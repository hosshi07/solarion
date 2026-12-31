package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** All 7 Abandoned Shrine yokai entities + boss spectral clone + foxfire orb projectile. */
final class ShrineEntities {
    private static final DustParticleOptions FOXFIRE =
            new DustParticleOptions(new Vector3f(0.45f, 0.88f, 1.0f), 1.45f);
    private static final DustParticleOptions CRIMSON =
            new DustParticleOptions(new Vector3f(0.92f, 0.16f, 0.28f), 1.65f);
    private static final DustParticleOptions WATER_PULL =
            new DustParticleOptions(new Vector3f(0.24f, 0.72f, 0.96f), 1.5f);
    private static final DustParticleOptions WIND_GUST =
            new DustParticleOptions(new Vector3f(0.86f, 0.96f, 1.0f), 1.4f);

    static boolean isHostileTarget(LivingEntity self, LivingEntity target) {
        if (target == null || !target.isAlive() || target == self) return false;
        if (target instanceof Player p) return !p.isCreative() && !p.isSpectator();
        return target instanceof ShrineFoxForm.ShrineFoxAllyEntity || target instanceof FormSummon;
    }

    // -----------------------------------------------------------------------
    // Shared Base
    // -----------------------------------------------------------------------
    abstract static class ShrineYokaiBase extends Monster {
        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(ShrineYokaiBase.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(ShrineYokaiBase.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(ShrineYokaiBase.class, EntityDataSerializers.INT);

        protected ShrineYokaiBase(EntityType<? extends Monster> type, Level level, int xp) {
            super(type, level);
            this.xpReward = xp;
        }

        protected abstract float shrineEyeHeight();

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTION_DURATION, 0);
        }

        int actionId() { return entityData.get(ACTION); }
        int actionTicks() { return entityData.get(ACTION_TICKS); }
        int actionDuration() { return entityData.get(ACTION_DURATION); }

        void setAction(int id, int ticks) {
            entityData.set(ACTION, id);
            entityData.set(ACTION_TICKS, ticks);
            entityData.set(ACTION_DURATION, ticks);
        }

        @Override public float getStandingEyeHeight(Pose pose, EntityDimensions dim) {
            return shrineEyeHeight();
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide && actionTicks() > 0) {
                int left = actionTicks() - 1;
                entityData.set(ACTION_TICKS, left);
                if (left == 0) {
                    entityData.set(ACTION, 0);
                    entityData.set(ACTION_DURATION, 0);
                }
            }
        }

