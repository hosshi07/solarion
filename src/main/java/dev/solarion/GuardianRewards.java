package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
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

import static dev.solarion.PetalRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class GuardianRewards extends SavedData {
    private static final String PARTICIPANTS="solarion_participants";
    private static final String BOSS="solarion:flower_guardian";
    private final CompoundTag pending;

    private GuardianRewards(CompoundTag tag) { pending=tag; }

    private static GuardianRewards get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GuardianRewards::new,
                ()->new GuardianRewards(new CompoundTag()),"solarion_guardian_pending");
    }

    @Override public CompoundTag save(CompoundTag out) { return out.merge(pending); }

    private static boolean won(ServerPlayer p) {
        return Guide.book(Solarion.persisted(p)).getCompound("wins").getBoolean(BOSS);
    }

    private static void record(FlowerGuardian boss,ServerPlayer p) {
        if (p.isSpectator()) return;
        var root=boss.getPersistentData();
        if (!root.contains(PARTICIPANTS)) root.put(PARTICIPANTS,new CompoundTag());
        root.getCompound(PARTICIPANTS).putBoolean(p.getStringUUID(),won(p));
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void participate(LivingDamageEvent e) {
        if (e.getAmount()<=0) return;
        var source=e.getSource().getEntity();
        if (DATA.participateByAttack() && e.getEntity() instanceof FlowerGuardian boss && source instanceof ServerPlayer p)
            record(boss,p);
        if (DATA.participateByInjury() && source instanceof FlowerGuardian boss && e.getEntity() instanceof ServerPlayer p)
            record(boss,p);
    }

    // Decide first wins before Encounters writes the killing player's level-cap flag.
    static void finish(FlowerGuardian boss,ServerPlayer killer) {
        var server=boss.getServer();
        if (server==null || !boss.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        var participants=boss.getPersistentData().getCompound(PARTICIPANTS);
        var store=get(server);
        for (String id:participants.getAllKeys()) {
            var p=server.getPlayerList().getPlayer(UUID.fromString(id));
            boolean repeat=participants.getBoolean(id) || store.pending.contains(id) || p!=null && won(p);
            if (repeat) {
                boss.repeatLoot=true;
                continue;
            }
            if (p==null || !p.isAlive()) {
                store.pending.putBoolean(id,true);
                store.setDirty();
            } else {
                if (p!=killer) unlock(p);
                grant(p);
            }
        }
    }

    static void join(ServerPlayer p) {
        var store=get(p.server);
        if (!store.pending.contains(p.getStringUUID())) return;
        store.pending.remove(p.getStringUUID());
        store.setDirty();
        unlock(p);
        grant(p);
    }

    private static void unlock(ServerPlayer p) {
        var book=Guide.book(Solarion.persisted(p));
        var wins=book.getCompound("wins");
        wins.putBoolean(BOSS,true);
        book.put("wins",wins);
        book.putBoolean("boss",true);
        Solarion.update(p,d->GrowthConfig.advance(d,Encounters.cap(p)));
    }

    private static void grant(ServerPlayer p) {
        for (var item:new Item[]{Meadow.LARGE.get(),Meadow.CORE.get(),Meadow.PETAL.get()}) {
            var stack=new ItemStack(item);
            // Creative Inventory.add silently discards rejected stacks when full.
            if (p.getInventory().getFreeSlot()>=0 || p.getInventory().getSlotWithRemainingSpace(stack)>=0)
                p.getInventory().add(stack);
            if (!stack.isEmpty()) {
                var overflow=new ItemEntity(p.level(),p.getX(),p.getY(),p.getZ(),stack,0,0,0);
                overflow.setTarget(p.getUUID());
                overflow.setNoPickUpDelay();
                p.level().addFreshEntity(overflow);
            }
        }
        CraftJournal.scan(p);
    }

    static void drops(FlowerGuardian boss,LivingDropsEvent event,ServerPlayer killer) {
        if (!boss.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        if (boss.getPersistentData().getCompound(PARTICIPANTS).isEmpty()) return;
        if (boss.repeatLoot) {
            drop(event,Meadow.CORE.get(),1);
            drop(event,Meadow.PETAL.get(),1);
            double bonus=killer!=null && DATA.boostRepeatCrystal()?Growth.Node.LOOT.fraction(Solarion.get(killer)):0;
            var profile=Encounters.boss(boss);
            if (profile!=null && profile.drops(boss.getRandom().nextDouble()/(1+bonus)))
                drop(event,Meadow.LARGE.get(),1);
        }
        drop(event,Items.EMERALD,DATA.emeralds());
        if (boss.getRandom().nextDouble()<DATA.boxChance()) drop(event,Meadow.BOX.get(),1);
    }

    private static void drop(LivingDropsEvent event,Item item,int count) {
        var mob=event.getEntity();
        while (count>0) {
            var stack=new ItemStack(item,Math.min(item.getMaxStackSize(),count));
            event.getDrops().add(new ItemEntity(mob.level(),mob.getX(),mob.getY(),mob.getZ(),stack));
            count-=stack.getCount();
        }
    }
}
