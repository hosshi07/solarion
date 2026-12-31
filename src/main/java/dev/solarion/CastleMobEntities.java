package dev.solarion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** All 7 custom entities for Elisabeth's Castle Step 2 (3 regular mobs + 4 Direct Lieutenants). */
final class CastleMobEntities {

    interface CastleActionMob {
        int action();
        float actionProgress();
    }

    static boolean isRetainerAlly(Entity entity) {
        return entity instanceof SataratAlly || entity instanceof RetainerAlly;
    }

    static UUID retainerOwner(Entity entity) {
        if (entity instanceof SataratAlly s) return s.getOwnerUUID();
        if (entity instanceof RetainerAlly r) return r.getOwnerUUID();
        return null;
    }

    private abstract static class BaseCastleMob extends Monster implements CastleActionMob {
        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(BaseCastleMob.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(BaseCastleMob.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(BaseCastleMob.class, EntityDataSerializers.INT);

        BaseCastleMob(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            setPersistenceRequired();
        }

        @Override public int action() { return entityData.get(ACTION); }
        @Override public float actionProgress() {
            int dur = entityData.get(ACTION_DURATION);
            int rem = entityData.get(ACTION_TICKS);
            return (dur <= 0 || rem <= 0) ? 0f : Mth.clamp(1f - (float) rem / dur, 0f, 1f);
        }

        void startAction(int act, int duration) {
            entityData.set(ACTION, act);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
            entityData.set(ACTION_TICKS, duration);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTION_DURATION, 1);
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide) {
                int rem = entityData.get(ACTION_TICKS);
                if (rem > 0) {
                    entityData.set(ACTION_TICKS, rem - 1);
                    if (rem - 1 == 0) entityData.set(ACTION, 0);
                }
            }
        }

        @Override public boolean removeWhenFarAway(double dist) { return false; }
        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
        @Override protected SoundEvent getHurtSound(DamageSource src) { return HereticForest.sound("heretic_hurt"); }
        @Override protected SoundEvent getDeathSound() { return HereticForest.sound("heretic_death"); }

