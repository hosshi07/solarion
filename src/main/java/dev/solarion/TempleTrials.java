package dev.solarion;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.*;
import static dev.solarion.LawTempleContent.*;
import static dev.solarion.LawTempleEntities.*;

final class TempleTrials {
    static final String SLOT="lawSlot", BOSS="sanctum";
    private static final SpawnerCfg RULE=CFG.spawner();

    static void hint(ServerPlayer p,LawTemple site,int id){
        switch(id){
            case 0 -> LawTemple.message(p,"law_west",site.trials.getInt("kills"),RULE.combatKills());
            case 1 -> LawTemple.message(p,"law_north",site.trials.getInt("runes"),RULE.runeOrder().size());
            case 2 -> LawTemple.message(p,"law_east");
        }
    }
    static BlockPos rune(BlockPos tablet,int index){
        var direction=Direction.byName(RULE.runeOrder().get(index));
        return tablet.below().relative(direction,RULE.runeDistance());
    }
    static boolean through(BlockPos pad,Vec3 last,Vec3 now){
        var cfg=Adventure.DATA;
        var center=Vec3.atBottomCenterOf(pad);
        var delta=now.subtract(last);
        double t=delta.horizontalDistanceSqr()==0?1:net.minecraft.util.Mth.clamp(
                ((center.x-last.x)*delta.x+(center.z-last.z)*delta.z)/delta.horizontalDistanceSqr(),0,1);
        var point=last.add(delta.scale(t)).subtract(center);
        return point.y>=-0.5 && point.y<=cfg.ringHeight() && point.horizontalDistanceSqr()<=cfg.ringRadius()*cfg.ringRadius();
    }
    static void tick(ServerLevel w,LawTemple site){
        if(site.open() || site.seals().size()!=3)return;
        var north=site.seals().get(1);

        for(var p:w.players()){
            if(!p.isAlive() || p.isSpectator() || AscensionBeacon.active(p))continue;
            if(w.getGameTime()%100==0 && site.contains(p.blockPosition())
                    && site.seals().stream().noneMatch(pos->pos.closerToCenterThan(p.position(),RULE.trialRange()))){
                int next=!site.cleared(0)?0:!site.cleared(1)?1:2;
                LawTemple.message(p,"law_next_"+next,site.count());
            }
            if(w.getGameTime()%60==0)for(int i=0;i<3;i++)
                if(!site.cleared(i) && site.seals().get(i).closerToCenterThan(p.position(),RULE.trialRange()))hint(p,site,i);
            if(site.cleared(1) || !north.closerToCenterThan(p.position(),RULE.trialRange()))continue;
            int step=site.trials.getInt("runes");
            if(step>=RULE.runeOrder().size()){site.complete(w,1);return;}
            var pad=rune(north,step);
            if(!through(pad,new Vec3(p.xo,p.yo,p.zo),p.position()))continue;
            site.trials.putInt("runes",++step);
            site.setDirty();
            w.playSound(null,pad,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                    net.minecraft.sounds.SoundSource.BLOCKS,1,.7f+.2f*step);
            if(step==RULE.runeOrder().size())site.complete(w,1);
            else hint(p,site,1);
        }
    }

    static boolean canRestore(ServerLevel w,BlockPos pos,Revival.Seal seal){
        if(w.dimension()!=net.minecraft.world.level.Level.OVERWORLD)return false;
        var site=LawTemple.get(w);
        return site.open() && site.contains(pos) && seal.nearby(pos,site.center)
                && site.trials.contains("ready"+BOSS) && !site.trials.hasUUID(BOSS);
    }

    static boolean restoreBoss(ServerPlayer player, Revival.Seal seal){
        var w=player.serverLevel();
        var site=LawTemple.get(w);
        var tag=site.trials;
        long before=tag.getLong("ready"+BOSS);
        tag.remove("ready"+BOSS);
        spawn(w,site,BOSS,site.center.above().north(4),ARCHANGEL.get());
        if(tag.hasUUID(BOSS))return true;
        tag.putLong("ready"+BOSS,before);
        return false;
    }

