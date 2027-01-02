package dev.solarion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
 * Moveset (6 distinct attacks, all numbers externalized in solarion-deep-sea-whale.json):
 *   1. Linear Rush         (ACT_RUSH)        - 3D swaying violet corridor + bow-wake ring
 *   2. Tail Sweep          (ACT_TAIL_SWEEP)  - crescent violet slash + subtle smoke/bubble wake
 *   3. Pressure Roar       (ACT_ROAR)        - 3D double-ring violet aurora wave (vertical dodge gap)
 *   4. Abyssal Pillars     (ACT_PILLARS)     - 4 towering 26b swaying violet light columns
 *   5. Spine Orb Barrage   (ACT_BARRAGE)     - 6 swaying violet light orbs from dorsal spine ridge
 *   6. Abyssal Maelstrom   (ACT_MAELSTROM)   - inward vortex pull + massive violet light implosion
 */
final class DeepSeaWhaleEntity extends Monster implements GeoEntity {
    static final int ACT_NONE = 0;
    static final int ACT_RUSH = 1;
    static final int ACT_TAIL_SWEEP = 2;
    static final int ACT_ROAR = 3;
    static final int ACT_PILLARS = 4;
    static final int ACT_BARRAGE = 5;
    static final int ACT_MAELSTROM = 6;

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

