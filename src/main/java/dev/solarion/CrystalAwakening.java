package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.solarion.GolemRules.DATA;

/** Individual contributions stay in PlayerPersisted. The cave owns only its spawn reservation. */
@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class CrystalAwakening extends SavedData {
    private static final String KEY="solarion_crystal_awakening";
    private final CompoundTag active, recovery;
    private final Map<String,Omen> omens=new HashMap<>();
    private record Omen(UUID player,BlockPos pos,long start) {}

    private CrystalAwakening(CompoundTag tag){
        active=tag.getCompound("active");
        recovery=tag.getCompound("recovery");
    }
    @Override public CompoundTag save(CompoundTag tag){
        tag.put("active",active);
        tag.put("recovery",recovery);
        return tag;
    }
    private static CrystalAwakening get(ServerLevel w){
        return w.getDataStorage().computeIfAbsent(CrystalAwakening::new,()->new CrystalAwakening(new CompoundTag()),KEY);
    }
    static boolean hasHistory(ServerLevel w){
        return w.getDataStorage().get(CrystalAwakening::new,KEY)!=null;
    }
    private static String cave(ServerLevel w,BlockPos p){
        int s=CaveSite.spacing(w);
        return Math.floorDiv(p.getX(),s)+","+Math.floorDiv(p.getZ(),s);
    }
    private static CompoundTag counts(ServerPlayer p){
        var root=Solarion.persisted(p);
        if(!root.contains(KEY)) root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }
    static boolean inside(ServerLevel w,BlockPos pos){
        return w.dimension()==Level.OVERWORLD && w.getBiome(pos).is(Cavern.KEY);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void kill(LivingDeathEvent event){
        var mob=event.getEntity();
        if(!(mob instanceof Enemy) || !(mob.level() instanceof ServerLevel w) || w.dimension()!=Level.OVERWORLD
                || Survey.boss(mob) || !inside(w,mob.blockPosition())) return;
        var attacker=event.getSource().getEntity() instanceof ServerPlayer p?p:mob.getKillCredit();
        if(!(attacker instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || p.level()!=w
                || !inside(w,p.blockPosition()) || p.isAlliedTo(mob)) return;
        String id=cave(w,mob.blockPosition());
        var state=get(w);
        if(!id.equals(cave(w,p.blockPosition())) || state.active.hasUUID(id) || state.omens.containsKey(id)
                || state.recovery.getLong(id)>w.getGameTime()) return;
        var progress=counts(p);
        int old=progress.getInt(id);
        if(old>=DATA.kills()) return;
        int next=old+1;
        progress.putInt(id,next);
        if(DATA.stage(old)!=DATA.stage(next)){
            p.displayClientMessage(Component.translatable("message.solarion.resonance",next,DATA.kills()),true);
            chime(w,p.blockPosition(),DATA.stage(next)*.3f);
        }
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel w) || w.dimension()!=Level.OVERWORLD
                || w.getGameTime()%5!=0) return;
        var state=get(w);
        long now=w.getGameTime();
        // Releasing an interrupted omen does not spend the player's threshold.
        state.omens.entrySet().removeIf(entry->{
            var omen=entry.getValue();
            var p=w.getPlayerByUUID(omen.player());
            return p==null || !p.isAlive() || p.isSpectator() || !inside(w,p.blockPosition())
                    || !entry.getKey().equals(cave(w,p.blockPosition()))
                    || !omen.pos().closerToCenterThan(p.position(),DATA.reach());
        });
        if(w.getDifficulty()==Difficulty.PEACEFUL){state.omens.clear();return;}
        for(var p:w.players()){
            if(!p.isAlive() || p.isSpectator() || !Solarion.persisted(p).contains(KEY)) continue;
            String id=cave(w,p.blockPosition());
            if(counts(p).getInt(id)<DATA.kills() || state.active.hasUUID(id) || !inside(w,p.blockPosition())
                    || state.recovery.getLong(id)>now) continue;
            var omen=state.omens.get(id);
            if(omen==null){
                if(now%20!=0) continue;
                var pos=find(w,p);
                if(pos==null){
                    if(now%100==0) p.displayClientMessage(Component.translatable("message.solarion.golem_space"),true);
                    continue;
                }
                omen=new Omen(p.getUUID(),pos,now);
                state.omens.put(id,omen);
                notify(w,id,"golem_omen");
            }
            if(!omen.player().equals(p.getUUID())) continue;
            long age=now-omen.start();
            var pos=omen.pos();
            if(age<DATA.omenTicks()){
                float t=(float)age/DATA.omenTicks();
                w.sendParticles(StoneCave.RESONANCE.get(),pos.getX()+.5,pos.getY()+.25,pos.getZ()+.5,
                        0,4.8-2.8*t,age*.04,2+t,1);
                w.sendParticles(ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+.3+t*2,pos.getZ()+.5,5,1,.25,1,.045);
                if(age%(t<.5?20:10)==0) chime(w,pos,t);
                continue;
            }
            state.omens.remove(id);
            if(!valid(w,pos) || !pos.closerToCenterThan(p.position(),DATA.reach()) ||
                    pos.closerToCenterThan(p.position(),DATA.spawnMin()*.5)) continue;
            spawn(w,p,id,pos,state);
        }
    }

    static boolean canRestore(ServerLevel w,BlockPos pos){
        if(!inside(w,pos))return false;
        var state=get(w);
        String id=cave(w,pos);
        return state.recovery.contains(id) && !state.active.hasUUID(id) && !state.omens.containsKey(id);
    }

    static boolean restoreBoss(ServerPlayer p){
        var w=p.serverLevel();
        var pos=find(w,p);
        return pos!=null && spawn(w,p,cave(w,p.blockPosition()),pos,get(w));
    }

    private static boolean spawn(ServerLevel w, ServerPlayer p, String id, BlockPos pos, CrystalAwakening state){
            var boss=StoneCave.GOLEM.get().create(w);
            if(boss==null) return false;
            boss.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            boss.face(p);
            boss.setPersistenceRequired();
            boss.getPersistentData().putString(KEY,id);
            if(!w.addFreshEntity(boss)) return false;
            state.active.putUUID(id,boss.getUUID());
            state.setDirty();
            counts(p).remove(id);
            notify(w,id,"golem_awake");
            boss.burst(w,boss.position());
            return true;
    }

    private static void notify(ServerLevel w,String id,String key){
        for(var p:w.players()) if(id.equals(cave(w,p.blockPosition())) && inside(w,p.blockPosition()))
            p.displayClientMessage(Component.translatable("message.solarion."+key),true);
    }
    private static void chime(ServerLevel w,BlockPos pos,float t){
        w.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_RESONATE,SoundSource.HOSTILE,1.5f+t,.5f+t*.9f);
    }
    // Unloading a chunk is not a defeat. Keep its UUID reserved until the entity is actually removed.
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        if(!(event.getEntity() instanceof CrystalGolem boss) || !(event.getLevel() instanceof ServerLevel w)
                || w.dimension()!=Level.OVERWORLD || boss.getRemovalReason()==null
                || !boss.getRemovalReason().shouldDestroy()) return;
        var state=get(w);
        String id=boss.getPersistentData().getString(KEY);
        if(state.active.hasUUID(id) && boss.getUUID().equals(state.active.getUUID(id))){
            state.active.remove(id);
            state.recovery.putLong(id,w.getGameTime()+DATA.recoveryTicks());
            state.setDirty();
        }
    }
    private static BlockPos find(ServerLevel w,ServerPlayer p){
        double start=w.random.nextDouble()*Math.PI*2;
        for(int i=0;i<DATA.searchTries();i++){
            double angle=start+2.399963*i;
            double radius=DATA.spawnMin()+w.random.nextDouble()*(DATA.spawnMax()-DATA.spawnMin());
            var origin=BlockPos.containing(p.getX()+Math.cos(angle)*radius,p.getY(),p.getZ()+Math.sin(angle)*radius);
            if(!w.hasChunkAt(origin) || !cave(w,p.blockPosition()).equals(cave(w,origin))) continue;
            for(int dy=DATA.searchHeight();dy>=-DATA.searchHeight();dy--){
                var pos=origin.above(dy);
                if(!w.getBlockState(pos).isAir() || w.getBlockState(pos.below()).isAir() || !valid(w,pos)) continue;
                var sight=w.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),Vec3.atBottomCenterOf(pos).add(0,3,0),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                if(sight.getType()==HitResult.Type.MISS) return pos;
            }
        }
        return null;
    }
    private static boolean valid(ServerLevel w,BlockPos pos){
        if(!w.hasChunksAt(pos.offset(-2,0,-2),pos.offset(2,6,2)) || !inside(w,pos)) return false;
        var box=StoneCave.GOLEM.get().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(pos));
        if(!w.getWorldBorder().isWithinBounds(box) || !w.noCollision(box) || w.containsAnyLiquid(box)
                || !w.getEntitiesOfClass(LivingEntity.class,box,LivingEntity::isAlive).isEmpty()) return false;
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++){
            var floor=pos.offset(x,-1,z);
            if(!w.getBlockState(floor).isFaceSturdy(w,floor,Direction.UP)) return false;
        }
        return true;
    }
}
