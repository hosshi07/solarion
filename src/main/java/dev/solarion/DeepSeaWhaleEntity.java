package dev.solarion;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.state.BoneSnapshot;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Colossal Deep Sea Whale Boss 「ザ・アビス」 (solarion:deep_sea_whale).
 *
 * Intentionally does NOT extend DeepSeaAquaticMob so DeepSeaPopulation never counts it.
 * Intentionally does NOT touch boss defeat records, progression caps, rewards, DeepPressure,
 * or DeepSeaCity — standalone /summon works cleanly and Codex can attach arena lifecycle hooks
 * via setArenaHome / setReturning / isReturning.
 */
final class DeepSeaWhaleEntity extends Monster implements GeoEntity {
    static final int ACT_NONE = 0;
    static final int ACT_RUSH = 1;
    static final int ACT_TAIL_SWEEP = 2;
    static final int ACT_ROAR = 3;

    private static final EntityDataAccessor<Integer> ACTION_ID =
            SynchedEntityData.defineId(DeepSeaWhaleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICK =
            SynchedEntityData.defineId(DeepSeaWhaleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_DURATION =
            SynchedEntityData.defineId(DeepSeaWhaleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TURN_DIR =
            SynchedEntityData.defineId(DeepSeaWhaleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RETURNING =
            SynchedEntityData.defineId(DeepSeaWhaleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DEATH_TICKS =
            SynchedEntityData.defineId(DeepSeaWhaleEntity.class, EntityDataSerializers.INT);

    private static final DustParticleOptions VIOLET_DOT =
            new DustParticleOptions(new Vector3f(0.68f, 0.28f, 0.96f), 1.6f);
    private static final DustParticleOptions MAGENTA_DOT =
            new DustParticleOptions(new Vector3f(1.0f, 0.42f, 0.91f), 1.8f);
    private static final DustParticleOptions CYAN_DOT =
            new DustParticleOptions(new Vector3f(0.45f, 0.95f, 1.0f), 1.7f);
    private static final DustParticleOptions NAVY_DOT =
            new DustParticleOptions(new Vector3f(0.14f, 0.36f, 0.78f), 1.9f);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.deep_sea_whale.idle");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.deep_sea_whale.swim");
    private static final RawAnimation TURN_L = RawAnimation.begin().thenLoop("animation.deep_sea_whale.turn_left");
    private static final RawAnimation TURN_R = RawAnimation.begin().thenLoop("animation.deep_sea_whale.turn_right");
    private static final RawAnimation RUSH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_rush");
    private static final RawAnimation SWEEP = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_tail_sweep");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_roar");
    private static final RawAnimation RETURN_CLIP = RawAnimation.begin().thenLoop("animation.deep_sea_whale.returning");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.deep_sea_whale.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.death");

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> hitThisAction = new HashSet<>();

    private BlockPos arenaHome;
    private int arenaRadius = DeepSeaWhaleRules.DATA.defaultArenaRadius();
    private int arenaHalfHeight = DeepSeaWhaleRules.DATA.defaultHalfHeight();

    private int rushCd = 90;
    private int sweepCd = 70;
    private int roarCd = 130;
    private double orbitAngle;
    private double orbitDir = 1.0;

    private Vec3 rushDir = new Vec3(0, 0, -1);
    private Vec3 rushStart = Vec3.ZERO;
    private float sweepCenterYawDeg;
    private Vec3 roarCenter = Vec3.ZERO;

    DeepSeaWhaleEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0; // Rewards are strictly handled by Codex's boss lifecycle registration.
        this.setPersistenceRequired();
        this.orbitAngle = level.random.nextDouble() * Math.PI * 2.0;
    }

    static AttributeSupplier.Builder createAttributes() {
        var cfg = DeepSeaWhaleRules.DATA;
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, cfg.hp())
                .add(Attributes.ARMOR, cfg.armor())
                .add(Attributes.MOVEMENT_SPEED, cfg.cruiseSpeed())
                .add(Attributes.ATTACK_DAMAGE, cfg.rush().damage())
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, cfg.followRange());
    }

