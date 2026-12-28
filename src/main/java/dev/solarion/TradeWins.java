package dev.solarion;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** Personal trading milestones do not change the level cap or award boss loot. */
@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class TradeWins {
    private record History(List<String> forgeStages,String shrineVictory){}
    private static final History HISTORY=FormDefinitions.read("/solarion-trade-history.json",History.class);
    private static final String PARTICIPANTS="solarionTradeParticipants";
    private static final Set<String> TARGETS=new HashSet<>();
    static {
        TradeCatalog.DATA.offers().forEach(o->TARGETS.addAll(o.wins()));
        TradeCatalog.DATA.books().values().forEach(b->TARGETS.addAll(b.wins()));
    }
    private static String id(LivingEntity entity){
        return EntityType.getKey(entity.getType()).toString();
    }
    private static void record(LivingEntity boss,ServerPlayer player){
        if(player.isSpectator())return;
        var tag=boss.getPersistentData();
        var members=tag.getCompound(PARTICIPANTS);
        members.putBoolean(player.getStringUUID(),true);
        tag.put(PARTICIPANTS,members);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent event){
        if(event.getAmount()>0 && event.getSource().getEntity() instanceof ServerPlayer p
                && TARGETS.contains(id(event.getEntity())))record(event.getEntity(),p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void defeat(LivingDeathEvent event){
        var boss=event.getEntity();
        if(!(boss.level() instanceof ServerLevel w) || !TARGETS.contains(id(boss)))return;
        if(event.getSource().getEntity() instanceof ServerPlayer p)record(boss,p);
        var state=TradeTownContent.BuiltState.get(w.getServer().overworld());
        for(String uuid:boss.getPersistentData().getCompound(PARTICIPANTS).getAllKeys()){
            var wins=state.victories.getCompound(uuid);
            wins.putBoolean(id(boss),true);
            state.victories.put(uuid,wins);
            state.setDirty();
        }
    }
    static boolean meets(ServerPlayer p,List<String> conditions){
        if(conditions.isEmpty())return true;
        var root=Solarion.persisted(p);
        var wins=Guide.book(root).getCompound("wins");
        var trade=TradeTownContent.BuiltState.get(p.server.overworld()).victories.getCompound(p.getStringUUID());
        return conditions.stream().allMatch(key->{
            if(wins.getBoolean(key) || trade.getBoolean(key))return true;
            int layer=HISTORY.forgeStages.indexOf(key);
            if(layer>=0)return ForgeProgress.stage(root)>layer;
            return key.equals(HISTORY.shrineVictory) && root.getBoolean(ShrineChest.RECEIVED);
        });
    }
}