    // Subtle mist/smoke dust reserved specifically for the Tail Sweep wake!
    private static final DustParticleOptions TAIL_MIST =
            new DustParticleOptions(new Vector3f(0.32f, 0.20f, 0.56f), 1.45f);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.deep_sea_whale.idle");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.deep_sea_whale.swim");
    private static final RawAnimation TURN_L = RawAnimation.begin().thenLoop("animation.deep_sea_whale.turn_left");
    private static final RawAnimation TURN_R = RawAnimation.begin().thenLoop("animation.deep_sea_whale.turn_right");
    private static final RawAnimation RUSH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_rush");
    private static final RawAnimation SWEEP = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_tail_sweep");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_roar");
    private static final RawAnimation PILLARS = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_pillars");
    private static final RawAnimation BARRAGE = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_barrage");
    private static final RawAnimation MAELSTROM = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.attack_maelstrom");
    private static final RawAnimation RETURN_CLIP = RawAnimation.begin().thenLoop("animation.deep_sea_whale.returning");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.deep_sea_whale.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_whale.death");

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> hitThisAction = new HashSet<>();

    private BlockPos arenaHome;
    private int arenaRadius = DeepSeaWhaleRules.DATA.defaultArenaRadius();
    private int arenaHalfHeight = DeepSeaWhaleRules.DATA.defaultHalfHeight();

    private int rushCd = 85;
    private int sweepCd = 65;
    private int roarCd = 115;
    private int pillarsCd = 95;
    private int barrageCd = 80;
    private int maelstromCd = 145;
    private int lastAttackId = ACT_NONE;
    private int barrageOrbsSpawned;

    private double orbitAngle;
    private double orbitDir = 1.0;

    private Vec3 rushDir = new Vec3(0, 0, -1);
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
        var ids=new net.minecraft.nbt.ListTag();
        contributors.forEach(id->ids.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
        tag.put("WhaleContributors",ids);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("WhaleArenaHome")) arenaHome = BlockPos.of(tag.getLong("WhaleArenaHome"));
        if (tag.contains("WhaleArenaRadius")) arenaRadius = Math.max(16, tag.getInt("WhaleArenaRadius"));
        if (tag.contains("WhaleArenaHalfHeight")) arenaHalfHeight = Math.max(8, tag.getInt("WhaleArenaHalfHeight"));
        entityData.set(RETURNING, tag.getBoolean("WhaleReturning"));
        contributors.clear();
        for(var id:tag.getList("WhaleContributors",net.minecraft.nbt.Tag.TAG_INT_ARRAY))
            contributors.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
    }

    private final java.util.Set<java.util.UUID> contributors = new java.util.HashSet<>();

    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        float before = getHealth();
        boolean hit = super.hurt(source, amount);
        if (hit && getHealth() < before && isAlive()
                && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player && !player.isSpectator())
            contributors.add(player.getUUID());
        return hit;
    }

    @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (!dead || !(level() instanceof ServerLevel w) || w.dimension()!=Level.OVERWORLD) return;
        var city=DeepSeaCity.get(w);
        if (!city.allowed(getUUID(),blockPosition())) return;
        // The final blow runs inside super.hurt, before the damage tracker above returns.
        var attacker=source.getEntity() instanceof Player p ? p : getKillCredit();
        if (attacker instanceof net.minecraft.server.level.ServerPlayer killer && !killer.isSpectator())
            contributors.add(killer.getUUID());
        var participants=w.players().stream().filter(p->!p.isSpectator() && p.isAlive()
                && contributors.contains(p.getUUID()) && city.area().arena(p.blockPosition())).toList();
        if (participants.isEmpty()) {
            city.abandon(getUUID());
            return;
        }
        if (!city.defeat(getUUID(),participants.stream().map(Player::getUUID).toList())) return;
        for (var p:participants) {
            Encounters.syncAbyssVictory(p);
            Solarion.update(p, data -> GrowthConfig.advance(data, Encounters.cap(p)));
        }
    }

    @Override public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel w && w.dimension()==Level.OVERWORLD)
            DeepSeaCity.get(w).abandon(getUUID());
        super.remove(reason);
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
    @Override public MobType getMobType() { return MobType.WATER; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean causeFallDamage(float dist, float mult, net.minecraft.world.damagesource.DamageSource src) { return false; }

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
        barrageOrbsSpawned = 0;
        lastAttackId = id;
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
        if (pillarsCd > 0) pillarsCd--;
        if (barrageCd > 0) barrageCd--;
        if (maelstromCd > 0) maelstromCd--;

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
            orbitAngle += orbitDir * 0.014;
            double orbitR = Math.min(safeCenterRadius() * 0.65, 22.0);
            Vec3 goal = clampToArena(new Vec3(
                    arenaHome.getX() + Math.cos(orbitAngle) * orbitR,
                    arenaHome.getY() + Math.sin(orbitAngle * 1.7) * 3.5,
                    arenaHome.getZ() + Math.sin(orbitAngle) * orbitR));
            steerTowards(goal, cfg.cruiseSpeed() * 0.72, cfg.maxYawRateDeg());
            return;
        }

        if (level() instanceof ServerLevel sl && tryStartNextAttack(sl, target)) {
            return;
        }

        orbitAngle += orbitDir * 0.022;
        if (tickCount % 220 == 0 && random.nextBoolean()) orbitDir = -orbitDir;
        double dist = position().distanceTo(target.position());
        double orbitR = Mth.clamp(dist * 0.85, cfg.orbitRadiusMin(), cfg.orbitRadiusMax());
        Vec3 goal = clampToArena(new Vec3(
                target.getX() + Math.cos(orbitAngle) * orbitR,
                target.getY() + 1.5 + Math.sin(orbitAngle * 1.5) * 3.0,
                target.getZ() + Math.sin(orbitAngle) * orbitR));
        steerTowards(goal, cfg.cruiseSpeed(), cfg.maxYawRateDeg());
    }

    /** Picks among all 6 ready attacks with anti-repeat variety so the fight feels dynamic. */
    private boolean tryStartNextAttack(ServerLevel sl, LivingEntity target) {
        var cfg = DeepSeaWhaleRules.DATA;
        double dist = position().distanceTo(target.position());
        List<Integer> ready = new ArrayList<>(6);

        if (sweepCd <= 0 && dist >= cfg.tailSweep().minRange() && dist <= cfg.tailSweep().maxRange())
            ready.add(ACT_TAIL_SWEEP);
        if (roarCd <= 0 && dist >= cfg.roar().minRange() && dist <= cfg.roar().maxRange())
            ready.add(ACT_ROAR);
        if (pillarsCd <= 0 && dist >= cfg.pillars().minRange() && dist <= cfg.pillars().maxRange())
            ready.add(ACT_PILLARS);
        if (barrageCd <= 0 && dist >= cfg.barrage().minRange() && dist <= cfg.barrage().maxRange())
            ready.add(ACT_BARRAGE);
        if (maelstromCd <= 0 && dist >= cfg.maelstrom().minRange() && dist <= cfg.maelstrom().maxRange())
            ready.add(ACT_MAELSTROM);
        if (rushCd <= 0 && dist >= cfg.rush().minRange() && dist <= cfg.rush().maxRange()) {
            Vec3 cand = target.getEyePosition().subtract(position().add(0, cfg.rush().hitHeight() * 0.45, 0)).normalize();
            if (hasClearRushPath(sl, position(), cand, cfg.rush().checkDistance(),
                    cfg.rush().checkHalfWidth(), cfg.rush().checkHeight())) {
                ready.add(ACT_RUSH);
            }
        }
        if (ready.isEmpty()) return false;
        if (ready.size() > 1) ready.remove(Integer.valueOf(lastAttackId));
        int pick = ready.get(random.nextInt(ready.size()));

        switch (pick) {
            case ACT_TAIL_SWEEP -> {
                var sw = cfg.tailSweep();
                sweepCenterYawDeg = getYRot() + 180.0f;
                sweepCd = sw.cooldownTicks();
                startAction(ACT_TAIL_SWEEP, sw.totalTicks());
                DeepSeaWhaleVfxEntity.spawn(sl, DeepSeaWhaleVfxEntity.TYPE_TAIL_ARC, position(), this,
                        sw.windupTicks(), sw.activeTicks(), sw.recoveryTicks(),
                        (float) sw.arcRadiusMax(), (float) sw.arcRadiusMin(), 0f,
                        new Vec3(0, 1, 0), sweepCenterYawDeg, 0f, 0f, 0f, 0f);
                sl.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 2.0f, 0.55f);
            }
            case ACT_ROAR -> {
                var ro = cfg.roar();
                Vec3 fwd = forwardHorizontal();
                roarCenter = position().add(fwd.scale(ro.mouthForwardOffset())).add(0.0, ro.mouthHeightOffset(), 0.0);
                roarCd = ro.cooldownTicks();
                startAction(ACT_ROAR, ro.totalTicks());
                DeepSeaWhaleVfxEntity.spawn(sl, DeepSeaWhaleVfxEntity.TYPE_ROAR_WAVE, roarCenter, this,
                        ro.windupTicks(), ro.activeTicks(), ro.recoveryTicks(),
                        (float) ro.ringEndRadius(), 0f, (float) ro.ringVerticalHalfBand(),
                        fwd, getYRot(), 0f, 0f, 0f, 0f);
                sl.playSound(null, blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.4f, 0.62f);
            }
            case ACT_PILLARS -> {
                var pl = cfg.pillars();
                pillarsCd = pl.cooldownTicks();
                startAction(ACT_PILLARS, pl.totalTicks());
                double baseY = clampToArena(target.position()).y - 4.0;
                // 1 pillar on target + (count - 1) flanking in a deep-sea constellation
                for (int i = 0; i < pl.count(); i++) {
                    Vec3 pos;
                    if (i == 0) {
                        pos = target.position();
                    } else {
                        double ang = (i - 1) * (Math.PI * 2.0 / Math.max(1, pl.count() - 1)) + random.nextDouble() * 0.6;
                        double distOff = 8.5 + random.nextDouble() * 5.5;
                        pos = target.position().add(Math.cos(ang) * distOff, 0, Math.sin(ang) * distOff);
                    }
                    Vec3 clamped = clampToArena(new Vec3(pos.x, baseY + 4.0, pos.z));
                    DeepSeaWhaleVfxEntity.spawn(sl, DeepSeaWhaleVfxEntity.TYPE_LIGHT_PILLAR,
                            new Vec3(clamped.x, clamped.y - 6.0, clamped.z), this,
                            pl.windupTicks(), pl.activeTicks(), pl.recoveryTicks(),
                            (float) pl.radius(), 0f, (float) pl.height(),
                            new Vec3(0, 1, 0), 0f,
                            (float) pl.damage(), (float) pl.knockback(), 0f, 0f);
                }
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.4f, 0.52f);
                sl.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.8f, 0.65f);
            }
            case ACT_BARRAGE -> {
                var br = cfg.barrage();
                barrageCd = br.cooldownTicks();
                startAction(ACT_BARRAGE, br.totalTicks());
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2.2f, 0.85f);
            }
            case ACT_MAELSTROM -> {
                var ml = cfg.maelstrom();
                maelstromCd = ml.cooldownTicks();
                startAction(ACT_MAELSTROM, ml.totalTicks());
                Vec3 fwd = forwardHorizontal();
                Vec3 raw = position().lerp(target.position(), 0.58).add(fwd.scale(ml.forwardOffset() * 0.3));
                Vec3 center = clampToArena(raw);
                DeepSeaWhaleVfxEntity.spawn(sl, DeepSeaWhaleVfxEntity.TYPE_MAELSTROM,
                        center.add(0, 2.5, 0), this,
                        ml.windupTicks(), ml.activeTicks(), ml.recoveryTicks(),
                        (float) ml.burstRadius(), 0f, 0f,
                        new Vec3(0, 1, 0), getYRot(),
                        (float) ml.damage(), (float) ml.knockback(),
                        (float) ml.pullRadius(), (float) ml.pullStrength());
                sl.playSound(null, blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 2.5f, 0.52f);
                sl.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 2.2f, 0.45f);
            }
            case ACT_RUSH -> {
                var r = cfg.rush();
                rushDir = target.getEyePosition().subtract(position().add(0, r.hitHeight() * 0.45, 0)).normalize();
                rushCd = r.cooldownTicks();
                startAction(ACT_RUSH, r.totalTicks());
                DeepSeaWhaleVfxEntity.spawn(sl, DeepSeaWhaleVfxEntity.TYPE_RUSH_CORRIDOR,
                        position().add(0, 1.0, 0), this,
                        r.windupTicks(), r.activeTicks(), r.recoveryTicks(),
                        (float) r.hitHalfWidth(), (float) r.checkDistance(), (float) r.hitHeight(),
                        rushDir, getYRot(), 0f, 0f, 0f, 0f);
                sl.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.9f, 0.52f);
            }
            default -> { return false; }
        }
        return true;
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
            case ACT_BARRAGE -> tickBarrage(sl, t);
            case ACT_PILLARS, ACT_MAELSTROM -> {
                setDeltaMovement(getDeltaMovement().scale(0.84));
                LivingEntity tgt = getTarget();
                if (tgt != null && tgt.isAlive()) {
                    float desiredYaw = (float) (Mth.atan2(tgt.getZ() - getZ(), tgt.getX() - getX()) * (180.0 / Math.PI)) - 90.0f;
                    setYRot(rotLerp(getYRot(), desiredYaw, (float) (DeepSeaWhaleRules.DATA.maxYawRateDeg() * 1.1)));
                    yBodyRot = getYRot();
                    yHeadRot = getYRot();
                }
            }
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
            setDeltaMovement(getDeltaMovement().scale(0.80));
            return;
        }

        if (t < r.windupTicks() + r.activeTicks()) {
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
                sl.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 2.5, getZ(), 5, 3.0, 1.5, 3.0, 0.05);
            }
            AABB box = getBoundingBox().inflate(r.hitHalfWidth() * 0.65, 1.5, r.hitHalfWidth() * 0.65)
                    .expandTowards(rushDir.scale(r.hitLength() * 0.75));
            for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, box, e -> DebugItems.combatTarget(this,e))) {
                if (!hitThisAction.add(p.getUUID())) continue;
                p.hurt(damageSources().mobAttack(this), (float) r.damage());
                Vec3 kb = rushDir.scale(r.knockback());
                p.setDeltaMovement(p.getDeltaMovement().add(kb.x, 0.42, kb.z));
                p.hurtMarked = true;
            }
            return;
        }

        setDeltaMovement(getDeltaMovement().scale(0.82));
    }

    private void tickTailSweep(ServerLevel sl, int t) {
        var sw = DeepSeaWhaleRules.DATA.tailSweep();
        setDeltaMovement(getDeltaMovement().scale(0.82));
        double halfRad = Math.toRadians(sw.arcHalfAngleDeg());
        double centerRad = Math.toRadians(sweepCenterYawDeg + 90.0);

        if (t >= sw.windupTicks() && t < sw.windupTicks() + sw.activeTicks()) {
            double pFrac = (t - sw.windupTicks()) / (double) Math.max(1, sw.activeTicks() - 1);
            double sweepAng = centerRad - halfRad + pFrac * (2.0 * halfRad);
            // Subtle smoke/mist & bubble wake reserved specifically for Tail Sweep!
            for (double rr = sw.arcRadiusMin(); rr <= sw.arcRadiusMax(); rr += 3.2) {
                double sx = getX() + Math.cos(sweepAng) * rr;
                double sz = getZ() + Math.sin(sweepAng) * rr;
                sl.sendParticles(TAIL_MIST, sx, getY() + 2.6, sz, 1, 0.35, 0.25, 0.35, 0.02);
                if (((int) rr) % 6 == 0) {
                    sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, sx, getY() + 2.4, sz, 1, 0.25, 0.2, 0.25, 0.01);
                }
            }
            if (t == sw.windupTicks()) {
                sl.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.2f, 0.50f);
            }
            AABB search = getBoundingBox().inflate(sw.arcRadiusMax(), 4.5, sw.arcRadiusMax());
            for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, search, e -> DebugItems.combatTarget(this,e))) {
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
        if (t >= ro.windupTicks() && t < ro.windupTicks() + ro.activeTicks()) {
            double frac = (t - ro.windupTicks()) / (double) Math.max(1, ro.activeTicks() - 1);
            double ringR = Mth.lerp(frac, ro.ringStartRadius(), ro.ringEndRadius());
            if (t == ro.windupTicks()) {
                sl.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.0f, 0.55f);
            }
            double halfThick = ro.ringThickness() * 0.5;
            AABB box = new AABB(
                    roarCenter.x - ringR - halfThick, roarCenter.y - ro.ringVerticalHalfBand(), roarCenter.z - ringR - halfThick,
                    roarCenter.x + ringR + halfThick, roarCenter.y + ro.ringVerticalHalfBand(), roarCenter.z + ringR + halfThick);
            for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, box, e -> DebugItems.combatTarget(this,e))) {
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

    private void tickBarrage(ServerLevel sl, int t) {
        var br = DeepSeaWhaleRules.DATA.barrage();
        setDeltaMovement(getDeltaMovement().scale(0.86));
        LivingEntity tgt = getTarget();
        if (tgt != null && tgt.isAlive()) {
            float desiredYaw = (float) (Mth.atan2(tgt.getZ() - getZ(), tgt.getX() - getX()) * (180.0 / Math.PI)) - 90.0f;
            setYRot(rotLerp(getYRot(), desiredYaw, (float) (DeepSeaWhaleRules.DATA.maxYawRateDeg() * 1.4)));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
        if (t >= br.windupTicks() && barrageOrbsSpawned < br.orbCount()) {
            int interval = Math.max(2, br.activeTicks() / Math.max(1, br.orbCount()));
            if ((t - br.windupTicks()) % interval == 0) {
                int idx = barrageOrbsSpawned++;
                Vec3 fwd = forwardHorizontal();
                Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
                double along = -8.0 + (idx / (double) Math.max(1, br.orbCount() - 1)) * 16.0;
                double lateral = (idx % 2 == 0 ? 1.0 : -1.0) * 3.8;
                Vec3 spawnPos = position().add(fwd.scale(along)).add(side.scale(lateral)).add(0, 8.6, 0);
                Vec3 drift = side.scale((idx % 2 == 0 ? 1.0 : -1.0) * 0.48).add(0, 0.36, 0);
                DeepSeaAbyssOrbEntity.launch(sl, this, tgt, spawnPos, drift, idx * 1.15f, br);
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
        var forced=getTarget();
        if(DebugItems.hostile(this,forced) && distanceToSqr(forced)<=range*range)return forced;
        LivingEntity best = null;
        double bestDist = range * range;
        for (LivingEntity p : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, arenaHalfHeight + 8, range), e -> DebugItems.combatTarget(this,e))) {
            double d = p.distanceToSqr(this);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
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
    // GeckoLib Animation Controller (seek-synced across all 6 attacks)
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
                return switch (mob.actionId()) {
                    case ACT_RUSH -> state.setAndContinue(RUSH);
                    case ACT_TAIL_SWEEP -> state.setAndContinue(SWEEP);
                    case ACT_ROAR -> state.setAndContinue(ROAR);
                    case ACT_PILLARS -> state.setAndContinue(PILLARS);
                    case ACT_BARRAGE -> state.setAndContinue(BARRAGE);
                    case ACT_MAELSTROM -> state.setAndContinue(MAELSTROM);
                    default -> {
                        if (mob.hurtTime > 0) yield state.setAndContinue(HURT);
                        if (mob.isReturning()) yield state.setAndContinue(RETURN_CLIP);
                        if (mob.turnDir() < 0) yield state.setAndContinue(TURN_L);
                        if (mob.turnDir() > 0) yield state.setAndContinue(TURN_R);
                        yield state.setAndContinue(state.isMoving() || mob.getDeltaMovement().horizontalDistanceSqr() > 0.002 ? SWIM : IDLE);
                    }
                };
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
                    case ACT_PILLARS -> 60.0;
                    case ACT_BARRAGE -> 56.0;
                    case ACT_MAELSTROM -> 72.0;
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