    // -----------------------------------------------------------------------
    // Codex Lifecycle Hooks (arena registration & smooth return without attacks)
    // -----------------------------------------------------------------------
    void setArenaHome(BlockPos home, int radius, int halfHeight) {
        this.arenaHome = home.immutable();
        this.arenaRadius = Math.max(16, radius);
        this.arenaHalfHeight = Math.max(8, halfHeight);
    }

    BlockPos arenaHome() {
        if (arenaHome == null) arenaHome = blockPosition();
        return arenaHome;
    }

    double safeCenterRadius() {
        return DeepSeaWhaleRules.DATA.safeCenterRadius(arenaRadius);
    }

    void setReturning(boolean returning) {
        if (returning) {
            setTarget(null);
            clearAction();
        }
        entityData.set(RETURNING, returning);
    }

    boolean isReturning() { return entityData.get(RETURNING); }
    int actionId() { return entityData.get(ACTION_ID); }
    int actionTick() { return entityData.get(ACTION_TICK); }
    int actionDuration() { return Math.max(1, entityData.get(ACTION_DURATION)); }
    int turnDir() { return entityData.get(TURN_DIR); }
    int deathTicksSynced() { return entityData.get(DEATH_TICKS); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION_ID, ACT_NONE);
        entityData.define(ACTION_TICK, 0);
        entityData.define(ACTION_DURATION, 1);
        entityData.define(TURN_DIR, 0);
        entityData.define(RETURNING, false);
        entityData.define(DEATH_TICKS, 0);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (arenaHome != null) tag.putLong("WhaleArenaHome", arenaHome.asLong());
        tag.putInt("WhaleArenaRadius", arenaRadius);
        tag.putInt("WhaleArenaHalfHeight", arenaHalfHeight);
        tag.putBoolean("WhaleReturning", isReturning());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("WhaleArenaHome")) arenaHome = BlockPos.of(tag.getLong("WhaleArenaHome"));
        if (tag.contains("WhaleArenaRadius")) arenaRadius = Math.max(16, tag.getInt("WhaleArenaRadius"));
        if (tag.contains("WhaleArenaHalfHeight")) arenaHalfHeight = Math.max(8, tag.getInt("WhaleArenaHalfHeight"));
        entityData.set(RETURNING, tag.getBoolean("WhaleReturning"));
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
    @Override public MobType getMobType() { return MobType.WATER; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean causeFallDamage(float dist, float mult, net.minecraft.world.damagesource.DamageSource src) { return false; }

    /** Prevent frustum culling when only the head/snout is near the camera edge. */
    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(14.0, 5.0, 14.0);
    }

    @Override public void travel(Vec3 travelVector) {
        if (isEffectiveAi()) {
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(isInWater() ? 0.90 : 0.85));
        } else {
            super.travel(travelVector);
        }
    }

    @Override protected void tickDeath() {
        ++this.deathTime;
        if (!level().isClientSide) {
            entityData.set(DEATH_TICKS, Math.min(this.deathTime, DeepSeaWhaleRules.DATA.deathFadeTicks() + 20));
            setDeltaMovement(0.0, -DeepSeaWhaleRules.DATA.deathSinkSpeed(), 0.0);
            move(MoverType.SELF, getDeltaMovement());
        }
        if (this.deathTime >= DeepSeaWhaleRules.DATA.deathFadeTicks() + 10 && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    private void startAction(int id, int duration) {
        hitThisAction.clear();
        entityData.set(ACTION_ID, id);
        entityData.set(ACTION_TICK, 0);
        entityData.set(ACTION_DURATION, Math.max(1, duration));
    }

    private void clearAction() {
        hitThisAction.clear();
        entityData.set(ACTION_ID, ACT_NONE);
        entityData.set(ACTION_TICK, 0);
        entityData.set(ACTION_DURATION, 1);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (arenaHome == null) arenaHome = blockPosition();
        if (isNoAi()) {
            entityData.set(TURN_DIR, 0);
            return;
        }
        var cfg = DeepSeaWhaleRules.DATA;
        if (rushCd > 0) rushCd--;
        if (sweepCd > 0) sweepCd--;
        if (roarCd > 0) roarCd--;

        if (isReturning()) {
            Vec3 home = Vec3.atCenterOf(arenaHome);
            double dist = position().distanceTo(home);
            steerTowards(home, cfg.returnSpeed(), cfg.maxYawRateDeg() * 1.25);
            if (dist <= cfg.returnCompleteDistance()) {
                entityData.set(RETURNING, false);
            }
            return;
        }

        if (actionId() != ACT_NONE) {
            tickActiveAction();
            return;
        }

        LivingEntity target = findTarget();
        setTarget(target);
        if (target == null) {
            // Calm majestically circling cruise inside the safe arena radius
            orbitAngle += orbitDir * 0.014;
            double orbitR = Math.min(safeCenterRadius() * 0.65, 22.0);
            Vec3 goal = clampToArena(new Vec3(
                    arenaHome.getX() + Math.cos(orbitAngle) * orbitR,
                    arenaHome.getY() + Math.sin(orbitAngle * 1.7) * 3.5,
                    arenaHome.getZ() + Math.sin(orbitAngle) * orbitR));
            steerTowards(goal, cfg.cruiseSpeed() * 0.72, cfg.maxYawRateDeg());
            return;
        }

        double dist = position().distanceTo(target.position());
        // Select next attack when cooldowns allow
        if (level() instanceof ServerLevel sl) {
            if (sweepCd <= 0 && dist >= cfg.tailSweep().minRange() && dist <= cfg.tailSweep().maxRange()) {
                sweepCenterYawDeg = getYRot() + 180.0f;
                sweepCd = cfg.tailSweep().cooldownTicks();
                startAction(ACT_TAIL_SWEEP, cfg.tailSweep().totalTicks());
                sl.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 2.0f, 0.55f);
                return;
            }
            if (roarCd <= 0 && dist >= cfg.roar().minRange() && dist <= cfg.roar().maxRange()) {
                Vec3 fwd = forwardHorizontal();
                roarCenter = position().add(fwd.scale(cfg.roar().mouthForwardOffset())).add(0.0, cfg.roar().mouthHeightOffset(), 0.0);
                roarCd = cfg.roar().cooldownTicks();
                startAction(ACT_ROAR, cfg.roar().totalTicks());
                sl.playSound(null, blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.4f, 0.62f);
                return;
            }
            if (rushCd <= 0 && dist >= cfg.rush().minRange() && dist <= cfg.rush().maxRange()) {
                Vec3 candidate = target.getEyePosition().subtract(position().add(0, cfg.rush().hitHeight() * 0.45, 0)).normalize();
                if (hasClearRushPath(sl, position(), candidate, cfg.rush().checkDistance(),
                        cfg.rush().checkHalfWidth(), cfg.rush().checkHeight())) {
                    rushDir = candidate;
                    rushStart = position();
                    rushCd = cfg.rush().cooldownTicks();
                    startAction(ACT_RUSH, cfg.rush().totalTicks());
                    sl.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.8f, 0.5f);
                    return;
                }
            }
        }

        // Smooth 3D orbital swim around the player while staying strictly inside safeCenterRadius
        orbitAngle += orbitDir * 0.022;
        if (tickCount % 220 == 0 && random.nextBoolean()) orbitDir = -orbitDir;
        double orbitR = Mth.clamp(dist * 0.85, cfg.orbitRadiusMin(), cfg.orbitRadiusMax());
        Vec3 goal = clampToArena(new Vec3(
                target.getX() + Math.cos(orbitAngle) * orbitR,
                target.getY() + 1.5 + Math.sin(orbitAngle * 1.5) * 3.0,
                target.getZ() + Math.sin(orbitAngle) * orbitR));
        steerTowards(goal, cfg.cruiseSpeed(), cfg.maxYawRateDeg());
    }

    private void tickActiveAction() {
        int act = actionId();
        int t = actionTick();
        int dur = actionDuration();
        if (!(level() instanceof ServerLevel sl)) return;

        switch (act) {
            case ACT_RUSH -> tickRush(sl, t);
            case ACT_TAIL_SWEEP -> tickTailSweep(sl, t);
            case ACT_ROAR -> tickRoar(sl, t);
        }

        if (t + 1 >= dur) {
            clearAction();
        } else {
            entityData.set(ACTION_TICK, t + 1);
        }
    }

    private void tickRush(ServerLevel sl, int t) {
        var r = DeepSeaWhaleRules.DATA.rush();
        float targetYaw = (float) (Mth.atan2(rushDir.z, rushDir.x) * (180.0 / Math.PI)) - 90.0f;
        setYRot(rotLerp(getYRot(), targetYaw, (float) (DeepSeaWhaleRules.DATA.maxYawRateDeg() * 2.2)));
        yBodyRot = getYRot();
        yHeadRot = getYRot();

        if (t < r.windupTicks()) {
            // Brake smoothly + show tail-to-head dorsal spine flare + twin pixel guide corridor
            setDeltaMovement(getDeltaMovement().scale(0.80));
            if (t % 3 == 0) {
                double frac = t / (double) Math.max(1, r.windupTicks());
                Vec3 fwd = rushDir;
                Vec3 side = new Vec3(-fwd.z, 0, fwd.x).normalize();
                // Traveling cyan/magenta spine glow pulse from tail to head
                Vec3 pulse = position().add(fwd.scale(-12.0 + 24.0 * frac)).add(0, 7.2, 0);
                sl.sendParticles(MAGENTA_DOT, pulse.x, pulse.y, pulse.z, 6, 0.4, 0.6, 0.4, 0.02);
                // Crisp pixel rail markers defining exact linear rush corridor
                for (double d = 4.0; d <= r.checkDistance(); d += 3.5) {
                    Vec3 c = position().add(fwd.scale(d)).add(0, 2.5, 0);
                    sl.sendParticles(CYAN_DOT, c.x + side.x * r.hitHalfWidth(), c.y, c.z + side.z * r.hitHalfWidth(), 1, 0, 0, 0, 0);
                    sl.sendParticles(CYAN_DOT, c.x - side.x * r.hitHalfWidth(), c.y, c.z - side.z * r.hitHalfWidth(), 1, 0, 0, 0, 0);
                    if (((int) d) % 7 == 0) {
                        sl.sendParticles(VIOLET_DOT, c.x, c.y, c.z, 1, 0.1, 0.1, 0.1, 0);
                    }
                }
            }
            return;
        }

        if (t < r.windupTicks() + r.activeTicks()) {
            // Stop immediately if ahead path hits a solid wall or exits the safe arena perimeter
            Vec3 ahead = position().add(rushDir.scale(2.8));
            if (!isBoxClear(sl, ahead, r.checkHalfWidth() * 0.72, r.checkHeight() * 0.72)
                    || horizontalDistFromHome(ahead) > safeCenterRadius() + 2.0) {
                setDeltaMovement(Vec3.ZERO);
                entityData.set(ACTION_TICK, r.windupTicks() + r.activeTicks() - 1);
                return;
            }
            setDeltaMovement(rushDir.scale(r.speed()));
            hurtMarked = true;
            if (t == r.windupTicks()) {
                sl.playSound(null, blockPosition(), SoundEvents.DOLPHIN_SPLASH, SoundSource.HOSTILE, 2.2f, 0.48f);
            }
            if (t % 2 == 0) {
                Vec3 side = new Vec3(-rushDir.z, 0, rushDir.x).normalize();
                Vec3 wake = position().add(rushDir.scale(4.0)).add(0, 2.8, 0);
                sl.sendParticles(CYAN_DOT, wake.x + side.x * 4.0, wake.y, wake.z + side.z * 4.0, 2, 0.25, 0.25, 0.25, 0.02);
                sl.sendParticles(CYAN_DOT, wake.x - side.x * 4.0, wake.y, wake.z - side.z * 4.0, 2, 0.25, 0.25, 0.25, 0.02);
            }
            // Oriented snout/torso hurt check (each player hit at most once per rush)
            AABB box = getBoundingBox().inflate(r.hitHalfWidth() * 0.65, 1.5, r.hitHalfWidth() * 0.65)
                    .expandTowards(rushDir.scale(r.hitLength() * 0.75));
            for (Player p : sl.getEntitiesOfClass(Player.class, box, this::canDamagePlayer)) {
                if (!hitThisAction.add(p.getUUID())) continue;
                p.hurt(damageSources().mobAttack(this), (float) r.damage());
                Vec3 kb = rushDir.scale(r.knockback());
                p.setDeltaMovement(p.getDeltaMovement().add(kb.x, 0.42, kb.z));
                p.hurtMarked = true;
            }
            return;
        }

        // Recovery brake
        setDeltaMovement(getDeltaMovement().scale(0.82));
    }

    private void tickTailSweep(ServerLevel sl, int t) {
        var sw = DeepSeaWhaleRules.DATA.tailSweep();
        setDeltaMovement(getDeltaMovement().scale(0.82));
        double halfRad = Math.toRadians(sw.arcHalfAngleDeg());
        double centerRad = Math.toRadians(sweepCenterYawDeg + 90.0);

        if (t < sw.windupTicks()) {
            if (t % 3 == 0) {
                for (int i = -6; i <= 6; i++) {
                    double a = centerRad + (i / 6.0) * halfRad;
                    double ex = getX() + Math.cos(a) * sw.arcRadiusMax();
                    double ez = getZ() + Math.sin(a) * sw.arcRadiusMax();
                    sl.sendParticles(i % 2 == 0 ? VIOLET_DOT : MAGENTA_DOT, ex, getY() + 2.8, ez, 1, 0, 0, 0, 0);
                }
            }
            return;
        }

        if (t < sw.windupTicks() + sw.activeTicks()) {
            double pFrac = (t - sw.windupTicks()) / (double) Math.max(1, sw.activeTicks() - 1);
            double sweepAng = centerRad - halfRad + pFrac * (2.0 * halfRad);
            // Draw luminous arc trail matching the sweeping tail fluke
            for (double rr = sw.arcRadiusMin(); rr <= sw.arcRadiusMax(); rr += 2.6) {
                sl.sendParticles(CYAN_DOT, getX() + Math.cos(sweepAng) * rr, getY() + 2.8, getZ() + Math.sin(sweepAng) * rr, 2, 0.25, 0.35, 0.25, 0.02);
            }
            if (t == sw.windupTicks()) {
                sl.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.2f, 0.50f);
            }
            AABB search = getBoundingBox().inflate(sw.arcRadiusMax(), 4.5, sw.arcRadiusMax());
            for (Player p : sl.getEntitiesOfClass(Player.class, search, this::canDamagePlayer)) {
                if (hitThisAction.contains(p.getUUID())) continue;
                double dx = p.getX() - getX();
                double dz = p.getZ() - getZ();
                double dy = p.getY() - getY();
                double hDist = Math.hypot(dx, dz);
                if (hDist < sw.arcRadiusMin() || hDist > sw.arcRadiusMax()) continue;
                if (dy < sw.hitMinY() || dy > sw.hitMaxY()) continue;
                double diff = wrapRadians(Math.atan2(dz, dx) - centerRad);
                if (Math.abs(diff) <= halfRad) {
                    hitThisAction.add(p.getUUID());
                    p.hurt(damageSources().mobAttack(this), (float) sw.damage());
                    Vec3 out = new Vec3(dx, 0, dz).normalize().scale(sw.knockback());
                    p.setDeltaMovement(p.getDeltaMovement().add(out.x, 0.48, out.z));
                    p.hurtMarked = true;
                }
            }
        }
    }

    private void tickRoar(ServerLevel sl, int t) {
        var ro = DeepSeaWhaleRules.DATA.roar();
        setDeltaMovement(getDeltaMovement().scale(0.84));
        if (t < ro.windupTicks()) {
            if (t % 2 == 0) {
                // Converging pixel dots pulling into the swollen grooved throat
                double rad = 6.5 * (1.0 - t / (double) Math.max(1, ro.windupTicks()));
                for (int i = 0; i < 8; i++) {
                    double a = i * (Math.PI / 4.0) + t * 0.25;
                    sl.sendParticles(i % 2 == 0 ? CYAN_DOT : NAVY_DOT,
                            roarCenter.x + Math.cos(a) * rad, roarCenter.y, roarCenter.z + Math.sin(a) * rad,
                            1, 0, 0, 0, 0);
                }
            }
            return;
        }

        if (t < ro.windupTicks() + ro.activeTicks()) {
            double frac = (t - ro.windupTicks()) / (double) Math.max(1, ro.activeTicks() - 1);
            double ringR = Mth.lerp(frac, ro.ringStartRadius(), ro.ringEndRadius());
            int count = 28;
            for (int i = 0; i < count; i++) {
                double a = i * (Math.PI * 2.0 / count);
                double px = roarCenter.x + Math.cos(a) * ringR;
                double pz = roarCenter.z + Math.sin(a) * ringR;
                sl.sendParticles(i % 2 == 0 ? CYAN_DOT : VIOLET_DOT, px, roarCenter.y, pz, 1, 0.1, 0.15, 0.1, 0);
                if (i % 4 == 0) {
                    sl.sendParticles(NAVY_DOT, px, roarCenter.y - 1.2, pz, 1, 0.1, 0.1, 0.1, 0);
                    sl.sendParticles(MAGENTA_DOT, px, roarCenter.y + 1.2, pz, 1, 0.1, 0.1, 0.1, 0);
                }
            }
            if (t == ro.windupTicks()) {
                sl.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.0f, 0.55f);
            }
            double halfThick = ro.ringThickness() * 0.5;
            AABB box = new AABB(
                    roarCenter.x - ringR - halfThick, roarCenter.y - ro.ringVerticalHalfBand(), roarCenter.z - ringR - halfThick,
                    roarCenter.x + ringR + halfThick, roarCenter.y + ro.ringVerticalHalfBand(), roarCenter.z + ringR + halfThick);
            for (Player p : sl.getEntitiesOfClass(Player.class, box, this::canDamagePlayer)) {
                if (hitThisAction.contains(p.getUUID())) continue;
                double dy = Math.abs(p.getEyeY() - roarCenter.y);
                if (dy > ro.ringVerticalHalfBand()) continue;
                double hDist = Math.hypot(p.getX() - roarCenter.x, p.getZ() - roarCenter.z);
                if (Math.abs(hDist - ringR) <= halfThick) {
                    hitThisAction.add(p.getUUID());
                    p.hurt(damageSources().sonicBoom(this), (float) ro.damage());
                    Vec3 out = new Vec3(p.getX() - roarCenter.x, 0, p.getZ() - roarCenter.z);
                    if (out.lengthSqr() > 1e-4) {
                        out = out.normalize().scale(ro.knockback());
                        p.setDeltaMovement(p.getDeltaMovement().add(out.x, 0.35, out.z));
                        p.hurtMarked = true;
                    }
                }
            }
        }
    }

    private void steerTowards(Vec3 goal, double speed, double maxYawDeg) {
        Vec3 delta = goal.subtract(position());
        double dist = delta.length();
        if (dist < 0.25) {
            entityData.set(TURN_DIR, 0);
            return;
        }
        float desiredYaw = (float) (Mth.atan2(delta.z, delta.x) * (180.0 / Math.PI)) - 90.0f;
        float yawDiff = Mth.wrapDegrees(desiredYaw - getYRot());
        float stepYaw = Mth.clamp(yawDiff, (float) -maxYawDeg, (float) maxYawDeg);
        setYRot(getYRot() + stepYaw);
        yBodyRot = getYRot();
        yHeadRot = getYRot();

        double thresh = DeepSeaWhaleRules.DATA.turnAnimThresholdDeg();
        entityData.set(TURN_DIR, Math.abs(stepYaw) < thresh ? 0 : (stepYaw > 0 ? 1 : -1));

        Vec3 dir = delta.scale(1.0 / dist);
        Vec3 next = position().add(dir.scale(speed));
        if (level() instanceof ServerLevel sl && !isBoxClear(sl, next, 3.8, 5.5)) {
            setDeltaMovement(getDeltaMovement().scale(0.6));
            return;
        }
        Vec3 vel = getDeltaMovement();
        Vec3 desiredVel = dir.scale(speed);
        setDeltaMovement(
                Mth.lerp(0.18, vel.x, desiredVel.x),
                Mth.lerp(0.18, vel.y, Mth.clamp(desiredVel.y, -0.22, 0.22)),
                Mth.lerp(0.18, vel.z, desiredVel.z));
    }

    private Vec3 clampToArena(Vec3 p) {
        double safeR = safeCenterRadius();
        double dx = p.x - arenaHome.getX();
        double dz = p.z - arenaHome.getZ();
        double hd = Math.hypot(dx, dz);
        if (hd > safeR && hd > 1e-4) {
            dx = dx / hd * safeR;
            dz = dz / hd * safeR;
        }
        double minY = arenaHome.getY() - arenaHalfHeight + DeepSeaWhaleRules.DATA.floorClearance();
        double maxY = arenaHome.getY() + arenaHalfHeight - DeepSeaWhaleRules.DATA.ceilingClearance();
        double clampedY = minY <= maxY ? Mth.clamp(p.y, minY, maxY) : arenaHome.getY();
        return new Vec3(arenaHome.getX() + dx, clampedY, arenaHome.getZ() + dz);
    }

    private double horizontalDistFromHome(Vec3 p) {
        return Math.hypot(p.x - arenaHome.getX(), p.z - arenaHome.getZ());
    }

    private boolean hasClearRushPath(ServerLevel sl, Vec3 start, Vec3 dir, double distance, double halfWidth, double height) {
        for (double d = 4.0; d <= distance; d += 4.0) {
            Vec3 sample = start.add(dir.scale(d));
            if (horizontalDistFromHome(sample) > safeCenterRadius() + 2.0) return false;
            if (!isBoxClear(sl, sample, halfWidth * 0.72, height * 0.72)) return false;
        }
        return true;
    }

    private boolean isBoxClear(ServerLevel sl, Vec3 base, double halfW, double h) {
        int minX = Mth.floor(base.x - halfW);
        int maxX = Mth.floor(base.x + halfW);
        int minY = Mth.floor(base.y);
        int maxY = Mth.floor(base.y + h);
        int minZ = Mth.floor(base.z - halfW);
        int maxZ = Mth.floor(base.z + halfW);
        int stepX = Math.max(1, (maxX - minX) / 2);
        int stepY = Math.max(1, (maxY - minY) / 2);
        int stepZ = Math.max(1, (maxZ - minZ) / 2);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x += stepX) {
            for (int y = minY; y <= maxY; y += stepY) {
                for (int z = minZ; z <= maxZ; z += stepZ) {
                    m.set(x, y, z);
                    if (!sl.hasChunkAt(m)) return false;
                    if (!sl.getBlockState(m).getCollisionShape(sl, m).isEmpty()) return false;
                }
            }
        }
        return true;
    }

    private Vec3 forwardHorizontal() {
        double rad = Math.toRadians(getYRot());
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private LivingEntity findTarget() {
        double range = DeepSeaWhaleRules.DATA.followRange();
        Player best = null;
        double bestDist = range * range;
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(range, arenaHalfHeight + 8, range), this::canDamagePlayer)) {
            double d = p.distanceToSqr(this);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    private boolean canDamagePlayer(Player p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    private static float rotLerp(float current, float target, float maxStep) {
        float diff = Mth.wrapDegrees(target - current);
        return current + Mth.clamp(diff, -maxStep, maxStep);
    }

    private static double wrapRadians(double a) {
        while (a <= -Math.PI) a += Math.PI * 2.0;
        while (a > Math.PI) a -= Math.PI * 2.0;
        return a;
    }

    // -----------------------------------------------------------------------
    // GeckoLib Animation Controller (seek-synced to server ACTION_TICK)
    // -----------------------------------------------------------------------
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animCache; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WhaleController(this));
    }

    private static final class WhaleController extends AnimationController<DeepSeaWhaleEntity> {
        private double seekTick = -1;
        private int activeAction;
        private int lastHurt;

        WhaleController(DeepSeaWhaleEntity mob) {
            super(mob, "whale", 4, state -> {
                if (mob.isDeadOrDying()) return state.setAndContinue(DEATH);
                int act = mob.actionId();
                if (act == ACT_RUSH) return state.setAndContinue(RUSH);
                if (act == ACT_TAIL_SWEEP) return state.setAndContinue(SWEEP);
                if (act == ACT_ROAR) return state.setAndContinue(ROAR);
                if (mob.hurtTime > 0) return state.setAndContinue(HURT);
                if (mob.isReturning()) return state.setAndContinue(RETURN_CLIP);
                if (mob.turnDir() < 0) return state.setAndContinue(TURN_L);
                if (mob.turnDir() > 0) return state.setAndContinue(TURN_R);
                return state.setAndContinue(state.isMoving() || mob.getDeltaMovement().horizontalDistanceSqr() > 0.002 ? SWIM : IDLE);
            });
        }

        @Override public void process(CoreGeoModel<DeepSeaWhaleEntity> model, AnimationState<DeepSeaWhaleEntity> state,
                                      Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots,
                                      double tick, boolean crashOnMissingBone) {
            var mob = state.getAnimatable();
            int act = mob.isDeadOrDying() ? ACT_NONE : mob.actionId();
            if (act != ACT_NONE) {
                double lenTicks = switch (act) {
                    case ACT_RUSH -> 64.0;
                    case ACT_TAIL_SWEEP -> 52.0;
                    case ACT_ROAR -> 56.0;
                    default -> 0.0;
                };
                double frac = Mth.clamp((mob.actionTick() + state.getPartialTick()) / mob.actionDuration(), 0.0, 1.0);
                seekTick = lenTicks * frac;
                if (activeAction != act) {
                    transitionLength(mob.actionTick() > 0 ? 0 : 3);
                    forceAnimationReset();
                    activeAction = act;
                }
            } else {
                seekTick = -1;
                activeAction = ACT_NONE;
                if (mob.isDeadOrDying()) transitionLength(0);
                else if (mob.hurtTime > 0) {
                    if (mob.hurtTime > lastHurt) forceAnimationReset();
                    transitionLength(1);
                } else transitionLength(6);
            }
            lastHurt = mob.hurtTime;
            super.process(model, state, bones, snapshots, tick, crashOnMissingBone);
        }

        @Override protected double adjustTick(double tick) {
            double local = super.adjustTick(tick);
            return seekTick < 0 || justStartedTransition ? local : seekTick;
        }
    }
}
