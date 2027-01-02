package dev.solarion;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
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
 * The two decided Deep Sea surrounding enemies (no undecided proposal species added):
 *  - solarion:deep_sea_squid (Abyssal Violet Squid)
 *  - solarion:deep_sea_shark (Abyssal Violet Shark)
 * Does NOT register ocean-wide biome spawns and does NOT duplicate tide_pearl drops.
 */
final class DeepSeaEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);

    private static final DustParticleOptions VIOLET_INK =
            new DustParticleOptions(new Vector3f(0.45f, 0.16f, 0.68f), 1.35f);
    private static final DustParticleOptions CYAN_SPARK =
            new DustParticleOptions(new Vector3f(0.44f, 0.95f, 1.0f), 1.15f);

    static final RegistryObject<EntityType<DeepSeaSquidEntity>> DEEP_SEA_SQUID = ENTITIES.register("deep_sea_squid",
            () -> EntityType.Builder.of(DeepSeaSquidEntity::new, MobCategory.MONSTER)
                    .sized(DeepSeaMobRules.DATA.squid().width(), DeepSeaMobRules.DATA.squid().height())
                    .clientTrackingRange(10).build("solarion:deep_sea_squid"));

    static final RegistryObject<EntityType<DeepSeaSharkEntity>> DEEP_SEA_SHARK = ENTITIES.register("deep_sea_shark",
            () -> EntityType.Builder.of(DeepSeaSharkEntity::new, MobCategory.MONSTER)
                    .sized(DeepSeaMobRules.DATA.shark().width(), DeepSeaMobRules.DATA.shark().height())
                    .clientTrackingRange(12).build("solarion:deep_sea_shark"));

    static final RegistryObject<EntityType<DeepSeaAnglerEntity>> DEEP_SEA_ANGLER = ENTITIES.register("deep_sea_angler",
            () -> EntityType.Builder.of(DeepSeaAnglerEntity::new, MobCategory.MONSTER)
                    .sized(DeepSeaMobRules.DATA.angler().width(), DeepSeaMobRules.DATA.angler().height())
                    .clientTrackingRange(10).build("solarion:deep_sea_angler"));

    static final RegistryObject<EntityType<DeepSeaJellyfishEntity>> DEEP_SEA_JELLYFISH = ENTITIES.register("deep_sea_jellyfish",
            () -> EntityType.Builder.of(DeepSeaJellyfishEntity::new, MobCategory.MONSTER)
                    .sized(DeepSeaMobRules.DATA.jellyfish().width(), DeepSeaMobRules.DATA.jellyfish().height())
                    .clientTrackingRange(10).build("solarion:deep_sea_jellyfish"));

    static final RegistryObject<EntityType<DeepSeaIsopodEntity>> DEEP_SEA_ISOPOD = ENTITIES.register("deep_sea_isopod",
            () -> EntityType.Builder.of(DeepSeaIsopodEntity::new, MobCategory.MONSTER)
                    .sized(DeepSeaMobRules.DATA.isopod().width(), DeepSeaMobRules.DATA.isopod().height())
                    .clientTrackingRange(10).build("solarion:deep_sea_isopod"));

    static final RegistryObject<EntityType<DeepSeaWhaleEntity>> DEEP_SEA_WHALE = ENTITIES.register("deep_sea_whale",
            () -> EntityType.Builder.of(DeepSeaWhaleEntity::new, MobCategory.MONSTER)
                    .sized(DeepSeaWhaleRules.DATA.hitboxWidth(), DeepSeaWhaleRules.DATA.hitboxHeight())
                    .clientTrackingRange(16).build("solarion:deep_sea_whale"));

    static final RegistryObject<EntityType<DeepSeaInkBoltEntity>> DEEP_SEA_INK_BOLT = ENTITIES.register("deep_sea_ink_bolt",
            () -> EntityType.Builder.<DeepSeaInkBoltEntity>of(DeepSeaInkBoltEntity::new, MobCategory.MISC)
                    .sized(0.45f, 0.45f).clientTrackingRange(10).updateInterval(1).noSave()
                    .build("solarion:deep_sea_ink_bolt"));

    static final RegistryObject<EntityType<DeepSeaWhaleVfxEntity>> DEEP_SEA_WHALE_VFX = ENTITIES.register("deep_sea_whale_vfx",
            () -> EntityType.Builder.<DeepSeaWhaleVfxEntity>of(DeepSeaWhaleVfxEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("solarion:deep_sea_whale_vfx"));

    static final RegistryObject<EntityType<DeepSeaAbyssOrbEntity>> DEEP_SEA_ABYSS_ORB = ENTITIES.register("deep_sea_abyss_orb",
            () -> EntityType.Builder.<DeepSeaAbyssOrbEntity>of(DeepSeaAbyssOrbEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("solarion:deep_sea_abyss_orb"));

    static void register(IEventBus bus) {
        ITEMS.register("deep_sea_squid_spawn_egg",
                () -> new ForgeSpawnEggItem(DEEP_SEA_SQUID, 0x392864, 0x70F2FF, new Item.Properties()));
        ITEMS.register("deep_sea_shark_spawn_egg",
                () -> new ForgeSpawnEggItem(DEEP_SEA_SHARK, 0x231C42, 0xFF6CE8, new Item.Properties()));
        ITEMS.register("deep_sea_angler_spawn_egg",
                () -> new ForgeSpawnEggItem(DEEP_SEA_ANGLER, 0x29153F, 0xFFE77A, new Item.Properties()));
        ITEMS.register("deep_sea_jellyfish_spawn_egg",
                () -> new ForgeSpawnEggItem(DEEP_SEA_JELLYFISH, 0x733BA0, 0x70F2FF, new Item.Properties()));
        ITEMS.register("deep_sea_isopod_spawn_egg",
                () -> new ForgeSpawnEggItem(DEEP_SEA_ISOPOD, 0x4F466E, 0xCF73FF, new Item.Properties()));
        ITEMS.register("deep_sea_whale_spawn_egg",
                () -> new ForgeSpawnEggItem(DEEP_SEA_WHALE, 0x102454, 0x8A3FE0, new Item.Properties()));
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(DeepSeaEntities::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        var sq = DeepSeaMobRules.DATA.squid();
        event.put(DEEP_SEA_SQUID.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, sq.hp())
                .add(Attributes.ARMOR, sq.armor())
                .add(Attributes.MOVEMENT_SPEED, sq.swimSpeed())
                .add(Attributes.ATTACK_DAMAGE, sq.attackDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, sq.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, sq.followRange()).build());

        var sh = DeepSeaMobRules.DATA.shark();
        event.put(DEEP_SEA_SHARK.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, sh.hp())
                .add(Attributes.ARMOR, sh.armor())
                .add(Attributes.MOVEMENT_SPEED, sh.swimSpeed())
                .add(Attributes.ATTACK_DAMAGE, sh.attackDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, sh.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, sh.followRange()).build());

        var an = DeepSeaMobRules.DATA.angler();
        event.put(DEEP_SEA_ANGLER.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, an.hp())
                .add(Attributes.ARMOR, an.armor())
                .add(Attributes.MOVEMENT_SPEED, an.swimSpeed())
                .add(Attributes.ATTACK_DAMAGE, an.attackDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, an.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, an.followRange()).build());

        var jf = DeepSeaMobRules.DATA.jellyfish();
        event.put(DEEP_SEA_JELLYFISH.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, jf.hp())
                .add(Attributes.ARMOR, jf.armor())
                .add(Attributes.MOVEMENT_SPEED, jf.swimSpeed())
                .add(Attributes.ATTACK_DAMAGE, jf.attackDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, jf.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, jf.followRange()).build());

        var iso = DeepSeaMobRules.DATA.isopod();
        event.put(DEEP_SEA_ISOPOD.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, iso.hp())
                .add(Attributes.ARMOR, iso.armor())
                .add(Attributes.MOVEMENT_SPEED, iso.walkSpeed())
                .add(Attributes.ATTACK_DAMAGE, iso.attackDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, iso.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, iso.followRange()).build());

        event.put(DEEP_SEA_WHALE.get(), DeepSeaWhaleEntity.createAttributes().build());
    }

    // -----------------------------------------------------------------------
    // Shared Aquatic Base (3D Swim + Display-Only Action Sync + GeckoLib)
    // -----------------------------------------------------------------------
    abstract static class DeepSeaAquaticMob extends Monster implements GeoEntity {
        private static final EntityDataAccessor<Integer> ACTION_ID =
                SynchedEntityData.defineId(DeepSeaAquaticMob.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICK =
                SynchedEntityData.defineId(DeepSeaAquaticMob.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(DeepSeaAquaticMob.class, EntityDataSerializers.INT);

        private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

        protected DeepSeaAquaticMob(EntityType<? extends Monster> type, Level level, int xp) {
            super(type, level);
            this.xpReward = xp;
            this.moveControl = new AquaticMoveControl(this);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION_ID, 0);
            entityData.define(ACTION_TICK, 0);
            entityData.define(ACTION_DURATION, 0);
        }

        int actionId() { return entityData.get(ACTION_ID); }
        int actionTick() { return entityData.get(ACTION_TICK); }
        int actionDuration() { return Math.max(1, entityData.get(ACTION_DURATION)); }

        protected void startAction(int id, int duration) {
            entityData.set(ACTION_ID, id);
            entityData.set(ACTION_TICK, 0);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
        }

        @Override protected PathNavigation createNavigation(Level level) {
            return new WaterBoundPathNavigation(this, level);
        }

        @Override public MobType getMobType() { return MobType.WATER; }
        @Override public boolean canBreatheUnderwater() { return true; }
        @Override public boolean isPushedByFluid() { return false; }

        @Override public void travel(Vec3 travelVector) {
            if (isEffectiveAi() && isInWater()) {
                moveRelative(getSpeed(), travelVector);
                move(MoverType.SELF, getDeltaMovement());
                setDeltaMovement(getDeltaMovement().scale(0.88));
            } else {
                super.travel(travelVector);
            }
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide && actionId() > 0) {
                int next = actionTick() + 1;
                if (next >= actionDuration()) {
                    entityData.set(ACTION_ID, 0);
                    entityData.set(ACTION_TICK, 0);
                    entityData.set(ACTION_DURATION, 0);
                } else {
                    entityData.set(ACTION_TICK, next);
                }
            }
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(6, new RandomSwimGoal(this));
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
            goalSelector.addGoal(8, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
            return animCache;
        }
    }

    private static final class AquaticMoveControl extends MoveControl {
        private final DeepSeaAquaticMob mob;

        AquaticMoveControl(DeepSeaAquaticMob mob) {
            super(mob);
            this.mob = mob;
        }

        @Override public void tick() {
            if (mob.isInWater()) {
                mob.setDeltaMovement(mob.getDeltaMovement().add(0.0, 0.002, 0.0));
            }
            if (operation == Operation.MOVE_TO && !mob.getNavigation().isDone() && mob.isInWater()) {
                double dx = wantedX - mob.getX();
                double dy = wantedY - mob.getY();
                double dz = wantedZ - mob.getZ();
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dist < 0.1) {
                    mob.setZza(0.0f);
                    return;
                }
                float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
                mob.setYRot(rotlerp(mob.getYRot(), targetYaw, 20.0f));
                mob.yBodyRot = mob.getYRot();
                float speed = (float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
                mob.setSpeed(Mth.lerp(0.18f, mob.getSpeed(), speed));
                Vec3 vel = mob.getDeltaMovement();
                mob.setDeltaMovement(vel.add(dx / dist * 0.04, dy / dist * 0.05, dz / dist * 0.04));
            } else if (!mob.isInWater()) {
                super.tick();
            } else {
                mob.setSpeed(0.0f);
            }
        }
    }

    private static final class RandomSwimGoal extends Goal {
        private final DeepSeaAquaticMob mob;
        private double tx, ty, tz;
        private int timer;

        RandomSwimGoal(DeepSeaAquaticMob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override public boolean canUse() {
            return mob.isInWater() && mob.getTarget() == null && mob.getRandom().nextInt(30) == 0;
        }

        @Override public void start() {
            var rng = mob.getRandom();
            tx = mob.getX() + (rng.nextDouble() - 0.5) * 14.0;
            ty = mob.getY() + (rng.nextDouble() - 0.5) * 6.0;
            tz = mob.getZ() + (rng.nextDouble() - 0.5) * 14.0;
            timer = 60;
            mob.getMoveControl().setWantedPosition(tx, ty, tz, 0.85);
        }

        @Override public boolean canContinueToUse() {
            return timer-- > 0 && mob.isInWater() && mob.getTarget() == null;
        }
    }

    // -----------------------------------------------------------------------
    // 1. Abyssal Violet Squid (solarion:deep_sea_squid)
    // -----------------------------------------------------------------------
    static final class DeepSeaSquidEntity extends DeepSeaAquaticMob {
        private static final int ACT_INK = 1;
        private static final int ACT_LASH = 2;
        private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.deep_sea_squid.idle");
        private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.deep_sea_squid.swim");
        private static final RawAnimation INK = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_squid.attack_ink");
        private static final RawAnimation LASH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_squid.attack_lash");
        private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.deep_sea_squid.hurt");
        private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_squid.death");

        private int inkCd = 35;
        private int lashCd = 20;

        DeepSeaSquidEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, DeepSeaMobRules.DATA.squid().xp());
        }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new ActionSeekController<>(this, "squid", IDLE, SWIM, HURT, DEATH,
                    id -> id == ACT_INK ? INK : id == ACT_LASH ? LASH : null,
                    id -> id == ACT_INK ? 18.0 : id == ACT_LASH ? 16.0 : 0.0));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive() || isNoAi()) return;
            var cfg = DeepSeaMobRules.DATA.squid();
            if (inkCd > 0) inkCd--;
            if (lashCd > 0) lashCd--;

            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            double dist = distanceTo(target);
            getLookControl().setLookAt(target, 30.0f, 30.0f);

            // Steer to hold mid-range combat distance in water
            if (isInWater()) {
                if (dist > 10.0) {
                    getMoveControl().setWantedPosition(target.getX(), target.getY() + 1.0, target.getZ(), 1.05);
                } else if (dist < 4.5) {
                    Vec3 away = position().subtract(target.position()).normalize().scale(6.0);
                    getMoveControl().setWantedPosition(getX() + away.x, target.getY() + 1.5, getZ() + away.z, 1.0);
                }
            }

            if (actionId() > 0) return;

            if (lashCd <= 0 && dist <= cfg.lashRadius()) {
                startAction(ACT_LASH, 16);
                lashCd = cfg.lashCooldownTicks();
                if (level() instanceof ServerLevel sl) {
                    sl.playSound(null, blockPosition(), SoundEvents.SQUID_SQUIRT, SoundSource.HOSTILE, 1.1f, 0.72f);
                    sl.sendParticles(VIOLET_INK, getX(), getY() + 0.6, getZ(), 20, cfg.lashRadius() * 0.5, 0.5, cfg.lashRadius() * 0.5, 0.08);
                    AABB area = getBoundingBox().inflate(cfg.lashRadius(), 1.6, cfg.lashRadius());
                    for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, area, e -> DebugItems.combatTarget(this,e))) {
                        hit.hurt(damageSources().mobAttack(this), (float) cfg.lashDamage());
                    }
                }
            } else if (inkCd <= 0 && dist >= 4.0 && dist <= 18.0 && hasLineOfSight(target)) {
                startAction(ACT_INK, 18);
                inkCd = cfg.inkCooldownTicks();
                Vec3 origin = getEyePosition();
                Vec3 dir = target.getEyePosition().subtract(origin).normalize();
                DeepSeaInkBoltEntity bolt = DEEP_SEA_INK_BOLT.get().create(level());
                if (bolt != null) {
                    bolt.launch(this, origin.add(dir.scale(0.8)), dir.scale(cfg.inkSpeed()),
                            (float) cfg.inkDamage(), cfg.inkBlindTicks(), cfg.inkSlowTicks());
                    level().addFreshEntity(bolt);
                }
                level().playSound(null, blockPosition(), SoundEvents.SQUID_SQUIRT, SoundSource.HOSTILE, 1.2f, 0.9f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 2. Abyssal Violet Shark (solarion:deep_sea_shark)
    // -----------------------------------------------------------------------
    static final class DeepSeaSharkEntity extends DeepSeaAquaticMob {
        private static final int ACT_BITE = 1;
        private static final int ACT_RUSH = 2;
        private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.deep_sea_shark.idle");
        private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.deep_sea_shark.swim");
        private static final RawAnimation BITE = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_shark.attack_bite");
        private static final RawAnimation RUSH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_shark.attack_rush");
        private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.deep_sea_shark.hurt");
        private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_shark.death");

        private int biteCd = 20;
        private int rushCd = 55;
        private int rushWindup;
        private int rushActive;
        private Vec3 rushDir = Vec3.ZERO;

        DeepSeaSharkEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, DeepSeaMobRules.DATA.shark().xp());
        }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new ActionSeekController<>(this, "shark", IDLE, SWIM, HURT, DEATH,
                    id -> id == ACT_BITE ? BITE : id == ACT_RUSH ? RUSH : null,
                    id -> id == ACT_BITE ? 14.0 : id == ACT_RUSH ? 22.0 : 0.0));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive() || isNoAi()) return;
            var cfg = DeepSeaMobRules.DATA.shark();
            if (biteCd > 0) biteCd--;
            if (rushCd > 0) rushCd--;

            if (rushWindup > 0) {
                rushWindup--;
                if (level() instanceof ServerLevel sl && rushWindup % 3 == 0) {
                    sl.sendParticles(CYAN_SPARK, getX(), getY() + 0.6, getZ(), 5, 0.5, 0.35, 0.5, 0.05);
                }
                if (rushWindup == 0) {
                    rushActive = 10;
                    setDeltaMovement(rushDir.scale(cfg.rushSpeed()));
                    hurtMarked = true;
                    level().playSound(null, blockPosition(), SoundEvents.DOLPHIN_SPLASH, SoundSource.HOSTILE, 1.3f, 0.62f);
                }
                return;
            }
            if (rushActive > 0) {
                rushActive--;
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(VIOLET_INK, getX(), getY() + 0.5, getZ(), 4, 0.35, 0.25, 0.35, 0.04);
                    for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.65),
                            e -> DebugItems.combatTarget(this,e))) {
                        hit.hurt(damageSources().mobAttack(this), (float) cfg.rushDamage());
                        Vec3 push = rushDir.scale(0.85);
                        hit.setDeltaMovement(push.x, 0.3, push.z);
                        hit.hurtMarked = true;
                        rushActive = 0;
                        break;
                    }
                }
                return;
            }

            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            double dist = distanceTo(target);
            getLookControl().setLookAt(target, 35.0f, 35.0f);
            if (isInWater()) {
                getMoveControl().setWantedPosition(target.getX(), target.getY() + 0.4, target.getZ(), 1.15);
            }

            if (actionId() > 0) return;

            if (biteCd <= 0 && dist <= 3.35) {
                startAction(ACT_BITE, 14);
                biteCd = cfg.biteCooldownTicks();
                target.hurt(damageSources().mobAttack(this), (float) cfg.biteDamage());
                level().playSound(null, blockPosition(), SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 1.2f, 0.72f);
            } else if (rushCd <= 0 && isInWater() && dist >= 5.0 && dist <= cfg.rushRange() && hasLineOfSight(target)) {
                rushDir = target.getEyePosition().subtract(getEyePosition()).normalize();
                rushWindup = cfg.rushWindupTicks();
                rushCd = cfg.rushCooldownTicks();
                startAction(ACT_RUSH, cfg.rushWindupTicks() + 10);
                level().playSound(null, blockPosition(), SoundEvents.GUARDIAN_AMBIENT, SoundSource.HOSTILE, 1.0f, 0.6f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 3. Abyssal Anglerfish (solarion:deep_sea_angler) — Lure Pull + Chomp
    // -----------------------------------------------------------------------
    static final class DeepSeaAnglerEntity extends DeepSeaAquaticMob {
        private static final int ACT_LURE = 1;
        private static final int ACT_CHOMP = 2;
        private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.deep_sea_angler.idle");
        private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.deep_sea_angler.swim");
        private static final RawAnimation LURE = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_angler.attack_lure");
        private static final RawAnimation CHOMP = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_angler.attack_chomp");
        private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.deep_sea_angler.hurt");
        private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_angler.death");

        private int lureCd = 55;
        private int chompCd = 20;
        private int lureTicks;

        DeepSeaAnglerEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, DeepSeaMobRules.DATA.angler().xp());
        }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new ActionSeekController<>(this, "angler", IDLE, SWIM, HURT, DEATH,
                    id -> id == ACT_LURE ? LURE : id == ACT_CHOMP ? CHOMP : null,
                    id -> id == ACT_LURE ? 28.0 : id == ACT_CHOMP ? 16.0 : 0.0));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive() || isNoAi()) return;
            var cfg = DeepSeaMobRules.DATA.angler();
            if (lureCd > 0) lureCd--;
            if (chompCd > 0) chompCd--;

            if (lureTicks > 0) {
                lureTicks--;
                if (level() instanceof ServerLevel sl) {
                    Vec3 bulb = getEyePosition().add(getLookAngle().scale(0.95)).add(0.0, 0.55, 0.0);
                    if (lureTicks % 3 == 0) {
                        sl.sendParticles(CYAN_SPARK, bulb.x, bulb.y, bulb.z, 4, 0.35, 0.35, 0.35, 0.03);
                    }
                    AABB pullBox = getBoundingBox().inflate(cfg.lureRange(), 5.0, cfg.lureRange());
                    for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, pullBox,
                            pl -> DebugItems.combatTarget(this,pl) && pl.isInWater())) {
                        Vec3 pull = position().subtract(p.position());
                        double len = pull.length();
                        if (len > 2.2) {
                            Vec3 dir = pull.scale(1.0 / len).scale(cfg.lurePull() * 0.14);
                            p.setDeltaMovement(p.getDeltaMovement().add(dir));
                            p.hurtMarked = true;
                        }
                    }
                }
                return;
            }

            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            double dist = distanceTo(target);
            getLookControl().setLookAt(target, 28.0f, 28.0f);
            if (isInWater()) {
                getMoveControl().setWantedPosition(target.getX(), target.getY() + 0.5, target.getZ(), 1.0);
            }
            if (actionId() > 0) return;

            if (chompCd <= 0 && dist <= 2.75) {
                startAction(ACT_CHOMP, 16);
                chompCd = cfg.chompCooldownTicks();
                target.hurt(damageSources().mobAttack(this), (float) cfg.chompDamage());
                level().playSound(null, blockPosition(), SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 1.3f, 0.58f);
            } else if (lureCd <= 0 && isInWater() && dist >= 4.0 && dist <= cfg.lureRange() && hasLineOfSight(target)) {
                lureTicks = 22;
                lureCd = cfg.lureCooldownTicks();
                startAction(ACT_LURE, 28);
                level().playSound(null, blockPosition(), SoundEvents.GUARDIAN_AMBIENT, SoundSource.HOSTILE, 1.1f, 0.85f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 4. Abyssal Violet Jellyfish (solarion:deep_sea_jellyfish) — Radial Sting
    // -----------------------------------------------------------------------
    static final class DeepSeaJellyfishEntity extends DeepSeaAquaticMob {
        private static final int ACT_STING = 1;
        private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.deep_sea_jellyfish.idle");
        private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.deep_sea_jellyfish.swim");
        private static final RawAnimation STING = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_jellyfish.attack_sting");
        private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.deep_sea_jellyfish.hurt");
        private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_jellyfish.death");

        private int stingCd = 40;
        private int stingWindup;

        DeepSeaJellyfishEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, DeepSeaMobRules.DATA.jellyfish().xp());
        }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new ActionSeekController<>(this, "jellyfish", IDLE, SWIM, HURT, DEATH,
                    id -> id == ACT_STING ? STING : null,
                    id -> id == ACT_STING ? 24.0 : 0.0));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive() || isNoAi()) return;
            var cfg = DeepSeaMobRules.DATA.jellyfish();
            if (stingCd > 0) stingCd--;

            if (stingWindup > 0) {
                stingWindup--;
                if (level() instanceof ServerLevel sl) {
                    if (stingWindup % 3 == 0) {
                        sl.sendParticles(CYAN_SPARK, getX(), getY() + 0.9, getZ(), 6, 0.7, 0.6, 0.7, 0.04);
                    }
                    if (stingWindup == 0) {
                        double r = cfg.stingRadius();
                        for (int i = 0; i < 16; i++) {
                            double a = i * (Math.PI * 2.0 / 16.0);
                            sl.sendParticles(i % 2 == 0 ? VIOLET_INK : CYAN_SPARK,
                                    getX() + Math.cos(a) * r * 0.7, getY() + 0.7, getZ() + Math.sin(a) * r * 0.7,
                                    2, 0.25, 0.25, 0.25, 0.06);
                        }
                        sl.playSound(null, blockPosition(), SoundEvents.GUARDIAN_ATTACK, SoundSource.HOSTILE, 0.9f, 1.35f);
                        AABB area = getBoundingBox().inflate(r, 2.5, r);
                        for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, area,
                                e -> DebugItems.combatTarget(this,e))) {
                            hit.hurt(damageSources().indirectMagic(this, this), (float) cfg.stingDamage());
                            hit.addEffect(new MobEffectInstance(MobEffects.POISON, cfg.poisonTicks(), 0));
                        }
                    }
                }
                return;
            }

            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            double dist = distanceTo(target);
            if (isInWater()) {
                getMoveControl().setWantedPosition(target.getX(), target.getY() + 1.0, target.getZ(), 0.95);
            }
            if (actionId() > 0) return;

            if (stingCd <= 0 && dist <= cfg.stingRadius()) {
                stingWindup = cfg.stingWindupTicks();
                stingCd = cfg.stingCooldownTicks();
                startAction(ACT_STING, cfg.stingWindupTicks() + 12);
                level().playSound(null, blockPosition(), SoundEvents.SQUID_SQUIRT, SoundSource.HOSTILE, 0.8f, 1.3f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 5. Abyssal Giant Isopod (solarion:deep_sea_isopod) — Seafloor Tank
    // -----------------------------------------------------------------------
    static final class DeepSeaIsopodEntity extends DeepSeaAquaticMob {
        private static final int ACT_RAM = 1;
        private static final int ACT_CURL = 2;
        private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.deep_sea_isopod.idle");
        private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.deep_sea_isopod.walk");
        private static final RawAnimation RAM = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_isopod.attack_ram");
        private static final RawAnimation CURL = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_isopod.attack_curl");
        private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.deep_sea_isopod.hurt");
        private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.deep_sea_isopod.death");

        private int ramCd = 30;
        private int curlCd = 70;
        private int curlTicks;

        DeepSeaIsopodEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level, DeepSeaMobRules.DATA.isopod().xp());
            this.moveControl = new MoveControl(this);
        }

        @Override protected PathNavigation createNavigation(Level level) {
            return new GroundPathNavigation(this, level);
        }

        @Override public void travel(Vec3 travelVector) {
            // Walk firmly along the seafloor without floating into midwater
            if (isEffectiveAi() && isInWater()) {
                moveRelative(getSpeed() * 0.85f, travelVector);
                move(MoverType.SELF, getDeltaMovement());
                Vec3 v = getDeltaMovement();
                setDeltaMovement(v.x * 0.82, Math.min(v.y - 0.04, 0.08), v.z * 0.82);
            } else {
                super.travel(travelVector);
            }
        }

        @Override public boolean hurt(DamageSource source, float amount) {
            if (curlTicks > 0) {
                amount *= (float) DeepSeaMobRules.DATA.isopod().curlDamageScale();
            }
            return super.hurt(source, amount);
        }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new ActionSeekController<>(this, "isopod", IDLE, WALK, HURT, DEATH,
                    id -> id == ACT_RAM ? RAM : id == ACT_CURL ? CURL : null,
                    id -> id == ACT_RAM ? 18.0 : id == ACT_CURL ? 26.0 : 0.0));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isAlive() || isNoAi()) return;
            var cfg = DeepSeaMobRules.DATA.isopod();
            if (ramCd > 0) ramCd--;
            if (curlCd > 0) curlCd--;

            if (curlTicks > 0) {
                curlTicks--;
                getNavigation().stop();
                if (curlTicks == 0 && level() instanceof ServerLevel sl) {
                    double r = cfg.curlSlamRadius();
                    sl.playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.HOSTILE, 1.3f, 0.65f);
                    sl.sendParticles(VIOLET_INK, getX(), getY() + 0.35, getZ(), 24, r * 0.55, 0.3, r * 0.55, 0.12);
                    AABB area = getBoundingBox().inflate(r, 1.6, r);
                    for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, area,
                            e -> DebugItems.combatTarget(this,e))) {
                        hit.hurt(damageSources().mobAttack(this), (float) cfg.curlSlamDamage());
                        Vec3 push = hit.position().subtract(position()).normalize().scale(0.95);
                        hit.setDeltaMovement(push.x, 0.35, push.z);
                        hit.hurtMarked = true;
                    }
                }
                return;
            }

            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            double dist = distanceTo(target);
            getLookControl().setLookAt(target, 22.0f, 22.0f);
            getNavigation().moveTo(target, 1.0);
            if (actionId() > 0) return;

            if (curlCd <= 0 && dist <= cfg.curlSlamRadius()) {
                curlTicks = 20;
                curlCd = cfg.curlCooldownTicks();
                startAction(ACT_CURL, 26);
                level().playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.2f, 0.6f);
            } else if (ramCd <= 0 && dist <= 2.95) {
                startAction(ACT_RAM, 18);
                ramCd = cfg.ramCooldownTicks();
                target.hurt(damageSources().mobAttack(this), (float) cfg.ramDamage());
                Vec3 push = target.position().subtract(position()).normalize().scale(0.75);
                target.setDeltaMovement(push.x, 0.25, push.z);
                target.hurtMarked = true;
                level().playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.0f, 0.72f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 6. Squid Violet Ink Bolt Projectile (transient, noSave)
    // -----------------------------------------------------------------------
    static final class DeepSeaInkBoltEntity extends Entity {
        private UUID ownerId;
        private float damage = 9.0f;
        private int blindTicks = 50;
        private int slowTicks = 60;
        private int life = 70;

        DeepSeaInkBoltEntity(EntityType<?> type, Level level) {
            super(type, level);
            this.noPhysics = true;
        }

        void launch(LivingEntity owner, Vec3 pos, Vec3 vel, float damage, int blindTicks, int slowTicks) {
            this.ownerId = owner.getUUID();
            this.damage = damage;
            this.blindTicks = blindTicks;
            this.slowTicks = slowTicks;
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
            if (--life <= 0) { discard(); return; }
            if (level().isClientSide) {
                level().addParticle(VIOLET_INK, getX(), getY(), getZ(), 0, 0, 0);
                return;
            }
            if (!(level() instanceof ServerLevel sl)) return;
            Vec3 next = position().add(getDeltaMovement());
            if (!level().getBlockState(net.minecraft.core.BlockPos.containing(next)).isAir()
                    && !level().getBlockState(net.minecraft.core.BlockPos.containing(next)).liquid()) {
                sl.sendParticles(VIOLET_INK, getX(), getY(), getZ(), 10, 0.25, 0.25, 0.25, 0.05);
                discard();
                return;
            }
            setPos(next.x, next.y, next.z);
            sl.sendParticles(VIOLET_INK, getX(), getY(), getZ(), 1, 0.06, 0.06, 0.06, 0.0);

            Entity owner = ownerId != null ? sl.getEntity(ownerId) : null;
            for (LivingEntity hit : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.55))) {
                if (!hit.isAlive() || hit == owner) continue;
                if (!DebugItems.combatTarget(owner,hit)) continue;
                var p=hit;
                p.hurt(owner instanceof LivingEntity le ? damageSources().mobAttack(le) : damageSources().magic(), damage);
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindTicks, 0));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 0));
                sl.sendParticles(VIOLET_INK, getX(), getY(), getZ(), 14, 0.4, 0.4, 0.4, 0.08);
                discard();
                return;
            }
        }
    }

    // -----------------------------------------------------------------------
    // Shared GeckoLib Action Seeking Controller (death > action > hurt > swim/idle)
    // -----------------------------------------------------------------------
    private static final class ActionSeekController<T extends DeepSeaAquaticMob> extends AnimationController<T> {
        private final java.util.function.IntFunction<RawAnimation> clipFor;
        private final java.util.function.IntToDoubleFunction lenFor;
        private double seekTick = -1;
        private int activeAction;
        private int lastHurt;

        ActionSeekController(T mob, String name, RawAnimation idle, RawAnimation swim,
                             RawAnimation hurt, RawAnimation death,
                             java.util.function.IntFunction<RawAnimation> clipFor,
                             java.util.function.IntToDoubleFunction lenFor) {
            super(mob, name, 3, state -> {
                if (mob.isDeadOrDying()) return state.setAndContinue(death);
                var c = clipFor.apply(mob.actionId());
                if (c != null) return state.setAndContinue(c);
                if (mob.hurtTime > 0) return state.setAndContinue(hurt);
                return state.setAndContinue(state.isMoving() || mob.getDeltaMovement().horizontalDistanceSqr() > 0.002 ? swim : idle);
            });
            this.clipFor = clipFor;
            this.lenFor = lenFor;
        }

        @Override public void process(CoreGeoModel<T> model, AnimationState<T> state,
                                      Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots,
                                      double tick, boolean crashOnMissingBone) {
            var mob = state.getAnimatable();
            int act = mob.isDeadOrDying() ? 0 : mob.actionId();
            var c = clipFor.apply(act);
            if (c != null) {
                double len = lenFor.applyAsDouble(act);
                double frac = Math.max(0.0, Math.min(1.0, (mob.actionTick() + state.getPartialTick()) / mob.actionDuration()));
                seekTick = len * frac;
                if (activeAction != act) {
                    transitionLength(mob.actionTick() > 0 ? 0 : 2);
                    forceAnimationReset();
                    activeAction = act;
                }
            } else {
                seekTick = -1;
                activeAction = 0;
                if (mob.isDeadOrDying()) transitionLength(0);
                else if (mob.hurtTime > 0) {
                    if (mob.hurtTime > lastHurt) forceAnimationReset();
                    transitionLength(1);
                } else transitionLength(4);
            }
            lastHurt = mob.hurtTime;
            super.process(model, state, bones, snapshots, tick, crashOnMissingBone);
        }

        @Override protected double adjustTick(double tick) {
            double local = super.adjustTick(tick);
            return seekTick < 0 || justStartedTransition ? local : seekTick;
        }
    }

    private DeepSeaEntities() {}
}