    static void populate(ServerLevel w,LawTemple site){
        if(w.getDifficulty()==Difficulty.PEACEFUL || site.seals().size()!=3)return;
        var seals=site.seals();
        group(w,site,0,seals.get(0),RULE.judgmentIslandMax(),List.of(ANGEL_JUDGMENT.get(),ANGEL_JUDGMENT.get(),ANGEL_PRAYER.get()));
        group(w,site,1,seals.get(1),RULE.purificationIslandMax(),List.of(ANGEL_PRAYER.get(),ANGEL_SUPPORT.get(),ANGEL_PRAYER.get()));
        group(w,site,2,seals.get(2),RULE.guardianIslandMax(),List.of(ANGEL_GUARDIAN.get(),ANGEL_SUPPORT.get(),ANGEL_JUDGMENT.get()));
        if(site.open())spawn(w,site,BOSS,site.center.above().north(4),ARCHANGEL.get());
    }
    private static void group(ServerLevel w,LawTemple site,int id,BlockPos seal,int count,
                              List<EntityType<? extends LawAngelMob>> types){
        for(int slot=0;slot<count;slot++){
            double angle=2*Math.PI*slot/count+.7;
            var at=seal.below().offset((int)Math.round(Math.cos(angle)*RULE.spawnRadius()),0,
                    (int)Math.round(Math.sin(angle)*RULE.spawnRadius()));
            spawn(w,site,id+"_"+slot,at,types.get(slot%types.size()));
        }
    }
    private static void spawn(ServerLevel w,LawTemple site,String slot,BlockPos at,EntityType<? extends LawAngelMob> type){
        var tag=site.trials;
        if(w.getGameTime()<tag.getLong("ready"+slot) || !w.isPositionEntityTicking(at))return;
        if(tag.hasUUID(slot)){
            if(w.getEntity(tag.getUUID(slot))!=null)return;
            // A missing UUID in an unloaded neighbouring chunk is not a kill.
            for(var pos:ChunkPos.rangeClosed(new ChunkPos(at),(int)Math.ceil(RULE.tether()/16)).toList())
                if(!w.areEntitiesLoaded(pos.toLong()))return;
        }
        if(slot.equals(BOSS)){
            var old=w.getEntitiesOfClass(ArchangelBoss.class,new AABB(site.center).inflate(RULE.tether()),LivingEntity::isAlive);
            if(!old.isEmpty()){
                bind(site,slot,old.get(0),at);
                return;
            }
        }
        var mob=type.create(w);
        if(mob==null)return;
        for(int dy:new int[]{0,-1,1})for(var test:BlockPos.spiralAround(at.offset(0,dy,0),2,Direction.NORTH,Direction.EAST)){
            var to=Vec3.atBottomCenterOf(test);
            if(!w.getBlockState(test.below()).isFaceSturdy(w,test.below(),Direction.UP)
                    || !w.noCollision(mob,type.getDimensions().makeBoundingBox(to)))continue;
            mob.moveTo(to.x,to.y,to.z,0,0);
            if(w.addFreshEntity(mob))bind(site,slot,mob,test.immutable());
            return;
        }
    }
    private static void bind(LawTemple site,String slot,LawAngelMob mob,BlockPos at){
        mob.setPersistenceRequired();
        mob.setHome(at);
        mob.getPersistentData().putString(SLOT,slot);
        site.trials.putUUID(slot,mob.getUUID());
        site.setDirty();
    }
    static void defeated(ServerLevel w,LawAngelMob mob,ServerPlayer player){
        var site=LawTemple.get(w);
        String slot=mob.getPersistentData().getString(SLOT);
        var tag=site.trials;
        if(!tag.hasUUID(slot) || !mob.getUUID().equals(tag.getUUID(slot)))return;
        tag.remove(slot);
        tag.putLong("ready"+slot,w.getGameTime()+(slot.equals(BOSS)?RULE.archangelRespawnTicks():RULE.angelRespawnTicks()));
        site.setDirty();
        if(slot.equals(BOSS)){
            TempleRewards.finish(w,site,(ArchangelBoss)mob,player);
            return;
        }
        if(player==null || player.isSpectator() || player.level()!=w)return;
        if(slot.startsWith("0_") && !site.cleared(0)){
            int kills=tag.getInt("kills")+1;
            tag.putInt("kills",kills);
            if(kills>=RULE.combatKills())site.complete(w,0);
            else hint(player,site,0);
        }else if(slot.startsWith("2_") && mob instanceof GuardianAngel)site.complete(w,2);
    }
}
