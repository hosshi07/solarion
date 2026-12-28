package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.solarion.ShrineRules.DATA;
import static dev.solarion.ShrineContent.Role.*;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class AbandonedShrine extends SavedData {
    private static final String KEY="solarion_abandoned_shrine";
    private final ShrineSite.Search search=new ShrineSite.Search();
    private final Map<String,Long> missingSince=new HashMap<>();
    private final CompoundTag actors;
    final ShrineCycle cycle;
    private BlockPos origin;
    private int attempt;
    private ShrineSite site;
    private boolean restorePending;

    static AbandonedShrine get(ServerLevel w){
        return w.getServer().overworld().getDataStorage().computeIfAbsent(AbandonedShrine::new,
                ()->new AbandonedShrine(new CompoundTag()),KEY);
    }
    public static Optional<ShrineSite> location(ServerLevel w){return Optional.ofNullable(get(w).site);}
    static boolean searchFailed(ServerLevel w){
        var shrine=get(w);
        return shrine.site==null && shrine.attempt>=DATA.attempts();
    }
    public static boolean sealed(ServerLevel w){return get(w).cycle.sealed();}
    public static boolean enterable(ServerLevel w){return get(w).cycle.enter();}
    AbandonedShrine(CompoundTag t){
        if(t.contains("origin"))origin=BlockPos.of(t.getLong("origin"));
        attempt=t.getInt("attempt");
        if(t.contains("site"))site=ShrineSite.read(t.getCompound("site"));
        restorePending=site!=null;
        actors=t.getCompound("actors");
        cycle=new ShrineCycle(t);
    }
    @Override public CompoundTag save(CompoundTag t){
        if(origin!=null)t.putLong("origin",origin.asLong());
        t.putInt("attempt",attempt);
        if(site!=null)t.put("site",site.save());
        t.put("actors",actors.copy());
        cycle.save(t);
        return t;
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel w)
                || w.dimension()!=Level.OVERWORLD || w.getGameTime()%DATA.interval()!=0)return;
        get(w).update(w);
    }
    private void update(ServerLevel w){
        if(site==null){
            if(origin==null){origin=w.getSharedSpawnPos();setDirty();}
            if(attempt>=DATA.attempts() || !search.advance(w,origin,attempt))return;
            site=search.finish(w);
            attempt++;
            setDirty();
            if(site!=null){
                ShrineContent.get().place(w,site);
                changed(w);
                Solarion.LOGGER.info("Abandoned shrine at {} (spawn {})",site.center(),origin);
            }else if(attempt==DATA.attempts())Solarion.LOGGER.warn("No suitable site for abandoned shrine near {}",origin);
            return;
        }
        if(restorePending && site.loaded(w)){
            ShrineContent.get().restore(w,site,cycle.sealed(),cycle.enter());
            restorePending=false;
        }
        if(cycle.reset(w.getGameTime()))changed(w);
        boolean active=false,approach=false;
        for(var p:w.players()){
            if(!p.isAlive() || p.isSpectator())continue;
            if(site.center().closerToCenterThan(p.position(),DATA.activation()))active=true;
            if(site.hall().closerToCenterThan(p.position(),DATA.approach()))approach=true;
        }
        if(!active || w.getDifficulty()==Difficulty.PEACEFUL)return;
        for(int i=0;i<site.shrines().size();i++)if(cycle.pending(i))ensure(w,GUARDIAN,i,site.shrines().get(i));
        for(int i=0;i<site.patrol().size();i++)ensure(w,ORDINARY,i,site.patrol().get(i));
        if(cycle.fighting() || cycle.canSummon() && approach){
            var boss=ensure(w,BOSS,0,site.boss());
            if(boss!=null && cycle.summon()){
                setDirty();
                ShrineContent.get().emerged(w,site,boss);
            }
        }
    }

    static boolean restoreCycle(ServerLevel w){
        var shrine=get(w);
        if(shrine.site==null || !shrine.site.loaded(w) || !shrine.cycle.enter() || !shrine.cycle.reset(Long.MAX_VALUE))return false;
        shrine.changed(w);
        return true;
    }
    private void changed(ServerLevel w){
        setDirty();
        ShrineContent.get().sealChanged(w,site,cycle.sealed(),cycle.enter());
    }
    private Mob ensure(ServerLevel w,ShrineContent.Role role,int index,BlockPos pos){
        if(!w.hasChunkAt(pos))return null;
        String slot=role.name()+index;
        if(role==ORDINARY && actors.getLong("next"+slot)>w.getGameTime())return null;
        if(actors.hasUUID(slot)){
            if(w.getEntity(actors.getUUID(slot)) instanceof Mob mob){
                missingSince.remove(slot);
                if(!mob.isAlive())return null;
                if(!pos.closerToCenterThan(mob.position(),DATA.leash())){
                    mob.getNavigation().stop();
                    mob.teleportTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
                }
                return mob;
            }
            // Allow the entity section to load after the terrain before repairing missing actors.
            if(w.getGameTime()-missingSince.computeIfAbsent(slot,k->w.getGameTime())<DATA.recoveryTicks())return null;
        }
        var mob=ShrineContent.get().create(w,role,index);
        if(mob==null)return null;
        mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        if(!w.noCollision(mob))return null;
        mob.setPersistenceRequired();
        mob.getPersistentData().putString(KEY,slot);
        var previous=actors.get(slot);
        actors.putUUID(slot,mob.getUUID());
        if(!w.addFreshEntity(mob)){
            if(previous==null)actors.remove(slot);else actors.put(slot,previous);
            return null;
        }
        missingSince.remove(slot);
        setDirty();
        return mob;
    }

    @SubscribeEvent public static void joined(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel w) || !(event.getEntity() instanceof Mob mob)
                || !mob.getPersistentData().contains(KEY))return;
        var actors=get(w).actors;
        String slot=mob.getPersistentData().getString(KEY);
        if(w.dimension()!=Level.OVERWORLD || !actors.hasUUID(slot) || !actors.getUUID(slot).equals(mob.getUUID()))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void hit(net.minecraftforge.event.entity.living.LivingDamageEvent e){
        if(e.getAmount()<=0 || !(e.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
                || p.isSpectator() || !(e.getEntity().level() instanceof ServerLevel w)
                || !(BOSS.name()+0).equals(e.getEntity().getPersistentData().getString(KEY)))return;
        var shrine=get(w);
        if(shrine.cycle.fighting() && shrine.actors.hasUUID(BOSS.name()+0)
                && shrine.actors.getUUID(BOSS.name()+0).equals(e.getEntity().getUUID()))
            shrine.participate(p);
    }
    private void participate(net.minecraft.server.level.ServerPlayer p){
        var members=actors.getCompound("participants");
        if(TempleRewards.reserve(members,p.getStringUUID())){
            actors.put("participants",members);
            setDirty();
        }
    }
    static void reserveWins(CompoundTag actors,boolean drops){
        var wins=actors.getCompound("rewards");
        if(drops)for(String id:actors.getCompound("participants").getAllKeys())
            wins.putInt(id,wins.getInt(id)+1);
        actors.put("rewards",wins);
        actors.remove("participants");
    }
    @SubscribeEvent public static void deliver(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof net.minecraft.server.level.ServerPlayer p)
                || !p.isAlive() || p.isSpectator() || p.tickCount%20!=0)return;
        var shrine=get(p.serverLevel());
        var wins=shrine.actors.getCompound("rewards");
        var id=p.getStringUUID();
        var root=Solarion.persisted(p);
        int count=wins.getInt(id);
        if(count>0){
            var pending=root.getCompound("shrinePending");
            boolean first=!root.getBoolean(ShrineChest.RECEIVED);
            for(int i=0;i<count;i++){
                var prize=ShrineContent.get().reward(first && i==0);
                if(prize.isEmpty())break;
                String key=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(prize.getItem()).toString();
                pending.putInt(key,pending.getInt(key)+prize.getCount());
                root.put("shrinePending",pending);
                root.putBoolean(ShrineChest.RECEIVED,true);
                if(i+1==count)wins.remove(id);else wins.putInt(id,count-i-1);
                shrine.setDirty();
            }
        }
        if(!root.contains("shrinePending"))return;
        var pending=root.getCompound("shrinePending");
        TempleRewards.deliverItems(p,pending);
        if(pending.isEmpty())root.remove("shrinePending");
        else if(p.tickCount%100==0)p.displayClientMessage(Component.translatable("shrine.solarion.full"),true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void died(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel w)
                || w.dimension()!=Level.OVERWORLD || !mob.getPersistentData().contains(KEY))return;
        var shrine=get(w);
        String slot=mob.getPersistentData().getString(KEY);
        if(!shrine.actors.hasUUID(slot) || !shrine.actors.getUUID(slot).equals(mob.getUUID()))return;
        shrine.actors.remove(slot);
        if(slot.startsWith(ORDINARY.name()))shrine.actors.putLong("next"+slot,w.getGameTime()+DATA.ordinaryRespawn());
        shrine.setDirty();
        for(int i=0;i<3;i++)if(slot.equals(GUARDIAN.name()+i) && shrine.cycle.defeat(i)){
            shrine.changed(w);
            ShrineArchitecture.release(w,shrine.site,i,shrine.cycle);
        }
        if(slot.equals(BOSS.name()+0) && shrine.cycle.victory()){
            if(event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer p && !p.isSpectator())
                shrine.participate(p);
            reserveWins(shrine.actors,w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT));
            shrine.cycle.claim(shrine.cycle.round(),w.getGameTime());
            shrine.changed(w);
        }
    }
}
