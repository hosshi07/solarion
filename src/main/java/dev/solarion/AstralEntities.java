package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Enemy;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;

/** Three signature 3D entities inhabiting the Astral Cavern (星海の洞窟). */
final class AstralEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Solarion.ID);

    static final RegistryObject<SoundEvent> SFX_SUMMON = sound("tzitzimitl_summon");
    static final RegistryObject<SoundEvent> SFX_MANIFEST = sound("tzitzimitl_manifest");
    static final RegistryObject<SoundEvent> SFX_PLANET_FLARE = sound("tzitzimitl_planet_flare");
    static final RegistryObject<SoundEvent> SFX_PLANET_AOE = sound("tzitzimitl_planet_aoe");
    static final RegistryObject<SoundEvent> SFX_PLANET_BARRIER = sound("tzitzimitl_planet_barrier");
    static final RegistryObject<SoundEvent> SFX_SUPERNOVA = sound("tzitzimitl_supernova");

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(AstralCavern.id(name)));
    }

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

    static final RegistryObject<EntityType<TzitzimitlEntity>> TZITZIMITL = TYPES.register("tzitzimitl", () ->
            EntityType.Builder.of(TzitzimitlEntity::new, MobCategory.MONSTER)
                    .sized(AstralCavern.SETTINGS.mobs().tzitzimitl().width(),
                            AstralCavern.SETTINGS.mobs().tzitzimitl().height())
                    .fireImmune()
                    .build(AstralCavern.id("tzitzimitl").toString()));

    static final RegistryObject<EntityType<TzitzimitlSummonEntity>> TZITZIMITL_SUMMON = TYPES.register("tzitzimitl_summon", () ->
            EntityType.Builder.<TzitzimitlSummonEntity>of(TzitzimitlSummonEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .fireImmune()
                    .noSave()
                    .build(AstralCavern.id("tzitzimitl_summon").toString()));

    static final RegistryObject<EntityType<TzitzimitlSupernovaEntity>> TZITZIMITL_SUPERNOVA = TYPES.register("tzitzimitl_supernova", () ->
            EntityType.Builder.<TzitzimitlSupernovaEntity>of(TzitzimitlSupernovaEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .fireImmune()
                    .noSave()
                    .build(AstralCavern.id("tzitzimitl_supernova").toString()));

    static void register(IEventBus bus) {
        ITEMS.register("starman_spawn_egg",
                () -> new ForgeSpawnEggItem(STARMAN, 0x0A0E24, 0x7FE3FF, new Item.Properties()));
        ITEMS.register("outer_fish_spawn_egg",
                () -> new ForgeSpawnEggItem(OUTER_FISH, 0x164E7C, 0x9CF5FF, new Item.Properties()));
        ITEMS.register("gitogremitok_spawn_egg",
                () -> new ForgeSpawnEggItem(GITOGREMITOK, 0x0E1B3A, 0x6AD4FF, new Item.Properties()));
        ITEMS.register("tzitzimitl_spawn_egg",
                () -> new ForgeSpawnEggItem(TZITZIMITL, 0x0C1028, 0xFFD470, new Item.Properties()));
        TYPES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(AstralEntities::attributes);
        bus.addListener(AstralEntities::spawns);
        MinecraftForge.EVENT_BUS.addListener(AstralEntities::onOrbBroken);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(STARMAN.get(), StarmanEntity.attributes());
        event.put(OUTER_FISH.get(), OuterFishEntity.attributes());
        event.put(GITOGREMITOK.get(), GitogremitokEntity.attributes());
        event.put(TZITZIMITL.get(), TzitzimitlEntity.attributes());
    }

    private static void onOrbBroken(BlockEvent.BreakEvent event) {
        if (!event.getState().is(AstralCavern.CELESTIAL_ORB_BLOCK.get())) return;
        if (!(event.getLevel() instanceof ServerLevel server)) return;
        Player breaker = event.getPlayer();
        if (breaker == null || breaker.isSpectator() || server.getDifficulty() == Difficulty.PEACEFUL) return;
        BlockPos pos = event.getPos();

        ritual(server,breaker,pos);
    }

    static boolean ritual(ServerLevel server, Player breaker, BlockPos pos) {
        // Prevent duplicate spawns if a ritual or Tzitzimitl is already active nearby
        AABB check = new AABB(pos).inflate(36.0);
        if (!server.getEntitiesOfClass(TzitzimitlEntity.class, check, Entity::isAlive).isEmpty()) return false;
        if (!server.getEntitiesOfClass(TzitzimitlSummonEntity.class, check, Entity::isAlive).isEmpty()) return false;

        var spec = AstralCavern.SETTINGS.mobs().tzitzimitl();
        Vec3 spawnPos = findRitualPosition(server, pos);
        TzitzimitlSummonEntity ritual = TZITZIMITL_SUMMON.get().create(server);
        if (ritual == null) return false;
        {
            ritual.setup(spec.summonTicks());
            ritual.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, 0f, 0f);
            if (!server.addFreshEntity(ritual)) return false;
            if (breaker instanceof ServerPlayer sp) {
                PlayerSync.startCircle(sp, new SigilStart(
                        "tzitzimitl_summon_sigil", server.getGameTime(), ritual.getId(),
                        spawnPos.add(0, 1.8, 0), 0f, -90f, server.random.nextLong()));
            }
        }
        server.playSound(null, pos, SFX_SUMMON.get(), SoundSource.HOSTILE, 1.8f, 1.0f);
        server.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.1f, 0.62f);
        for (ServerPlayer p : server.players()) {
            if (p.position().distanceToSqr(spawnPos) <= 40.0 * 40.0) {
                p.displayClientMessage(Component.translatable("message.solarion.tzitzimitl_awaken"), true);
            }
        }
        return true;
    }

    private static Vec3 findRitualPosition(ServerLevel server, BlockPos origin) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int r = 0; r <= 4; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                        BlockPos cand = origin.offset(dx, dy, dz);
                        if (hasClearance(server, cand)) {
                            return Vec3.atBottomCenterOf(cand);
                        }
                    }
                }
            }
        }
        return Vec3.atBottomCenterOf(origin);
    }

    private static boolean hasClearance(ServerLevel server, BlockPos base) {
        for (int y = 0; y < 4; y++) {
            if (!server.isEmptyBlock(base.above(y))) return false;
        }
        return true;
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

    // -----------------------------------------------------------------------
    // 4. TZITZIMITL SUMMON RITUAL — Eclipse Convergence Before Boss Arrival
    // -----------------------------------------------------------------------
    static final class TzitzimitlSummonEntity extends Entity {
        static final int AFTERMATH_TICKS = 16;

        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(TzitzimitlSummonEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DURATION =
                SynchedEntityData.defineId(TzitzimitlSummonEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Boolean> MANIFESTED =
                SynchedEntityData.defineId(TzitzimitlSummonEntity.class, EntityDataSerializers.BOOLEAN);

        private static final DustParticleOptions CYAN_DUST =
                new DustParticleOptions(new Vector3f(0.53f, 0.91f, 1.0f), 1.45f);
        private static final DustParticleOptions GOLD_DUST =
                new DustParticleOptions(new Vector3f(1.0f, 0.85f, 0.47f), 1.35f);
        private static final DustParticleOptions INDIGO_DUST =
                new DustParticleOptions(new Vector3f(0.24f, 0.28f, 0.78f), 1.5f);

        private boolean shakeTriggered;

        TzitzimitlSummonEntity(EntityType<? extends TzitzimitlSummonEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(int durationTicks) {
            entityData.set(AGE, 0);
            entityData.set(DURATION, Math.max(20, durationTicks));
            entityData.set(MANIFESTED, false);
        }

        int ageTicks() { return entityData.get(AGE); }
        int durationTicks() { return Math.max(1, entityData.get(DURATION)); }
        boolean manifested() { return entityData.get(MANIFESTED); }

        @Override protected void defineSynchedData() {
            entityData.define(AGE, 0);
            entityData.define(DURATION, 70);
            entityData.define(MANIFESTED, false);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return super.getBoundingBoxForCulling().inflate(14.0);
        }

        @Override public boolean isPickable() { return false; }

        @Override public boolean shouldRenderAtSqrDistance(double distSqr) {
            return distSqr < 140.0 * 140.0;
        }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                clientParticles();
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            int age = ageTicks() + 1;
            int dur = durationTicks();
            entityData.set(AGE, age);

            if (!manifested()) {
                if (age == 15 || age == 35 || age == 52) {
                    float pitch = 0.65f + (age / (float) dur) * 0.75f;
                    server.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                            SoundSource.HOSTILE, 1.5f, pitch);
                }
                if (age >= dur) {
                    entityData.set(MANIFESTED, true);
                    TzitzimitlEntity boss = TZITZIMITL.get().create(server);
                    if (boss != null) {
                        Player nearest = server.getNearestPlayer(getX(), getY(), getZ(), 42.0, false);
                        float yaw = 0f;
                        if (nearest != null) {
                            yaw = (float) Math.toDegrees(Math.atan2(nearest.getZ() - getZ(), nearest.getX() - getX())) - 90f;
                        }
                        boss.moveTo(getX(), getY(), getZ(), yaw, 0f);
                        boss.setPersistenceRequired();
                        server.addFreshEntity(boss);
                    }
                    double cy = getY() + 1.9;
                    server.sendParticles(AstralCavern.ASTRAL_STAR.get(), getX(), cy, getZ(), 70, 2.2, 2.4, 2.2, 0.22);
                    server.sendParticles(CYAN_DUST, getX(), cy, getZ(), 42, 2.0, 2.0, 2.0, 0.14);
                    server.sendParticles(GOLD_DUST, getX(), cy, getZ(), 32, 1.8, 1.8, 1.8, 0.14);
                    server.sendParticles(ParticleTypes.END_ROD, getX(), cy, getZ(), 34, 1.6, 2.0, 1.6, 0.18);
                    server.playSound(null, blockPosition(), SFX_MANIFEST.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
                    server.playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 0.9f, 0.68f);
                }
            } else if (age >= dur + AFTERMATH_TICKS) {
                discard();
            }
        }

        private void clientParticles() {
            int age = ageTicks();
            int dur = durationTicks();
            double cy = getY() + 1.9;
            if (!manifested()) {
                float p = Mth.clamp((float) age / dur, 0f, 1f);
                int count = 4 + (int) (p * 4);
                Vec3 center = new Vec3(getX(), cy, getZ());
                for (int i = 0; i < count; i++) {
                    double angle = random.nextDouble() * Math.PI * 2.0;
                    double rad = 6.0 + random.nextDouble() * 5.0;
                    double dy = (random.nextDouble() - 0.5) * 4.5;
                    double px = getX() + Math.cos(angle) * rad;
                    double py = cy + dy;
                    double pz = getZ() + Math.sin(angle) * rad;
                    // The dust starts up to eleven blocks away. Keep it on the ritual side of walls.
                    if (level().clip(new ClipContext(center, new Vec3(px, py, pz),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) continue;
                    double pull = 0.08 + p * 0.07;
                    double swirl = 0.085 + p * 0.04;
                    var pt = (i % 3 == 0) ? GOLD_DUST : (i % 2 == 0) ? CYAN_DUST : INDIGO_DUST;
                    level().addParticle(pt, px, py, pz,
                            -Math.cos(angle) * pull - Math.sin(angle) * swirl,
                            -dy * 0.06,
                            -Math.sin(angle) * pull + Math.cos(angle) * swirl);
                }
                if (age % 2 == 0) {
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(), getX(), getY() + random.nextDouble() * 4.2, getZ(), 0, 0.04, 0);
                }
            } else if (!shakeTriggered) {
                shakeTriggered = true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleStage3Client.triggerCameraShake(position(), 1.85f));
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}

        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }
    }

    // -----------------------------------------------------------------------
    // 5. TZITZIMITL — Orbiting Planet Skills & Heavy-Element Supernova Boss
    // -----------------------------------------------------------------------
    static final class TzitzimitlEntity extends Monster {
        static final int PLANET_AOE = 0;      // Crimson-Orange: radial shockwave
        static final int PLANET_BARRIER = 1;  // Emerald-Teal: polygonal barrier
        static final int PLANET_BUFF = 2;     // Golden-Amber: self empowerment
        static final int PLANET_VOLLEY = 3;   // Violet-Sapphire: slowing star volley

        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(TzitzimitlEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(TzitzimitlEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTIVE_PLANET =
                SynchedEntityData.defineId(TzitzimitlEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> PLANET_WINDUP =
                SynchedEntityData.defineId(TzitzimitlEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> BARRIER_HP =
                SynchedEntityData.defineId(TzitzimitlEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Integer> BUFF_TICKS =
                SynchedEntityData.defineId(TzitzimitlEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AOE_PULSE =
                SynchedEntityData.defineId(TzitzimitlEntity.class, EntityDataSerializers.INT);

        private int actionDuration = 1;
        private int meleeCooldown;
        private int boltCooldown;
        private int planetCooldown = 50;
        private int planetRotation;
        private int barrierRemaining;

        TzitzimitlEntity(EntityType<? extends TzitzimitlEntity> type, Level level) {
            super(type, level);
            xpReward = 450;
            setMaxUpStep(1.25f);
        }

        static AttributeSupplier attributes() {
            var s = AstralCavern.SETTINGS.mobs().tzitzimitl();
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, s.hp())
                    .add(Attributes.ATTACK_DAMAGE, s.damage())
                    .add(Attributes.ARMOR, s.armor())
                    .add(Attributes.KNOCKBACK_RESISTANCE, s.knockbackResistance())
                    .add(Attributes.MOVEMENT_SPEED, s.speed())
                    .add(Attributes.FOLLOW_RANGE, s.follow())
                    .build();
        }

        int action() { return entityData.get(ACTION); }
        int activePlanet() { return entityData.get(ACTIVE_PLANET); }
        int planetWindup() { return entityData.get(PLANET_WINDUP); }
        float barrierHp() { return entityData.get(BARRIER_HP); }
        int buffTicks() { return entityData.get(BUFF_TICKS); }
        int aoePulse() { return entityData.get(AOE_PULSE); }

        float actionProgress() {
            int t = entityData.get(ACTION_TICKS);
            return actionDuration <= 0 ? 0f : Mth.clamp(1f - (t / (float) actionDuration), 0f, 1f);
        }

        private void startAction(int act, int ticks) {
            actionDuration = Math.max(1, ticks);
            entityData.set(ACTION, act);
            entityData.set(ACTION_TICKS, ticks);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTIVE_PLANET, -1);
            entityData.define(PLANET_WINDUP, 0);
            entityData.define(BARRIER_HP, 0f);
            entityData.define(BUFF_TICKS, 0);
            entityData.define(AOE_PULSE, 0);
        }

        @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
            return AstralCavern.SETTINGS.mobs().tzitzimitl().eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.08, false));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
            return false;
        }

        @Override public boolean hurt(DamageSource source, float amount) {
            if (!level().isClientSide && amount > 0f && barrierHp() > 0f
                    && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                float cur = barrierHp();
                float absorbed = Math.min(cur, amount);
                float next = cur - absorbed;
                entityData.set(BARRIER_HP, next);
                if (level() instanceof ServerLevel server) {
                    if (next <= 0f) {
                        barrierRemaining = 0;
                        server.sendParticles(new DustParticleOptions(new Vector3f(0.35f, 0.95f, 0.86f), 1.35f),
                                getX(), getY() + 2.0, getZ(), 26, 1.1, 1.4, 1.1, 0.12);
                        server.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                                SoundSource.HOSTILE, 1.1f, 0.85f);
                    } else {
                        server.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT,
                                SoundSource.HOSTILE, 0.85f, 1.15f);
                    }
                }
                float remaining = amount - absorbed;
                return remaining > 0f ? super.hurt(source, remaining) : false;
            }
            return super.hurt(source, amount);
        }

        @Override public void die(DamageSource source) {
            super.die(source);
            if (!(level() instanceof ServerLevel server)) return;
            var spec = AstralCavern.SETTINGS.mobs().tzitzimitl();
            TzitzimitlSupernovaEntity nova = TZITZIMITL_SUPERNOVA.get().create(server);
            if (nova != null) {
                nova.setup(spec.supernovaTicks(), (float) spec.supernovaRadius(),
                        (float) spec.supernovaHealAmount(), (float) spec.supernovaMaxHeal(),
                        (float) spec.supernovaEnemyDamage(), (float) spec.supernovaBurstDamage());
                nova.moveTo(getX(), getY() + 1.8, getZ(), 0f, 0f);
                server.addFreshEntity(nova);
            }
            server.playSound(null, blockPosition(), SFX_SUPERNOVA.get(), SoundSource.HOSTILE, 2.4f, 1.0f);
        }

        @Override protected SoundEvent getAmbientSound() { return SoundEvents.BEACON_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.AMETHYST_BLOCK_HIT; }
        @Override protected SoundEvent getDeathSound() { return SFX_SUPERNOVA.get(); }
        @Override protected float getSoundVolume() { return 1.15f; }

        @Override public void aiStep() {
            super.aiStep();
            if (!onGround() && getDeltaMovement().y < -0.14) {
                setDeltaMovement(getDeltaMovement().multiply(1.0, 0.65, 1.0));
            }
            if (level().isClientSide) {
                if (tickCount % 4 == 0) {
                    double a = random.nextDouble() * Math.PI * 2.0;
                    double dist = 0.8 + random.nextDouble() * 0.9;
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(),
                            getX() + Math.cos(a) * dist,
                            getY() + 0.5 + random.nextDouble() * 3.1,
                            getZ() + Math.sin(a) * dist,
                            -Math.sin(a) * 0.02, 0.02, Math.cos(a) * 0.02);
                }
                return;
            }
            if (meleeCooldown > 0) meleeCooldown--;
            if (boltCooldown > 0) boltCooldown--;
            if (planetCooldown > 0) planetCooldown--;
            if (aoePulse() > 0) entityData.set(AOE_PULSE, aoePulse() - 1);
            if (buffTicks() > 0) entityData.set(BUFF_TICKS, buffTicks() - 1);
            if (barrierRemaining > 0 && --barrierRemaining == 0) {
                entityData.set(BARRIER_HP, 0f);
            }
            int ticks = entityData.get(ACTION_TICKS);
            if (ticks > 0) {
                entityData.set(ACTION_TICKS, ticks - 1);
                if (ticks - 1 == 0) entityData.set(ACTION, 0);
            }
            if (!(level() instanceof ServerLevel server)) return;
            var target = getTarget();
            var spec = AstralCavern.SETTINGS.mobs().tzitzimitl();

            // Active planet telegraph countdown -> execute skill
            int ap = activePlanet();
            if (ap >= 0) {
                int w = planetWindup() - 1;
                entityData.set(PLANET_WINDUP, Math.max(0, w));
                if (w <= 0) {
                    executePlanetSkill(server, ap, target, spec);
                    entityData.set(ACTIVE_PLANET, -1);
                    planetCooldown = spec.planetCooldownTicks();
                }
                return;
            }

            // Pick next orbiting planet skill when off cooldown
            if (target != null && target.isAlive() && planetCooldown <= 0) {
                int chosen;
                if (barrierHp() <= 0f && getHealth() < getMaxHealth() * 0.85f && planetRotation % 3 == 1) {
                    chosen = PLANET_BARRIER;
                } else if (buffTicks() <= 0 && planetRotation % 3 == 2) {
                    chosen = PLANET_BUFF;
                } else if (distanceTo(target) <= spec.aoeRadius() + 1.5 && planetRotation % 2 == 0) {
                    chosen = PLANET_AOE;
                } else {
                    chosen = planetRotation % 4;
                }
                planetRotation++;
                entityData.set(ACTIVE_PLANET, chosen);
                entityData.set(PLANET_WINDUP, spec.planetWindupTicks());
                startAction(2, spec.planetWindupTicks() + 10);
                float pitch = switch (chosen) {
                    case PLANET_AOE -> 0.86f;
                    case PLANET_BARRIER -> 1.12f;
                    case PLANET_BUFF -> 1.24f;
                    default -> 0.98f;
                };
                server.playSound(null, blockPosition(), SFX_PLANET_FLARE.get(), SoundSource.HOSTILE, 1.5f, pitch);
                return;
            }

            if (target != null && target.isAlive() && boltCooldown <= 0 && hasLineOfSight(target)) {
                double dist = distanceTo(target);
                if (dist >= 6.0 && dist <= spec.boltRange()) {
                    boltCooldown = spec.boltCooldownTicks();
                    startAction(2, 18);
                    float dmg = (float) (spec.boltDamage() * (buffTicks() > 0 ? spec.buffDamageMult() : 1.0));
                    fireStarBolt(server, target, dmg, false);
                }
            }
        }

        private void executePlanetSkill(ServerLevel server, int planet, LivingEntity target,
                                        AstralCavernRules.TzitzimitlSpec spec) {
            float mult = buffTicks() > 0 ? (float) spec.buffDamageMult() : 1.0f;
            switch (planet) {
                case PLANET_AOE -> {
                    entityData.set(AOE_PULSE, 16);
                    server.playSound(null, blockPosition(), SFX_PLANET_AOE.get(), SoundSource.HOSTILE, 1.9f, 1.0f);
                    double r = spec.aoeRadius();
                    var center = position().add(0, 1.2, 0);
                    server.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.42f, 0.20f), 1.5f),
                            center.x, center.y, center.z, 40, r * 0.45, 0.6, r * 0.45, 0.14);
                    server.sendParticles(AstralCavern.ASTRAL_STAR.get(),
                            center.x, center.y, center.z, 28, r * 0.4, 0.7, r * 0.4, 0.18);
                    var box = getBoundingBox().inflate(r, 3.0, r);
                    for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, box,
                            ent -> ent != this && ent.isAlive() && !ent.isSpectator()
                                    && ((ent instanceof Player p && !p.isCreative()) || DebugItems.hostile(this, ent)))) {
                        Vec3 diff = e.position().subtract(position());
                        if (diff.horizontalDistance() <= r) {
                            e.hurt(damageSources().indirectMagic(this, this), (float) (spec.aoeDamage() * mult));
                            Vec3 n = diff.multiply(1, 0, 1);
                            if (n.lengthSqr() > 1e-4) {
                                n = n.normalize();
                                e.push(n.x * 1.15, 0.42, n.z * 1.15);
                            }
                        }
                    }
                }
                case PLANET_BARRIER -> {
                    entityData.set(BARRIER_HP, (float) spec.barrierHp());
                    barrierRemaining = spec.barrierTicks();
                    server.playSound(null, blockPosition(), SFX_PLANET_BARRIER.get(), SoundSource.HOSTILE, 1.7f, 1.0f);
                    server.sendParticles(new DustParticleOptions(new Vector3f(0.35f, 0.95f, 0.86f), 1.4f),
                            getX(), getY() + 2.0, getZ(), 28, 1.1, 1.4, 1.1, 0.08);
                }
                case PLANET_BUFF -> {
                    entityData.set(BUFF_TICKS, spec.buffTicks());
                    addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, spec.buffTicks(), 0, false, false));
                    addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, spec.buffTicks(), 0, false, false));
                    server.playSound(null, blockPosition(), SFX_PLANET_FLARE.get(), SoundSource.HOSTILE, 1.8f, 1.25f);
                    server.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.88f, 0.40f), 1.45f),
                            getX(), getY() + 2.1, getZ(), 30, 1.2, 1.5, 1.2, 0.10);
                }
                default -> { // PLANET_VOLLEY
                    if (target != null && target.isAlive()) {
                        float dmg = (float) (spec.boltDamage() * mult);
                        for (int k = 0; k < 3; k++) {
                            fireStarBolt(server, target, dmg * 0.72f, true);
                        }
                        server.playSound(null, blockPosition(), SFX_PLANET_FLARE.get(), SoundSource.HOSTILE, 1.6f, 0.88f);
                    }
                }
            }
        }

        private void fireStarBolt(ServerLevel server, LivingEntity target, float dmg, boolean applySlow) {
            Vec3 from = getEyePosition().add(0, -0.35, 0);
            Vec3 to = target.getBoundingBox().getCenter();
            Vec3 dir = to.subtract(from).normalize();
            double dist = from.distanceTo(to);
            playSound(SFX_PLANET_FLARE.get(), 0.75f, applySlow ? 1.38f : 1.18f);
            for (double d = 1.0; d <= dist; d += 0.8) {
                Vec3 pt = from.add(dir.scale(d));
                server.sendParticles(AstralCavern.ASTRAL_STAR.get(), pt.x, pt.y, pt.z, 2, 0.14, 0.14, 0.14, 0.02);
                server.sendParticles(ParticleTypes.END_ROD, pt.x, pt.y, pt.z, 1, 0.08, 0.08, 0.08, 0.01);
            }
            target.hurt(damageSources().indirectMagic(this, this), dmg);
            if (applySlow) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0));
            }
            target.push(dir.x * 0.45, 0.22, dir.z * 0.45);
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (meleeCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                meleeCooldown = 22;
                startAction(1, 14);
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.25f, 0.82f);
                server.sendParticles(AstralCavern.ASTRAL_STAR.get(),
                        target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                        12, 0.5, 0.45, 0.5, 0.10);
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.push(push.x * 0.85, 0.30, push.z * 0.85);
                }
            }
            return hit;
        }
    }

    // -----------------------------------------------------------------------
    // 6. TZITZIMITL SUPERNOVA — Heavy-Element Death Sparkle (Heal Player + Hurt Enemies)
    // -----------------------------------------------------------------------
    static final class TzitzimitlSupernovaEntity extends Entity {
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(TzitzimitlSupernovaEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DURATION =
                SynchedEntityData.defineId(TzitzimitlSupernovaEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> RADIUS =
                SynchedEntityData.defineId(TzitzimitlSupernovaEntity.class, EntityDataSerializers.FLOAT);

        private static final DustParticleOptions GOLD_SPARK =
                new DustParticleOptions(new Vector3f(1.0f, 0.85f, 0.47f), 1.35f);
        private static final DustParticleOptions CYAN_SPARK =
                new DustParticleOptions(new Vector3f(0.49f, 0.91f, 1.0f), 1.25f);
        private static final DustParticleOptions PLATINUM_SPARK =
                new DustParticleOptions(new Vector3f(0.95f, 0.98f, 1.0f), 1.15f);
        private static final DustParticleOptions VIOLET_SPARK =
                new DustParticleOptions(new Vector3f(0.85f, 0.53f, 1.0f), 1.25f);

        private float healAmount = 2.0f;
        private float maxHeal = 8.0f;
        private float enemyDamage = 8.0f;
        private float burstDamage = 18.0f;
        private final java.util.Map<java.util.UUID, Float> healedByPlayer = new java.util.HashMap<>();
        private boolean shakeTriggered;

        TzitzimitlSupernovaEntity(EntityType<? extends TzitzimitlSupernovaEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(int durationTicks, float radius, float healAmount, float maxHeal,
                   float enemyDamage, float burstDamage) {
            this.healAmount = healAmount;
            this.maxHeal = maxHeal;
            this.enemyDamage = enemyDamage;
            this.burstDamage = burstDamage;
            entityData.set(AGE, 0);
            entityData.set(DURATION, Math.max(20, durationTicks));
            entityData.set(RADIUS, Math.max(2.0f, radius));
        }

        int ageTicks() { return entityData.get(AGE); }
        int durationTicks() { return Math.max(1, entityData.get(DURATION)); }
        float radius() { return entityData.get(RADIUS); }

        @Override protected void defineSynchedData() {
            entityData.define(AGE, 0);
            entityData.define(DURATION, 140);
            entityData.define(RADIUS, 6.0f);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return super.getBoundingBoxForCulling().inflate(14.0);
        }

        @Override public boolean isPickable() { return false; }

        @Override public boolean shouldRenderAtSqrDistance(double distSqr) {
            return distSqr < 140.0 * 140.0;
        }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                clientTick();
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            int age = ageTicks() + 1;
            entityData.set(AGE, age);
            float r = radius();
            AABB box = new AABB(position(), position()).inflate(r);

            if (age == 1 || age % 15 == 0) {
                float dmg = age == 1 ? burstDamage : enemyDamage;
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, box,
                        ent -> ent.isAlive() && (ent instanceof Enemy || ent instanceof Monster)
                                && !(ent instanceof TzitzimitlEntity)
                                && !(ent instanceof OwnableEntity pet && pet.getOwnerUUID() != null))) {
                    if (e.position().distanceToSqr(position()) <= r * r + 1.5) {
                        e.hurt(damageSources().magic(), dmg);
                        server.sendParticles(GOLD_SPARK, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(),
                                6, 0.35, 0.35, 0.35, 0.08);
                    }
                }
            }
            if (age % 20 == 0) {
                for (ServerPlayer p : server.getEntitiesOfClass(ServerPlayer.class, box,
                        pl -> pl.isAlive() && !pl.isSpectator())) {
                    if (p.position().distanceToSqr(position()) > r * r + 1.5) continue;
                    float used = healedByPlayer.getOrDefault(p.getUUID(), 0f);
                    if (used >= maxHeal || p.getHealth() >= p.getMaxHealth()) continue;
                    float grant = Math.min(healAmount, maxHeal - used);
                    p.heal(grant);
                    healedByPlayer.put(p.getUUID(), used + grant);
                    server.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.8, p.getZ(),
                            2, 0.3, 0.25, 0.3, 0.02);
                    server.sendParticles(AstralCavern.ASTRAL_STAR.get(), p.getX(), p.getY() + 1.1, p.getZ(),
                            6, 0.4, 0.5, 0.4, 0.06);
                    server.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                            SoundSource.PLAYERS, 0.45f, 1.45f);
                }
            }
            if (age >= durationTicks()) discard();
        }

        private void clientTick() {
            if (!shakeTriggered) {
                shakeTriggered = true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleStage3Client.triggerCameraShake(position(), 1.25f));
            }
            float p = Mth.clamp((float) ageTicks() / durationTicks(), 0f, 1f);
            float r = radius() * (0.45f + 0.65f * p);
            for (int i = 0; i < 6; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double e = (random.nextDouble() - 0.5) * Math.PI;
                double dist = random.nextDouble() * r;
                double px = getX() + Math.cos(a) * Math.cos(e) * dist;
                double py = getY() + Math.sin(e) * dist * 0.72;
                double pz = getZ() + Math.sin(a) * Math.cos(e) * dist;
                var pt = switch (i % 5) {
                    case 0 -> GOLD_SPARK;
                    case 1 -> CYAN_SPARK;
                    case 2 -> PLATINUM_SPARK;
                    case 3 -> VIOLET_SPARK;
                    default -> (random.nextBoolean() ? AstralCavern.ASTRAL_STAR.get() : ParticleTypes.END_ROD);
                };
                level().addParticle(pt, px, py, pz,
                        (random.nextDouble() - 0.5) * 0.05,
                        0.02 + random.nextDouble() * 0.04,
                        (random.nextDouble() - 0.5) * 0.05);
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}

        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }
    }
}
