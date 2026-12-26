package dev.solarion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static dev.solarion.GolemRules.DATA;

final class CrystalGolem extends Monster {
    private static final EntityDataAccessor<Integer> WIND=SynchedEntityData.defineId(CrystalGolem.class,EntityDataSerializers.INT);
    private Vec3 aim;
    private int wait;
    private boolean slam;

    CrystalGolem(EntityType<? extends Monster> type,Level level){
        super(type,level);
        setMaxUpStep(1.25f);
    }
    static AttributeSupplier attributes(){
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,DATA.health())
                .add(Attributes.ARMOR,DATA.armor()).add(Attributes.MOVEMENT_SPEED,DATA.speed())
                .add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.FOLLOW_RANGE,DATA.reach()).build();
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(2,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }
    @Override protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(WIND,0);
    }
    @Override public boolean canChangeDimensions(){return !getPersistentData().contains("solarion_crystal_awakening");}
    boolean preparing(){return entityData.get(WIND)!=0;}
    float raise(){
        int wind=entityData.get(WIND);
        if(wind==0) return 0;
        return 1-Math.abs(wind)/(float)(wind>0?DATA.slam():DATA.eruption()).windup();
    }
    void face(LivingEntity target){
        float yaw=(float)Math.toDegrees(Math.atan2(target.getZ()-getZ(),target.getX()-getX()))-90;
        setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
    }
    private boolean opponent(LivingEntity e){
        return e!=null && e.isAlive() && ((e instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator())
                || DebugItems.hostile(this,e)) && !isAlliedTo(e);
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        var w=(ServerLevel)level();
        var target=getTarget();
        if(!preparing()){
            if(!opponent(target) || distanceTo(target)>DATA.reach()){
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(target);
            boolean close=distanceTo(target)<DATA.slam().radius()*.85;
            if(close) getNavigation().stop();
            else if(tickCount%10==0) getNavigation().moveTo(target,1);
            if(wait>0){wait--;return;}
            if(!hasLineOfSight(target)) return;
            getNavigation().stop();
            face(target);
            slam=close;
            aim=slam?position():target.position();
            entityData.set(WIND,slam?DATA.slam().windup():-DATA.eruption().windup());
            playSound(SoundEvents.AMETHYST_BLOCK_RESONATE,2,.6f);
            for(var p:w.players()) if(opponent(p) && p.position().distanceToSqr(aim)<=attackWarningRangeSquared()){
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        slam?"message.solarion.golem_slam":"message.solarion.golem_eruption"),true);
            }
            return;
        }
        var attack=slam?DATA.slam():DATA.eruption();
        int left=Math.abs(entityData.get(WIND))-1;
        entityData.set(WIND,slam?left:-left);
        if(left%4==0) outline(w,aim,attack.radius(),left*.04);
        if(left>0) return;
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        burst(w,aim);
        for(var e:w.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(DATA.reach()+attack.radius()),this::opponent)){
            var d=e.position().subtract(aim);
            if(!DATA.within(attack,d.x,d.y,d.z) || !hasLineOfSight(e)) continue;
            if(e.hurt(damageSources().mobAttack(this),attack.damage()))
                e.knockback(DATA.knockback(),-d.x,-d.z);
        }
        wait=attack.rest();
    }

    private double attackWarningRangeSquared(){
        double radius=(slam?DATA.slam():DATA.eruption()).radius()+2;
        return radius*radius;
    }
    static void outline(ServerLevel w,Vec3 center,double radius,double phase){
        // One particle packet carries the radius and rotation. The viewer builds the full perimeter.
        w.sendParticles(StoneCave.RESONANCE.get(),center.x,center.y+.24,center.z,0,radius,phase,0,1);
    }
    void burst(ServerLevel w,Vec3 spot){
        w.playSound(null,spot.x,spot.y,spot.z,SoundEvents.IRON_GOLEM_ATTACK,SoundSource.HOSTILE,2,.6f);
        w.playSound(null,spot.x,spot.y,spot.z,SoundEvents.AMETHYST_CLUSTER_BREAK,SoundSource.HOSTILE,2,.75f);
        w.sendParticles(ParticleTypes.FLASH,spot.x,spot.y+1,spot.z,1,0,0,0,0);
        w.sendParticles(StoneCave.RESONANCE.get(),spot.x,spot.y+.3,spot.z,0,2,0,1,1);
    }
    @Override protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource src){return SoundEvents.AMETHYST_BLOCK_HIT;}
    @Override protected SoundEvent getDeathSound(){return SoundEvents.AMETHYST_CLUSTER_BREAK;}
    @Override protected SoundEvent getAmbientSound(){return SoundEvents.IRON_GOLEM_REPAIR;}
}