        protected static AttributeSupplier buildAttrs(double hp, double dmg, double armor, double kb, double spd, double follow) {
            return createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, hp)
                    .add(Attributes.ATTACK_DAMAGE, dmg)
                    .add(Attributes.ARMOR, armor)
                    .add(Attributes.KNOCKBACK_RESISTANCE, kb)
                    .add(Attributes.MOVEMENT_SPEED, spd)
                    .add(Attributes.FOLLOW_RANGE, follow)
                    .build();
        }
    }

    // -----------------------------------------------------------------------
    // 1. DARK KNIGHT (Regular — heavy armored greatsword knight)
    // -----------------------------------------------------------------------
    static final class DarkKnight extends BaseCastleMob {
        DarkKnight(EntityType<? extends DarkKnight> type, Level level) {
            super(type, level);
            xpReward = 26;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.regular().get("dark_knight");
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override public MobType getMobType() { return MobType.UNDEAD; }
        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.regular().get("dark_knight").eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.05, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.75));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 10f));
            goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                startAction(1, 14);
                CastleMobs.playSound(this, "dark_knight_slash");
                HereticVfxEntity.spawnSlashArc(server, getEyePosition().add(0, -0.4, 0).add(getLookAngle().scale(1.1)), getYRot(), -20f, 2.2f);
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.push(push.x * 0.45, 0.14, push.z * 0.45);
                }
            }
            return hit;
        }
    }

    // -----------------------------------------------------------------------
    // 2. EIMA (Regular — agile vampire maid with twin silver daggers)
    // -----------------------------------------------------------------------
    static final class Eima extends BaseCastleMob {
        private int throwCooldown = 45;

        Eima(EntityType<? extends Eima> type, Level level) {
            super(type, level);
            xpReward = 24;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.regular().get("eima");
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override public MobType getMobType() { return MobType.UNDEAD; }
        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.regular().get("eima").eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.85));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 12f));
            goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (!level().isClientSide && level() instanceof ServerLevel server) {
                var target = getTarget();
                if (target != null && target.isAlive() && --throwCooldown <= 0) {
                    double d = distanceTo(target);
                    if (d >= 4.0 && d <= 16.0 && hasLineOfSight(target)) {
                        throwCooldown = 62;
                        startAction(2, 12);
                        Vec3 dir = target.getEyePosition().subtract(getEyePosition());
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_EIMA_DAGGER, 0,
                                getEyePosition().add(dir.normalize().scale(0.6)), dir, 10.0f, 1.35, 36, 0, false);
                        CastleMobs.playSound(this, "eima_dagger");
                    } else {
                        throwCooldown = 14;
                    }
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit) {
                heal(2.5f);
                startAction(1, 10);
                CastleMobs.playSound(this, "eima_dagger");
            }
            return hit;
        }
    }

    // -----------------------------------------------------------------------
    // 3. ARCANE TOME (Regular — hovering enchanted grimoire opening to cast)
    // -----------------------------------------------------------------------
    static final class ArcaneTome extends BaseCastleMob {
        private static final EntityDataAccessor<Float> OPEN_AMOUNT =
                SynchedEntityData.defineId(ArcaneTome.class, EntityDataSerializers.FLOAT);
        private int castCooldown = 36;
        private int elementCycle;

        ArcaneTome(EntityType<? extends ArcaneTome> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 24;
        }

        float openAmount() { return entityData.get(OPEN_AMOUNT); }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.regular().get("arcane_tome");
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(OPEN_AMOUNT, 0.2f);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.regular().get("arcane_tome").eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.25f) {
                    level().addParticle(ParticleTypes.ENCHANT, getX(), getY() + 0.5, getZ(),
                            (random.nextDouble() - 0.5) * 0.4, 0.1, (random.nextDouble() - 0.5) * 0.4);
                }
                return;
            }
            // Hover gently ~1.3 blocks above nearby ground
            double targetY = findHoverY(this, 1.35);
            double dy = (targetY - getY()) * 0.14;
            var target = getTarget();
            Vec3 move = new Vec3(0, Mth.clamp(dy, -0.15, 0.15), 0);
            if (target != null && target.isAlive()) {
                getLookControl().setLookAt(target, 30f, 30f);
                double dist = distanceTo(target);
                Vec3 toTarget = target.position().subtract(position()).multiply(1, 0, 1);
                if (toTarget.lengthSqr() > 1e-4) {
                    toTarget = toTarget.normalize();
                    if (dist > 11.0) move = move.add(toTarget.scale(0.14));
                    else if (dist < 5.5) move = move.add(toTarget.scale(-0.10));
                    else move = move.add(new Vec3(-toTarget.z, 0, toTarget.x).scale(0.08 * Math.sin(tickCount * 0.05)));
                }
                float open = Math.min(1f, openAmount() + 0.09f);
                entityData.set(OPEN_AMOUNT, open);
                if (--castCooldown <= 0 && dist <= 20.0 && hasLineOfSight(target)) {
                    castCooldown = 48;
                    int el = elementCycle++ & 3;
                    startAction(1, 14);
                    if (level() instanceof ServerLevel server) {
                        Vec3 dir = target.getEyePosition().subtract(getEyePosition());
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_ARCANE_ORB, el,
                                getEyePosition().add(dir.normalize().scale(0.6)), dir, 11.0f, 1.15, 48, 55, false);
                    }
                    CastleMobs.playSound(this, "arcane_tome_cast");
                }
            } else {
                entityData.set(OPEN_AMOUNT, Math.max(0.15f, openAmount() - 0.05f));
            }
            setDeltaMovement(getDeltaMovement().scale(0.7).add(move));
        }
    }

    // -----------------------------------------------------------------------
    // 4. AGRA (Lieutenant #1 — floating Gothic witch with crimson-orb branch staff)
    // -----------------------------------------------------------------------
    static final class Agra extends BaseCastleMob {
        private static final EntityDataAccessor<Integer> ELEMENT =
                SynchedEntityData.defineId(Agra.class, EntityDataSerializers.INT);
        private static final DustParticleOptions[] ELEMENT_DUST = {
                new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.28f), 1.2f),
                new DustParticleOptions(new Vector3f(0.62f, 0.28f, 0.98f), 1.2f),
                new DustParticleOptions(new Vector3f(0.18f, 0.92f, 0.45f), 1.2f),
                new DustParticleOptions(new Vector3f(1.00f, 0.85f, 0.30f), 1.2f)
        };

        private int boltCooldown = 28;
        private int barrageCooldown = 68;
        private int sigilCooldown = 92;
        private int barrageTimer;
        private int barrageShotsLeft;
        private int barrageIndex;
        private int cycle;
        private int faceTargetTicks;
        private int orbitSign = 1;
        private Vec3 pendingSigilPos;
        private int pendingSigilTimer;
        private int pendingSigilElement;

        Agra(EntityType<? extends Agra> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 140;
        }

        int element() { return entityData.get(ELEMENT); }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.agra();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ELEMENT, 0);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.agra().eyeHeight();
        }

        @Override protected SoundEvent getDeathSound() { return CastleMobs.sound("castle_lieutenant_death"); }

        @Override protected void registerGoals() {
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.35f) {
                    int el = Mth.clamp(element(), 0, 3);
                    double a = tickCount * 0.14;
                    level().addParticle(ELEMENT_DUST[el],
                            getX() + Math.cos(a) * 0.9, getY() + 0.3 + random.nextDouble() * 1.4,
                            getZ() + Math.sin(a) * 0.9, 0, 0.03, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            var cfg = CastleMobs.CFG.agra();
            if (faceTargetTicks > 0) faceTargetTicks--;
            if (boltCooldown > 0) boltCooldown--;
            if (barrageCooldown > 0) barrageCooldown--;
            if (sigilCooldown > 0) sigilCooldown--;
            if (tickCount % 120 == 0) orbitSign = -orbitSign;

            if (pendingSigilTimer > 0 && --pendingSigilTimer == 0 && pendingSigilPos != null) {
                detonateAgraSigil(server, this, pendingSigilPos, pendingSigilElement,
                        cfg.sigilRadius(), (float) cfg.sigilDamage(),
                        e -> enemyHitFilter(this, e));
                pendingSigilPos = null;
            }

            double dy = Mth.clamp((findHoverY(this, 0.55) - getY()) * 0.14, -0.15, 0.15);
            Vec3 move = new Vec3(0, dy, 0);
            var target = getTarget();
            if (target != null && target.isAlive()) {
                double dist = distanceTo(target);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) {
                    to = to.normalize();
                    Vec3 tangent = new Vec3(-to.z * orbitSign, 0, to.x * orbitSign);
                    if (dist > 13.5) move = move.add(to.scale(0.16)).add(tangent.scale(0.06));
                    else if (dist < 5.5) move = move.add(tangent.scale(0.15)).add(to.scale(-0.06));
                    else move = move.add(tangent.scale(0.12));
                }

                if (barrageShotsLeft > 0) {
                    faceTargetTicks = Math.max(faceTargetTicks, 8);
                    if (--barrageTimer <= 0) {
                        barrageTimer = 5;
                        int idx = barrageIndex++;
                        barrageShotsLeft--;
                        fireAgraBarrageOrb(server, this, target, idx, (cycle + idx) & 3,
                                (float) cfg.orbDamage(), cfg.orbSpeed());
                    }
                } else if (hasLineOfSight(target)) {
                    if (sigilCooldown <= 0 && dist <= 22.0) {
                        sigilCooldown = cfg.sigilCooldownTicks();
                        int el = cycle++ & 3;
                        entityData.set(ELEMENT, el);
                        startAction(3, 24);
                        faceTargetTicks = 20;
                        pendingSigilPos = target.position();
                        pendingSigilTimer = cfg.sigilWarningTicks();
                        pendingSigilElement = el;
                        CastleMobs.playSound(this, "agra_cast");
                        HereticVfxEntity.spawnBloodSigil(server, pendingSigilPos, (float) cfg.sigilRadius(), cfg.sigilWarningTicks());
                        sendSigilNearby(server, getId(), "crimson_pillar", pendingSigilPos.add(0, 0.14, 0), 0f, -90f);
                    } else if (barrageCooldown <= 0 && dist <= 24.0) {
                        barrageCooldown = cfg.barrageCooldownTicks();
                        barrageShotsLeft = 3;
                        barrageIndex = 0;
                        barrageTimer = 2;
                        entityData.set(ELEMENT, cycle & 3);
                        startAction(2, 22);
                        faceTargetTicks = 20;
                        CastleMobs.playSound(this, "agra_cast");
                        spawnAgraBarrageCircles(server, this, target);
                    } else if (boltCooldown <= 0 && dist <= 26.0) {
                        boltCooldown = cfg.boltDelay();
                        int el = cycle++ & 3;
                        entityData.set(ELEMENT, el);
                        startAction(1, 14);
                        faceTargetTicks = 16;
                        CastleMobs.playSound(this, "agra_cast");
                        Vec3 dir = target.getEyePosition().subtract(getEyePosition()).normalize();
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_ARCANE_ORB, el,
                                getEyePosition().add(dir.scale(0.8)), dir,
                                (float) cfg.orbDamage(), cfg.orbSpeed() * 1.12, 52, 65, false);
                    }
                }
            }
            Vec3 newVel = getDeltaMovement().scale(0.72).add(move);
            setDeltaMovement(newVel);
            orientFlyingMob(this, newVel, target, faceTargetTicks > 0 || action() > 0);
        }
    }

    // -----------------------------------------------------------------------
    // 5. SATARAT (Lieutenant #2 — sleek black cat with yellow eyes & illusions)
    // -----------------------------------------------------------------------
    static final class Satarat extends BaseCastleMob {
        private static final EntityDataAccessor<Boolean> IS_ILLUSION =
                SynchedEntityData.defineId(Satarat.class, EntityDataSerializers.BOOLEAN);

        private UUID realOwner;
        private int illusionCooldown = 90;
        private int slashCooldown;
        private int pounceCooldown = 55;
        private int pounceWindup;
        private int pounceDashTicks;
        private Vec3 pounceDir = Vec3.ZERO;
        private final Set<UUID> pounceHitIds = new HashSet<>();
        private final List<Satarat> clones = new ArrayList<>();

        Satarat(EntityType<? extends Satarat> type, Level level) {
            super(type, level);
            xpReward = 135;
        }

        boolean isIllusion() { return entityData.get(IS_ILLUSION); }

        void configureAsIllusion(Satarat owner) {
            entityData.set(IS_ILLUSION, true);
            realOwner = owner.getUUID();
            xpReward = 0;
            var hpAttr = getAttribute(Attributes.MAX_HEALTH);
            var dmgAttr = getAttribute(Attributes.ATTACK_DAMAGE);
            if (hpAttr != null) {
                hpAttr.setBaseValue(CastleMobs.CFG.satarat().cloneHp());
                setHealth((float) CastleMobs.CFG.satarat().cloneHp());
            }
            if (dmgAttr != null) dmgAttr.setBaseValue(CastleMobs.CFG.satarat().cloneDamage());
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.satarat();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(IS_ILLUSION, false);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.satarat().eyeHeight();
        }

        @Override public boolean shouldDropExperience() { return !isIllusion(); }
        @Override public boolean shouldDropLoot() { return !isIllusion(); }

        @Override protected SoundEvent getDeathSound() {
            return isIllusion() ? CastleMobs.sound("satarat_mirage") : CastleMobs.sound("castle_lieutenant_death");
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.9));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (!(level() instanceof ServerLevel server)) return;
            if (slashCooldown > 0) slashCooldown--;
            if (pounceCooldown > 0) pounceCooldown--;
            if (isIllusion()) {
                if (tickCount > 360 || (realOwner != null && !(server.getEntity(realOwner) instanceof Satarat r && r.isAlive()))) {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 10, 0.2, 0.2, 0.2, 0.02);
                    discard();
                }
                return;
            }
            clones.removeIf(c -> !c.isAlive() || c.isRemoved());
            var target = getTarget();
            var cfg = CastleMobs.CFG.satarat();

            // Active Shadow Pounce windup / dash
            if (pounceWindup > 0) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.25, 1.0, 0.25));
                if (target != null && target.isAlive()) {
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    pounceDir = target.position().subtract(position()).multiply(1, 0, 1);
                    if (pounceDir.lengthSqr() > 1e-4) pounceDir = pounceDir.normalize();
                }
                server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.35, getZ(), 4, 0.25, 0.2, 0.25, 0.02);
                if (pounceWindup == 1) {
                    server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.55, getZ(), 6, 0.15, 0.1, 0.15, 0.05);
                }
                if (--pounceWindup == 0 && pounceDir.lengthSqr() > 1e-4) {
                    pounceDashTicks = 7;
                    pounceHitIds.clear();
                    CastleMobs.playSound(this, "satarat_slash");
                    setDeltaMovement(pounceDir.scale(1.15).add(0, 0.22, 0));
                }
                return;
            }
            if (pounceDashTicks > 0) {
                pounceDashTicks--;
                setDeltaMovement(pounceDir.scale(1.12).add(0, Math.max(-0.08, getDeltaMovement().y), 0));
                orientFlyingMob(this, pounceDir, target, false);
                server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.35, getZ(), 5, 0.25, 0.2, 0.25, 0.02);
                performSataratPounceHit(server, this, pounceHitIds, (float) cfg.pounceDamage(),
                        e -> enemyHitFilter(this, e));
                return;
            }

            if (target != null && target.isAlive()) {
                double dist = distanceTo(target);
                if (--illusionCooldown <= 0 && clones.size() < cfg.maxClones()) {
                    illusionCooldown = cfg.illusionCooldownTicks();
                    startAction(2, 16);
                    CastleMobs.playSound(this, "satarat_mirage");
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 18, 0.4, 0.3, 0.4, 0.04);
                    server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.4, getZ(), 12, 0.35, 0.25, 0.35, 0.04);
                    // Blink real Satarat to target's flank
                    Vec3 blinkPos = findBlinkSpot(server, target, 3.4, 0.0, random);
                    moveTo(blinkPos.x, blinkPos.y, blinkPos.z, getYRot(), getXRot());
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, blinkPos.x, blinkPos.y + 0.4, blinkPos.z, 14, 0.3, 0.3, 0.3, 0.04);
                    // Spawn shadow clones on opposing flanks
                    int toSpawn = Math.min(2, cfg.maxClones() - clones.size());
                    double baseAngle = Math.atan2(position().z - target.getZ(), position().x - target.getX());
                    for (int i = 0; i < toSpawn; i++) {
                        var clone = CastleMobs.SATARAT.get().create(server);
                        if (clone == null) continue;
                        double a = baseAngle + (i == 0 ? 2.1 : -2.1);
                        double rx = target.getX() + Math.cos(a) * 3.6;
                        double rz = target.getZ() + Math.sin(a) * 3.6;
                        clone.moveTo(rx, target.getY(), rz, random.nextFloat() * 360f, 0f);
                        clone.configureAsIllusion(this);
                        clone.setTarget(target);
                        if (server.addFreshEntity(clone)) {
                            clones.add(clone);
                            server.sendParticles(ParticleTypes.LARGE_SMOKE, rx, target.getY() + 0.4, rz, 12, 0.3, 0.3, 0.3, 0.03);
                        }
                    }
                } else if (pounceCooldown <= 0 && dist >= 3.5 && dist <= 13.0 && hasLineOfSight(target)) {
                    pounceCooldown = cfg.pounceCooldownTicks();
                    pounceWindup = 10;
                    pounceDir = target.position().subtract(position()).multiply(1, 0, 1);
                    if (pounceDir.lengthSqr() > 1e-4) pounceDir = pounceDir.normalize();
                    startAction(3, 18);
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (slashCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                slashCooldown = CastleMobs.CFG.satarat().slashCooldownTicks();
                startAction(1, 10);
                CastleMobs.playSound(this, "satarat_slash");
                HereticVfxEntity.spawnSlashArc(server, target.position().add(0, target.getBbHeight() * 0.5, 0),
                        getYRot(), random.nextBoolean() ? -26f : 26f, 1.9f);
            }
            return hit;
        }

        @Override public void die(DamageSource source) {
            super.die(source);
            if (!isIllusion() && level() instanceof ServerLevel server) {
                for (var clone : clones) {
                    if (clone.isAlive()) {
                        server.sendParticles(ParticleTypes.LARGE_SMOKE, clone.getX(), clone.getY() + 0.3, clone.getZ(),
                                12, 0.25, 0.25, 0.25, 0.03);
                        clone.discard();
                    }
                }
                clones.clear();
            }
        }

        @Override public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            if (tag.getBoolean("IsIllusion")) entityData.set(IS_ILLUSION, true);
        }

        @Override public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            if (isIllusion()) tag.putBoolean("IsIllusion", true);
        }
    }

    // -----------------------------------------------------------------------
    // 6. GUAPAL (Lieutenant #3 — legless flying Grim Reaper w/ purple-eye scythe)
    // -----------------------------------------------------------------------
    static final class Guapal extends BaseCastleMob {
        private int meleeCooldown;
        private int scytheCooldown = 36;
        private int blinkCooldown = 90;
        private int faceTargetTicks;

        Guapal(EntityType<? extends Guapal> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 155;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.guapal();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override public MobType getMobType() { return MobType.UNDEAD; }
        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.guapal().eyeHeight();
        }

        @Override protected SoundEvent getDeathSound() { return CastleMobs.sound("castle_lieutenant_death"); }

        @Override protected void registerGoals() {
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.3f) {
                    level().addParticle(ParticleTypes.WITCH,
                            getX() + (random.nextDouble() - 0.5) * 0.8,
                            getY() + 0.1 + random.nextDouble() * 1.4,
                            getZ() + (random.nextDouble() - 0.5) * 0.8, 0, -0.02, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            var cfg = CastleMobs.CFG.guapal();
            if (meleeCooldown > 0) meleeCooldown--;
            if (scytheCooldown > 0) scytheCooldown--;
            if (blinkCooldown > 0) blinkCooldown--;
            if (faceTargetTicks > 0) faceTargetTicks--;
            double desiredY = findHoverY(this, 1.35 + Math.sin(tickCount * 0.06) * 0.35);
            Vec3 move = new Vec3(0, Mth.clamp((desiredY - getY()) * 0.14, -0.18, 0.18), 0);

            var target = getTarget();
            if (target != null && target.isAlive()) {
                double dist = distanceTo(target);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) {
                    to = to.normalize();
                    double orbit = Math.sin(tickCount * 0.05) * 0.14;
                    if (dist > 3.8) move = move.add(to.scale(0.19)).add(new Vec3(-to.z, 0, to.x).scale(orbit));
                    else move = move.add(new Vec3(-to.z, 0, to.x).scale(0.13));
                }

                // Normal: wide purple crescent scythe cleave
                if (dist <= 4.2 && meleeCooldown <= 0) {
                    meleeCooldown = cfg.meleeCooldownTicks();
                    startAction(1, 16);
                    faceTargetTicks = 14;
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    applyGuapalCleave(server, this, 4.2, 135.0, (float) cfg.damage(), cfg.debuffTicks(),
                            e -> enemyHitFilter(this, e));
                } else if (blinkCooldown <= 0 && dist >= 4.0 && dist <= 18.0) {
                    // Skill 2: Phantom Blink Reap & Curse Domain
                    blinkCooldown = cfg.blinkCooldownTicks();
                    startAction(3, 18);
                    faceTargetTicks = 18;
                    performGuapalBlinkReap(server, this, target, cfg.blinkDamage(),
                            cfg.debuffTicks(), e -> enemyHitFilter(this, e));
                } else if (scytheCooldown <= 0 && dist >= 3.5 && hasLineOfSight(target)) {
                    // Skill 1: Boomerang Spectral Scythe
                    scytheCooldown = cfg.scytheCooldownTicks();
                    startAction(2, 18);
                    faceTargetTicks = 18;
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    CastleMobs.playSound(this, "guapal_scythe");
                    Vec3 dir = target.getEyePosition().subtract(getEyePosition()).normalize();
                    CastleProjectile.fireBoomerangScythe(server, this, getEyePosition().add(dir.scale(0.95)), dir,
                            (float) cfg.scytheDamage(), cfg.scytheSpeed(), cfg.boomerangOutTicks(), cfg.debuffTicks());
                }
            }
            Vec3 newVel = getDeltaMovement().scale(0.75).add(move);
            setDeltaMovement(newVel);
            orientFlyingMob(this, newVel, target, faceTargetTicks > 0 || action() > 0);
        }
    }

    // -----------------------------------------------------------------------
    // 7. ABYSSAL DEMON (Lieutenant #4 — colossal horned demon of 2F East Crucible)
    // -----------------------------------------------------------------------
    static final class AbyssalDemon extends BaseCastleMob {
        private int slamCooldown;
        private int novaCooldown = 70;
        private int fissureCooldown = 50;
        private int fissureWindup;
        private float fissureYaw;
        private int leapAirTicks;

        AbyssalDemon(EntityType<? extends AbyssalDemon> type, Level level) {
            super(type, level);
            xpReward = 175;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.abyssalDemon();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.abyssalDemon().eyeHeight();
        }

        @Override protected SoundEvent getDeathSound() { return CastleMobs.sound("castle_lieutenant_death"); }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.7));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 22f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            var cfg = CastleMobs.CFG.abyssalDemon();
            if (slamCooldown > 0) slamCooldown--;
            if (novaCooldown > 0) novaCooldown--;
            if (fissureCooldown > 0) fissureCooldown--;

            // Active Hellfire Core Leap
            if (leapAirTicks > 0) {
                leapAirTicks++;
                server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.2, getZ(), 6, 0.5, 0.6, 0.5, 0.05);
                server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1.2, getZ(), 2, 0.35, 0.4, 0.35, 0.03);
                if ((leapAirTicks >= 5 && onGround()) || leapAirTicks >= 20) {
                    leapAirTicks = 0;
                    executeAbyssalEruption(server, this, cfg.novaRadius(), (float) cfg.novaDamage(),
                            e -> enemyHitFilter(this, e));
                }
                return;
            }

            // Active Hellfire Fissure Line windup
            if (fissureWindup > 0) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.2, 1.0, 0.2));
                var t = getTarget();
                if (t != null && t.isAlive()) {
                    orientFlyingMob(this, Vec3.ZERO, t, true);
                    fissureYaw = getYRot();
                }
                server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.6, getZ(), 5, 0.55, 0.5, 0.55, 0.04);
                server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1.5, getZ(), 2, 0.4, 0.3, 0.4, 0.02);
                if (--fissureWindup == 0) {
                    executeHellfireFissure(server, this, fissureYaw, cfg.fissureLength(),
                            (float) cfg.fissureDamage(), e -> enemyHitFilter(this, e));
                }
                return;
            }

            var target = getTarget();
            if (target == null || !target.isAlive()) return;
            double dist = distanceTo(target);

            if (novaCooldown <= 0 && dist >= 2.5 && dist <= 14.0 && onGround()) {
                novaCooldown = cfg.novaCooldownTicks();
                startAction(3, 24);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) to = to.normalize();
                orientFlyingMob(this, to, target, true);
                leapAirTicks = 1;
                setDeltaMovement(to.scale(0.85).add(0, 0.72, 0));
                CastleMobs.playSound(this, "demon_slam");
            } else if (fissureCooldown <= 0 && dist >= 4.0 && dist <= cfg.fissureLength() && hasLineOfSight(target)) {
                fissureCooldown = cfg.fissureCooldownTicks();
                fissureWindup = 10;
                orientFlyingMob(this, Vec3.ZERO, target, true);
                fissureYaw = getYRot();
                startAction(2, 22);
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (slamCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                slamCooldown = CastleMobs.CFG.abyssalDemon().slamCooldownTicks();
                startAction(1, 16);
                CastleMobs.playSound(this, "demon_slam");
                HereticVfxEntity.spawnCrimsonNova(server, target.position().add(0, 0.3, 0), 3.0f, 10);
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.push(push.x * 0.9, 0.3, push.z * 0.9);
                }
                target.setSecondsOnFire(3);
            }
            return hit;
        }
    }

    // -----------------------------------------------------------------------
    // 8. SATARAT ALLY (Summoned by 思い出の鈴 — identical stats, clones & slash VFX, never despawns)
    // -----------------------------------------------------------------------
    static final class SataratAlly extends TamableAnimal implements CastleActionMob {
        private static final EntityDataAccessor<Boolean> IS_ILLUSION =
                SynchedEntityData.defineId(SataratAlly.class, EntityDataSerializers.BOOLEAN);
        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(SataratAlly.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(SataratAlly.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(SataratAlly.class, EntityDataSerializers.INT);

        private UUID mainAllyId;
        private int illusionCooldown = 90;
        private int slashCooldown;
        private int pounceCooldown = 55;
        private int pounceWindup;
        private int pounceDashTicks;
        private Vec3 pounceDir = Vec3.ZERO;
        private final Set<UUID> pounceHitIds = new HashSet<>();
        private final List<SataratAlly> clones = new ArrayList<>();

        SataratAlly(EntityType<? extends SataratAlly> type, Level level) {
            super(type, level);
            setPersistenceRequired();
            xpReward = 0;
        }

        @Override public int action() { return entityData.get(ACTION); }
        @Override public float actionProgress() {
            int dur = entityData.get(ACTION_DURATION);
            int rem = entityData.get(ACTION_TICKS);
            return (dur <= 0 || rem <= 0) ? 0f : Mth.clamp(1f - (float) rem / dur, 0f, 1f);
        }

        void startAction(int act, int duration) {
            entityData.set(ACTION, act);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
            entityData.set(ACTION_TICKS, duration);
        }

        boolean isIllusion() { return entityData.get(IS_ILLUSION); }

        void configureAsIllusion(SataratAlly main) {
            entityData.set(IS_ILLUSION, true);
            mainAllyId = main.getUUID();
            if (main.getOwnerUUID() != null) {
                setTame(true);
                setOwnerUUID(main.getOwnerUUID());
            }
            var hpAttr = getAttribute(Attributes.MAX_HEALTH);
            var dmgAttr = getAttribute(Attributes.ATTACK_DAMAGE);
            if (hpAttr != null) {
                hpAttr.setBaseValue(CastleMobs.CFG.satarat().cloneHp());
                setHealth((float) CastleMobs.CFG.satarat().cloneHp());
            }
            if (dmgAttr != null) dmgAttr.setBaseValue(CastleMobs.CFG.satarat().cloneDamage());
            setOrderedToSit(false);
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.satarat();
            return Mob.createMobAttributes()
                    .add(Attributes.MAX_HEALTH, s.hp())
                    .add(Attributes.ATTACK_DAMAGE, s.damage())
                    .add(Attributes.ARMOR, s.armor())
                    .add(Attributes.KNOCKBACK_RESISTANCE, s.knockbackResistance())
                    .add(Attributes.MOVEMENT_SPEED, s.speed())
                    .add(Attributes.FOLLOW_RANGE, s.follow())
                    .build();
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(IS_ILLUSION, false);
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTION_DURATION, 1);
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide) {
                int rem = entityData.get(ACTION_TICKS);
                if (rem > 0) {
                    entityData.set(ACTION_TICKS, rem - 1);
                    if (rem - 1 == 0) entityData.set(ACTION, 0);
                }
            }
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.satarat().eyeHeight();
        }

        @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
        @Override public boolean shouldDropExperience() { return false; }
        @Override public boolean shouldDropLoot() { return false; }

        @Override public net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
            return net.minecraft.world.InteractionResult.PASS;
        }

        @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
            return null;
        }

        @Override protected SoundEvent getDeathSound() {
            return isIllusion() ? CastleMobs.sound("satarat_mirage") : CastleMobs.sound("castle_lieutenant_death");
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
            goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.15, 10.0f, 3.0f, false) {
                @Override public boolean canUse() { return !isIllusion() && super.canUse(); }
                @Override public boolean canContinueToUse() { return !isIllusion() && super.canContinueToUse(); }
            });
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.9));
            goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                    e -> e instanceof net.minecraft.world.entity.monster.Enemy && canAttack(e)));
        }

        @Override public boolean canAttack(LivingEntity target) {
            if (!SummonOrders.fights(this)) return false;
            if(DebugItems.hostile(this,target)) return true;
            if (target == this) return false;
            var owner = getOwner();
            if (owner != null) {
                if (target == owner || owner.isAlliedTo(target) || target.isAlliedTo(owner)) return false;
                if (isRetainerAlly(target) && owner.getUUID().equals(retainerOwner(target))) return false;
                if (target instanceof FormSummon fs && owner.getUUID().equals(fs.getOwnerUUID())) return false;
            }
            if (target instanceof Player p && (owner == null || !(owner instanceof Player op) || !op.canHarmPlayer(p))) {
                return false;
            }
            return super.canAttack(target);
        }

        void cancelOrderAttack() {
            pounceWindup = pounceDashTicks = 0;
            pounceHitIds.clear();
            startAction(0, 1);
            if (level() instanceof ServerLevel server) clearClones(server);
        }

        void clearClones(ServerLevel server) {
            for (var clone : clones) {
                if (clone.isAlive()) {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, clone.getX(), clone.getY() + 0.3, clone.getZ(),
                            12, 0.25, 0.25, 0.25, 0.03);
                    clone.discard();
                }
            }
            clones.clear();
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (!(level() instanceof ServerLevel server)) return;
            if (slashCooldown > 0) slashCooldown--;
            if (pounceCooldown > 0) pounceCooldown--;
            if (isIllusion()) {
                if (tickCount > 360 || (mainAllyId != null && !(server.getEntity(mainAllyId) instanceof SataratAlly r && r.isAlive()))) {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 10, 0.2, 0.2, 0.2, 0.02);
                    discard();
                }
                return;
            }
            CastleRewards.trackSataratAlly(this);
            if (!SummonOrders.fights(this)) return;
            clones.removeIf(c -> !c.isAlive() || c.isRemoved());
            var target = getTarget();
            var cfg = CastleMobs.CFG.satarat();

            if (pounceWindup > 0) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.25, 1.0, 0.25));
                if (target != null && target.isAlive()) {
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    pounceDir = target.position().subtract(position()).multiply(1, 0, 1);
                    if (pounceDir.lengthSqr() > 1e-4) pounceDir = pounceDir.normalize();
                }
                server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.35, getZ(), 4, 0.25, 0.2, 0.25, 0.02);
                if (pounceWindup == 1) {
                    server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.55, getZ(), 6, 0.15, 0.1, 0.15, 0.05);
                }
                if (--pounceWindup == 0 && pounceDir.lengthSqr() > 1e-4) {
                    pounceDashTicks = 7;
                    pounceHitIds.clear();
                    CastleMobs.playSound(this, "satarat_slash");
                    setDeltaMovement(pounceDir.scale(1.15).add(0, 0.22, 0));
                }
                return;
            }
            if (pounceDashTicks > 0) {
                pounceDashTicks--;
                setDeltaMovement(pounceDir.scale(1.12).add(0, Math.max(-0.08, getDeltaMovement().y), 0));
                orientFlyingMob(this, pounceDir, target, false);
                server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.35, getZ(), 5, 0.25, 0.2, 0.25, 0.02);
                performSataratPounceHit(server, this, pounceHitIds, (float) cfg.pounceDamage(),
                        e -> e.isAlive() && canAttack(e));
                return;
            }

            if (target != null && target.isAlive() && canAttack(target)) {
                double dist = distanceTo(target);
                if (--illusionCooldown <= 0 && clones.size() < cfg.maxClones()) {
                    illusionCooldown = cfg.illusionCooldownTicks();
                    startAction(2, 16);
                    CastleMobs.playSound(this, "satarat_mirage");
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 18, 0.4, 0.3, 0.4, 0.04);
                    server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.4, getZ(), 12, 0.35, 0.25, 0.35, 0.04);
                    Vec3 blinkPos = findBlinkSpot(server, target, 3.4, 0.0, random);
                    moveTo(blinkPos.x, blinkPos.y, blinkPos.z, getYRot(), getXRot());
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, blinkPos.x, blinkPos.y + 0.4, blinkPos.z, 14, 0.3, 0.3, 0.3, 0.04);
                    int toSpawn = Math.min(2, cfg.maxClones() - clones.size());
                    double baseAngle = Math.atan2(position().z - target.getZ(), position().x - target.getX());
                    for (int i = 0; i < toSpawn; i++) {
                        var clone = CastleMobs.SATARAT_ALLY.get().create(server);
                        if (clone == null) continue;
                        double a = baseAngle + (i == 0 ? 2.1 : -2.1);
                        double rx = target.getX() + Math.cos(a) * 3.6;
                        double rz = target.getZ() + Math.sin(a) * 3.6;
                        clone.moveTo(rx, target.getY(), rz, random.nextFloat() * 360f, 0f);
                        clone.configureAsIllusion(this);
                        clone.setTarget(target);
                        if (server.addFreshEntity(clone)) {
                            clones.add(clone);
                            server.sendParticles(ParticleTypes.LARGE_SMOKE, rx, target.getY() + 0.4, rz, 12, 0.3, 0.3, 0.3, 0.03);
                        }
                    }
                } else if (pounceCooldown <= 0 && dist >= 3.5 && dist <= 13.0 && hasLineOfSight(target)) {
                    pounceCooldown = cfg.pounceCooldownTicks();
                    pounceWindup = 10;
                    pounceDir = target.position().subtract(position()).multiply(1, 0, 1);
                    if (pounceDir.lengthSqr() > 1e-4) pounceDir = pounceDir.normalize();
                    startAction(3, 18);
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (slashCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                slashCooldown = CastleMobs.CFG.satarat().slashCooldownTicks();
                startAction(1, 10);
                CastleMobs.playSound(this, "satarat_slash");
                HereticVfxEntity.spawnSlashArc(server, target.position().add(0, target.getBbHeight() * 0.5, 0),
                        getYRot(), random.nextBoolean() ? -26f : 26f, 1.9f);
            }
            return hit;
        }

        @Override public void die(DamageSource source) {
            if (isIllusion()) {
                setOwnerUUID(null);
            }
            super.die(source);
            if (level() instanceof ServerLevel server) {
                if (!isIllusion()) {
                    clearClones(server);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 24, 0.4, 0.4, 0.4, 0.05);
                    server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.4, getZ(), 16, 0.35, 0.35, 0.35, 0.05);
                    CastleRewards.onSataratAllyDied(this);
                } else {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 12, 0.25, 0.25, 0.25, 0.03);
                }
            }
        }

        @Override public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            if (tag.getBoolean("IsIllusion")) {
                entityData.set(IS_ILLUSION, true);
                var hpAttr = getAttribute(Attributes.MAX_HEALTH);
                var dmgAttr = getAttribute(Attributes.ATTACK_DAMAGE);
                if (hpAttr != null) hpAttr.setBaseValue(CastleMobs.CFG.satarat().cloneHp());
                if (dmgAttr != null) dmgAttr.setBaseValue(CastleMobs.CFG.satarat().cloneDamage());
            }
            if (tag.hasUUID("MainAlly")) mainAllyId = tag.getUUID("MainAlly");
        }

        @Override public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            if (isIllusion()) tag.putBoolean("IsIllusion", true);
            if (mainAllyId != null) tag.putUUID("MainAlly", mainAllyId);
        }
    }

    private static double findHoverY(Mob mob, double clearance) {
        var pos = mob.blockPosition();
        for (int dy = 0; dy <= 8; dy++) {
            var check = pos.below(dy);
            if (!mob.level().isEmptyBlock(check)) {
                return check.getY() + 1.0 + clearance;
            }
        }
        return mob.getY();
    }

    private static boolean enemyHitFilter(Mob attacker, LivingEntity e) {
        if (e == attacker || !e.isAlive() || e.isSpectator()) return false;
        if (e instanceof Player p) return !p.isCreative();
        return isRetainerAlly(e) || DebugItems.hostile(attacker, e);
    }

    private static void orientFlyingMob(Mob mob, Vec3 vel, LivingEntity target, boolean faceTarget) {
        float targetYaw;
        if (faceTarget && target != null && target.isAlive()) {
            Vec3 d = target.getEyePosition().subtract(mob.getEyePosition());
            targetYaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
            mob.getLookControl().setLookAt(target, 35f, 35f);
        } else if (vel.horizontalDistanceSqr() > 1.5e-4) {
            targetYaw = (float) Math.toDegrees(Math.atan2(vel.z, vel.x)) - 90.0f;
            mob.setXRot(Mth.approachDegrees(mob.getXRot(), 0.0f, 10.0f));
        } else if (target != null && target.isAlive()) {
            Vec3 d = target.getEyePosition().subtract(mob.getEyePosition());
            targetYaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        } else {
            return;
        }
        float step = faceTarget ? 32.0f : 18.0f;
        float next = Mth.approachDegrees(mob.getYRot(), targetYaw, step);
        mob.setYRot(next);
        mob.yRotO = next;
        mob.yBodyRot = next;
        mob.yBodyRotO = next;
        mob.setYHeadRot(next);
    }

    private static void sendSigilNearby(ServerLevel server, int ownerId, String style, Vec3 pos, float yaw, float pitch) {
        var pkt = new SigilStart(style, server.getGameTime(), ownerId, pos, yaw, pitch, server.random.nextInt());
        for (var p : server.players()) {
            if (p.position().closerThan(pos, 52.0)) PlayerSync.startCircle(p, pkt);
        }
    }

    private static Vec3 findBlinkSpot(ServerLevel server, LivingEntity target, double dist, double yOffset, RandomSource rng) {
        Vec3 look = target.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
        else look = look.normalize();
        Vec3 behind = look.scale(-1.0);
        Vec3 left = new Vec3(-look.z, 0, look.x);
        Vec3 right = left.scale(-1.0);
        Vec3[] dirs = {behind, left, right, look};
        double baseY = target.getY() + yOffset;
        for (Vec3 d : dirs) {
            double tx = target.getX() + d.x * dist;
            double tz = target.getZ() + d.z * dist;
            var bp = net.minecraft.core.BlockPos.containing(tx, baseY, tz);
            if (!server.getBlockState(bp).blocksMotion() && !server.getBlockState(bp.above()).blocksMotion()) {
                return new Vec3(tx, baseY, tz);
            }
        }
        return new Vec3(target.getX() + (rng.nextDouble() - 0.5) * 2.0, baseY + 0.5,
                target.getZ() + (rng.nextDouble() - 0.5) * 2.0);
    }

    private static Vec3 agraCirclePos(Mob agra, LivingEntity target, int index) {
        Vec3 fwd = target.getEyePosition().subtract(agra.getEyePosition()).multiply(1, 0, 1);
        if (fwd.lengthSqr() < 1e-4) fwd = new Vec3(0, 0, 1);
        else fwd = fwd.normalize();
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
        Vec3 center = agra.position().add(0, agra.getBbHeight() * 0.65, 0).add(fwd.scale(0.8));
        return switch (index) {
            case 0 -> center.add(right.scale(-1.65)).add(0, 0.35, 0);
            case 1 -> center.add(0, 1.35, 0);
            default -> center.add(right.scale(1.65)).add(0, 0.35, 0);
        };
    }

    private static void spawnAgraBarrageCircles(ServerLevel server, Mob agra, LivingEntity target) {
        Vec3 fwd = target.getEyePosition().subtract(agra.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(fwd.x, fwd.z));
        float pitch = (float) Math.toDegrees(Math.atan2(fwd.y, Math.max(0.01, fwd.horizontalDistance())));
        for (int i = 0; i < 3; i++) {
            sendSigilNearby(server, agra.getId(), "filigree", agraCirclePos(agra, target, i), yaw, pitch);
        }
    }

    private static void fireAgraBarrageOrb(ServerLevel server, Mob agra, LivingEntity target, int index, int el,
                                           float damage, double speed) {
        Vec3 start = agraCirclePos(agra, target, index);
        Vec3 dir = target.getEyePosition().subtract(start).normalize();
        CastleProjectile.fire(server, agra, CastleProjectile.KIND_ARCANE_ORB, el,
                start, dir, damage, speed * 1.15, 52, 65, false);
        server.sendParticles(ParticleTypes.WITCH, start.x, start.y, start.z, 6, 0.15, 0.15, 0.15, 0.03);
    }

    private static void detonateAgraSigil(ServerLevel server, Mob attacker, Vec3 pos, int el,
                                          double radius, float damage, Predicate<LivingEntity> filter) {
        float r = (float) radius;
        var box = new AABB(pos.x - r, pos.y - 1.5, pos.z - r, pos.x + r, pos.y + 4.0, pos.z + r);
        for (var e : server.getEntitiesOfClass(LivingEntity.class, box,
                ent -> filter.test(ent) && ent.position().subtract(pos).horizontalDistance() <= r)) {
            e.hurt(attacker.damageSources().indirectMagic(attacker, attacker), damage);
            switch (el) {
                case 1 -> {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1));
                    Vec3 pull = pos.subtract(e.position()).multiply(1, 0, 1);
                    if (pull.lengthSqr() > 1e-4) {
                        pull = pull.normalize();
                        e.push(pull.x * 0.55, 0.15, pull.z * 0.55);
                    }
                }
                case 2 -> {
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
                    HereticVfxEntity.briar(server, e, 1.4f, 2.0f, 36);
                }
                case 3 -> {
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                    HereticVfxEntity.lightArrow(server, e.position().add(0, 9.0, 0), e.getEyePosition(), true);
                }
                default -> e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 70, 0));
            }
        }
        HereticVfxEntity.spawnCrimsonNova(server, pos.add(0, 0.3, 0), r, 14);
    }

    private static void performSataratPounceHit(ServerLevel server, Mob attacker, Set<UUID> hitIds,
                                                float damage, Predicate<LivingEntity> filter) {
        var box = attacker.getBoundingBox().inflate(1.35);
        for (var e : server.getEntitiesOfClass(LivingEntity.class, box, filter)) {
            if (!hitIds.add(e.getUUID())) continue;
            e.hurt(attacker.damageSources().mobAttack(attacker), damage);
            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
            HereticVfxEntity.spawnSlashArc(server, c, attacker.getYRot(), -32f, 2.1f);
            HereticVfxEntity.spawnSlashArc(server, c, attacker.getYRot(), 32f, 2.1f);
            CastleMobs.playSound(attacker, "satarat_slash");
        }
    }

    private static void applyGuapalCleave(ServerLevel server, Mob attacker, double reach, double degrees,
                                          float damage, int debuffTicks, Predicate<LivingEntity> filter) {
        Vec3 fwd = attacker.getLookAngle().multiply(1, 0, 1);
        if (fwd.lengthSqr() < 1e-4) fwd = new Vec3(0, 0, 1);
        else fwd = fwd.normalize();
        double minDot = Math.cos(Math.toRadians(degrees * 0.5));
        for (var e : server.getEntitiesOfClass(LivingEntity.class, attacker.getBoundingBox().inflate(reach), filter)) {
            Vec3 delta = e.position().subtract(attacker.position()).multiply(1, 0, 1);
            if (delta.length() > reach) continue;
            if (delta.lengthSqr() > 1e-4 && delta.normalize().dot(fwd) < minDot) continue;
            e.hurt(attacker.damageSources().mobAttack(attacker), damage);
            if (debuffTicks > 0) {
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, debuffTicks, 0));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, debuffTicks, 0));
            }
        }
        CastleMobs.playSound(attacker, "guapal_scythe");
        HereticVfxEntity.reaperSweep(server, attacker.getEyePosition().add(0, -0.35, 0),
                attacker.getYRot(), (float) reach, (float) degrees);
    }

    private static void performGuapalBlinkReap(ServerLevel server, Mob attacker, LivingEntity target,
                                               float damage, int debuffTicks, Predicate<LivingEntity> filter) {
        server.sendParticles(ParticleTypes.WITCH, attacker.getX(), attacker.getY() + 1.0, attacker.getZ(), 18, 0.5, 0.7, 0.5, 0.06);
        server.sendParticles(ParticleTypes.END_ROD, attacker.getX(), attacker.getY() + 1.0, attacker.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
        Vec3 spot = findBlinkSpot(server, target, 2.4, 0.7, attacker.getRandom());
        attacker.moveTo(spot.x, spot.y, spot.z, attacker.getYRot(), attacker.getXRot());
        orientFlyingMob(attacker, Vec3.ZERO, target, true);
        server.sendParticles(ParticleTypes.WITCH, spot.x, spot.y + 0.9, spot.z, 24, 0.8, 0.8, 0.8, 0.08);
        server.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 0.9, spot.z, 12, 0.5, 0.5, 0.5, 0.05);
        CastleMobs.playSound(attacker, "guapal_curse");
        HereticVfxEntity.reaperSweep(server, attacker.getEyePosition().add(0, -0.35, 0),
                attacker.getYRot(), 4.2f, 160f);
        for (var e : server.getEntitiesOfClass(LivingEntity.class, attacker.getBoundingBox().inflate(4.0), filter)) {
            e.hurt(attacker.damageSources().mobAttack(attacker), damage);
        }
        int dur = Math.max(40, debuffTicks / 2);
        for (var e : server.getEntitiesOfClass(LivingEntity.class, attacker.getBoundingBox().inflate(6.0), filter)) {
            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, dur, 0));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dur, 1));
            e.addEffect(new MobEffectInstance(MobEffects.WITHER, dur, 0));
        }
    }

    private static void executeHellfireFissure(ServerLevel server, Mob attacker, float yaw, double length,
                                               float damage, Predicate<LivingEntity> filter) {
        double rad = Math.toRadians(yaw);
        Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
        Vec3 origin = attacker.position();
        CastleMobs.playSound(attacker, "demon_slam");
        HereticVfxEntity.hellfireLine(server, origin.add(0, 0.15, 0), yaw, (float) length, 2.6f);
        var box = attacker.getBoundingBox().expandTowards(fwd.scale(length)).inflate(2.0, 2.0, 2.0);
        for (var e : server.getEntitiesOfClass(LivingEntity.class, box, filter)) {
            Vec3 d = e.position().subtract(origin).multiply(1, 0, 1);
            double along = d.dot(fwd);
            double lateral = Math.abs(d.dot(right));
            if (along >= -0.5 && along <= length + 0.6 && lateral <= 1.65) {
                e.hurt(attacker.damageSources().indirectMagic(attacker, attacker), damage);
                e.push(0, 0.55, 0);
                e.setSecondsOnFire(4);
            }
        }
    }

    private static void executeAbyssalEruption(ServerLevel server, Mob attacker, double radius,
                                               float damage, Predicate<LivingEntity> filter) {
        CastleMobs.playSound(attacker, "demon_slam");
        HereticVfxEntity.hellfireRadial(server, attacker.position().add(0, 0.25, 0), (float) radius);
        HereticVfxEntity.spawnCrimsonNova(server, attacker.position().add(0, 0.35, 0), (float) radius, 16);
        for (var e : server.getEntitiesOfClass(LivingEntity.class, attacker.getBoundingBox().inflate(radius),
                ent -> filter.test(ent) && ent.position().subtract(attacker.position()).horizontalDistance() <= radius)) {
            e.hurt(attacker.damageSources().indirectMagic(attacker, attacker), damage);
            Vec3 push = e.position().subtract(attacker.position()).multiply(1, 0, 1);
            if (push.lengthSqr() > 1e-4) {
                push = push.normalize();
                e.push(push.x * 1.25, 0.48, push.z * 1.25);
            }
            e.setSecondsOnFire(4);
        }
    }

    // -----------------------------------------------------------------------
    // 9. WALPURGIS NIGHT ALLIES (Agra, Guapal, Abyssal Demon as persistent allies)
    // -----------------------------------------------------------------------
    abstract static class RetainerAlly extends TamableAnimal implements CastleActionMob {
        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(RetainerAlly.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(RetainerAlly.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(RetainerAlly.class, EntityDataSerializers.INT);

        RetainerAlly(EntityType<? extends RetainerAlly> type, Level level) {
            super(type, level);
            setPersistenceRequired();
            xpReward = 0;
        }

        abstract CastleRewards.RetainerKind retainerKind();
        void cancelOrderAttack() { startAction(0, 1); }

        @Override public int action() { return entityData.get(ACTION); }
        @Override public float actionProgress() {
            int dur = entityData.get(ACTION_DURATION);
            int rem = entityData.get(ACTION_TICKS);
            return (dur <= 0 || rem <= 0) ? 0f : Mth.clamp(1f - (float) rem / dur, 0f, 1f);
        }

        void startAction(int act, int duration) {
            entityData.set(ACTION, act);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
            entityData.set(ACTION_TICKS, duration);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTION_DURATION, 1);
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide) {
                int rem = entityData.get(ACTION_TICKS);
                if (rem > 0) {
                    entityData.set(ACTION_TICKS, rem - 1);
                    if (rem - 1 == 0) entityData.set(ACTION, 0);
                }
            }
        }

        @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
        @Override public boolean shouldDropExperience() { return false; }
        @Override public boolean shouldDropLoot() { return false; }
        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }

        @Override public net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
            return net.minecraft.world.InteractionResult.PASS;
        }

        @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }

        @Override protected SoundEvent getHurtSound(DamageSource src) { return HereticForest.sound("heretic_hurt"); }
        @Override protected SoundEvent getDeathSound() { return CastleMobs.sound("castle_lieutenant_death"); }

        @Override protected void registerGoals() {
            goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                    e -> e instanceof net.minecraft.world.entity.monster.Enemy && canAttack(e)));
        }

        @Override public boolean canAttack(LivingEntity target) {
            if (!SummonOrders.fights(this)) return false;
            if (DebugItems.hostile(this, target)) return true;
            if (target == this) return false;
            var owner = getOwner();
            if (owner != null) {
                if (target == owner || owner.isAlliedTo(target) || target.isAlliedTo(owner)) return false;
                if (isRetainerAlly(target) && owner.getUUID().equals(retainerOwner(target))) return false;
                if (target instanceof FormSummon fs && owner.getUUID().equals(fs.getOwnerUUID())) return false;
            }
            if (target instanceof Player p && (owner == null || !(owner instanceof Player op) || !op.canHarmPlayer(p))) {
                return false;
            }
            return super.canAttack(target);
        }

        protected Vec3 followOwnerHover(ServerLevel server, double hoverOffset) {
            var owner = getOwner();
            if (owner == null || owner.level() != server) return Vec3.ZERO;
            double dist = distanceTo(owner);
            if (dist > 22.0) {
                double a = random.nextDouble() * Math.PI * 2;
                moveTo(owner.getX() + Math.cos(a) * 2.8, owner.getY() + hoverOffset + 0.5,
                        owner.getZ() + Math.sin(a) * 2.8, getYRot(), getXRot());
                return Vec3.ZERO;
            }
            if (getTarget() == null && dist > 5.5) {
                Vec3 to = owner.position().add(0, hoverOffset, 0).subtract(position());
                if (to.lengthSqr() > 1e-4) return to.normalize().scale(0.18);
            }
            return Vec3.ZERO;
        }

        @Override public void aiStep() {
            super.aiStep();
            if (!level().isClientSide && level() instanceof ServerLevel) {
                CastleRewards.trackRetainerAlly(retainerKind(), this);
            }
        }

        @Override public void die(DamageSource source) {
            super.die(source);
            if (level() instanceof ServerLevel server) {
                CastleRewards.spawnRetainerBurst(server, retainerKind(), position().add(0, getBbHeight() * 0.5, 0));
                CastleRewards.onRetainerAllyDied(retainerKind(), this);
            }
        }

        protected static AttributeSupplier buildAllyAttrs(double hp, double dmg, double armor, double kb, double spd, double follow) {
            return Mob.createMobAttributes()
                    .add(Attributes.MAX_HEALTH, hp)
                    .add(Attributes.ATTACK_DAMAGE, dmg)
                    .add(Attributes.ARMOR, armor)
                    .add(Attributes.KNOCKBACK_RESISTANCE, kb)
                    .add(Attributes.MOVEMENT_SPEED, spd)
                    .add(Attributes.FOLLOW_RANGE, follow)
                    .build();
        }
    }

    static final class AgraAlly extends RetainerAlly {
        private static final EntityDataAccessor<Integer> ELEMENT =
                SynchedEntityData.defineId(AgraAlly.class, EntityDataSerializers.INT);
        private static final DustParticleOptions[] ELEMENT_DUST = {
                new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.28f), 1.2f),
                new DustParticleOptions(new Vector3f(0.62f, 0.28f, 0.98f), 1.2f),
                new DustParticleOptions(new Vector3f(0.18f, 0.92f, 0.45f), 1.2f),
                new DustParticleOptions(new Vector3f(1.00f, 0.85f, 0.30f), 1.2f)
        };
        private int boltCooldown = 28;
        private int barrageCooldown = 68;
        private int sigilCooldown = 92;
        private int barrageTimer;
        private int barrageShotsLeft;
        private int barrageIndex;
        private int cycle;
        private int faceTargetTicks;
        private int orbitSign = 1;
        private Vec3 pendingSigilPos;
        private int pendingSigilTimer;
        private int pendingSigilElement;

        AgraAlly(EntityType<? extends AgraAlly> type, Level level) {
            super(type, level);
            setNoGravity(true);
        }

        @Override CastleRewards.RetainerKind retainerKind() { return CastleRewards.RetainerKind.AGRA; }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.agra();
            return buildAllyAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ELEMENT, 0);
        }

        @Override protected void registerGoals() {
            targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                    e -> e instanceof net.minecraft.world.entity.monster.Enemy && canAttack(e)));
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.agra().eyeHeight();
        }

        @Override void cancelOrderAttack() {
            super.cancelOrderAttack();
            barrageTimer = barrageShotsLeft = pendingSigilTimer = 0;
            pendingSigilPos = null;
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.35f) {
                    int el = Mth.clamp(entityData.get(ELEMENT), 0, 3);
                    double a = tickCount * 0.14;
                    level().addParticle(ELEMENT_DUST[el],
                            getX() + Math.cos(a) * 0.9, getY() + 0.3 + random.nextDouble() * 1.4,
                            getZ() + Math.sin(a) * 0.9, 0, 0.03, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            if (SummonOrders.waiting(this)) return;
            var cfg = CastleMobs.CFG.agra();
            if (faceTargetTicks > 0) faceTargetTicks--;
            if (boltCooldown > 0) boltCooldown--;
            if (barrageCooldown > 0) barrageCooldown--;
            if (sigilCooldown > 0) sigilCooldown--;
            if (tickCount % 120 == 0) orbitSign = -orbitSign;

            if (pendingSigilTimer > 0 && --pendingSigilTimer == 0 && pendingSigilPos != null) {
                detonateAgraSigil(server, this, pendingSigilPos, pendingSigilElement,
                        cfg.sigilRadius(), (float) cfg.sigilDamage(),
                        e -> e.isAlive() && canAttack(e));
                pendingSigilPos = null;
            }

            double dy = Mth.clamp((findHoverY(this, 0.55) - getY()) * 0.14, -0.15, 0.15);
            Vec3 move = new Vec3(0, dy, 0).add(followOwnerHover(server, 0.65));
            var target = getTarget();
            if (target != null && target.isAlive() && canAttack(target)) {
                double dist = distanceTo(target);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) {
                    to = to.normalize();
                    Vec3 tangent = new Vec3(-to.z * orbitSign, 0, to.x * orbitSign);
                    if (dist > 13.5) move = move.add(to.scale(0.16)).add(tangent.scale(0.06));
                    else if (dist < 5.5) move = move.add(tangent.scale(0.15)).add(to.scale(-0.06));
                    else move = move.add(tangent.scale(0.12));
                }

                if (barrageShotsLeft > 0) {
                    faceTargetTicks = Math.max(faceTargetTicks, 8);
                    if (--barrageTimer <= 0) {
                        barrageTimer = 5;
                        int idx = barrageIndex++;
                        barrageShotsLeft--;
                        fireAgraBarrageOrb(server, this, target, idx, (cycle + idx) & 3,
                                (float) cfg.orbDamage(), cfg.orbSpeed());
                    }
                } else if (hasLineOfSight(target)) {
                    if (sigilCooldown <= 0 && dist <= 22.0) {
                        sigilCooldown = cfg.sigilCooldownTicks();
                        int el = cycle++ & 3;
                        entityData.set(ELEMENT, el);
                        startAction(3, 24);
                        faceTargetTicks = 20;
                        pendingSigilPos = target.position();
                        pendingSigilTimer = cfg.sigilWarningTicks();
                        pendingSigilElement = el;
                        CastleMobs.playSound(this, "agra_cast");
                        HereticVfxEntity.spawnBloodSigil(server, pendingSigilPos, (float) cfg.sigilRadius(), cfg.sigilWarningTicks());
                        sendSigilNearby(server, getId(), "crimson_pillar", pendingSigilPos.add(0, 0.14, 0), 0f, -90f);
                    } else if (barrageCooldown <= 0 && dist <= 24.0) {
                        barrageCooldown = cfg.barrageCooldownTicks();
                        barrageShotsLeft = 3;
                        barrageIndex = 0;
                        barrageTimer = 2;
                        entityData.set(ELEMENT, cycle & 3);
                        startAction(2, 22);
                        faceTargetTicks = 20;
                        CastleMobs.playSound(this, "agra_cast");
                        spawnAgraBarrageCircles(server, this, target);
                    } else if (boltCooldown <= 0 && dist <= 26.0) {
                        boltCooldown = cfg.boltDelay();
                        int el = cycle++ & 3;
                        entityData.set(ELEMENT, el);
                        startAction(1, 14);
                        faceTargetTicks = 16;
                        CastleMobs.playSound(this, "agra_cast");
                        Vec3 dir = target.getEyePosition().subtract(getEyePosition()).normalize();
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_ARCANE_ORB, el,
                                getEyePosition().add(dir.scale(0.8)), dir,
                                (float) cfg.orbDamage(), cfg.orbSpeed() * 1.12, 52, 65, false);
                    }
                }
            }
            Vec3 newVel = getDeltaMovement().scale(0.72).add(move);
            setDeltaMovement(newVel);
            orientFlyingMob(this, newVel, target, faceTargetTicks > 0 || action() > 0);
        }
    }

    static final class GuapalAlly extends RetainerAlly {
        private int meleeCooldown;
        private int scytheCooldown = 36;
        private int blinkCooldown = 90;
        private int faceTargetTicks;

        GuapalAlly(EntityType<? extends GuapalAlly> type, Level level) {
            super(type, level);
            setNoGravity(true);
        }

        @Override CastleRewards.RetainerKind retainerKind() { return CastleRewards.RetainerKind.GUAPAL; }
        @Override public MobType getMobType() { return MobType.UNDEAD; }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.guapal();
            return buildAllyAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void registerGoals() {
            targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                    e -> e instanceof net.minecraft.world.entity.monster.Enemy && canAttack(e)));
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.guapal().eyeHeight();
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.3f) {
                    level().addParticle(ParticleTypes.WITCH,
                            getX() + (random.nextDouble() - 0.5) * 0.8,
                            getY() + 0.1 + random.nextDouble() * 1.4,
                            getZ() + (random.nextDouble() - 0.5) * 0.8, 0, -0.02, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            if (SummonOrders.waiting(this)) return;
            var cfg = CastleMobs.CFG.guapal();
            if (meleeCooldown > 0) meleeCooldown--;
            if (scytheCooldown > 0) scytheCooldown--;
            if (blinkCooldown > 0) blinkCooldown--;
            if (faceTargetTicks > 0) faceTargetTicks--;
            double desiredY = findHoverY(this, 1.35 + Math.sin(tickCount * 0.06) * 0.35);
            Vec3 move = new Vec3(0, Mth.clamp((desiredY - getY()) * 0.14, -0.18, 0.18), 0)
                    .add(followOwnerHover(server, 1.25));

            var target = getTarget();
            if (target != null && target.isAlive() && canAttack(target)) {
                double dist = distanceTo(target);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) {
                    to = to.normalize();
                    double orbit = Math.sin(tickCount * 0.05) * 0.14;
                    if (dist > 3.8) move = move.add(to.scale(0.19)).add(new Vec3(-to.z, 0, to.x).scale(orbit));
                    else move = move.add(new Vec3(-to.z, 0, to.x).scale(0.13));
                }

                if (dist <= 4.2 && meleeCooldown <= 0) {
                    meleeCooldown = cfg.meleeCooldownTicks();
                    startAction(1, 16);
                    faceTargetTicks = 14;
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    applyGuapalCleave(server, this, 4.2, 135.0, (float) cfg.damage(), cfg.debuffTicks(),
                            e -> e.isAlive() && canAttack(e));
                } else if (blinkCooldown <= 0 && dist >= 4.0 && dist <= 18.0) {
                    blinkCooldown = cfg.blinkCooldownTicks();
                    startAction(3, 18);
                    faceTargetTicks = 18;
                    performGuapalBlinkReap(server, this, target, cfg.blinkDamage(),
                            cfg.debuffTicks(), e -> e.isAlive() && canAttack(e));
                } else if (scytheCooldown <= 0 && dist >= 3.5 && hasLineOfSight(target)) {
                    scytheCooldown = cfg.scytheCooldownTicks();
                    startAction(2, 18);
                    faceTargetTicks = 18;
                    orientFlyingMob(this, Vec3.ZERO, target, true);
                    CastleMobs.playSound(this, "guapal_scythe");
                    Vec3 dir = target.getEyePosition().subtract(getEyePosition()).normalize();
                    CastleProjectile.fireBoomerangScythe(server, this, getEyePosition().add(dir.scale(0.95)), dir,
                            (float) cfg.scytheDamage(), cfg.scytheSpeed(), cfg.boomerangOutTicks(), cfg.debuffTicks());
                }
            }
            Vec3 newVel = getDeltaMovement().scale(0.75).add(move);
            setDeltaMovement(newVel);
            orientFlyingMob(this, newVel, target, faceTargetTicks > 0 || action() > 0);
        }
    }

    static final class AbyssalDemonAlly extends RetainerAlly {
        private int slamCooldown;
        private int novaCooldown = 70;
        private int fissureCooldown = 50;
        private int fissureWindup;
        private float fissureYaw;
        private int leapAirTicks;

        AbyssalDemonAlly(EntityType<? extends AbyssalDemonAlly> type, Level level) {
            super(type, level);
        }

        @Override CastleRewards.RetainerKind retainerKind() { return CastleRewards.RetainerKind.ABYSSAL_DEMON; }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.abyssalDemon();
            return buildAllyAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.abyssalDemon().eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.05, true));
            goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.12, 12.0f, 3.5f, false));
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.72));
            super.registerGoals();
        }

        @Override void cancelOrderAttack() {
            super.cancelOrderAttack();
            fissureWindup = leapAirTicks = 0;
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            if (!SummonOrders.fights(this)) return;
            var cfg = CastleMobs.CFG.abyssalDemon();
            if (slamCooldown > 0) slamCooldown--;
            if (novaCooldown > 0) novaCooldown--;
            if (fissureCooldown > 0) fissureCooldown--;

            if (leapAirTicks > 0) {
                leapAirTicks++;
                server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.2, getZ(), 6, 0.5, 0.6, 0.5, 0.05);
                server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1.2, getZ(), 2, 0.35, 0.4, 0.35, 0.03);
                if ((leapAirTicks >= 5 && onGround()) || leapAirTicks >= 20) {
                    leapAirTicks = 0;
                    executeAbyssalEruption(server, this, cfg.novaRadius(), (float) cfg.novaDamage(),
                            e -> e.isAlive() && canAttack(e));
                }
                return;
            }

            if (fissureWindup > 0) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.2, 1.0, 0.2));
                var t = getTarget();
                if (t != null && t.isAlive()) {
                    orientFlyingMob(this, Vec3.ZERO, t, true);
                    fissureYaw = getYRot();
                }
                server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.6, getZ(), 5, 0.55, 0.5, 0.55, 0.04);
                server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1.5, getZ(), 2, 0.4, 0.3, 0.4, 0.02);
                if (--fissureWindup == 0) {
                    executeHellfireFissure(server, this, fissureYaw, cfg.fissureLength(),
                            (float) cfg.fissureDamage(), e -> e.isAlive() && canAttack(e));
                }
                return;
            }

            var target = getTarget();
            if (target == null || !target.isAlive() || !canAttack(target)) return;
            double dist = distanceTo(target);

            if (novaCooldown <= 0 && dist >= 2.5 && dist <= 14.0 && onGround()) {
                novaCooldown = cfg.novaCooldownTicks();
                startAction(3, 24);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) to = to.normalize();
                orientFlyingMob(this, to, target, true);
                leapAirTicks = 1;
                setDeltaMovement(to.scale(0.85).add(0, 0.72, 0));
                CastleMobs.playSound(this, "demon_slam");
            } else if (fissureCooldown <= 0 && dist >= 4.0 && dist <= cfg.fissureLength() && hasLineOfSight(target)) {
                fissureCooldown = cfg.fissureCooldownTicks();
                fissureWindup = 10;
                orientFlyingMob(this, Vec3.ZERO, target, true);
                fissureYaw = getYRot();
                startAction(2, 22);
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (slamCooldown > 0 || (target instanceof LivingEntity l && !canAttack(l))) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                slamCooldown = CastleMobs.CFG.abyssalDemon().slamCooldownTicks();
                startAction(1, 16);
                CastleMobs.playSound(this, "demon_slam");
                HereticVfxEntity.spawnCrimsonNova(server, target.position().add(0, 0.3, 0), 3.0f, 10);
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.push(push.x * 0.9, 0.3, push.z * 0.9);
                }
                target.setSecondsOnFire(3);
            }
            return hit;
        }
    }
}
