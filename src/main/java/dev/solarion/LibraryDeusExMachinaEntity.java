package dev.solarion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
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
 * World Library 4F Celestial Star Dome Grand Boss: 「デウス・エクス・マキナ」
 * (solarion:library_deus_ex_machina).
 *
 * Humanoid android maiden hovering side-saddle on a black-and-gold mechanical magic broom.
 * Fights with 5 aerial magic/clockwork attacks + summoned World Library minions + Phase 2 overdrive.
 */
final class LibraryDeusExMachinaEntity extends WorldLibraryEntities.LibraryMobBase implements GeoEntity {
    static final int ACT_NONE = 0;
    static final int ACT_ARCANE_ARRAY = 1;
    static final int ACT_ORBITAL_BEAM = 2;
    static final int ACT_BROOM_SWEEP = 3;
    static final int ACT_SUMMON = 4;
    static final int ACT_JUDGMENT = 5;
    static final int ACT_PHASE_SHIFT = 6;

    static final String MINION_OWNER_TAG = "deus_minion_owner";

    private static final EntityDataAccessor<Integer> DEUS_ACTION =
            SynchedEntityData.defineId(LibraryDeusExMachinaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DEUS_TICK =
            SynchedEntityData.defineId(LibraryDeusExMachinaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DEUS_DUR =
            SynchedEntityData.defineId(LibraryDeusExMachinaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DEATH_TICKS =
            SynchedEntityData.defineId(LibraryDeusExMachinaEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.library_deus_ex_machina.idle");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.library_deus_ex_machina.fly");
    private static final RawAnimation ARRAY = RawAnimation.begin().thenPlayAndHold("animation.library_deus_ex_machina.attack_arcane_array");
    private static final RawAnimation BEAM = RawAnimation.begin().thenPlayAndHold("animation.library_deus_ex_machina.attack_orbital_beam");
    private static final RawAnimation SWEEP = RawAnimation.begin().thenPlayAndHold("animation.library_deus_ex_machina.attack_broom_sweep");
    private static final RawAnimation SUMMON = RawAnimation.begin().thenPlayAndHold("animation.library_deus_ex_machina.attack_summon_minions");
    private static final RawAnimation JUDGMENT = RawAnimation.begin().thenPlayAndHold("animation.library_deus_ex_machina.attack_clockwork_judgment");
    private static final RawAnimation PHASE = RawAnimation.begin().thenPlayAndHold("animation.library_deus_ex_machina.phase_shift");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.library_deus_ex_machina.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.library_deus_ex_machina.death");

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private BlockPos homeAnchor = null;
    private double orbitAngle;
    private int lastAttack = ACT_NONE;

    private int arrayCd = 45;
    private int beamCd = 90;
    private int sweepCd = 115;
    private int summonCd = 135;
    private int judgmentCd = 155;

    private Vec3 beamLockedEnd = Vec3.ZERO;
    private Vec3 sweepDir = Vec3.ZERO;
    private int minesDropped;

    static final class DomeBossState extends SavedData {
        private final CompoundTag nextSpawn;

        DomeBossState(CompoundTag tag) {
            this.nextSpawn = tag.getCompound("nextSpawn");
        }

        @Override public CompoundTag save(CompoundTag tag) {
            tag.put("nextSpawn", nextSpawn.copy());
            return tag;
        }

        static DomeBossState get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(DomeBossState::new,
                    () -> new DomeBossState(new CompoundTag()), "solarion_world_library_dome");
        }

        boolean ready(BlockPos center, long now) {
            return nextSpawn.getLong(Long.toString(center.asLong())) <= now;
        }

        void recordDefeat(BlockPos center, long now) {
            nextSpawn.putLong(Long.toString(center.asLong()),
                    now + WorldLibraryRules.DATA.mobs().deusExMachina().respawnTicks());
            setDirty();
        }
    }

    LibraryDeusExMachinaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 1400;
        this.setNoGravity(true);
        this.orbitAngle = level.random.nextDouble() * Math.PI * 2.0;
    }

    static AttributeSupplier.Builder createAttributes() {
        var cfg = WorldLibraryRules.DATA.mobs().deusExMachina();
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, cfg.hp())
                .add(Attributes.ARMOR, cfg.armor())
                .add(Attributes.MOVEMENT_SPEED, cfg.speed())
                .add(Attributes.ATTACK_DAMAGE, cfg.orbDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, 44.0);
    }

