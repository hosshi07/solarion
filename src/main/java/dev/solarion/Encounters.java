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
            if (!key.equals(RULES)) entries.put(key, GSON.fromJson(json, Profile.class));
        });
        profiles = Map.copyOf(entries);
        rules = settings;
    }

    static int crystalPoints() { return rules.points(); }

    static double factor(List<Double> species, CompoundTag overrides, PlayerData.Affinity affinity) {
        String key = affinity.name();
        double individual = overrides.getDouble(key);
        return overrides.contains(key, Tag.TAG_ANY_NUMERIC) && Double.isFinite(individual) && individual >= 0
                ? individual : species.get(affinity.ordinal());
    }

    static double factor(LivingEntity target, PlayerData.Affinity affinity) {
        var id = EntityType.getKey(target.getType());
        var profile = profiles.get(id);
        var guide = GuideData.DATA;
        var defaults = profile == null ? guide.resistances().getOrDefault(id.toString(), guide.neutral()) : profile.factors();
        return factor(defaults, target.getPersistentData().getCompound("solarion_resistance"), affinity);
    }

    static boolean ordinary(LivingEntity victim) {
        return victim instanceof Enemy && !GuideData.DATA.bosses().contains(EntityType.getKey(victim.getType()).toString());
    }

    static boolean canDropCrystal(LivingEntity target) {
        return ordinary(target) && rules.crystalChance() > 0;
    }

    private static ServerPlayer credited(DamageSource source, LivingEntity victim) {
        if (victim.level().isClientSide || !ordinary(victim)) return null;
        var killer = source.getEntity() instanceof ServerPlayer p ? p : victim.getKillCredit();
        return killer instanceof ServerPlayer player && !player.isSpectator() ? player : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void killed(LivingDeathEvent event) {
        var target = event.getEntity();
        var player = credited(event.getSource(), target);
        if (player == null) return;
        var profile = profiles.get(EntityType.getKey(target.getType()));
        int xp = rules.reward(Solarion.get(player).level(), profile == null ? rules.defaultLevel() : profile.level(),
                profile == null ? rules.defaultXp() : profile.xp());
        if (xp > 0) {
            Solarion.update(player, data -> data.gainExperience(xp));
            player.displayClientMessage(Component.translatable("message.solarion.defeat", target.getName(), xp), true);
        }
    }

    @SubscribeEvent public static void drops(LivingDropsEvent event) {
        var mob = event.getEntity();
        if (credited(event.getSource(), mob) == null || !mob.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)
                || !rules.drops(mob.getRandom().nextDouble())) return;
        event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), new ItemStack(Meadow.CRYSTAL.get())));
    }
}
