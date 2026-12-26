package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class GolemRewards extends SavedData {
    private static final String PARTICIPANTS = "solarion_participants";
    private static final String BOSS = "solarion:crystal_golem";
    private final CompoundTag pending;

    private GolemRewards(CompoundTag tag) { pending = tag; }

    private static GolemRewards get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GolemRewards::new,
                () -> new GolemRewards(new CompoundTag()), "solarion_golem_pending");
    }

    @Override public CompoundTag save(CompoundTag out) { return out.merge(pending); }

    private static boolean won(ServerPlayer p) {
        return Guide.book(Solarion.persisted(p)).getCompound("wins").getBoolean(BOSS);
    }

    private static void record(CrystalGolem boss, ServerPlayer p) {
        if (p.isSpectator()) return;
        var root = boss.getPersistentData();
        if (!root.contains(PARTICIPANTS)) root.put(PARTICIPANTS, new CompoundTag());
        root.getCompound(PARTICIPANTS).putBoolean(p.getStringUUID(), won(p));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void participate(LivingDamageEvent e) {
        if (e.getAmount() <= 0) return;
        var rules = GolemRules.DATA.rewards();
        var source = e.getSource().getEntity();
        if (rules.participateByAttack() && e.getEntity() instanceof CrystalGolem boss && source instanceof ServerPlayer p) {
            record(boss, p);
        }
        if (rules.participateByInjury() && source instanceof CrystalGolem boss && e.getEntity() instanceof ServerPlayer p) {
            record(boss, p);
        }
    }

    // Decide first wins before Encounters writes the killing player's level-cap flag.
    static void finish(CrystalGolem boss, ServerPlayer killer) {
        var server = boss.getServer();
        if (server == null || !boss.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        var participants = boss.getPersistentData().getCompound(PARTICIPANTS);
        var store = get(server);
        for (String id : participants.getAllKeys()) {
            var p = server.getPlayerList().getPlayer(UUID.fromString(id));
            boolean repeat = participants.getBoolean(id) || store.pending.contains(id) || (p != null && won(p));
            if (repeat) {
                boss.repeatLoot = true;
                continue;
            }
            if (p == null || !p.isAlive()) {
                store.pending.putBoolean(id, true);
                store.setDirty();
            } else {
                if (p != killer) unlock(p);
                grant(p);
            }
        }
    }

    static void join(ServerPlayer p) {
        var store = get(p.server);
        if (!store.pending.contains(p.getStringUUID())) return;
        store.pending.remove(p.getStringUUID());
        store.setDirty();
        unlock(p);
        grant(p);
    }

    private static void unlock(ServerPlayer p) {
        int oldCap = Encounters.cap(p);
        var book = Guide.book(Solarion.persisted(p));
        var wins = book.getCompound("wins");
        wins.putBoolean(BOSS, true);
        book.put("wins", wins);
        int newCap = Encounters.cap(p);
        Solarion.update(p, d -> GrowthConfig.advance(d, newCap));
        if (newCap > oldCap) {
            p.displayClientMessage(Component.translatable("message.solarion.unlock", oldCap, newCap), true);
        }
    }

    private static void grant(ServerPlayer p) {
        for (var item : new Item[]{Meadow.LARGE.get(), StoneCave.RADIANT_VIOLET_CORE.get()}) {
            var stack = new ItemStack(item);
            if (p.getInventory().getFreeSlot() >= 0 || p.getInventory().getSlotWithRemainingSpace(stack) >= 0) {
                p.getInventory().add(stack);
            }
            if (!stack.isEmpty()) {
                var overflow = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack, 0, 0, 0);
                overflow.setTarget(p.getUUID());
                overflow.setNoPickUpDelay();
                p.level().addFreshEntity(overflow);
            }
        }
        CraftJournal.scan(p);
    }

    static void drops(CrystalGolem boss, LivingDropsEvent event, ServerPlayer killer) {
        if (!boss.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        if (boss.getPersistentData().getCompound(PARTICIPANTS).isEmpty()) return;
        var rules = GolemRules.DATA.rewards();
        if (boss.repeatLoot) {
            if (boss.getRandom().nextDouble() < rules.coreChance()) {
                drop(event, StoneCave.RADIANT_VIOLET_CORE.get(), 1);
            }
            double bonus = killer != null && rules.boostRepeatCrystal() ? Growth.Node.LOOT.fraction(Solarion.get(killer)) : 0;
            var profile = Encounters.boss(boss);
            if (profile != null && profile.drops(boss.getRandom().nextDouble() / (1 + bonus))) {
                drop(event, Meadow.LARGE.get(), 1);
            }
        }
        int emeralds = Mth.nextInt(boss.getRandom(), rules.emeraldsMin(), rules.emeraldsMax());
        if (emeralds > 0) drop(event, Items.EMERALD, emeralds);
        if (boss.getRandom().nextDouble() < rules.gauntletChance()) {
            drop(event, StoneCave.CRYSTAL_GOLEM_GAUNTLET.get(), 1);
        }
    }

    private static void drop(LivingDropsEvent event, Item item, int count) {
        var mob = event.getEntity();
        while (count > 0) {
            var stack = new ItemStack(item, Math.min(item.getMaxStackSize(), count));
            event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), stack));
            count -= stack.getCount();
        }
    }
}