        @Override public void die(DamageSource source) {
            super.die(source);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() * 0.5, getZ(),
                        18, getBbWidth() * 0.5, getBbHeight() * 0.35, getBbWidth() * 0.5, 0.04);
                sl.sendParticles(FOXFIRE, getX(), getY() + getBbHeight() * 0.5, getZ(),
                        10, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.06);
            }
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
            goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.85));
            goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0f));
            goalSelector.addGoal(9, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        protected static AttributeSupplier.Builder baseAttrs(double hp, double armor, double speed,
                                                             double follow, double dmg, double kbResist) {
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, hp)
                    .add(Attributes.ARMOR, armor)
                    .add(Attributes.MOVEMENT_SPEED, speed)
                    .add(Attributes.FOLLOW_RANGE, follow)
                    .add(Attributes.ATTACK_DAMAGE, dmg)
                    .add(Attributes.KNOCKBACK_RESISTANCE, kbResist);
        }
    }

    // -----------------------------------------------------------------------
    // 1. Oni (鬼) — Heavy melee + telegraphed ground kanabo slam AoE
    // -----------------------------------------------------------------------
    static final class ShrineOniEntity extends ShrineYokaiBase {
        private int slamCd = 50;
        private int slamWindup;

        ShrineOniEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, ShrineMobsRules.DATA.oni().xp());
        }

        @Override protected float shrineEyeHeight() {
            return ShrineMobsRules.DATA.oni().eyeHeight();
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.oni();
            return baseAttrs(c.hp(), c.armor(), c.speed(), c.followRange(), c.attackDamage(), c.knockbackResistance()).build();
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive()) return;
            var c = ShrineMobsRules.DATA.oni();
            if (slamWindup > 0) {
                slamWindup--;
                getNavigation().stop();
                if (level() instanceof ServerLevel sl && slamWindup % 4 == 0) {
                    sl.sendParticles(CRIMSON, getX(), getY() + 0.3, getZ(), 6, 1.4, 0.2, 1.4, 0.04);
                }
                if (slamWindup == 0) {
                    executeSlam(c);
                    slamCd = c.slamCooldownTicks();
                }
                return;
            }
            if (slamCd > 0) slamCd--;
            var t = getTarget();
            if (t != null && t.isAlive() && slamCd <= 0 && distanceToSqr(t) <= (c.slamRadius() + 1.0) * (c.slamRadius() + 1.0)) {
                slamWindup = c.slamWindupTicks();
                setAction(1, c.slamWindupTicks() + 10);
                level().playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.HOSTILE, 1.4f, 0.55f);
            }
        }

        private void executeSlam(ShrineMobsRules.Oni c) {
            if (!(level() instanceof ServerLevel sl)) return;
            sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.3f, 0.65f);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.35, getZ(), 3, 1.0, 0.2, 1.0, 0.0);
            sl.sendParticles(CRIMSON, getX(), getY() + 0.25, getZ(), 28, c.slamRadius() * 0.6, 0.25, c.slamRadius() * 0.6, 0.14);
            AABB area = getBoundingBox().inflate(c.slamRadius(), 1.8, c.slamRadius());
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, area, x -> isHostileTarget(this, x))) {
                e.hurt(damageSources().mobAttack(this), (float) c.slamDamage());
                Vec3 push = e.position().subtract(position()).normalize().scale(0.95);
                e.setDeltaMovement(push.x, 0.45, push.z);
                e.hurtMarked = true;
            }
        }
    }

    // -----------------------------------------------------------------------
    // 2. Tengu (天狗) — Aerial swoop + directional wind gust pushback
    // -----------------------------------------------------------------------
    static final class ShrineTenguEntity extends ShrineYokaiBase {
        private int gustCd = 55;
        private int swoopCd = 70;

        ShrineTenguEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, ShrineMobsRules.DATA.tengu().xp());
            this.moveControl = new FlyingMoveControl(this, 18, true);
        }

        @Override protected float shrineEyeHeight() {
            return ShrineMobsRules.DATA.tengu().eyeHeight();
        }

        @Override protected PathNavigation createNavigation(Level level) {
            var nav = new FlyingPathNavigation(this, level);
            nav.setCanOpenDoors(false);
            nav.setCanFloat(true);
            return nav;
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.tengu();
            return baseAttrs(c.hp(), c.armor(), c.speed(), c.followRange(), c.attackDamage(), c.knockbackResistance())
                    .add(Attributes.FLYING_SPEED, c.flySpeed()).build();
        }

        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
        @Override protected void checkFallDamage(double y, boolean onGround, BlockState s, BlockPos p) {}

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive()) return;
            var c = ShrineMobsRules.DATA.tengu();
            if (gustCd > 0) gustCd--;
            if (swoopCd > 0) swoopCd--;
            var t = getTarget();
            if (t == null || !t.isAlive()) return;

            double dSq = distanceToSqr(t);
            if (swoopCd <= 0 && dSq > 16.0 && dSq < 196.0) {
                Vec3 dir = t.position().add(0, 0.8, 0).subtract(position()).normalize();
                setDeltaMovement(dir.scale(1.15).add(0, 0.22, 0));
                hurtMarked = true;
                setAction(2, 18);
                level().playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 1.2f, 1.35f);
                swoopCd = c.swoopCooldownTicks();
            } else if (gustCd <= 0 && dSq < c.gustRange() * c.gustRange()) {
                fireGust(t, c);
                setAction(1, 16);
                gustCd = c.gustCooldownTicks();
            }
        }

        private void fireGust(LivingEntity t, ShrineMobsRules.Tengu c) {
            if (!(level() instanceof ServerLevel sl)) return;
            Vec3 origin = getEyePosition();
            Vec3 dir = t.getEyePosition().subtract(origin).normalize();
            sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1.4f, 0.8f);
            for (int i = 1; i <= 8; i++) {
                Vec3 pt = origin.add(dir.scale(i * 1.15));
                sl.sendParticles(WIND_GUST, pt.x, pt.y, pt.z, 4, 0.45, 0.35, 0.45, 0.08);
            }
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(c.gustRange(), 3.0, c.gustRange()),
                    x -> isHostileTarget(this, x))) {
                Vec3 to = e.getEyePosition().subtract(origin).normalize();
                if (to.dot(dir) > 0.65) {
                    e.hurt(damageSources().mobAttack(this), (float) c.gustDamage());
                    e.setDeltaMovement(dir.x * 1.25, 0.38, dir.z * 1.25);
                    e.hurtMarked = true;
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 3. Kappa (河童) — Waterside speed + water pull (引き寄せ)
    // -----------------------------------------------------------------------
    static final class ShrineKappaEntity extends ShrineYokaiBase {
        private int pullCd = 65;

        ShrineKappaEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, ShrineMobsRules.DATA.kappa().xp());
        }

        @Override protected float shrineEyeHeight() {
            return ShrineMobsRules.DATA.kappa().eyeHeight();
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.kappa();
            return baseAttrs(c.hp(), c.armor(), c.speed(), c.followRange(), c.attackDamage(), c.knockbackResistance()).build();
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive()) return;
            var c = ShrineMobsRules.DATA.kappa();
            if (isInWater()) {
                Vec3 v = getDeltaMovement();
                setDeltaMovement(v.x * Math.min(1.08, 1.0 + (c.waterSpeedBonus() - 1.0) * 0.15), v.y,
                        v.z * Math.min(1.08, 1.0 + (c.waterSpeedBonus() - 1.0) * 0.15));
            }
            if (pullCd > 0) pullCd--;
            var t = getTarget();
            if (t != null && t.isAlive() && pullCd <= 0) {
                double d = distanceTo(t);
                if (d >= 3.2 && d <= c.pullRange() && hasLineOfSight(t)) {
                    executeWaterPull(t, c);
                    setAction(1, 18);
                    pullCd = c.pullCooldownTicks();
                }
            }
        }

        private void executeWaterPull(LivingEntity t, ShrineMobsRules.Kappa c) {
            if (!(level() instanceof ServerLevel sl)) return;
            Vec3 from = t.position().add(0, 0.9, 0);
            Vec3 to = position().add(0, 0.9, 0);
            Vec3 dir = to.subtract(from).normalize();
            for (int i = 0; i <= 10; i++) {
                Vec3 pt = from.lerp(to, i / 10.0);
                sl.sendParticles(WATER_PULL, pt.x, pt.y, pt.z, 3, 0.25, 0.25, 0.25, 0.05);
                sl.sendParticles(ParticleTypes.SPLASH, pt.x, pt.y, pt.z, 2, 0.2, 0.2, 0.2, 0.04);
            }
            sl.playSound(null, blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 1.2f, 0.85f);
            t.hurt(damageSources().mobAttack(this), (float) c.pullDamage());
            t.setDeltaMovement(dir.x * c.pullStrength(), 0.32, dir.z * c.pullStrength());
            t.hurtMarked = true;
        }
    }

    // -----------------------------------------------------------------------
    // 4. Lantern Yokai (提灯お化け) — Floats & spits foxfire
    // -----------------------------------------------------------------------
    static final class ShrineLanternEntity extends ShrineYokaiBase {
        private int fireCd = 45;

        ShrineLanternEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, ShrineMobsRules.DATA.lantern().xp());
            this.moveControl = new FlyingMoveControl(this, 16, true);
        }

        @Override protected float shrineEyeHeight() {
            return ShrineMobsRules.DATA.lantern().eyeHeight();
        }

        @Override protected PathNavigation createNavigation(Level level) {
            var nav = new FlyingPathNavigation(this, level);
            nav.setCanFloat(true);
            return nav;
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.lantern();
            return baseAttrs(c.hp(), c.armor(), c.speed(), c.followRange(), c.attackDamage(), c.knockbackResistance())
                    .add(Attributes.FLYING_SPEED, c.flySpeed()).build();
        }

        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
        @Override protected void checkFallDamage(double y, boolean onGround, BlockState s, BlockPos p) {}

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive()) return;
            var c = ShrineMobsRules.DATA.lantern();
            if (fireCd > 0) fireCd--;
            var t = getTarget();
            if (t != null && t.isAlive() && fireCd <= 0 && distanceToSqr(t) <= 22.0 * 22.0 && hasLineOfSight(t)) {
                Vec3 dir = t.getEyePosition().subtract(getEyePosition()).normalize();
                ShrineFoxfireOrb orb = ShrineDungeon.FOXFIRE_ORB.get().create(level());
                if (orb != null) {
                    orb.launch(this, t, getEyePosition().add(dir.scale(0.6)), dir.scale(c.fireSpeed()),
                            (float) c.fireDamage(), false);
                    level().addFreshEntity(orb);
                }
                level().playSound(null, blockPosition(), ShrineDungeon.SFX_FOXFIRE.get(), SoundSource.HOSTILE, 0.9f, 1.15f);
                setAction(1, 14);
                fireCd = c.fireCooldownTicks();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 5. Umbrella Yokai (唐傘お化け) — Rapid hopping gap-closer
    // -----------------------------------------------------------------------
    static final class ShrineUmbrellaEntity extends ShrineYokaiBase {
        private int hopCd = 20;

        ShrineUmbrellaEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, ShrineMobsRules.DATA.umbrella().xp());
        }

        @Override protected float shrineEyeHeight() {
            return ShrineMobsRules.DATA.umbrella().eyeHeight();
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.umbrella();
            return baseAttrs(c.hp(), c.armor(), c.speed(), c.followRange(), c.attackDamage(), c.knockbackResistance()).build();
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive()) return;
            var c = ShrineMobsRules.DATA.umbrella();
            if (hopCd > 0) hopCd--;
            var t = getTarget();
            if (t != null && t.isAlive() && onGround() && hopCd <= 0 && distanceToSqr(t) > 2.2 && distanceToSqr(t) < 256.0) {
                Vec3 dir = t.position().subtract(position()).normalize();
                setDeltaMovement(dir.x * c.hopHorizontal(), c.hopVertical(), dir.z * c.hopHorizontal());
                hurtMarked = true;
                setAction(1, 14);
                level().playSound(null, blockPosition(), SoundEvents.RABBIT_JUMP, SoundSource.HOSTILE, 1.1f, 0.72f);
                hopCd = c.hopCooldownTicks();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 6. One-Eye Kid (一つ目小僧) — Small quick ambush dasher
    // -----------------------------------------------------------------------
    static final class ShrineOneEyeEntity extends ShrineYokaiBase {
        private int dashCd = 35;

        ShrineOneEyeEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, ShrineMobsRules.DATA.oneEye().xp());
        }

        @Override protected float shrineEyeHeight() {
            return ShrineMobsRules.DATA.oneEye().eyeHeight();
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.oneEye();
            return baseAttrs(c.hp(), c.armor(), c.speed(), c.followRange(), c.attackDamage(), c.knockbackResistance()).build();
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive()) return;
            var c = ShrineMobsRules.DATA.oneEye();
            if (dashCd > 0) dashCd--;
            var t = getTarget();
            if (t != null && t.isAlive() && dashCd <= 0 && distanceToSqr(t) > 4.0 && distanceToSqr(t) < 120.0) {
                Vec3 dir = t.position().subtract(position()).normalize();
                setDeltaMovement(dir.x * c.dashSpeed(), 0.22, dir.z * c.dashSpeed());
                hurtMarked = true;
                setAction(1, 12);
                dashCd = c.dashCooldownTicks();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 7. Nine-Tailed Fox Boss (九尾の狐) — Foxfire / Clones / Illusion / Tail AoE
    // -----------------------------------------------------------------------
    static class ShrineNineTailsEntity extends ShrineYokaiBase implements ShrineNineTailsMotion.FoxVisual {
        private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
        private int foxfireCd = 45;
        private int cloneCd = 130;
        private int illusionCd = 95;
        private int tailCd = 75;
        private final List<UUID> clones = new ArrayList<>();

        ShrineNineTailsEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, ShrineMobsRules.DATA.nineTails().xp());
        }

        @Override public int foxAction() { return actionId(); }
        @Override public int foxActionElapsed() { return Math.max(0, actionDuration() - actionTicks()); }
        @Override public int foxActionDuration() { return Math.max(1, actionDuration()); }
        @Override public boolean isSpectralFox() { return false; }
        @Override public float foxRenderScale() { return ShrineMobsRules.DATA.nineTails().scale(); }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            ShrineNineTailsMotion.register(this, controllers);
        }

        @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
            return animCache;
        }

        @Override protected float shrineEyeHeight() {
            return ShrineMobsRules.DATA.nineTails().eyeHeight();
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.nineTails();
            return baseAttrs(c.hp(), c.armor(), c.speed(), c.followRange(), c.attackDamage(), c.knockbackResistance()).build();
        }

        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }

        @Override public void die(DamageSource source) {
            super.die(source);
            if (level() instanceof ServerLevel sl) {
                for (UUID id : clones) {
                    Entity e = sl.getEntity(id);
                    if (e != null) e.discard();
                }
                clones.clear();
            }
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive()) return;
            var c = ShrineMobsRules.DATA.nineTails();
            if (foxfireCd > 0) foxfireCd--;
            if (cloneCd > 0) cloneCd--;
            if (illusionCd > 0) illusionCd--;
            if (tailCd > 0) tailCd--;

            var t = getTarget();
            if (t == null || !t.isAlive()) return;
            double d = distanceTo(t);

            if (tailCd <= 0 && d <= c.tailRadius() + 1.0) {
                castTailSweep(c);
                tailCd = c.tailCooldownTicks();
            } else if (cloneCd <= 0 && activeCloneCount() < c.cloneMax()) {
                castClones(t, c);
                cloneCd = c.cloneCooldownTicks();
            } else if (illusionCd <= 0 && d <= 22.0) {
                castIllusion(t, c);
                illusionCd = c.illusionCooldownTicks();
            } else if (foxfireCd <= 0 && d <= 30.0) {
                castFoxfire(t, c);
                foxfireCd = c.foxfireCooldownTicks();
            }
        }

        private int activeCloneCount() {
            if (!(level() instanceof ServerLevel sl)) return 0;
            clones.removeIf(id -> {
                Entity e = sl.getEntity(id);
                return e == null || !e.isAlive();
            });
            return clones.size();
        }

        private void castFoxfire(LivingEntity t, ShrineMobsRules.NineTails c) {
            if (!(level() instanceof ServerLevel sl)) return;
            setAction(1, 20);
            sl.playSound(null, blockPosition(), ShrineDungeon.SFX_FOXFIRE.get(), SoundSource.HOSTILE, 1.5f, 0.95f);
            Vec3 origin = getEyePosition().add(0, 0.8, 0);
            for (int i = 0; i < c.foxfireCount(); i++) {
                double ang = (i - (c.foxfireCount() - 1) * 0.5) * 0.38;
                Vec3 dir = t.getEyePosition().subtract(origin).normalize()
                        .yRot((float) ang).add(0, 0.14, 0).normalize();
                ShrineFoxfireOrb orb = ShrineDungeon.FOXFIRE_ORB.get().create(sl);
                if (orb != null) {
                    orb.launch(this, t, origin.add(dir.scale(1.1)), dir.scale(c.foxfireSpeed()),
                            (float) c.foxfireDamage(), false);
                    sl.addFreshEntity(orb);
                }
            }
        }

        private void castClones(LivingEntity t, ShrineMobsRules.NineTails c) {
            if (!(level() instanceof ServerLevel sl)) return;
            setAction(2, 24);
            sl.playSound(null, blockPosition(), ShrineDungeon.SFX_FOX_ROAR.get(), SoundSource.HOSTILE, 1.4f, 1.18f);
            int toSpawn = Math.min(2, c.cloneMax() - activeCloneCount());
            for (int i = 0; i < toSpawn; i++) {
                double a = (i == 0 ? 1 : -1) * Math.PI * 0.45 + getYRot() * Mth.DEG_TO_RAD;
                ShrineFoxCloneEntity clone = ShrineDungeon.FOX_CLONE.get().create(sl);
                if (clone != null) {
                    double sx = getX() + Math.cos(a) * 3.2;
                    double sz = getZ() + Math.sin(a) * 3.2;
                    clone.moveTo(sx, getY(), sz, getYRot(), 0f);
                    clone.setup(getUUID(), c.cloneLifeTicks());
                    clone.setTarget(t);
                    sl.addFreshEntity(clone);
                    clones.add(clone.getUUID());
                    sl.sendParticles(FOXFIRE, sx, getY() + 1.0, sz, 18, 0.7, 0.7, 0.7, 0.05);
                }
            }
        }

        private void castIllusion(LivingEntity t, ShrineMobsRules.NineTails c) {
            if (!(level() instanceof ServerLevel sl)) return;
            setAction(3, 22);
            Vec3 center = t.position();
            sl.playSound(null, t.blockPosition(), ShrineDungeon.SFX_SEAL_BREAK.get(), SoundSource.HOSTILE, 1.5f, 1.1f);
            for (ServerPlayer sp : sl.players()) {
                if (sp.distanceToSqr(center) <= 48.0 * 48.0) {
                    PlayerSync.startCircle(sp, new SigilStart(
                            "shrine_illusion_sigil", sl.getGameTime(), -1,
                            center.add(0, 0.2, 0), 0f, -90f, sl.random.nextLong()));
                }
            }
            sl.sendParticles(CRIMSON, center.x, center.y + 1.0, center.z, 24, c.illusionRadius() * 0.5, 0.8, c.illusionRadius() * 0.5, 0.08);
            AABB area = new AABB(center, center).inflate(c.illusionRadius(), 2.5, c.illusionRadius());
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, area, x -> isHostileTarget(this, x))) {
                e.hurt(damageSources().mobAttack(this), (float) c.illusionDamage());
                e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, c.illusionDurationTicks(), 0));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, c.illusionDurationTicks(), 1));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, c.illusionDurationTicks(), 0));
            }
        }

        private void castTailSweep(ShrineMobsRules.NineTails c) {
            if (!(level() instanceof ServerLevel sl)) return;
            setAction(4, 24);
            sl.playSound(null, blockPosition(), ShrineDungeon.SFX_TAIL_SWEEP.get(), SoundSource.HOSTILE, 1.7f, 0.95f);
            for (ServerPlayer sp : sl.players()) {
                if (sp.distanceToSqr(position()) <= 48.0 * 48.0) {
                    PlayerSync.startCircle(sp, new SigilStart(
                            "shrine_tail_sweep_sigil", sl.getGameTime(), getId(),
                            position().add(0, 0.35, 0), 0f, -90f, sl.random.nextLong()));
                }
            }
            sl.sendParticles(FOXFIRE, getX(), getY() + 0.8, getZ(), 32, c.tailRadius() * 0.55, 0.4, c.tailRadius() * 0.55, 0.14);
            AABB area = getBoundingBox().inflate(c.tailRadius(), 2.2, c.tailRadius());
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, area, x -> isHostileTarget(this, x))) {
                e.hurt(damageSources().mobAttack(this), (float) c.tailDamage());
                Vec3 push = e.position().subtract(position()).normalize().scale(c.tailKnockback());
                e.setDeltaMovement(push.x, 0.48, push.z);
                e.hurtMarked = true;
            }
        }
    }

    // -----------------------------------------------------------------------
    // Helper: Boss Spectral Clone (分身)
    // -----------------------------------------------------------------------
    static final class ShrineFoxCloneEntity extends ShrineYokaiBase implements ShrineNineTailsMotion.FoxVisual {
        private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
        private UUID bossId;
        private int lifeTicks = 240;

        ShrineFoxCloneEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, 0);
        }

        @Override public int foxAction() { return actionId(); }
        @Override public int foxActionElapsed() { return Math.max(0, actionDuration() - actionTicks()); }
        @Override public int foxActionDuration() { return Math.max(1, actionDuration()); }
        @Override public boolean isSpectralFox() { return true; }
        @Override public float foxRenderScale() { return 1.22f; }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            ShrineNineTailsMotion.register(this, controllers);
        }

        @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
            return animCache;
        }

        @Override protected float shrineEyeHeight() {
            return 1.25f;
        }

        void setup(UUID boss, int life) {
            this.bossId = boss;
            this.lifeTicks = life;
        }

        static AttributeSupplier attributes() {
            var c = ShrineMobsRules.DATA.nineTails();
            return baseAttrs(c.cloneHp(), 2.0, c.speed() * 1.12, 32.0, c.cloneDamage(), 0.2).build();
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide) {
                lifeTicks--;
                boolean bossAlive = bossId == null || (level() instanceof ServerLevel sl && sl.getEntity(bossId) instanceof LivingEntity b && b.isAlive());
                if (lifeTicks <= 0 || !bossAlive) {
                    if (level() instanceof ServerLevel sl) {
                        sl.sendParticles(FOXFIRE, getX(), getY() + 0.9, getZ(), 12, 0.5, 0.5, 0.5, 0.04);
                    }
                    discard();
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Helper: Glowing Foxfire Orb Projectile (狐火)
    // -----------------------------------------------------------------------
    static final class ShrineFoxfireOrb extends Entity {
        private UUID ownerId;
        private int targetId = -1;
        private float damage = 8.0f;
        private boolean friendly;
        private int life = 85;
        private PlayerData.Affinity affinity = PlayerData.Affinity.NATURE;

        ShrineFoxfireOrb(EntityType<?> type, Level level) {
            super(type, level);
            this.noPhysics = true;
        }

        void launch(LivingEntity owner, LivingEntity target, Vec3 pos, Vec3 vel, float damage, boolean friendly) {
            this.ownerId = owner.getUUID();
            this.targetId = target != null ? target.getId() : -1;
            this.damage = damage;
            this.friendly = friendly;
            setPos(pos.x, pos.y, pos.z);
            setDeltaMovement(vel);
        }

        @Override protected void defineSynchedData() {}
        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }

        @Override public void tick() {
            super.tick();
            life--;
            if (level().isClientSide) {
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 0, 0.02, 0);
                return;
            }
            if (life <= 0 || !(level() instanceof ServerLevel sl)) { discard(); return; }

            // Soft homing steering
            if (targetId >= 0 && sl.getEntity(targetId) instanceof LivingEntity target && target.isAlive()) {
                Vec3 want = target.getEyePosition().subtract(position()).normalize();
                Vec3 cur = getDeltaMovement();
                double spd = Math.max(0.55, cur.length());
                setDeltaMovement(cur.normalize().lerp(want, 0.14).normalize().scale(spd));
            }

            Vec3 next = position().add(getDeltaMovement());
            setPos(next.x, next.y, next.z);
            sl.sendParticles(FOXFIRE, getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.0);

            Entity owner = ownerId != null ? sl.getEntity(ownerId) : null;
            AABB hitBox = getBoundingBox().inflate(0.55);
            for (LivingEntity victim : sl.getEntitiesOfClass(LivingEntity.class, hitBox)) {
                if (!victim.isAlive() || victim == owner) continue;
                if (friendly && owner instanceof ServerPlayer sp) {
                    if (!FormBehaviors.validTarget(sp, victim)) continue;
                    float dmg = AffinityScaling.damage(sp, victim, affinity, damage);
                    victim.hurt(damageSources().indirectMagic(this, sp), dmg);
                } else {
                    if (!(victim instanceof Player) && !(victim instanceof FormSummon)) continue;
                    if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
                    victim.hurt(owner instanceof LivingEntity le ? damageSources().mobAttack(le) : damageSources().magic(), damage);
                }
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 10, 0.35, 0.35, 0.35, 0.06);
                discard();
                return;
            }
        }
    }

    private ShrineEntities() {}
}
