package dev.solarion;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.solarion.LawTempleEntities.ArchangelBoss;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class TempleRewards {
    private static final String MEMBERS="lawParticipants", CLAIM="lawReward", PENDING="lawPending";

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e){
        if(e.getAmount()<=0 || !(e.getEntity() instanceof ArchangelBoss boss)
                || !(e.getSource().getEntity() instanceof ServerPlayer p) || p.isSpectator())return;
        record(boss,p);
    }
    private static void record(ArchangelBoss boss,ServerPlayer player){
        var tag=boss.getPersistentData();
        var members=tag.getCompound(MEMBERS);
        members.putBoolean(player.getStringUUID(),true);
        tag.put(MEMBERS,members);
    }

    // World ledger reserves one delivery per UUID even if a contributor is offline at the kill.
    static boolean reserve(CompoundTag ledger,String uuid){
        if(ledger.contains(uuid))return false;
        ledger.putBoolean(uuid,true);
        return true;
    }
    static void finish(ServerLevel w,LawTemple site,ArchangelBoss boss,ServerPlayer killer){
        if(killer!=null)record(boss,killer);
        var access=site.trials.getCompound("volcanoAccess");
        for(String uuid:boss.getPersistentData().getCompound(MEMBERS).getAllKeys())
            access.putBoolean(uuid,true);
        site.trials.put("volcanoAccess",access);
        site.setDirty();
        if(!w.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return;
        var ledger=site.trials.getCompound(CLAIM);
        boolean repeat=false;
        for(String uuid:boss.getPersistentData().getCompound(MEMBERS).getAllKeys()){
            if(!reserve(ledger,uuid))repeat=true;
        }
        site.trials.put(CLAIM,ledger);
        site.setDirty();
        boss.getPersistentData().putBoolean("lawRepeat",repeat);
    }

    // The remaining item counts live beside the inventory, never in a public item entity.
    @SubscribeEvent public static void deliver(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()
                || p.isSpectator() || p.tickCount%20!=0)return;
        var root=Solarion.persisted(p);
        var site=LawTemple.get(p.serverLevel());
        var ledger=site.trials.getCompound(CLAIM);
        String uuid=p.getStringUUID();
        if(ledger.getBoolean(uuid)){
            int oldCap=Encounters.cap(p);
            var book=Guide.book(root);
            var wins=book.getCompound("wins");
            if(!wins.getBoolean("solarion:archangel")){
                wins.putBoolean("solarion:archangel",true);
                book.put("wins",wins);
                int newCap=Encounters.cap(p);
                Solarion.update(p,d->GrowthConfig.advance(d,newCap));
                if(newCap>oldCap){
                    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.solarion.unlock",oldCap,newCap),true);
                }
            }
            if(!root.getBoolean(CLAIM)){
                var pending=new CompoundTag();
                LawTempleContent.CFG.firstReward().forEach(pending::putInt);
                root.put(PENDING,pending);
                root.putBoolean(CLAIM,true);
                LawTemple.message(p,"law_reward");
            }
            ledger.putBoolean(uuid,false);
            site.setDirty();
        }
        if(!root.contains(PENDING))return;
        var pending=root.getCompound(PENDING);
        deliverItems(p,pending);
        if(pending.isEmpty())root.remove(PENDING);
        else if(p.tickCount%100==0)LawTemple.message(p,"law_pending");
    }

    static void deliverItems(ServerPlayer p,CompoundTag pending){
        boolean changed=false;
        for(String key:new HashSet<>(pending.getAllKeys())){
            var item=ForgeRegistries.ITEMS.getValue(key.contains(":")?net.minecraft.resources.ResourceLocation.tryParse(key):Meadow.id(key));
            if(item==null)continue;
            var stack=new ItemStack(item,pending.getInt(key));
            var inv=p.getInventory();
            // Use a specific slot to avoid creative mode silently discarding a remainder.
            int slot=inv.getSlotWithRemainingSpace(stack);
            if(slot<0)slot=inv.getFreeSlot();
            if(slot<0)continue;
            int amount=Math.min(stack.getCount(),stack.getMaxStackSize()-inv.getItem(slot).getCount());
            if(amount<=0)continue;
            if(inv.getItem(slot).isEmpty())inv.setItem(slot,stack.split(amount));
            else {inv.getItem(slot).grow(amount);stack.shrink(amount);}
            changed=true;
            if(stack.isEmpty())pending.remove(key);else pending.putInt(key,stack.getCount());
        }
        if(changed){
            p.getInventory().setChanged();
            CraftJournal.scan(p);
        }
    }
}
