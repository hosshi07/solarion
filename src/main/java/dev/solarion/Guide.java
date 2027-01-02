package dev.solarion;

import com.google.gson.JsonElement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.storage.loot.Deserializers;
import net.minecraft.world.level.storage.loot.LootDataManager;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static dev.solarion.GuideData.DATA;
import static dev.solarion.MagicConfig.*;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class Guide {
    enum Action { TALK, OPEN, RESEARCH, NAVIGATION }
    private static final Set<String> VOLCANO_ENTITIES = Set.of(
            "solarion:forge_upper", "solarion:forge_middle", "solarion:forge_deep",
            "solarion:forge_guardian_one", "solarion:forge_guardian_two", "solarion:furnace_heart");

    static void handle(ServerPlayer player, Action action) {
        if (action==Action.NAVIGATION && player!=null && player.isAlive() && !player.isSpectator()) {
            open(player,true);
            return;
        }
        if (player == null || (action==Action.TALK && Form.active(player)) || !player.isAlive() || player.isSpectator()) return;
        var anna = Magic.guide(player);
        if (anna == null || anna.isRemoved() || anna.level() != player.level()) return;
        if (action == Action.TALK) {
            anna.talk(player);
        } else if (action == Action.OPEN) open(player);
        else {
            var target = aim(player,RESEARCH_RANGE.get());
            boolean guided = MagicState.get(player).guided();
            if (!Survey.search(player,anna,guided ? target : null)) return;
            if (target==null) return;
            if (guided) research(player,target);
            else player.displayClientMessage(Component.translatable("message.solarion.guide"),true);
        }
    }

    static void say(ServerPlayer player, String key, Object... args) {
        PlayerSync.say(player, Component.translatable("anna.solarion." + key, args));
    }

    static CompoundTag book(CompoundTag persisted) {
        if (!persisted.contains("solarion_guide")) persisted.put("solarion_guide", new CompoundTag());
        return persisted.getCompound("solarion_guide");
    }

    static void open(ServerPlayer player) { open(player,false); }

    private static void open(ServerPlayer player,boolean navigation) {
        CraftJournal.scan(player);
        var snapshot = book(Solarion.persisted(player)).copy();
        var preview=DebugJournal.preview(player);
        if(preview!=null){
            for(String key:preview.getAllKeys())snapshot.put(key,preview.get(key).copy());
        }
        // Reuse the existing journal and packet. Send only known ability items, never undiscovered entries.
        var recorded=new CompoundTag();
        var found=snapshot.getCompound("materials");
        for(String id:AbilityCatalog.DATA.items().keySet())
            if(found.getBoolean(id))recorded.putBoolean(id,true);
        snapshot.put("materials",recorded);
        snapshot.putBoolean("navigation",navigation);
        snapshot.putBoolean("guided", MagicState.get(player).guided());
        snapshot.putInt("goal", RESEARCH_GOAL.get());
        Encounters.goals(player, snapshot);
        var entries = snapshot.getCompound("entries");
        int playerLevel = Solarion.get(player).level();
        for (String id : entries.getAllKeys()) {
            var entry = entries.getCompound(id);
            entry.putBoolean("boss",Encounters.bossId(id) || GuideData.DATA.bosses().contains(id)
                    || BossBars.DATA.themes().containsKey(net.minecraft.resources.ResourceLocation.tryParse(id)));
            entry.putInt("enemyLevel", Encounters.enemyLevel(id));
            entry.putInt("defeatXp", Encounters.defeatXp(id, playerLevel));
            // Always refresh tactic, species resistances, and loot data from live definitions so old saves stay accurate.
            // Keep read/pin status intact (stored separately in enemyMarks).
            entry.putString("tactic", DATA.tactics().getOrDefault(id, "general"));
            var species = Encounters.speciesFactors(id);
            if (species != null) {
                for (var affinity : PlayerData.Affinity.values())
                    entry.putDouble(affinity.name(), species.get(affinity.ordinal()));
            }
            EntityType.byString(id).ifPresent(type -> {
                var table = type.getDefaultLootTable();
                var freshDrops = new TreeSet<>(DATA.additionalDrops().getOrDefault(id, List.of()));
                try {
                    collectDrops(player.server.getLootData(), table, new HashSet<>(), freshDrops);
                } catch (RuntimeException e) {
                    Solarion.LOGGER.warn("Unable to inspect loot table for {}", id, e);
                }
                var rates = DropRates.read(player.server.getLootData(), table, id);
                String crystal = Meadow.CRYSTAL.getId().toString();
                String large = Meadow.LARGE.getId().toString();
                if (!DATA.bosses().contains(id) && !Encounters.bossId(id) && rates.contains(crystal))
                    freshDrops.add(crystal);
                if (rates.contains(large)) freshDrops.add(large);
                var list = new ListTag();
                freshDrops.forEach(item -> list.add(StringTag.valueOf(item)));
                entry.put("drops", list);
                entry.put("rates", rates);
                var boostable = new CompoundTag();
                for (String item : rates.getAllKeys())
                    if (Encounters.boostsSecondaryDrops(id) || item.equals(crystal) || item.equals(large))
                        boostable.putBoolean(item, true);
                entry.put("boostable", boostable);
            });
            if (id.equals(Meadow.GUARDIAN.getId().toString())) guardianDrops(entry,id);
            else if (id.equals(StoneCave.GOLEM.getId().toString())) golemDrops(entry,id);
            else if (VOLCANO_ENTITIES.contains(id)) volcanoDrops(entry,id);
            if (Encounters.boostsSecondaryDrops(id)) {
                var boostable = entry.getCompound("boostable");
                for (String item : entry.getCompound("rates").getAllKeys()) boostable.putBoolean(item, true);
                entry.put("boostable", boostable);
            }
            Revival.guideDrops(player.serverLevel(),player.blockPosition(),id,entry);
        }
        PlayerSync.openGuide(player, snapshot);
    }

    static LivingEntity aim(ServerPlayer player, double range) {
        var start = player.getEyePosition();
        var end = player.pick(range, 1, false).getLocation();
        var box = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1);
        var hit = ProjectileUtil.getEntityHitResult(player, start, end, box,
                entity -> (entity instanceof LivingEntity || entity instanceof net.minecraft.world.entity.boss.EnderDragonPart)
                        && entity.isPickable() && entity.isAlive()
                        && !entity.isSpectator(), start.distanceToSqr(end));
        var picked = hit == null ? null : hit.getEntity();
        var subject = picked instanceof net.minecraft.world.entity.boss.EnderDragonPart part ? part.parentMob : picked;
        if (!(subject instanceof LivingEntity target) || !(target instanceof Enemy) || !target.isAlive()
                || !player.hasLineOfSight(picked)) return null;
        return target;
    }

    static CompoundTag describeTarget(ServerPlayer player, LivingEntity target) {
        String id = EntityType.getKey(target.getType()).toString();
        var drops = new TreeSet<>(DATA.additionalDrops().getOrDefault(id, List.of()));
        try {
            collectDrops(player.server.getLootData(), target.getLootTable(), new HashSet<>(), drops);
        } catch (RuntimeException e) {
            Solarion.LOGGER.warn("Unable to inspect loot table for {}", id, e);
        }
        if (Encounters.canDropCrystal(target)) drops.add(Meadow.CRYSTAL.getId().toString());
        var boss = Encounters.boss(target);
        if (boss != null && boss.chance() > 0) drops.add(Meadow.LARGE.getId().toString());
        var entry = describe(id, drops);
        for (var affinity : PlayerData.Affinity.values()) entry.putDouble(affinity.name(), Encounters.factor(target, affinity));
        var rates = DropRates.read(player.server.getLootData(),target.getLootTable(),id);
        entry.put("rates",rates);
        var boostable = new CompoundTag();
        for (var key : rates.getAllKeys())
            if (Encounters.boostsSecondaryDrops(id) || key.equals(Meadow.CRYSTAL.getId().toString())
                    || key.equals(Meadow.LARGE.getId().toString())) boostable.putBoolean(key,true);
        entry.put("boostable",boostable);
        if (target instanceof FlowerGuardian) guardianDrops(entry,id);
        else if (target instanceof CrystalGolem) golemDrops(entry,id);
        else if (VOLCANO_ENTITIES.contains(id)) volcanoDrops(entry,id);
        return entry;
    }

    private static boolean isAllNeutral(CompoundTag entry) {
        for (var affinity : PlayerData.Affinity.values())
            if (Math.abs(entry.getDouble(affinity.name()) - 1.0) > 1e-6) return false;
        return true;
    }

    static void volcanoDrops(CompoundTag entry, String id) {
        if (!VOLCANO_ENTITIES.contains(id)) return;
        var drops = entry.getList("drops", net.minecraft.nbt.Tag.TAG_STRING);
        for (var item : DATA.additionalDrops().getOrDefault(id, List.of())) {
            var name = StringTag.valueOf(item);
            if (!drops.contains(name)) drops.add(name);
        }
        entry.put("drops", drops);
        var rates = entry.getCompound("rates");
        var cfg = ForgingRules.DATA;
        switch (id) {
            case "solarion:forge_upper" -> {
                rates.putDouble("solarion:volcano_slag_shard", 1.0);
                rates.putDouble("solarion:magma_beast_fang", cfg.fangDrop() > 0 ? 1.0 : 0.0);
                rates.putDouble("solarion:tempering_catalyst", cfg.catalystDrop());
            }
            case "solarion:forge_middle", "solarion:forge_deep" -> {
                rates.putDouble("solarion:volcano_slag_shard", 1.0);
                rates.putDouble("solarion:tempering_catalyst", cfg.catalystDrop());
            }
            case "solarion:furnace_heart" ->
                rates.putDouble("solarion:furnace_heart_core", cfg.repeatCore() > 0 ? 1.0 : 0.0);
            default -> {
                // First-clear guardian trophies and ingots intentionally stay unrated (conditional).
            }
        }
        entry.put("rates", rates);
    }

    private static void golemDrops(CompoundTag entry,String id) {
        String large=Meadow.LARGE.getId().toString();
        String core=StoneCave.RADIANT_VIOLET_CORE.getId().toString();
        String gauntlet=StoneCave.CRYSTAL_GOLEM_GAUNTLET.getId().toString();
        var drops=entry.getList("drops",net.minecraft.nbt.Tag.TAG_STRING);
        var rewards=new TreeSet<>(DATA.additionalDrops().getOrDefault(id,List.of()));
        rewards.add(large);
        rewards.add(core);
        rewards.add(gauntlet);
        for (var item:rewards) {
            var name=StringTag.valueOf(item);
            if (!drops.contains(name)) drops.add(name);
        }
        var rates=entry.getCompound("rates");
        Encounters.crystalRates(id,rates);
        rates.putDouble(core,GolemRules.DATA.rewards().coreChance());
        rates.putDouble(gauntlet,GolemRules.DATA.rewards().gauntletChance());
        rates.putDouble("minecraft:emerald",GolemRules.DATA.rewards().emeraldsMax()>0?1:0);
        var boostable=entry.getCompound("boostable");
        boostable.putBoolean(large,GolemRules.DATA.rewards().boostRepeatCrystal());
        entry.put("boostable",boostable);
        entry.put("rates",rates);
        entry.put("drops",drops);
        entry.putBoolean("golem",true);
    }

    private static void guardianDrops(CompoundTag entry,String id) {
        String large=Meadow.LARGE.getId().toString();
        var drops=entry.getList("drops",net.minecraft.nbt.Tag.TAG_STRING);
        var rewards=new TreeSet<>(DATA.additionalDrops().getOrDefault(id,List.of()));
        rewards.add(large);
        for (var item:rewards) {
            var name=StringTag.valueOf(item);
            if (!drops.contains(name)) drops.add(name);
        }
        var rates=entry.getCompound("rates");
        Encounters.crystalRates(id,rates);
        rates.putDouble(Meadow.CORE.getId().toString(),1);
        rates.putDouble(Meadow.PETAL.getId().toString(),1);
        rates.putDouble(Meadow.BOX.getId().toString(),PetalRules.DATA.boxChance());
        rates.putDouble("minecraft:emerald",PetalRules.DATA.emeralds()>0?1:0);
        var boostable=entry.getCompound("boostable");
        boostable.putBoolean(large,PetalRules.DATA.boostRepeatCrystal());
        entry.put("boostable",boostable);
        entry.put("rates",rates);
        entry.put("drops",drops);
        entry.putBoolean("guardian",true);
    }

    static void researchNearby(ServerPlayer player, java.util.Map<String,LivingEntity> targets) {
        var book = book(Solarion.persisted(player));
        var known = book.getCompound("entries");
        int count = 0;
        LivingEntity first = null;
        for (var pair : targets.entrySet()) {
            if (known.contains(pair.getKey())) continue;
            if (record(book, pair.getKey(), describeTarget(player, pair.getValue()))) {
                if (count++ == 0) first = pair.getValue();
            }
        }
        if (count == 0) return;
        int reward = (int)Math.min(Integer.MAX_VALUE, (long)RESEARCH_XP.get() * count);
        long before=Solarion.get(player).experience();
        Solarion.update(player, old -> old.awardResearch(reward));
        long received=Solarion.get(player).experience()-before;
        if (count == 1) say(player, "researched", first.getType().getDescription());
        else say(player, "researched_many", count);
        if (received > 0) player.displayClientMessage(Component.translatable("message.solarion.research_xp", received), true);
    }

    private static void research(ServerPlayer player, LivingEntity target) {
        String id = EntityType.getKey(target.getType()).toString();
        var book = book(Solarion.persisted(player));
        var entry = describeTarget(player,target);
        int reward = RESEARCH_XP.get();
        if (record(book, id, entry)) {
            long before=Solarion.get(player).experience();
            Solarion.update(player, old -> old.awardResearch(reward));
            long received=Solarion.get(player).experience()-before;
            say(player, "researched", target.getType().getDescription());
            if (received>0) player.displayClientMessage(Component.translatable("message.solarion.research_xp",received),true);
        } else {
            // Refresh the last observed individual without granting another discovery reward.
            var entries = book.getCompound("entries");
            boolean changed = !entry.equals(entries.getCompound(id));
            if (changed) entries.put(id, entry);
        }
    }

    static CompoundTag describe(String id, Set<String> drops) {
        var entry = new CompoundTag();
        var factors = DATA.resistances().getOrDefault(id, DATA.neutral());
        for (var affinity : PlayerData.Affinity.values()) entry.putDouble(affinity.name(), factors.get(affinity.ordinal()));
        var items = new ListTag();
        drops.forEach(item -> items.add(StringTag.valueOf(item)));
        entry.put("drops", items);
        entry.putString("tactic", DATA.tactics().getOrDefault(id, "general"));
        return entry;
    }

    static boolean record(CompoundTag book, String id, CompoundTag entry) {
        if (!book.contains("entries")) book.put("entries", new CompoundTag());
        var entries = book.getCompound("entries");
        if (entries.contains(id)) return false;
        entries.put(id, entry);
        CraftJournal.newEnemy(book, id);
        return true;
    }

    // Inspect possible items, including conditional drops, without rolling loot or changing RNG.
    private static void collectDrops(LootDataManager loot, ResourceLocation id, Set<ResourceLocation> seen, Set<String> drops) {
        if (!seen.add(id)) return;
        var json = Deserializers.createLootTableSerializer().create().toJsonTree(loot.getLootTable(id));
        inspect(json, drops, ref -> collectDrops(loot, ref, seen, drops));
    }

    static void inspect(JsonElement node, Set<String> drops, java.util.function.Consumer<ResourceLocation> reference) {
        if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(child -> inspect(child, drops, reference));
        } else if (node.isJsonObject()) {
            var obj = node.getAsJsonObject();
            if (obj.has("type") && obj.has("name")) {
                String name = obj.get("name").getAsString();
                switch (obj.get("type").getAsString()) {
                    case "minecraft:item" -> drops.add(name);
                    case "minecraft:loot_table" -> reference.accept(ResourceLocation.tryParse(name));
                }
            }
            for (String field : List.of("pools", "entries", "children"))
                if (obj.has(field)) inspect(obj.get(field), drops, reference);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!DATA.bosses().contains(EntityType.getKey(victim.getType()).toString())) return;
        var player = event.getSource().getEntity() instanceof ServerPlayer killer ? killer : victim.getKillCredit();
        if (player instanceof ServerPlayer server && MagicState.get(server).guided()) {
            book(Solarion.persisted(server)).putBoolean("boss", true);
            say(server, "victory", victim.getName());
        }
    }
}