    void setHomeAnchor(BlockPos center) {
        this.homeAnchor = center.immutable();
        setPersistenceRequired();
    }

    int deusAction() { return entityData.get(DEUS_ACTION); }
    int deusTick() { return entityData.get(DEUS_TICK); }
    int deusDuration() { return Math.max(1, entityData.get(DEUS_DUR)); }
    int deathTicksSynced() { return entityData.get(DEATH_TICKS); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DEUS_ACTION, ACT_NONE);
        entityData.define(DEUS_TICK, 0);
        entityData.define(DEUS_DUR, 1);
        entityData.define(DEATH_TICKS, 0);
    }

    @Override protected void registerGoals() {
        registerCommonGoals();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (homeAnchor != null) tag.putLong("DeusHome", homeAnchor.asLong());
        tag.putBoolean("DeusEnraged", isEnraged());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DeusHome")) {
            homeAnchor = BlockPos.of(tag.getLong("DeusHome"));
            setPersistenceRequired();
        }
        setEnraged(tag.getBoolean("DeusEnraged"));
    }

    @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return homeAnchor == null && distanceToClosestPlayer > 96.0 * 96.0;
    }

    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(5.0, 4.0, 5.0);
    }

    @Override protected void tickDeath() {
        ++this.deathTime;
        if (!level().isClientSide) {
            entityData.set(DEATH_TICKS, Math.min(this.deathTime, 48));
        }
        if (this.deathTime >= 48 && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            if (homeAnchor != null) DomeBossState.get(sl).recordDefeat(homeAnchor, sl.getGameTime());
            // Clean up summoned minions on boss defeat
            for (Entity e : sl.getEntitiesOfClass(WorldLibraryEntities.LibraryMobBase.class, getBoundingBox().inflate(48.0))) {
                if (e != this && e.getPersistentData().hasUUID(MINION_OWNER_TAG)
                        && getUUID().equals(e.getPersistentData().getUUID(MINION_OWNER_TAG))) {
                    e.discard();
                }
            }
        }
    }

    private void startDeus(int act, int dur) {
        minesDropped = 0;
        if (act != ACT_PHASE_SHIFT) lastAttack = act;
        entityData.set(DEUS_ACTION, act);
        entityData.set(DEUS_TICK, 0);
        entityData.set(DEUS_DUR, Math.max(1, dur));
    }

    private void endDeus() {
        entityData.set(DEUS_ACTION, ACT_NONE);
        entityData.set(DEUS_TICK, 0);
        entityData.set(DEUS_DUR, 1);
    }

    private void facePoint(Vec3 point, float maxYawStep) {
        double dx = point.x - getX();
        double dy = point.y - getEyeY();
        double dz = point.z - getZ();
        double horiz = Math.hypot(dx, dz);
        if (horiz >= 1e-4) {
            float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
            float next = Mth.approachDegrees(getYRot(), targetYaw, maxYawStep);
            setYRot(next);
            yBodyRot = next;
            yHeadRot = next;
        }
        float targetPitch = (float) (-(Mth.atan2(dy, Math.max(1e-4, horiz)) * (180.0 / Math.PI)));
        setXRot(Mth.clamp(targetPitch, -45.0f, 45.0f));
    }

    private void faceDirection(Vec3 dir, float maxYawStep) {
        if (dir.horizontalDistanceSqr() >= 1e-6) {
            float targetYaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0 / Math.PI)) - 90.0f;
            float next = Mth.approachDegrees(getYRot(), targetYaw, maxYawStep);
            setYRot(next);
            yBodyRot = next;
            yHeadRot = next;
        }
        setXRot(0.0f);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive() || !(level() instanceof ServerLevel sl)) return;
        if (sl.getDifficulty() == Difficulty.PEACEFUL && homeAnchor != null) {
            discard();
            return;
        }
        var cfg = WorldLibraryRules.DATA.mobs().deusExMachina();

        // Phase 2 overdrive at <= 50% HP
        if (!isEnraged() && getHealth() <= getMaxHealth() * 0.5f && deusAction() == ACT_NONE) {
            setEnraged(true);
            LivingEntity pTarget = getTarget();
            if (pTarget != null && isValidHostileTarget(pTarget)) {
                facePoint(pTarget.getBoundingBox().getCenter(), 180.0f);
            }
            startDeus(ACT_PHASE_SHIFT, 36);
            WorldLibraryEntities.broadcastSigil(sl, "deus_judgment_sigil", getId(), position().add(0, 0.25, 0), 0f, -90f);
            LibraryDeusVfxEntity.spawn(sl, LibraryDeusVfxEntity.TYPE_PHASE_BURST,
                    position().add(0, 1.4, 0), position().add(0, 1.4, 0), this, 6, 18, 12, 10.0f, 0f);
            sl.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.2f, 1.3f);
            sl.playSound(null, blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0f, 0.85f);
            return;
        }

        if (arrayCd > 0) arrayCd--;
        if (beamCd > 0) beamCd--;
        if (sweepCd > 0) sweepCd--;
        if (summonCd > 0) summonCd--;
        if (judgmentCd > 0) judgmentCd--;

        double desiredY = computeHoverY(sl, deusAction() == ACT_ORBITAL_BEAM || deusAction() == ACT_JUDGMENT ? 5.2 : 3.4);
        double vy = Mth.clamp((desiredY - getY()) * 0.14, -0.28, 0.28);

        // Keep boss leashed inside the 4F Celestial Star Dome arena
        if (homeAnchor != null) {
            double dx = homeAnchor.getX() + 0.5 - getX();
            double dz = homeAnchor.getZ() + 0.5 - getZ();
            if (Math.hypot(dx, dz) > cfg.leashRadius()) {
                Vec3 back = new Vec3(dx, 0, dz).normalize().scale(0.28);
                setDeltaMovement(back.x, vy, back.z);
            }
        }

        int act = deusAction();
        if (act != ACT_NONE) {
            tickAction(sl, act, deusTick(), vy);
            if (deusTick() + 1 >= deusDuration()) endDeus();
            else entityData.set(DEUS_TICK, deusTick() + 1);
            return;
        }

        LivingEntity target = getTarget();
        if (target != null && isValidHostileTarget(target)) {
            getLookControl().setLookAt(target, 30f, 30f);
            facePoint(target.getBoundingBox().getCenter(), 12.0f);
            double dist = distanceTo(target);
            // Smooth aerial broom orbit around target
            orbitAngle += (isEnraged() ? 0.036 : 0.026);
            double idealR = 9.5;
            Vec3 goal = new Vec3(target.getX() + Math.cos(orbitAngle) * idealR, desiredY, target.getZ() + Math.sin(orbitAngle) * idealR);
            if (homeAnchor != null) {
                double dx = goal.x - (homeAnchor.getX() + 0.5);
                double dz = goal.z - (homeAnchor.getZ() + 0.5);
                double hd = Math.hypot(dx, dz);
                if (hd > cfg.leashRadius() - 2.0) {
                    goal = new Vec3(homeAnchor.getX() + 0.5 + dx / hd * (cfg.leashRadius() - 2.0), desiredY,
                            homeAnchor.getZ() + 0.5 + dz / hd * (cfg.leashRadius() - 2.0));
                }
            }
            Vec3 delta = goal.subtract(position());
            Vec3 vel = delta.lengthSqr() > 0.25 ? delta.normalize().scale(cfg.speed() * (isEnraged() ? 1.15 : 1.0)) : Vec3.ZERO;
            setDeltaMovement(Mth.lerp(0.18, getDeltaMovement().x, vel.x), vy, Mth.lerp(0.18, getDeltaMovement().z, vel.z));

            tryStartAttack(sl, target, dist);
        } else {
            // Calm hovering figure patrol around dome center
            orbitAngle += 0.015;
            if (homeAnchor != null) {
                Vec3 goal = new Vec3(homeAnchor.getX() + 0.5 + Math.cos(orbitAngle) * 6.5, desiredY,
                        homeAnchor.getZ() + 0.5 + Math.sin(orbitAngle) * 6.5);
                Vec3 d = goal.subtract(position());
                if (d.lengthSqr() > 0.4) {
                    Vec3 v = d.normalize().scale(0.16);
                    setDeltaMovement(v.x, vy, v.z);
                    faceDirection(v, 8.0f);
                }
            } else {
                setDeltaMovement(getDeltaMovement().x * 0.85, vy, getDeltaMovement().z * 0.85);
            }
        }
    }

    private void tryStartAttack(ServerLevel sl, LivingEntity target, double dist) {
        var cfg = WorldLibraryRules.DATA.mobs().deusExMachina();
        double cdScale = isEnraged() ? 0.75 : 1.0;
        List<Integer> ready = new ArrayList<>(5);
        if (arrayCd <= 0 && dist <= 32.0) ready.add(ACT_ARCANE_ARRAY);
        if (beamCd <= 0 && dist <= cfg.beamRange() && hasLineOfSight(target)) ready.add(ACT_ORBITAL_BEAM);
        if (sweepCd <= 0 && dist <= 26.0) ready.add(ACT_BROOM_SWEEP);
        if (judgmentCd <= 0 && dist <= 30.0) ready.add(ACT_JUDGMENT);
        if (summonCd <= 0 && countOwnedMinions(sl) < cfg.maxMinions()) ready.add(ACT_SUMMON);
        if (ready.isEmpty()) return;
        if (ready.size() > 1) ready.remove(Integer.valueOf(lastAttack));
        int pick = ready.get(random.nextInt(ready.size()));

        switch (pick) {
            case ACT_ARCANE_ARRAY -> {
                arrayCd = (int) (78 * cdScale);
                facePoint(target.getBoundingBox().getCenter(), 180.0f);
                Vec3 from = getEyePosition();
                Vec3 dir = target.getBoundingBox().getCenter().subtract(from).normalize();
                startDeus(ACT_ARCANE_ARRAY, 36);
                WorldLibraryEntities.broadcastSigil(sl, "deus_arcane_sigil", getId(),
                        from.add(dir.scale(1.9)), getYRot(), getXRot());
                sl.playSound(null, blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.HOSTILE, 1.5f, 1.15f);
            }
            case ACT_ORBITAL_BEAM -> {
                beamCd = (int) (145 * cdScale);
                Vec3 from = position().add(0, 1.6, 0);
                Vec3 dir = target.getBoundingBox().getCenter().subtract(from).normalize();
                facePoint(target.getBoundingBox().getCenter(), 180.0f);
                beamLockedEnd = clipRay(sl, from, from.add(dir.scale(cfg.beamRange())));
                startDeus(ACT_ORBITAL_BEAM, cfg.beamWindupTicks() + cfg.beamDurationTicks() + 6);
                LibraryDeusVfxEntity.spawn(sl, LibraryDeusVfxEntity.TYPE_ORBITAL_BEAM,
                        from, beamLockedEnd, this, cfg.beamWindupTicks(), cfg.beamDurationTicks(), 6, 0.9f, 0f);
                WorldLibraryEntities.broadcastSigil(sl, "deus_beam_sigil", getId(),
                        from.add(dir.scale(2.0)), getYRot(), getXRot());
                sl.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.8f, 1.05f);
            }
            case ACT_BROOM_SWEEP -> {
                sweepCd = (int) (160 * cdScale);
                Vec3 flat = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
                sweepDir = flat.lengthSqr() > 1e-4 ? flat.normalize() : getLookAngle();
                faceDirection(sweepDir, 180.0f);
                startDeus(ACT_BROOM_SWEEP, 44);
                sl.playSound(null, blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 1.6f, 1.35f);
            }
            case ACT_SUMMON -> {
                summonCd = (int) (210 * cdScale);
                facePoint(target.getBoundingBox().getCenter(), 180.0f);
                startDeus(ACT_SUMMON, 36);
                WorldLibraryEntities.broadcastSigil(sl, "deus_summon_sigil", getId(), position().add(0, 0.25, 0), 0f, -90f);
                sl.playSound(null, blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.HOSTILE, 1.8f, 0.95f);
            }
            case ACT_JUDGMENT -> {
                judgmentCd = (int) (190 * cdScale);
                facePoint(target.getBoundingBox().getCenter(), 180.0f);
                startDeus(ACT_JUDGMENT, 56);
                int count = isEnraged() ? cfg.judgmentCount() + 2 : cfg.judgmentCount();
                double baseY = homeAnchor != null ? WorldLibraryRules.DATA.baseY() + WorldLibraryLayout.Y_4F + 1.0 : target.getY();
                for (int i = 0; i < count; i++) {
                    Vec3 pos;
                    if (i == 0) pos = new Vec3(target.getX(), baseY, target.getZ());
                    else {
                        double a = (i - 1) * (Math.PI * 2.0 / Math.max(1, count - 1)) + random.nextDouble() * 0.6;
                        double rr = 6.0 + random.nextDouble() * 6.5;
                        pos = new Vec3(target.getX() + Math.cos(a) * rr, baseY, target.getZ() + Math.sin(a) * rr);
                    }
                    if (homeAnchor != null) {
                        double dx = pos.x - (homeAnchor.getX() + 0.5);
                        double dz = pos.z - (homeAnchor.getZ() + 0.5);
                        double hd = Math.hypot(dx, dz);
                        if (hd > cfg.leashRadius() - 2.5) {
                            pos = new Vec3(homeAnchor.getX() + 0.5 + dx / hd * (cfg.leashRadius() - 2.5), baseY,
                                    homeAnchor.getZ() + 0.5 + dz / hd * (cfg.leashRadius() - 2.5));
                        }
                    }
                    LibraryDeusVfxEntity.spawn(sl, LibraryDeusVfxEntity.TYPE_JUDGMENT_PILLAR,
                            pos, pos.add(0, 20.0, 0), this, 26, 20, 10,
                            (float) cfg.judgmentRadius(), (float) cfg.judgmentDamage());
                }
                WorldLibraryEntities.broadcastSigil(sl, "deus_judgment_sigil", getId(), position().add(0, 0.25, 0), 0f, -90f);
                sl.playSound(null, blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0f, 1.05f);
            }
        }
    }

    private void tickAction(ServerLevel sl, int act, int t, double vy) {
        var cfg = WorldLibraryRules.DATA.mobs().deusExMachina();
        LivingEntity target = getTarget();

        switch (act) {
            case ACT_ARCANE_ARRAY -> {
                setDeltaMovement(getDeltaMovement().x * 0.8, vy, getDeltaMovement().z * 0.8);
                if (target != null && isValidHostileTarget(target)) {
                    getLookControl().setLookAt(target, 30f, 30f);
                    facePoint(target.getBoundingBox().getCenter(), 24.0f);
                }
                int total = isEnraged() ? 8 : 6;
                int step = 3;
                if (t >= 10 && t < 10 + total * step && (t - 10) % step == 0) {
                    int idx = (t - 10) / step;
                    Vec3 launch = getEyePosition().add(getLookAngle().scale(1.2));
                    double baseYaw = target != null ? Math.atan2(target.getZ() - launch.z, target.getX() - launch.x)
                            : getYRot() * Mth.DEG_TO_RAD;
                    double fan = ((idx % 3) - 1) * 0.18 + ((idx / 3) - 1) * 0.06;
                    double pitch = target != null
                            ? Mth.clamp((target.getEyeY() - launch.y) / Math.max(2.0, launch.distanceTo(target.position())), -0.4, 0.4)
                            : 0.0;
                    Vec3 dir = new Vec3(Math.cos(baseYaw + fan), pitch, Math.sin(baseYaw + fan)).normalize();
                    var orb = new WorldLibraryEntities.LibraryArcaneOrbEntity(sl, this, cfg.orbDamage(), idx % 3);
                    orb.setPos(launch);
                    orb.setDeltaMovement(dir.scale(cfg.orbSpeed()));
                    sl.addFreshEntity(orb);
                    sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.2f, 1.05f + idx * 0.06f);
                }
            }
            case ACT_ORBITAL_BEAM -> {
                setDeltaMovement(0, vy * 0.5, 0);
                facePoint(beamLockedEnd, 30.0f);
                int wind = cfg.beamWindupTicks();
                if (t == wind) {
                    sl.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0f, 1.35f);
                } else if (t > wind && t < wind + cfg.beamDurationTicks() && t % 4 == 0) {
                    Vec3 from = position().add(0, 1.6, 0);
                    AABB box = new AABB(from, beamLockedEnd).inflate(1.1);
                    for (Player p : sl.getEntitiesOfClass(Player.class, box, LibraryDeusVfxEntity::canHit)) {
                        if (p.getBoundingBox().inflate(0.7).clip(from, beamLockedEnd).isPresent()) {
                            dealArcaneDamage(p, cfg.beamDamage() * 0.32);
                        }
                    }
                }
            }
            case ACT_BROOM_SWEEP -> {
                if (t >= 8 && t < 36) {
                    Vec3 next = position().add(sweepDir.scale(cfg.sweepSpeed()));
                    if (homeAnchor != null && Math.hypot(next.x - (homeAnchor.getX() + 0.5), next.z - (homeAnchor.getZ() + 0.5)) > cfg.leashRadius() - 2.0) {
                        sweepDir = new Vec3(-sweepDir.z, 0, sweepDir.x);
                    }
                    setDeltaMovement(sweepDir.x * cfg.sweepSpeed() * 0.72, vy, sweepDir.z * cfg.sweepSpeed() * 0.72);
                    if (minesDropped < 4 && (t - 8) % 7 == 0) {
                        minesDropped++;
                        LibraryDeusVfxEntity.spawn(sl, LibraryDeusVfxEntity.TYPE_STAR_MINE,
                                position().add(0, 0.8, 0), position().add(0, 0.8, 0), this,
                                22, 4, 8, (float) cfg.mineRadius(), (float) cfg.mineDamage());
                        sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.HOSTILE, 1.3f, 1.4f);
                    }
                } else {
                    setDeltaMovement(getDeltaMovement().x * 0.8, vy, getDeltaMovement().z * 0.8);
                }
                // Always keep broom prow aligned with forward charge direction (windup, sweep, and recovery)
                faceDirection(sweepDir, 36.0f);
            }
            case ACT_SUMMON -> {
                setDeltaMovement(0, vy * 0.5, 0);
                if (target != null && isValidHostileTarget(target)) facePoint(target.getBoundingBox().getCenter(), 20.0f);
                if (t == 18) {
                    int cap = cfg.maxMinions();
                    int have = countOwnedMinions(sl);
                    int spawnCount = Math.min(2, cap - have);
                    for (int i = 0; i < spawnCount; i++) {
                        double ang = orbitAngle + i * Math.PI;
                        BlockPos pos = BlockPos.containing(getX() + Math.cos(ang) * 4.5,
                                homeAnchor != null ? WorldLibraryRules.DATA.baseY() + WorldLibraryLayout.Y_4F + 1 : getY(),
                                getZ() + Math.sin(ang) * 4.5);
                        WorldLibraryEntities.LibraryMobBase minion = (i % 2 == 0)
                                ? WorldLibraryEntities.AUTOMATON.get().create(sl)
                                : WorldLibraryEntities.WEAVER.get().create(sl);
                        if (minion == null) continue;
                        minion.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, getYRot(), 0f);
                        minion.finalizeSpawn(sl, sl.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
                        minion.clearXpReward();
                        minion.getPersistentData().putUUID(MINION_OWNER_TAG, getUUID());
                        var hpAttr = minion.getAttribute(Attributes.MAX_HEALTH);
                        if (hpAttr != null) {
                            double scaled = hpAttr.getBaseValue() * cfg.minionHpScale();
                            hpAttr.setBaseValue(scaled);
                            minion.setHealth((float) scaled);
                        }
                        sl.addFreshEntity(minion);
                        LibraryDeusVfxEntity.spawn(sl, LibraryDeusVfxEntity.TYPE_SUMMON_BEAM,
                                minion.position(), minion.position().add(0, 14.0, 0), this, 0, 14, 10, 1.6f, 0f);
                    }
                    sl.playSound(null, blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.7f, 1.15f);
                }
            }
            default -> {
                setDeltaMovement(0, vy * 0.4, 0);
                if (target != null && isValidHostileTarget(target)) facePoint(target.getBoundingBox().getCenter(), 20.0f);
            }
        }
    }

    private int countOwnedMinions(ServerLevel sl) {
        int n = 0;
        for (var e : sl.getEntitiesOfClass(WorldLibraryEntities.LibraryMobBase.class, getBoundingBox().inflate(40.0))) {
            if (e != this && e.isAlive() && e.getPersistentData().hasUUID(MINION_OWNER_TAG)
                    && getUUID().equals(e.getPersistentData().getUUID(MINION_OWNER_TAG))) n++;
        }
        return n;
    }

    private double computeHoverY(ServerLevel sl, double clearance) {
        if (homeAnchor != null) {
            return WorldLibraryRules.DATA.baseY() + WorldLibraryLayout.Y_4F + clearance + Math.sin(tickCount * 0.08) * 0.45;
        }
        for (int i = 0; i < 8; i++) {
            BlockPos probe = blockPosition().below(i);
            if (!sl.getBlockState(probe).isAir()) {
                return probe.getY() + clearance + Math.sin(tickCount * 0.08) * 0.45;
            }
        }
        return getY();
    }

    private Vec3 clipRay(ServerLevel sl, Vec3 from, Vec3 to) {
        HitResult hit = sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getLocation();
    }

    // -----------------------------------------------------------------------
    // GeckoLib Animation Controller (seek-synced across all 10 clips)
    // -----------------------------------------------------------------------
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animCache; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new DeusController(this));
    }

    private static final class DeusController extends AnimationController<LibraryDeusExMachinaEntity> {
        private double seekTick = -1;
        private int activeAction;
        private int lastHurt;

        DeusController(LibraryDeusExMachinaEntity mob) {
            super(mob, "deus", 4, state -> {
                if (mob.isDeadOrDying()) return state.setAndContinue(DEATH);
                return switch (mob.deusAction()) {
                    case ACT_ARCANE_ARRAY -> state.setAndContinue(ARRAY);
                    case ACT_ORBITAL_BEAM -> state.setAndContinue(BEAM);
                    case ACT_BROOM_SWEEP -> state.setAndContinue(SWEEP);
                    case ACT_SUMMON -> state.setAndContinue(SUMMON);
                    case ACT_JUDGMENT -> state.setAndContinue(JUDGMENT);
                    case ACT_PHASE_SHIFT -> state.setAndContinue(PHASE);
                    default -> {
                        if (mob.hurtTime > 0) yield state.setAndContinue(HURT);
                        yield state.setAndContinue(mob.getDeltaMovement().horizontalDistanceSqr() > 0.004 ? FLY : IDLE);
                    }
                };
            });
        }

        @Override public void process(CoreGeoModel<LibraryDeusExMachinaEntity> model,
                                      AnimationState<LibraryDeusExMachinaEntity> state,
                                      Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots,
                                      double tick, boolean crashOnMissingBone) {
            var mob = state.getAnimatable();
            int act = mob.isDeadOrDying() ? ACT_NONE : mob.deusAction();
            if (act != ACT_NONE) {
                double lenTicks = switch (act) {
                    case ACT_ARCANE_ARRAY -> 32.0;
                    case ACT_ORBITAL_BEAM -> 52.0;
                    case ACT_BROOM_SWEEP -> 44.0;
                    case ACT_SUMMON -> 36.0;
                    case ACT_JUDGMENT -> 56.0;
                    case ACT_PHASE_SHIFT -> 36.0;
                    default -> 0.0;
                };
                double frac = Mth.clamp((mob.deusTick() + state.getPartialTick()) / mob.deusDuration(), 0.0, 1.0);
                seekTick = lenTicks * frac;
                if (activeAction != act) {
                    transitionLength(mob.deusTick() > 0 ? 0 : 2);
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
                } else transitionLength(5);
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
