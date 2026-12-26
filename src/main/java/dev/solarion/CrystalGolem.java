package dev.solarion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import static dev.solarion.GolemRules.DATA;

final class CrystalGolem extends Monster {
    static final int ACTION_IDLE = 0;
    static final int ACTION_SLAM = 1;
    static final int ACTION_ERUPTION = 2;
    static final int ACTION_SWEEP = 3;
    static final int ACTION_CHARGE_WINDUP = 4;
    static final int ACTION_CHARGE_RUSH = 5;

    private static final EntityDataAccessor<Integer> WIND = SynchedEntityData.defineId(CrystalGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CrystalGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_SIDE = SynchedEntityData.defineId(CrystalGolem.class, EntityDataSerializers.INT);

    boolean repeatLoot;
    private Vec3 aim;
    private Vec3 chargeDir = new Vec3(0, 0, 1);
    private int wait;
    private int lastAction = ACTION_IDLE;
    private int sweepSide = 1;
    private final Set<UUID> chargeHits = new HashSet<>();

    CrystalGolem(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(1.25f);
    }

    static AttributeSupplier attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, DATA.health())
                .add(Attributes.ARMOR, DATA.armor()).add(Attributes.MOVEMENT_SPEED, DATA.speed())
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, DATA.reach()).build();
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(WIND, 0);
        entityData.define(ACTION, ACTION_IDLE);
        entityData.define(ACTION_SIDE, 1);
    }

    @Override public boolean canChangeDimensions() {
        return !getPersistentData().contains("solarion_crystal_awakening");
    }

    int action() { return entityData.get(ACTION); }
    int actionSide() { return entityData.get(ACTION_SIDE) < 0 ? -1 : 1; }
    boolean preparing() { return entityData.get(ACTION) != ACTION_IDLE || entityData.get(WIND) != 0; }

    float actionProgress() {
        int act = entityData.get(ACTION);
        int wind = Math.abs(entityData.get(WIND));
        if (act == ACTION_IDLE || wind == 0) return 0f;
        int total = switch (act) {
            case ACTION_SLAM -> DATA.slam().windup();
            case ACTION_ERUPTION -> DATA.eruption().windup();
            case ACTION_SWEEP -> DATA.sweep().windup();
            case ACTION_CHARGE_WINDUP -> DATA.charge().windup();
            case ACTION_CHARGE_RUSH -> DATA.charge().rushTicks();
            default -> 1;
        };
        float p = 1f - wind / (float) Math.max(1, total);
        return Math.max(0f, Math.min(1f, p));
    }

    float raise() {
        int act = entityData.get(ACTION);
        if (act == ACTION_SLAM || act == ACTION_ERUPTION) return actionProgress();
        return 0f;
    }

    void face(LivingEntity target) {
        faceDir(target.getX() - getX(), target.getZ() - getZ());
    }

    private void faceDir(double dx, double dz) {
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private boolean opponent(LivingEntity e) {
        return e != null && e.isAlive() && ((e instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator())
                || DebugItems.hostile(this, e)) && !isAlliedTo(e);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var w = (ServerLevel) level();
        var target = getTarget();
        int act = entityData.get(ACTION);

        if (act == ACTION_IDLE) {
            if (!opponent(target) || distanceTo(target) > DATA.reach()) {
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(target);
            double dist = distanceTo(target);
            boolean close = dist < DATA.slam().radius() * 0.85;
            if (close) getNavigation().stop();
            else if (tickCount % 10 == 0) getNavigation().moveTo(target, 1);
            if (wait > 0) {
                wait--;
                return;
            }
            if (!hasLineOfSight(target)) return;
            getNavigation().stop();
            face(target);

            if (close) {
                if (lastAction == ACTION_SLAM || random.nextFloat() < 0.58f) {
                    startSweep(w, target);
                } else {
                    startSlamOrEruption(w, target, true);
                }
            } else if (dist >= DATA.charge().minRange() && dist <= DATA.charge().maxRange()
                    && lastAction != ACTION_CHARGE_WINDUP && random.nextFloat() < 0.68f) {
                startChargeWindup(w, target);
            } else {
                startSlamOrEruption(w, target, false);
            }
            return;
        }

        switch (act) {
            case ACTION_SLAM -> tickSlamOrEruption(w, true);
            case ACTION_ERUPTION -> tickSlamOrEruption(w, false);
            case ACTION_SWEEP -> tickSweep(w);
            case ACTION_CHARGE_WINDUP -> tickChargeWindup(w);
            case ACTION_CHARGE_RUSH -> tickChargeRush(w);
            default -> {
                entityData.set(ACTION, ACTION_IDLE);
                entityData.set(WIND, 0);
            }
        }
    }

    private void startSlamOrEruption(ServerLevel w, LivingEntity target, boolean slam) {
        aim = slam ? position() : target.position();
        int windup = slam ? DATA.slam().windup() : DATA.eruption().windup();
        entityData.set(ACTION, slam ? ACTION_SLAM : ACTION_ERUPTION);
        entityData.set(WIND, slam ? windup : -windup);
        playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2f, 0.6f);
        double warnR = (slam ? DATA.slam() : DATA.eruption()).radius() + 2.0;
        for (var p : w.players()) {
            if (opponent(p) && p.position().distanceToSqr(aim) <= warnR * warnR) {
                p.displayClientMessage(Component.translatable(
                        slam ? "message.solarion.golem_slam" : "message.solarion.golem_eruption"), true);
            }
        }
    }

    private void tickSlamOrEruption(ServerLevel w, boolean slam) {
        var attack = slam ? DATA.slam() : DATA.eruption();
        int left = Math.abs(entityData.get(WIND)) - 1;
        entityData.set(WIND, slam ? left : -left);
        if (left % 4 == 0) outline(w, aim, attack.radius(), left * 0.04);
        if (left > 0) return;
        swing(InteractionHand.MAIN_HAND);
        burst(w, aim);
        for (var e : w.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(DATA.reach() + attack.radius()), this::opponent)) {
            var d = e.position().subtract(aim);
            if (!DATA.within(attack, d.x, d.y, d.z) || !hasLineOfSight(e)) continue;
            if (e.hurt(damageSources().mobAttack(this), attack.damage())) {
                e.knockback(DATA.knockback(), -d.x, -d.z);
            }
        }
        wait = attack.rest();
        lastAction = slam ? ACTION_SLAM : ACTION_ERUPTION;
        entityData.set(ACTION, ACTION_IDLE);
        entityData.set(WIND, 0);
    }

    private void startSweep(ServerLevel w, LivingEntity target) {
        sweepSide = -sweepSide;
        aim = position();
        Vec3 horiz = target.position().subtract(position()).multiply(1, 0, 1);
        chargeDir = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : Vec3.directionFromRotation(0, getYRot()).normalize();
        faceDir(chargeDir.x, chargeDir.z);
        entityData.set(ACTION_SIDE, sweepSide);
        entityData.set(ACTION, ACTION_SWEEP);
        entityData.set(WIND, DATA.sweep().windup());
        playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.9f, 0.85f);
        double warnR = DATA.sweep().radius() + 2.5;
        for (var p : w.players()) {
            if (opponent(p) && p.position().distanceToSqr(aim) <= warnR * warnR) {
                p.displayClientMessage(Component.translatable("message.solarion.golem_sweep"), true);
            }
        }
    }

    private void tickSweep(ServerLevel w) {
        var attack = DATA.sweep();
        int left = Math.abs(entityData.get(WIND)) - 1;
        entityData.set(WIND, left);
        faceDir(chargeDir.x, chargeDir.z);
        if (left % 4 == 0) {
            Vec3 right = new Vec3(-chargeDir.z, 0, chargeDir.x).scale(sweepSide);
            Vec3 sideSpot = position().add(right.scale(2.4)).add(chargeDir.scale(0.8));
            w.sendParticles(StoneCave.RESONANCE.get(), sideSpot.x, sideSpot.y + 1.5, sideSpot.z, 0, 1.6, left * 0.15, 0, 1);
            w.sendParticles(ParticleTypes.END_ROD, sideSpot.x, sideSpot.y + 1.6, sideSpot.z, 3, 0.3, 0.3, 0.3, 0.03);
        }
        if (left > 0) return;

        swing(InteractionHand.MAIN_HAND);
        Vec3 impact = position().add(chargeDir.scale(2.8));
        w.playSound(null, impact.x, impact.y, impact.z, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 2.0f, 0.78f);
        w.playSound(null, impact.x, impact.y, impact.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2.0f, 0.95f);
        w.sendParticles(StoneCave.RESONANCE.get(), impact.x, impact.y + 1.2, impact.z, 0, 2.4, 0, 1, 1);
        Vec3 right = new Vec3(-chargeDir.z, 0, chargeDir.x);
        for (int i = -2; i <= 2; i++) {
            double ang = Math.toRadians(i * 28.0);
            Vec3 dir = chargeDir.scale(Math.cos(ang)).add(right.scale(Math.sin(ang)));
            Vec3 pt = position().add(dir.scale(attack.radius() * 0.68));
            w.sendParticles(ParticleTypes.SWEEP_ATTACK, pt.x, pt.y + 1.6, pt.z, 1, 0, 0, 0, 0);
            w.sendParticles(ParticleTypes.FLASH, pt.x, pt.y + 1.6, pt.z, 1, 0, 0, 0, 0);
        }

        for (var e : w.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(attack.radius() + 1.5), this::opponent)) {
            var d = e.position().subtract(position());
            if (!DATA.withinArc(d.x, d.y, d.z, attack.radius(), chargeDir.x, chargeDir.z, attack.arcDegrees())) continue;
            if (!hasLineOfSight(e)) continue;
            if (e.hurt(damageSources().mobAttack(this), attack.damage())) {
                Vec3 push = chargeDir.scale(0.65).add(right.scale(-sweepSide * 0.75)).normalize();
                e.knockback(attack.knockback(), -push.x, -push.z);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.28, 0));
            }
        }
        wait = attack.rest();
        lastAction = ACTION_SWEEP;
        entityData.set(ACTION, ACTION_IDLE);
        entityData.set(WIND, 0);
    }

    private void startChargeWindup(ServerLevel w, LivingEntity target) {
        Vec3 horiz = target.position().subtract(position()).multiply(1, 0, 1);
        chargeDir = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : Vec3.directionFromRotation(0, getYRot()).normalize();
        faceDir(chargeDir.x, chargeDir.z);
        chargeHits.clear();
        entityData.set(ACTION, ACTION_CHARGE_WINDUP);
        entityData.set(WIND, DATA.charge().windup());
        playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2.2f, 0.48f);
        playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.8f, 0.6f);
        double warnR = DATA.charge().maxRange() + 4.0;
        for (var p : w.players()) {
            if (opponent(p) && p.position().distanceToSqr(position()) <= warnR * warnR) {
                p.displayClientMessage(Component.translatable("message.solarion.golem_charge"), true);
            }
        }
    }

    private void tickChargeWindup(ServerLevel w) {
        int left = Math.abs(entityData.get(WIND)) - 1;
        entityData.set(WIND, left);
        faceDir(chargeDir.x, chargeDir.z);
        if (left % 4 == 0) {
            for (double dist : new double[]{2.2, 5.2, 8.2, 11.2}) {
                Vec3 spot = position().add(chargeDir.scale(dist));
                w.sendParticles(StoneCave.RESONANCE.get(), spot.x, spot.y + 0.35, spot.z, 0, 1.35, left * 0.1, 0, 1);
                w.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 0.6, spot.z, 2, 0.35, 0.2, 0.35, 0.02);
            }
        }
        if (left > 0) return;

        entityData.set(ACTION, ACTION_CHARGE_RUSH);
        entityData.set(WIND, DATA.charge().rushTicks());
        playSound(SoundEvents.RAVAGER_ROAR, 1.4f, 0.55f);
        playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.8f, 0.65f);
    }

    private void tickChargeRush(ServerLevel w) {
        var attack = DATA.charge();
        int left = Math.abs(entityData.get(WIND)) - 1;
        int elapsed = attack.rushTicks() - left;
        entityData.set(WIND, left);
        faceDir(chargeDir.x, chargeDir.z);

        double spd = attack.speed();
        setDeltaMovement(chargeDir.x * spd, Math.max(getDeltaMovement().y, -0.45), chargeDir.z * spd);
        hasImpulse = true;

        if (elapsed % 3 == 0) {
            w.sendParticles(StoneCave.RESONANCE.get(), getX(), getY() + 0.5, getZ(), 0, 2.0, elapsed * 0.2, 0, 1);
            w.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(), 8, 1.1, 0.7, 1.1, 0.18);
        }

        for (var e : w.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(attack.hitWidth(), 0.6, attack.hitWidth()), this::opponent)) {
            if (!chargeHits.add(e.getUUID())) continue;
            if (e.hurt(damageSources().mobAttack(this), attack.damage())) {
                e.knockback(attack.knockback(), -chargeDir.x, -chargeDir.z);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.42, 0));
                w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 2.0f, 0.55f);
                w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.8f, 0.75f);
                w.sendParticles(ParticleTypes.FLASH, e.getX(), e.getY() + 1.0, e.getZ(), 1, 0, 0, 0, 0);
            }
        }

        if (left <= 0 || (horizontalCollision && elapsed > 3)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            burst(w, position().add(chargeDir.scale(1.6)));
            wait = attack.rest();
            lastAction = ACTION_CHARGE_WINDUP;
            entityData.set(ACTION, ACTION_IDLE);
            entityData.set(WIND, 0);
        }
    }

    static void outline(ServerLevel w, Vec3 center, double radius, double phase) {
        // One particle packet carries the radius and rotation. The viewer builds the full perimeter.
        w.sendParticles(StoneCave.RESONANCE.get(), center.x, center.y + 0.24, center.z, 0, radius, phase, 0, 1);
    }

    void burst(ServerLevel w, Vec3 spot) {
        w.playSound(null, spot.x, spot.y, spot.z, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 2, 0.6f);
        w.playSound(null, spot.x, spot.y, spot.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2, 0.75f);
        w.sendParticles(ParticleTypes.FLASH, spot.x, spot.y + 1, spot.z, 1, 0, 0, 0, 0);
        w.sendParticles(StoneCave.RESONANCE.get(), spot.x, spot.y + 0.3, spot.z, 0, 2, 0, 1, 1);
    }

    @Override protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource src) { return SoundEvents.AMETHYST_BLOCK_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.AMETHYST_CLUSTER_BREAK; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.IRON_GOLEM_REPAIR; }
}
