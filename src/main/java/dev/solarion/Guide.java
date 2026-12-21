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
    enum Action { TALK, OPEN, RESEARCH }

    static void handle(ServerPlayer player, Action action) {
        if (player == null || Form.active(player) || !player.isAlive() || player.isSpectator()) return;
        var anna = Magic.guide(player);
        if (anna == null || anna.isRemoved() || anna.level() != player.level()) return;
        if (action == Action.TALK) {
            anna.talk(player);
        } else if (action == Action.OPEN) open(player);
        else if (!MagicState.get(player).guided()) {
            player.displayClientMessage(Component.translatable("message.solarion.guide"), true);
        } else research(player);
    }

    static void say(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("anna.solarion." + key, args));
    }

    static CompoundTag book(CompoundTag persisted) {
        if (!persisted.contains("solarion_guide")) persisted.put("solarion_guide", new CompoundTag());
        return persisted.getCompound("solarion_guide");
    }

    static void open(ServerPlayer player) {
        var snapshot = book(Solarion.persisted(player)).copy();
        snapshot.putBoolean("guided", MagicState.get(player).guided());
        snapshot.putInt("goal", RESEARCH_GOAL.get());
        Encounters.goals(player, snapshot);
        PlayerSync.openGuide(player, snapshot);
    }

    private static void research(ServerPlayer player) {
        var start = player.getEyePosition();
        var end = player.pick(RESEARCH_RANGE.get(), 1, false).getLocation();
        var box = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1);
        var hit = ProjectileUtil.getEntityHitResult(player, start, end, box,
                entity -> entity instanceof LivingEntity && entity.isPickable() && entity.isAlive()
                        && !entity.isSpectator(), start.distanceToSqr(end));
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target) || !(target instanceof Enemy)
                || !player.hasLineOfSight(target)) {
            player.displayClientMessage(Component.translatable("anna.solarion.aim", RESEARCH_RANGE.get()), true);
            return;
        }
        String id = EntityType.getKey(target.getType()).toString();
        var book = book(Solarion.persisted(player));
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
        int reward = RESEARCH_XP.get();
        if (record(book, id, entry)) {
            Solarion.update(player, old -> old.awardResearch(reward));
            say(player, "researched", target.getType().getDescription(), reward, Component.keybind("key.solarion.guide"));
        } else {
            // Refresh the last observed individual without granting another discovery reward.
            var entries = book.getCompound("entries");
            boolean changed = !entry.equals(entries.getCompound(id));
            if (changed) entries.put(id, entry);
            player.displayClientMessage(Component.translatable(changed ? "anna.solarion.updated" : "anna.solarion.known",
                    target.getName()), true);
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
