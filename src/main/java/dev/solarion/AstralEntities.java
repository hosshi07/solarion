package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Three signature 3D entities inhabiting the Astral Cavern (星海の洞窟). */
final class AstralEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);

    static final RegistryObject<EntityType<StarmanEntity>> STARMAN = TYPES.register("starman", () ->
            EntityType.Builder.of(StarmanEntity::new, MobCategory.MONSTER)
                    .sized(AstralCavern.SETTINGS.mobs().starman().width(),
                            AstralCavern.SETTINGS.mobs().starman().height())
                    .build(AstralCavern.id("starman").toString()));

    static final RegistryObject<EntityType<OuterFishEntity>> OUTER_FISH = TYPES.register("outer_fish", () ->
            EntityType.Builder.of(OuterFishEntity::new, MobCategory.AMBIENT)
                    .sized(AstralCavern.SETTINGS.mobs().outerFish().width(),
                            AstralCavern.SETTINGS.mobs().outerFish().height())
                    .build(AstralCavern.id("outer_fish").toString()));

    static final RegistryObject<EntityType<GitogremitokEntity>> GITOGREMITOK = TYPES.register("gitogremitok", () ->
            EntityType.Builder.of(GitogremitokEntity::new, MobCategory.MONSTER)
                    .sized(AstralCavern.SETTINGS.mobs().gitogremitok().width(),
                            AstralCavern.SETTINGS.mobs().gitogremitok().height())
                    .build(AstralCavern.id("gitogremitok").toString()));

    static void register(IEventBus bus) {
        ITEMS.register("starman_spawn_egg",
                () -> new ForgeSpawnEggItem(STARMAN, 0x0A0E24, 0x7FE3FF, new Item.Properties()));
        ITEMS.register("outer_fish_spawn_egg",
                () -> new ForgeSpawnEggItem(OUTER_FISH, 0x164E7C, 0x9CF5FF, new Item.Properties()));
        ITEMS.register("gitogremitok_spawn_egg",
                () -> new ForgeSpawnEggItem(GITOGREMITOK, 0x0E1B3A, 0x6AD4FF, new Item.Properties()));
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(AstralEntities::attributes);
        bus.addListener(AstralEntities::spawns);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(STARMAN.get(), StarmanEntity.attributes());
        event.put(OUTER_FISH.get(), OuterFishEntity.attributes());
        event.put(GITOGREMITOK.get(), GitogremitokEntity.attributes());
    }

    private static void spawns(SpawnPlacementRegisterEvent event) {
        event.register(STARMAN.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, AstralEntities::canSpawnAstralMonster,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GITOGREMITOK.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, AstralEntities::canSpawnAstralMonster,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(OUTER_FISH.get(), SpawnPlacements.Type.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, AstralEntities::canSpawnOuterFish,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static boolean canSpawnAstralMonster(EntityType<? extends Monster> type, ServerLevelAccessor level,
                                                 MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        var scenery = AstralCavern.SETTINGS.scenery();
        if (pos.getY() < scenery.minY() || pos.getY() > scenery.maxY()) return false;
        if (!level.getBiome(pos).is(AstralCavern.BIOME)) return false;
        return level.getBlockState(pos.below()).isSolidRender(level, pos.below())
                && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above());
    }

    private static boolean canSpawnOuterFish(EntityType<OuterFishEntity> type, ServerLevelAccessor level,
                                             MobSpawnType reason, BlockPos pos, RandomSource random) {
        var scenery = AstralCavern.SETTINGS.scenery();
        if (pos.getY() < scenery.minY() + 1 || pos.getY() > scenery.maxY() - 1) return false;
        if (!level.getBiome(pos).is(AstralCavern.BIOME)) return false;
        return level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above());
    }

    // -----------------------------------------------------------------------
    // 1. STARMAN — Featureless cosmic nebula humanoid silhouette filled with stars
    // -----------------------------------------------------------------------
    static final class StarmanEntity extends Monster {
        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(StarmanEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(StarmanEntity.class, EntityDataSerializers.INT);

        private int strikeCooldown;

        StarmanEntity(EntityType<? extends StarmanEntity> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 22;
        }

        int action() { return entityData.get(ACTION); }
        float actionProgress() {
            int rem = entityData.get(ACTION_TICKS);
            return rem <= 0 ? 0f : Mth.clamp(1f - rem / 14f, 0f, 1f);
        }

        static AttributeSupplier attributes() {
            var s = AstralCavern.SETTINGS.mobs().starman();
            return createMonsterAttributes()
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
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return AstralCavern.SETTINGS.mobs().starman().eyeHeight();
        }

        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }

        @Override protected SoundEvent getHurtSound(DamageSource src) { return SoundEvents.AMETHYST_BLOCK_CHIME; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.AMETHYST_CLUSTER_BREAK; }

        @Override protected void registerGoals() {
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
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

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.42f) {
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(),
                            getX() + (random.nextDouble() - 0.5) * 0.75,
                            getY() + 0.25 + random.nextDouble() * 1.65,
                            getZ() + (random.nextDouble() - 0.5) * 0.75,
                            (random.nextDouble() - 0.5) * 0.015,
                            0.015 + random.nextDouble() * 0.02,
                            (random.nextDouble() - 0.5) * 0.015);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            if (strikeCooldown > 0) strikeCooldown--;

            // Smooth eerie hover ~0.35 blocks above floor
            double groundY = getY();
            var bp = blockPosition();
            for (int dy = 0; dy <= 5; dy++) {
                if (!server.isEmptyBlock(bp.below(dy))) {
                    groundY = bp.below(dy).getY() + 1.35 + Math.sin(tickCount * 0.07) * 0.18;
                    break;
                }
            }
            Vec3 move = new Vec3(0, Mth.clamp((groundY - getY()) * 0.12, -0.12, 0.12), 0);
            var target = getTarget();
            if (target != null && target.isAlive()) {
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                double dist = to.length();
                if (dist > 0.1) {
                    to = to.normalize();
                    double targetYaw = Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0;
                    float nextYaw = Mth.approachDegrees(getYRot(), (float) targetYaw, 20f);
                    setYRot(nextYaw);
                    yBodyRot = nextYaw;
                    setYHeadRot(nextYaw);
                    if (dist > 1.8) move = move.add(to.scale(0.14));
                }
                if (dist <= 2.35 && strikeCooldown <= 0 && hasLineOfSight(target)) {
                    strikeCooldown = 28;
                    entityData.set(ACTION, 1);
                    entityData.set(ACTION_TICKS, 14);
                    doHurtTarget(target);
                    server.sendParticles(AstralCavern.ASTRAL_STAR.get(),
                            target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                            14, 0.45, 0.45, 0.45, 0.08);
                    playSound(SoundEvents.AMETHYST_CLUSTER_HIT, 0.9f, 1.25f);
                }
            } else if (tickCount % 60 == 0) {
                double a = random.nextDouble() * Math.PI * 2;
                move = move.add(Math.cos(a) * 0.08, 0, Math.sin(a) * 0.08);
            }
            setDeltaMovement(getDeltaMovement().scale(0.76).add(move));
        }
    }

    // -----------------------------------------------------------------------
    // 2. OUTER FISH — Luminous medium floating fish swimming freely in 3D
    // -----------------------------------------------------------------------
    static final class OuterFishEntity extends PathfinderMob {
        private Vec3 waypoint;
        private int retargetTicks;
        private int fleeTicks;

        OuterFishEntity(EntityType<? extends OuterFishEntity> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 5;
        }

        static AttributeSupplier attributes() {
            var s = AstralCavern.SETTINGS.mobs().outerFish();
            return Mob.createMobAttributes()
                    .add(Attributes.MAX_HEALTH, s.hp())
                    .add(Attributes.MOVEMENT_SPEED, s.speed())
                    .add(Attributes.FOLLOW_RANGE, 20.0)
                    .build();
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return AstralCavern.SETTINGS.mobs().outerFish().eyeHeight();
        }

        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
        @Override protected SoundEvent getHurtSound(DamageSource src) { return SoundEvents.AMETHYST_BLOCK_CHIME; }

        @Override public boolean hurt(DamageSource source, float amount) {
            boolean hit = super.hurt(source, amount);
            if (hit && !level().isClientSide) {
                fleeTicks = 45;
                waypoint = null;
                retargetTicks = 0;
            }
            return hit;
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.25f) {
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(),
                            getX() + (random.nextDouble() - 0.5) * 0.5,
                            getY() + 0.25 + (random.nextDouble() - 0.5) * 0.35,
                            getZ() + (random.nextDouble() - 0.5) * 0.5,
                            0, 0.008, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            if (fleeTicks > 0) fleeTicks--;

            if (waypoint == null || --retargetTicks <= 0 || position().distanceToSqr(waypoint) < 2.25) {
                pickWaypoint(server);
            }
            Vec3 vel = getDeltaMovement();
            if (waypoint != null) {
                Vec3 dir = waypoint.subtract(position());
                if (dir.lengthSqr() > 1e-4) {
                    double spd = fleeTicks > 0 ? 0.24 : 0.11;
                    Vec3 desired = dir.normalize().scale(spd);
                    vel = vel.scale(0.84).add(desired.scale(0.16));
                    if (vel.lengthSqr() > 1e-5) {
                        double yaw = Math.toDegrees(Math.atan2(vel.z, vel.x)) - 90.0;
                        double pitch = -Math.toDegrees(Math.atan2(vel.y, Math.max(0.01, vel.horizontalDistance())));
                        float nextYaw = Mth.approachDegrees(getYRot(), (float) yaw, 14f);
                        float nextPitch = Mth.approachDegrees(getXRot(), (float) Mth.clamp(pitch, -42, 42), 10f);
                        setYRot(nextYaw);
                        yBodyRot = nextYaw;
                        setYHeadRot(nextYaw);
                        setXRot(nextPitch);
                    }
                }
            }
            setDeltaMovement(vel);
        }

        private void pickWaypoint(ServerLevel server) {
            retargetTicks = 60 + random.nextInt(80);
            var scenery = AstralCavern.SETTINGS.scenery();
            for (int i = 0; i < 12; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                double dist = 7.0 + random.nextDouble() * 11.0;
                double dy = (random.nextDouble() - 0.5) * 8.0;
                BlockPos cand = BlockPos.containing(getX() + Math.cos(a) * dist,
                        Mth.clamp(getY() + dy, scenery.minY() + 2, scenery.maxY() - 2),
                        getZ() + Math.sin(a) * dist);
                if (server.hasChunkAt(cand) && server.isEmptyBlock(cand) && server.isEmptyBlock(cand.above())) {
                    waypoint = Vec3.atCenterOf(cand);
                    return;
                }
            }
            waypoint = position().add(0, 1.5, 0);
        }
    }

    // -----------------------------------------------------------------------
    // 3. GITOGREMITOK — Towering navy & pale-blue-flame knight w/ cosmic greatsword
    // -----------------------------------------------------------------------
    static final class GitogremitokEntity extends Monster {
        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(GitogremitokEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(GitogremitokEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(GitogremitokEntity.class, EntityDataSerializers.INT);

        private int cleaveCooldown;
        private int waveCooldown = 60;
        private int waveWindup;
        private float waveYaw;

        GitogremitokEntity(EntityType<? extends GitogremitokEntity> type, Level level) {
            super(type, level);
            xpReward = 85;
        }

        int action() { return entityData.get(ACTION); }
        float actionProgress() {
            int dur = entityData.get(ACTION_DURATION);
            int rem = entityData.get(ACTION_TICKS);
            return (dur <= 0 || rem <= 0) ? 0f : Mth.clamp(1f - (float) rem / dur, 0f, 1f);
        }

        private void startAction(int act, int duration) {
            entityData.set(ACTION, act);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
            entityData.set(ACTION_TICKS, duration);
        }

        static AttributeSupplier attributes() {
            var s = AstralCavern.SETTINGS.mobs().gitogremitok();
            return createMonsterAttributes()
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
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTION_DURATION, 1);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return AstralCavern.SETTINGS.mobs().gitogremitok().eyeHeight();
        }

        @Override protected SoundEvent getHurtSound(DamageSource src) { return SoundEvents.IRON_GOLEM_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.72));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 22f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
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

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.40f) {
                    level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                            getX() + (random.nextDouble() - 0.5) * 1.35,
                            getY() + 1.8 + random.nextDouble() * 2.0,
                            getZ() + (random.nextDouble() - 0.5) * 1.35,
                            0, 0.032, 0);
                }
                if (random.nextFloat() < 0.28f) {
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(),
                            getX() + (random.nextDouble() - 0.5) * 1.55,
                            getY() + 0.8 + random.nextDouble() * 3.1,
                            getZ() + (random.nextDouble() - 0.5) * 1.55,
                            0, 0.02, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            var cfg = AstralCavern.SETTINGS.mobs().gitogremitok();
            if (cleaveCooldown > 0) cleaveCooldown--;
            if (waveCooldown > 0) waveCooldown--;

            if (waveWindup > 0) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.2, 1.0, 0.2));
                var t = getTarget();
                if (t != null && t.isAlive()) {
                    Vec3 d = t.position().subtract(position());
                    waveYaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90f;
                    setYRot(waveYaw);
                    yBodyRot = waveYaw;
                    setYHeadRot(waveYaw);
                }
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.6, getZ(), 6, 0.78, 0.65, 0.78, 0.04);
                if (--waveWindup == 0) {
                    fireCosmicWave(server, cfg.waveRange(), (float) cfg.waveDamage());
                }
                return;
            }

            var target = getTarget();
            if (target != null && target.isAlive()) {
                double dist = distanceTo(target);
                if (waveCooldown <= 0 && dist >= 4.0 && dist <= cfg.waveRange() && hasLineOfSight(target)) {
                    waveCooldown = cfg.waveCooldownTicks();
                    waveWindup = 10;
                    startAction(2, 22);
                    playSound(SoundEvents.SOUL_ESCAPE, 1.2f, 0.85f);
                }
            }
        }

        private void fireCosmicWave(ServerLevel server, double range, float damage) {
            double rad = Math.toRadians(waveYaw);
            Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
            Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
            Vec3 origin = position();
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.68f);
            playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.1f, 0.78f);

            for (double d = 1.4; d <= range; d += 0.9) {
                Vec3 pt = origin.add(fwd.scale(d)).add(0, 1.1, 0);
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pt.x, pt.y, pt.z, 5, 0.75, 0.35, 0.75, 0.04);
                server.sendParticles(AstralCavern.ASTRAL_STAR.get(), pt.x, pt.y, pt.z, 3, 0.85, 0.45, 0.85, 0.06);
            }

            var box = getBoundingBox().expandTowards(fwd.scale(range)).inflate(2.2, 2.0, 2.2);
            for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, box,
                    ent -> ent != this && ent.isAlive() && !ent.isSpectator()
                            && ((ent instanceof Player p && !p.isCreative()) || DebugItems.hostile(this, ent)))) {
                Vec3 delta = e.position().subtract(origin).multiply(1, 0, 1);
                double along = delta.dot(fwd);
                double lateral = Math.abs(delta.dot(right));
                if (along >= 0.0 && along <= range + 0.6 && lateral <= 1.85) {
                    e.hurt(damageSources().indirectMagic(this, this), damage);
                    e.push(fwd.x * 0.7, 0.32, fwd.z * 0.7);
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (cleaveCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                cleaveCooldown = 26;
                startAction(1, 16);
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.75f);
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                        12, 0.5, 0.4, 0.5, 0.07);
                server.sendParticles(AstralCavern.ASTRAL_STAR.get(),
                        target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                        8, 0.45, 0.4, 0.45, 0.08);
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.push(push.x * 0.85, 0.28, push.z * 0.85);
                }
            }
            return hit;
        }
    }
}
