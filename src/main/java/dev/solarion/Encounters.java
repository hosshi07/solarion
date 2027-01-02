package dev.solarion;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class Encounters extends SimpleJsonResourceReloadListener {
    record Profile(int level, int xp, List<Double> factors) {
        Profile {
            if (level < 1 || xp < 0 || factors.size() != PlayerData.Affinity.values().length
                    || factors.stream().anyMatch(n -> !Double.isFinite(n) || n < 0))
                throw new IllegalArgumentException("Invalid Solarion encounter profile");
            factors = List.copyOf(factors);
        }
    }

    record Rules(int defaultLevel, int defaultXp, int weakerBy, int noXpBy, double reducedRate,
                 double crystalChance, int points) {
        Rules {
            if (defaultLevel < 1 || defaultXp < 0 || weakerBy < 1 || noXpBy <= weakerBy
                    || !(reducedRate >= 0 && reducedRate <= 1) || !(crystalChance >= 0 && crystalChance <= 1)
                    || points < 1) throw new IllegalArgumentException("Invalid Solarion encounter settings");
        }

        int reward(int playerLevel, int enemyLevel, int xp) {
            int gap = playerLevel - enemyLevel;
            if (gap >= noXpBy) return 0;
            return gap >= weakerBy ? (int) Math.floor(xp * reducedRate) : xp;
        }

        boolean drops(double roll) { return roll < crystalChance; }
    }

    record Boss(int cap, double chance) {
        Boss {
            if (cap < 1 || !(chance >= 0 && chance <= 1)) throw new IllegalArgumentException("Invalid boss reward");
        }
        boolean drops(double roll) { return roll < chance; }
    }

    record Progression(int initialCap, int largePoints, Map<String, Boss> bosses) {
        Progression {
            if (initialCap < 1 || largePoints < 1) throw new IllegalArgumentException("Invalid progression");
            bosses = Map.copyOf(bosses);
        }

        int cap(CompoundTag wins) {
            int result = initialCap;
            for (var entry : bosses.entrySet())
                if (wins.getBoolean(entry.getKey())) result = Math.max(result, entry.getValue().cap());
            return result;
        }
    }

    private static final ResourceLocation PROGRESSION = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "progression");
    private static volatile Progression progression;
    private static final Gson GSON = new Gson();
    private static final ResourceLocation RULES = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "rules");
    private static volatile Rules rules;
    private static volatile Map<ResourceLocation, Profile> profiles = Map.of();

    private Encounters() { super(GSON, "solarion_encounters"); }

    @SubscribeEvent public static void reload(AddReloadListenerEvent event) {
        event.addListener(new Encounters());
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        var settings = GSON.fromJson(files.get(RULES), Rules.class);
        if (settings == null) throw new IllegalArgumentException("Missing Solarion encounter settings");
        var entries = new HashMap<ResourceLocation, Profile>();
        files.forEach((key, json) -> {
            if (!key.equals(RULES) && !key.equals(PROGRESSION)) entries.put(key, GSON.fromJson(json, Profile.class));
        });
        var stages = GSON.fromJson(files.get(PROGRESSION), Progression.class);
        for (String id : stages.bosses().keySet())
            if (!entries.containsKey(ResourceLocation.tryParse(id)))
                throw new IllegalArgumentException("Missing encounter profile for " + id);
        progression = stages;
        profiles = Map.copyOf(entries);
        rules = settings;
    }

    static final String ABYSS = "solarion:deep_sea_whale";

    // The city keeps the authoritative list, including victories saved before this unlock.
    static void syncAbyssVictory(ServerPlayer player) {
        var book = Guide.book(Solarion.persisted(player));
        var wins = book.getCompound("wins");
        if (wins.getBoolean(ABYSS) || !DeepSeaCity.get(player.server.overworld()).won(player.getUUID())) return;
        int before = progression.cap(wins);
        wins.putBoolean(ABYSS, true);
        book.put("wins", wins);
        int after = progression.cap(wins);
        if (after > before) {
            player.displayClientMessage(Component.translatable("message.solarion.unlock", before, after), false);
        }
    }

    static int cap(ServerPlayer player) {
        return progression.cap(Guide.book(Solarion.persisted(player)).getCompound("wins"));
    }

    static void goals(ServerPlayer player, CompoundTag snapshot) {
        int cap = Math.max(Solarion.get(player).level(), cap(player));
        snapshot.putInt("cap", cap);
        progression.bosses().entrySet().stream().filter(e -> e.getValue().cap() > cap)
                .min(java.util.Comparator.comparingInt(e -> e.getValue().cap())).ifPresent(e -> {
                    snapshot.putString("nextBoss", e.getKey());
                    snapshot.putInt("nextCap", e.getValue().cap());
                });
    }

    static boolean bossId(String id){return progression.bosses().containsKey(id);}
    static Boss boss(LivingEntity mob) {
        return progression.bosses().get(EntityType.getKey(mob.getType()).toString());
    }

    static int largePoints() { return progression.largePoints(); }
    static int crystalPoints() { return rules.points(); }

    static double factor(List<Double> species, CompoundTag overrides, PlayerData.Affinity affinity) {
        String key = affinity.name();
        double individual = overrides.getDouble(key);
        return overrides.contains(key, Tag.TAG_ANY_NUMERIC) && Double.isFinite(individual) && individual >= 0
                ? individual : species.get(affinity.ordinal());
    }

    static List<Double> speciesFactors(String id) {
        var key = ResourceLocation.tryParse(id);
        var profile = key == null ? null : profiles.get(key);
        return profile != null ? profile.factors() : null;
    }

    static double factor(LivingEntity target, PlayerData.Affinity affinity) {
        var id = EntityType.getKey(target.getType());
        var profile = profiles.get(id);
        var guide = GuideData.DATA;
        var defaults = profile == null ? guide.resistances().getOrDefault(id.toString(), guide.neutral()) : profile.factors();
        return factor(defaults, target.getPersistentData().getCompound("solarion_resistance"), affinity);
    }

    static boolean ordinary(LivingEntity victim) {
        return victim instanceof Enemy && boss(victim) == null && !GuideData.DATA.bosses().contains(EntityType.getKey(victim.getType()).toString());
    }

    static boolean canDropCrystal(LivingEntity target) {
        return ordinary(target) && rules.crystalChance() > 0;
    }

    static boolean boostsSecondaryDrops(String id) {
        var key = ResourceLocation.tryParse(id);
        return key != null && Solarion.ID.equals(key.getNamespace())
                && (Meadow.MOBS.containsKey(key.getPath()) || HereticForest.MOBS.containsKey(key.getPath())
                    || id.equals(HereticForest.ELDER_VAMPIRE.getId().toString()));
    }

    static int defeatXp(String id, int playerLevel) {
        var key = ResourceLocation.tryParse(id);
        if (key == null) return 0;
        var profile = profiles.get(key);
        if (progression.bosses().containsKey(id) || "solarion:archangel".equals(id) && profile!=null) return Adventure.DATA.reward(profile.xp(),true);
        // Bosses tracked only by the guide are excluded from ordinary kill rewards.
        if (GuideData.DATA.bosses().contains(id)) return 0;
        int xp = profile == null ? rules.defaultXp() : profile.xp();
        return rules.reward(playerLevel, enemyLevel(id), Adventure.DATA.reward(xp,false));
    }

    static int enemyLevel(String id) {
        var key = ResourceLocation.tryParse(id);
        var profile = key == null ? null : profiles.get(key);
        return profile == null ? rules.defaultLevel() : profile.level();
    }

    private static ServerPlayer credited(DamageSource source, LivingEntity victim) {
        if (victim.level().isClientSide || (!ordinary(victim) && boss(victim) == null && !(victim instanceof LawTempleEntities.ArchangelBoss))) return null;
        var killer = source.getEntity() instanceof ServerPlayer p ? p : victim.getKillCredit();
        return killer instanceof ServerPlayer player && !player.isSpectator() ? player : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void killed(LivingDeathEvent event) {
        var target = event.getEntity();
        // Only the registered arena whale may grant a victory, after death is confirmed.
        if (target instanceof DeepSeaWhaleEntity) return;
        var player = credited(event.getSource(), target);
        if(target instanceof LawTempleEntities.LawAngelMob angel && target.level() instanceof net.minecraft.server.level.ServerLevel w
                && w.dimension()==net.minecraft.world.level.Level.OVERWORLD)TempleTrials.defeated(w,angel,player);
        if (target instanceof FlowerGuardian boss) GuardianRewards.finish(boss,player);
        if (target instanceof CrystalGolem golem) GolemRewards.finish(golem,player);
        if (player == null) return;
        String id = EntityType.getKey(target.getType()).toString();
        var reward = boss(target);
        var notice = Component.empty();
        if (reward != null) {
            int oldCap = cap(player);
            var book = Guide.book(Solarion.persisted(player));
            var wins = book.getCompound("wins");
            wins.putBoolean(id, true);
            book.put("wins", wins);
            if (cap(player) > oldCap)
                notice.append(Component.translatable("message.solarion.unlock", oldCap, cap(player)));
        }
        int xp = defeatXp(id, Solarion.get(player).level());
        if (xp > 0 || reward != null) {
            long before=Solarion.get(player).experience();
            Solarion.update(player, data -> xp == 0 ? GrowthConfig.advance(data, cap(player)) : data.gainExperience(xp));
            var defeat = Component.translatable("message.solarion.defeat",target.getName(),Solarion.get(player).experience()-before);
            if (!notice.getSiblings().isEmpty()) defeat.append("\n").append(notice);
            player.displayClientMessage(defeat,true);
        }
    }

    static void crystalRates(String id, CompoundTag rates) {
        var boss = progression.bosses().get(id);
        if (boss!=null && boss.chance()==0) return;
        if (boss!=null) rates.putDouble(Meadow.LARGE.getId().toString(),boss.chance());
        else rates.putDouble(Meadow.CRYSTAL.getId().toString(),rules.crystalChance());
    }

    // Only retry a missing secondary item, with odds conditional on the first roll failing.
    static double retry(double base, double bonus) {
        return base>=1 ? 0 : Math.min(1,base*bonus/(1-base));
    }

    @SubscribeEvent public static void drops(LivingDropsEvent event) {
        var mob = event.getEntity();
        var player = credited(event.getSource(),mob);
        if(mob instanceof LawTempleEntities.ArchangelBoss){
            if(!mob.getPersistentData().getBoolean("lawRepeat"))event.getDrops().clear();
            return;
        }
        if (mob instanceof FlowerGuardian guardian) {
            GuardianRewards.drops(guardian,event,player);
            return;
        }
        if (mob instanceof CrystalGolem golem) {
            GolemRewards.drops(golem,event,player);
            return;
        }
        if (player == null || !mob.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        var boss = boss(mob);
        double roll = mob.getRandom().nextDouble();
        double bonus = Growth.Node.LOOT.fraction(Solarion.get(player));
        if (bonus>0 && boostsSecondaryDrops(EntityType.getKey(mob.getType()).toString())) {
            var rates = DropRates.read(player.server.getLootData(),mob.getLootTable(),EntityType.getKey(mob.getType()).toString());
            for (var id : rates.getAllKeys()) {
                if (id.equals(Meadow.CRYSTAL.getId().toString())) continue;
                var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
                if (item!=null && event.getDrops().stream().noneMatch(d->d.getItem().is(item))
                        && mob.getRandom().nextDouble()<retry(rates.getDouble(id),bonus))
                    event.getDrops().add(new ItemEntity(mob.level(),mob.getX(),mob.getY(),mob.getZ(),new ItemStack(item)));
            }
        }
        if (roll >= (boss==null ? rules.crystalChance() : boss.chance())*(1+bonus)) return;
        var crystal = boss == null ? Meadow.CRYSTAL : Meadow.LARGE;
        event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), new ItemStack(crystal.get())));
    }
}
