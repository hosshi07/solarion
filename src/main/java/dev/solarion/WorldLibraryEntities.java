package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

import static dev.solarion.WorldLibraryRules.DATA;

/**
 * Three bespoke Lv. 35–38 World Library (世界の図書館) entities with natural dungeon spawning:
 *  - library_automaton (Lv.35): Melee vanguard with halberd slash, corridor thrust, and silence seal pillar.
 *  - library_weaver    (Lv.36): Floating caster with 3 satellite grimoires, rune volley, blink, and ink pulse.
 *  - library_astrolabe (Lv.38): Large armillary colossus with starlight beam, orbital barrage, and gravity pull.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID)
final class WorldLibraryEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);

    static final int ACT_NONE = 0;
    static final int ACT_SLASH = 1;
    static final int ACT_THRUST = 2;
    static final int ACT_SEAL = 3;
    static final int ACT_VOLLEY = 4;
    static final int ACT_BLINK = 5;
    static final int ACT_NOVA = 6;
    static final int ACT_BEAM = 7;
    static final int ACT_ORBIT_BARRAGE = 8;
    static final int ACT_GRAVITY = 9;

    static final RegistryObject<EntityType<LibraryAutomatonEntity>> AUTOMATON = ENTITIES.register("library_automaton",
            () -> EntityType.Builder.of(LibraryAutomatonEntity::new, MobCategory.MONSTER)
                    .sized(0.82f, 2.35f).clientTrackingRange(10)
                    .build("solarion:library_automaton"));

    static final RegistryObject<EntityType<LibraryWeaverEntity>> WEAVER = ENTITIES.register("library_weaver",
            () -> EntityType.Builder.of(LibraryWeaverEntity::new, MobCategory.MONSTER)
                    .sized(0.80f, 2.25f).clientTrackingRange(10)
                    .build("solarion:library_weaver"));

    static final RegistryObject<EntityType<LibraryAstrolabeEntity>> ASTROLABE = ENTITIES.register("library_astrolabe",
            () -> EntityType.Builder.of(LibraryAstrolabeEntity::new, MobCategory.MONSTER)
                    .sized(1.65f, 2.75f).clientTrackingRange(12).fireImmune()
                    .build("solarion:library_astrolabe"));

    static final RegistryObject<EntityType<LibraryArcaneOrbEntity>> ARCANE_ORB = ENTITIES.register("library_arcane_orb",
            () -> EntityType.Builder.<LibraryArcaneOrbEntity>of(LibraryArcaneOrbEntity::new, MobCategory.MISC)
                    .sized(0.45f, 0.45f).clientTrackingRange(10).updateInterval(1).noSave()
                    .build("solarion:library_arcane_orb"));

    static void register(IEventBus bus) {
        ITEMS.register("library_automaton_spawn_egg",
                () -> new ForgeSpawnEggItem(AUTOMATON, 0xE2D8C4, 0x74E6FF, new Item.Properties()));
        ITEMS.register("library_weaver_spawn_egg",
                () -> new ForgeSpawnEggItem(WEAVER, 0x2D3A66, 0xC58BFF, new Item.Properties()));
        ITEMS.register("library_astrolabe_spawn_egg",
                () -> new ForgeSpawnEggItem(ASTROLABE, 0xE2BC5E, 0x182147, new Item.Properties()));
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(WorldLibraryEntities::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        var auto = DATA.mobs().automaton();
        e.put(AUTOMATON.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, auto.hp())
                .add(Attributes.ARMOR, auto.armor())
                .add(Attributes.MOVEMENT_SPEED, auto.speed())
                .add(Attributes.ATTACK_DAMAGE, auto.attackDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, auto.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, DATA.mobs().spawner().activationRange()).build());

        var wv = DATA.mobs().weaver();
        e.put(WEAVER.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, wv.hp())
                .add(Attributes.ARMOR, wv.armor())
                .add(Attributes.MOVEMENT_SPEED, wv.speed())
                .add(Attributes.ATTACK_DAMAGE, wv.orbDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, wv.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, DATA.mobs().spawner().activationRange()).build());

        var ast = DATA.mobs().astrolabe();
        e.put(ASTROLABE.get(), Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, ast.hp())
                .add(Attributes.ARMOR, ast.armor())
                .add(Attributes.MOVEMENT_SPEED, ast.speed())
                .add(Attributes.ATTACK_DAMAGE, ast.beamDamage())
                .add(Attributes.KNOCKBACK_RESISTANCE, ast.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, DATA.mobs().spawner().activationRange() + 6.0).build());
    }

    static void broadcastSigil(ServerLevel level, String def, int anchorId, Vec3 pos, float yaw, float pitch) {
        long time = level.getGameTime();
        SigilStart pkt = new SigilStart(def, time, anchorId, pos, yaw, pitch, time ^ anchorId);
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(pos) <= 64.0 * 64.0) {
                PlayerSync.startCircle(sp, pkt);
            }
        }
    }

    // -----------------------------------------------------------------------
    // Shared Base Class (Synced Action State + Natural Mob Despawn Behavior)
    // -----------------------------------------------------------------------
    abstract static class LibraryMobBase extends Monster {
        private static final EntityDataAccessor<Integer> ACTION_ID =
                SynchedEntityData.defineId(LibraryMobBase.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICK =
                SynchedEntityData.defineId(LibraryMobBase.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(LibraryMobBase.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> BEAM_X =
                SynchedEntityData.defineId(LibraryMobBase.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> BEAM_Y =
                SynchedEntityData.defineId(LibraryMobBase.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> BEAM_Z =
                SynchedEntityData.defineId(LibraryMobBase.class, EntityDataSerializers.FLOAT);

        protected LibraryMobBase(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION_ID, ACT_NONE);
            entityData.define(ACTION_TICK, 0);
            entityData.define(ACTION_DURATION, 1);
            entityData.define(BEAM_X, 0f);
            entityData.define(BEAM_Y, 0f);
            entityData.define(BEAM_Z, 0f);
        }

        int actionId() { return entityData.get(ACTION_ID); }
        int actionTick() { return entityData.get(ACTION_TICK); }
        int actionDuration() { return Math.max(1, entityData.get(ACTION_DURATION)); }
        Vec3 beamTarget() { return new Vec3(entityData.get(BEAM_X), entityData.get(BEAM_Y), entityData.get(BEAM_Z)); }

        protected void startAction(int id, int duration) {
            entityData.set(ACTION_ID, id);
            entityData.set(ACTION_TICK, 0);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
        }

        protected void setBeamTarget(Vec3 pos) {
            entityData.set(BEAM_X, (float) pos.x);
            entityData.set(BEAM_Y, (float) pos.y);
            entityData.set(BEAM_Z, (float) pos.z);
        }

        protected void advanceAction() {
            int id = actionId();
            if (id == ACT_NONE) return;
            int next = actionTick() + 1;
            if (next >= actionDuration()) {
                entityData.set(ACTION_ID, ACT_NONE);
                entityData.set(ACTION_TICK, 0);
            } else {
                entityData.set(ACTION_TICK, next);
            }
        }

        @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) {
            return distanceToClosestPlayer > 68.0 * 68.0;
        }

        protected void registerCommonGoals() {
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
            goalSelector.addGoal(8, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        protected boolean isValidHostileTarget(LivingEntity target) {
            return target != null && target.isAlive() && !(target instanceof LibraryMobBase)
                    && (!(target instanceof Player p) || (!p.isCreative() && !p.isSpectator()));
        }

        protected void dealArcaneDamage(LivingEntity target, double amount) {
            if (!isValidHostileTarget(target)) return;
            DamageSource src = damageSources().indirectMagic(this, this);
            target.hurt(src, (float) amount);
        }
    }

    // -----------------------------------------------------------------------
    // 1. ARCANA AUTOMATON (Lv.35 — Melee Vanguard)
    // -----------------------------------------------------------------------
    static final class LibraryAutomatonEntity extends LibraryMobBase {
        private int thrustCd = 40;
        private int sealCd = 75;
        private Vec3 sealPos = null;
        private Vec3 thrustDir = Vec3.ZERO;

        LibraryAutomatonEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            this.xpReward = 145;
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.78));
            registerCommonGoals();
        }

        @Override public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit && !level().isClientSide && actionId() == ACT_NONE) {
                startAction(ACT_SLASH, 12);
                level().playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 0.9f, 1.25f);
            }
            return hit;
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            if (thrustCd > 0) thrustCd--;
            if (sealCd > 0) sealCd--;

            LivingEntity target = getTarget();
            int act = actionId();
            int t = actionTick();
            var cfg = DATA.mobs().automaton();

            if (act == ACT_THRUST) {
                getNavigation().stop();
                if (t == 10) {
                    setDeltaMovement(thrustDir.x * 1.15, 0.14, thrustDir.z * 1.15);
                    hurtMarked = true;
                    server.playSound(null, blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 1.0f, 0.95f);
                } else if (t >= 11 && t <= 16) {
                    for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.25, 0.4, 1.25))) {
                        if (isValidHostileTarget(hit)) {
                            dealArcaneDamage(hit, cfg.thrustDamage());
                            Vec3 kb = thrustDir.scale(0.65);
                            hit.push(kb.x, 0.22, kb.z);
                            startAction(ACT_SLASH, 8);
                            break;
                        }
                    }
                }
                advanceAction();
                return;
            }
            if (act == ACT_SEAL) {
                if (t == 16 && sealPos != null) {
                    double r = cfg.sealRadius();
                    server.sendParticles(ParticleTypes.END_ROD, sealPos.x, sealPos.y + 1.5, sealPos.z, 28, r * 0.35, 1.6, r * 0.35, 0.05);
                    server.sendParticles(new DustParticleOptions(new Vector3f(0.45f, 0.89f, 1.0f), 1.3f),
                            sealPos.x, sealPos.y + 0.6, sealPos.z, 22, r * 0.5, 0.4, r * 0.5, 0.04);
                    server.playSound(null, BlockPos.containing(sealPos), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.1f, 1.15f);
                    AABB area = new AABB(sealPos.x - r, sealPos.y - 1.0, sealPos.z - r, sealPos.x + r, sealPos.y + 3.6, sealPos.z + r);
                    for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, area)) {
                        if (isValidHostileTarget(hit)) {
                            dealArcaneDamage(hit, cfg.sealDamage());
                            hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                            hit.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 0));
                        }
                    }
                    sealPos = null;
                }
                advanceAction();
                return;
            }
            if (act != ACT_NONE) {
                advanceAction();
                return;
            }

            if (target != null && isValidHostileTarget(target) && hasLineOfSight(target)) {
                double d = distanceTo(target);
                if (sealCd <= 0 && d >= 4.0 && d <= 16.0) {
                    sealPos = target.position();
                    sealCd = cfg.sealCooldownTicks();
                    startAction(ACT_SEAL, 22);
                    broadcastSigil(server, "library_silence_sigil", getId(), sealPos.add(0, 0.12, 0), getYRot(), -90f);
                    server.playSound(null, blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.HOSTILE, 1.0f, 0.9f);
                } else if (thrustCd <= 0 && d >= 4.5 && d <= 11.0 && onGround()) {
                    Vec3 flat = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
                    thrustDir = flat.lengthSqr() > 1e-4 ? flat.normalize() : getLookAngle();
                    thrustCd = cfg.thrustCooldownTicks();
                    startAction(ACT_THRUST, 18);
                    server.playSound(null, blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.HOSTILE, 0.8f, 1.45f);
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 2. GRIMOIRE WEAVER (Lv.36 — Floating Ranged Caster)
    // -----------------------------------------------------------------------
    static final class LibraryWeaverEntity extends LibraryMobBase {
        private int volleyCd = 35;
        private int blinkCd = 70;
        private int novaCd = 95;
        private Vec3 volleyAim = Vec3.ZERO;

        LibraryWeaverEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            this.xpReward = 165;
            setNoGravity(true);
        }

        @Override protected void registerGoals() {
            registerCommonGoals();
        }

        @Override public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
            return false;
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            if (volleyCd > 0) volleyCd--;
            if (blinkCd > 0) blinkCd--;
            if (novaCd > 0) novaCd--;

            var cfg = DATA.mobs().weaver();
            LivingEntity target = getTarget();

            // Gentle floating bob above ground
            BlockPos below = blockPosition().below();
            double desiredY = below.getY() + 1.85;
            for (int i = 0; i < 6; i++) {
                BlockPos probe = blockPosition().below(i);
                if (!server.getBlockState(probe).isAir()) {
                    desiredY = probe.getY() + 2.35 + Math.sin(tickCount * 0.09) * 0.25;
                    break;
                }
            }
            double vy = Mth.clamp((desiredY - getY()) * 0.14, -0.25, 0.25);

            int act = actionId();
            int t = actionTick();
            if (act == ACT_VOLLEY) {
                if (target != null && isValidHostileTarget(target)) {
                    getLookControl().setLookAt(target, 30f, 30f);
                    volleyAim = target.getBoundingBox().getCenter();
                }
                if (t == 6 || t == 11 || t == 16) {
                    int idx = (t - 6) / 5;
                    Vec3 launch = getEyePosition().add(getLookAngle().scale(0.9));
                    Vec3 dir = volleyAim.subtract(launch);
                    if (dir.lengthSqr() < 1e-4) dir = getLookAngle();
                    dir = dir.normalize();
                    LibraryArcaneOrbEntity orb = new LibraryArcaneOrbEntity(server, this, cfg.orbDamage(), idx % 3);
                    orb.setPos(launch);
                    orb.setDeltaMovement(dir.scale(cfg.orbSpeed()));
                    server.addFreshEntity(orb);
                    server.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.95f, 1.1f + idx * 0.15f);
                }
                setDeltaMovement(getDeltaMovement().x * 0.85, vy, getDeltaMovement().z * 0.85);
                advanceAction();
                return;
            }
            if (act == ACT_NOVA) {
                if (t == 8) {
                    double r = cfg.novaRadius();
                    server.sendParticles(new DustParticleOptions(new Vector3f(0.77f, 0.55f, 1.0f), 1.35f),
                            getX(), getY() + 1.1, getZ(), 28, r * 0.45, 0.4, r * 0.45, 0.08);
                    server.playSound(null, blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 1.0f, 1.2f);
                    for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 1.8, r))) {
                        if (isValidHostileTarget(hit)) {
                            dealArcaneDamage(hit, cfg.novaDamage());
                            Vec3 kb = hit.position().subtract(position()).normalize().scale(0.75);
                            hit.push(kb.x, 0.25, kb.z);
                        }
                    }
                }
                setDeltaMovement(0, vy, 0);
                advanceAction();
                return;
            }
            if (act != ACT_NONE) {
                advanceAction();
            }

            if (target != null && isValidHostileTarget(target)) {
                getLookControl().setLookAt(target, 30f, 30f);
                double d = distanceTo(target);
                Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize();
                double speed = 0.06;
                if (d < cfg.preferredRange() - 2.5) {
                    setDeltaMovement(-to.x * speed, vy, -to.z * speed);
                } else if (d > cfg.preferredRange() + 3.0) {
                    setDeltaMovement(to.x * speed, vy, to.z * speed);
                } else {
                    // Slow orbital strafe
                    double sgn = (getId() % 2 == 0) ? 1.0 : -1.0;
                    setDeltaMovement(-to.z * speed * sgn, vy, to.x * speed * sgn);
                }

                if (d < 4.5 && blinkCd <= 0 && tryBlink(server, target)) {
                    blinkCd = cfg.blinkCooldownTicks();
                    return;
                }
                if (d < 5.0 && novaCd <= 0) {
                    novaCd = 110;
                    startAction(ACT_NOVA, 14);
                    broadcastSigil(server, "library_weaver_sigil", getId(), position().add(0, 1.0, 0), getYRot(), 0f);
                    return;
                }
                if (volleyCd <= 0 && d <= 22.0 && hasLineOfSight(target)) {
                    volleyAim = target.getBoundingBox().getCenter();
                    volleyCd = cfg.volleyCooldownTicks();
                    startAction(ACT_VOLLEY, 20);
                    Vec3 front = getEyePosition().add(getLookAngle().scale(1.2));
                    broadcastSigil(server, "library_weaver_sigil", getId(), front, getYRot(), getXRot());
                }
            } else {
                setDeltaMovement(getDeltaMovement().x * 0.85, vy, getDeltaMovement().z * 0.85);
            }
        }

        private boolean tryBlink(ServerLevel server, LivingEntity target) {
            for (int i = 0; i < 12; i++) {
                double ang = random.nextDouble() * Math.PI * 2.0;
                double dist = 6.5 + random.nextDouble() * 3.5;
                BlockPos cand = BlockPos.containing(target.getX() + Math.cos(ang) * dist, getY(), target.getZ() + Math.sin(ang) * dist);
                if (!server.hasChunkAt(cand) || !DATA.isNear(cand.getX(), cand.getZ(), 0)) continue;
                if (server.isEmptyBlock(cand) && server.isEmptyBlock(cand.above())) {
                    server.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 1.0, getZ(), 24, 0.5, 0.8, 0.5, 0.25);
                    server.playSound(null, blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.HOSTILE, 1.1f, 1.35f);
                    teleportTo(cand.getX() + 0.5, cand.getY(), cand.getZ() + 0.5);
                    server.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.65f, 1.45f);
                    return true;
                }
            }
            return false;
        }
    }

    // -----------------------------------------------------------------------
    // 3. ASTRAL ASTROLABE (Lv.38 — Large Armillary Colossus)
    // -----------------------------------------------------------------------
    static final class LibraryAstrolabeEntity extends LibraryMobBase {
        private int beamCd = 55;
        private int barrageCd = 75;
        private int gravityCd = 115;
        private Vec3 lockedEnd = Vec3.ZERO;

        LibraryAstrolabeEntity(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            this.xpReward = 280;
            setNoGravity(true);
        }

        @Override protected void registerGoals() {
            registerCommonGoals();
        }

        @Override public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
            return false;
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            if (beamCd > 0) beamCd--;
            if (barrageCd > 0) barrageCd--;
            if (gravityCd > 0) gravityCd--;

            var cfg = DATA.mobs().astrolabe();
            LivingEntity target = getTarget();

            double desiredY = getY();
            for (int i = 0; i < 8; i++) {
                BlockPos probe = blockPosition().below(i);
                if (!server.getBlockState(probe).isAir()) {
                    desiredY = probe.getY() + 2.85 + Math.sin(tickCount * 0.055) * 0.28;
                    break;
                }
            }
            double vy = Mth.clamp((desiredY - getY()) * 0.12, -0.2, 0.2);

            int act = actionId();
            int t = actionTick();
            if (act == ACT_BEAM) {
                setDeltaMovement(0, vy * 0.4, 0);
                int wind = cfg.beamWindupTicks();
                if (t < wind) {
                    if (target != null && isValidHostileTarget(target) && t < wind - 8) {
                        getLookControl().setLookAt(target, 20f, 20f);
                        Vec3 from = position().add(0, 1.5, 0);
                        Vec3 dir = target.getBoundingBox().getCenter().subtract(from).normalize();
                        lockedEnd = clipBeam(server, from, from.add(dir.scale(cfg.beamRange())));
                        setBeamTarget(lockedEnd);
                    }
                } else if (t == wind) {
                    server.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.4f, 1.25f);
                } else if (t > wind && t % 3 == 0) {
                    // Damage entities intersected by the pillar-clipped starlight beam!
                    Vec3 from = position().add(0, 1.5, 0);
                    AABB box = new AABB(from, lockedEnd).inflate(0.95);
                    for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, box)) {
                        if (!isValidHostileTarget(hit)) continue;
                        if (hit.getBoundingBox().inflate(0.65).clip(from, lockedEnd).isPresent()) {
                            dealArcaneDamage(hit, cfg.beamDamage() * 0.35);
                        }
                    }
                }
                advanceAction();
                return;
            }
            if (act == ACT_ORBIT_BARRAGE) {
                setDeltaMovement(0, vy, 0);
                if (t == 6 || t == 11 || t == 16 || t == 21) {
                    int idx = (t - 6) / 5;
                    double ang = idx * (Math.PI * 0.5) + tickCount * 0.1;
                    Vec3 launch = position().add(Math.cos(ang) * 1.4, 1.6, Math.sin(ang) * 1.4);
                    Vec3 dir = target != null ? target.getBoundingBox().getCenter().subtract(launch).normalize()
                            : new Vec3(Math.cos(ang), -0.05, Math.sin(ang));
                    LibraryArcaneOrbEntity orb = new LibraryArcaneOrbEntity(server, this, cfg.orbDamage(), idx % 3);
                    orb.setPos(launch);
                    orb.setDeltaMovement(dir.scale(cfg.orbSpeed()));
                    server.addFreshEntity(orb);
                    server.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.0f, 1.1f + idx * 0.1f);
                }
                advanceAction();
                return;
            }
            if (act == ACT_GRAVITY) {
                setDeltaMovement(0, vy * 0.3, 0);
                double r = cfg.gravityRadius();
                if (t < 14) {
                    // Gentle inward pull telegraph
                    for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 3.0, r))) {
                        if (isValidHostileTarget(hit)) {
                            Vec3 pull = position().subtract(hit.position()).normalize().scale(0.085);
                            hit.push(pull.x, 0.01, pull.z);
                        }
                    }
                } else if (t == 14) {
                    server.playSound(null, blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.HOSTILE, 1.25f, 0.8f);
                    server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0, getZ(), 36, r * 0.4, 0.8, r * 0.4, 0.12);
                    for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 3.0, r))) {
                        if (isValidHostileTarget(hit)) {
                            dealArcaneDamage(hit, cfg.gravityDamage());
                            Vec3 kb = hit.position().subtract(position()).normalize().scale(1.1);
                            hit.push(kb.x, 0.32, kb.z);
                        }
                    }
                }
                advanceAction();
                return;
            }

            if (target != null && isValidHostileTarget(target)) {
                getLookControl().setLookAt(target, 20f, 20f);
                double d = distanceTo(target);
                Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize();
                if (d > 10.5) {
                    setDeltaMovement(to.x * 0.045, vy, to.z * 0.045);
                } else if (d < 5.5) {
                    setDeltaMovement(-to.x * 0.035, vy, -to.z * 0.035);
                } else {
                    setDeltaMovement(getDeltaMovement().x * 0.8, vy, getDeltaMovement().z * 0.8);
                }

                if (gravityCd <= 0 && d <= cfg.gravityRadius() + 1.0) {
                    gravityCd = cfg.gravityCooldownTicks();
                    startAction(ACT_GRAVITY, 24);
                    broadcastSigil(server, "library_gravity_sigil", getId(), position().add(0, 0.15, 0), 0f, -90f);
                    server.playSound(null, blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 1.1f, 0.7f);
                } else if (beamCd <= 0 && d <= cfg.beamRange() && hasLineOfSight(target)) {
                    beamCd = cfg.beamCooldownTicks();
                    Vec3 from = position().add(0, 1.5, 0);
                    Vec3 dir = target.getBoundingBox().getCenter().subtract(from).normalize();
                    lockedEnd = clipBeam(server, from, from.add(dir.scale(cfg.beamRange())));
                    setBeamTarget(lockedEnd);
                    startAction(ACT_BEAM, cfg.beamWindupTicks() + cfg.beamDurationTicks());
                    broadcastSigil(server, "library_astrolabe_beam_sigil", getId(), from.add(dir.scale(1.6)), getYRot(), getXRot());
                    server.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.2f, 0.85f);
                } else if (barrageCd <= 0 && d <= 20.0) {
                    barrageCd = cfg.barrageCooldownTicks();
                    startAction(ACT_ORBIT_BARRAGE, 24);
                }
            } else {
                setDeltaMovement(getDeltaMovement().x * 0.82, vy, getDeltaMovement().z * 0.82);
            }
        }

        private Vec3 clipBeam(ServerLevel server, Vec3 from, Vec3 to) {
            HitResult hit = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            return hit.getLocation();
        }
    }

    // -----------------------------------------------------------------------
    // Arcane Orb Projectile (used by Weaver & Astrolabe)
    // -----------------------------------------------------------------------
    static final class LibraryArcaneOrbEntity extends Entity {
        private static final EntityDataAccessor<Integer> COLOR =
                SynchedEntityData.defineId(LibraryArcaneOrbEntity.class, EntityDataSerializers.INT);
        private int ownerId = -1;
        private double damage = 10.0;
        private int life = 0;

        LibraryArcaneOrbEntity(EntityType<?> type, Level level) {
            super(type, level);
            noPhysics = true;
        }

        LibraryArcaneOrbEntity(Level level, LivingEntity owner, double damage, int colorVariant) {
            this(ARCANE_ORB.get(), level);
            this.ownerId = owner.getId();
            this.damage = damage;
            entityData.set(COLOR, colorVariant);
        }

        int colorVariant() { return entityData.get(COLOR); }

        @Override protected void defineSynchedData() {
            entityData.define(COLOR, 0);
        }

        @Override protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }

        @Override public void tick() {
            super.tick();
            life++;
            Vec3 vel = getDeltaMovement();
            Vec3 next = position().add(vel);
            if (!level().isClientSide && level() instanceof ServerLevel server) {
                if (life > 55) { discard(); return; }
                HitResult blk = server.clip(new ClipContext(position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                if (blk.getType() != HitResult.Type.MISS) {
                    server.sendParticles(ParticleTypes.END_ROD, blk.getLocation().x, blk.getLocation().y, blk.getLocation().z, 6, 0.15, 0.15, 0.15, 0.04);
                    discard();
                    return;
                }
                Entity owner = server.getEntity(ownerId);
                for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), next).inflate(0.55))) {
                    if (hit == owner || hit instanceof LibraryMobBase || !hit.isAlive()) continue;
                    if (hit instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
                    hit.hurt(damageSources().indirectMagic(this, owner != null ? owner : this), (float) damage);
                    server.sendParticles(ParticleTypes.ENCHANT, hit.getX(), hit.getY() + 1.0, hit.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
                    discard();
                    return;
                }
            } else {
                // Client trail sparks
                var col = switch (colorVariant()) {
                    case 1 -> new Vector3f(0.77f, 0.55f, 1.0f);
                    case 2 -> new Vector3f(0.96f, 0.84f, 0.48f);
                    default -> new Vector3f(0.45f, 0.89f, 1.0f);
                };
                level().addParticle(new DustParticleOptions(col, 0.72f), getX(), getY(), getZ(), 0, 0, 0);
            }
            setPos(next);
        }
    }

    // -----------------------------------------------------------------------
    // Natural-Mob-Style World Library Spawner (works inside brightly lit halls!)
    // -----------------------------------------------------------------------
    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel server)
                || server.dimension() != Level.OVERWORLD || server.getDifficulty() == Difficulty.PEACEFUL) return;
        var sp = DATA.mobs().spawner();
        if (server.getGameTime() % sp.intervalTicks() != 0) return;

        Set<BlockPos> visited = new HashSet<>();
        for (ServerPlayer player : server.players()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            if (!DATA.isNear(player.getX(), player.getZ(), 16.0)) continue;
            BlockPos c = DATA.center(player.getBlockX(), player.getBlockZ());
            if (!visited.add(c)) continue;

            AABB bounds = new AABB(
                    c.getX() - DATA.halfExtent(), DATA.minVaultY() - 2, c.getZ() - DATA.halfExtent(),
                    c.getX() + DATA.halfExtent(), DATA.maxY() + 2, c.getZ() + DATA.halfExtent());
            var existing = server.getEntitiesOfClass(LibraryMobBase.class, bounds);
            if (existing.size() >= sp.maxPerLibrary()) continue;
            long astrolabeCount = existing.stream().filter(e -> e instanceof LibraryAstrolabeEntity).count();

            int[] floorBands = {WorldLibraryLayout.Y_B1, WorldLibraryLayout.Y_1F, WorldLibraryLayout.Y_2F,
                    WorldLibraryLayout.Y_3F, WorldLibraryLayout.Y_4F};
            for (int attempt = 0; attempt < sp.attemptsPerTick(); attempt++) {
                int dx = server.random.nextInt(DATA.halfExtent() * 2 - 4) - (DATA.halfExtent() - 2);
                int dz = server.random.nextInt(DATA.halfExtent() * 2 - 4) - (DATA.halfExtent() - 2);
                int dy = floorBands[server.random.nextInt(floorBands.length)];
                BlockPos feet = c.offset(dx, dy + 1, dz);
                if (!server.hasChunkAt(feet)) continue;

                // Distance check vs players (natural mob spawn ring)
                boolean okDist = false;
                boolean tooClose = false;
                for (ServerPlayer p : server.players()) {
                    if (!p.isAlive() || p.isSpectator()) continue;
                    double d = Math.sqrt(feet.distToCenterSqr(p.position()));
                    if (d < sp.minPlayerDist()) { tooClose = true; break; }
                    if (d <= sp.maxPlayerDist()) okDist = true;
                }
                if (tooClose || !okDist) continue;

                BlockState floor = server.getBlockState(feet.below());
                if (!isLibraryFloor(floor)) continue;
                if (!server.isEmptyBlock(feet) || !server.isEmptyBlock(feet.above()) || !server.isEmptyBlock(feet.above(2))) continue;

                double roll = server.random.nextDouble();
                boolean canAst = astrolabeCount < sp.maxAstrolabe();
                LibraryMobBase mob;
                if (dy == WorldLibraryLayout.Y_B1 || dy == WorldLibraryLayout.Y_4F) {
                    mob = (canAst && roll < 0.45) ? ASTROLABE.get().create(server)
                            : (roll < 0.75 ? WEAVER.get().create(server) : AUTOMATON.get().create(server));
                } else if (dy == WorldLibraryLayout.Y_3F) {
                    mob = (canAst && roll < 0.20) ? ASTROLABE.get().create(server)
                            : (roll < 0.65 ? WEAVER.get().create(server) : AUTOMATON.get().create(server));
                } else {
                    mob = (canAst && roll < 0.06) ? ASTROLABE.get().create(server)
                            : (roll < 0.45 ? WEAVER.get().create(server) : AUTOMATON.get().create(server));
                }
                if (mob == null) continue;
                mob.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, server.random.nextFloat() * 360f, 0f);
                if (!server.noCollision(mob)) continue;
                mob.finalizeSpawn(server, server.getCurrentDifficultyAt(feet), MobSpawnType.NATURAL, null, null);
                server.addFreshEntity(mob);
                if (mob instanceof LibraryAstrolabeEntity) astrolabeCount++;
                break;
            }
        }
    }

    private static boolean isLibraryFloor(BlockState state) {
        return state.is(WorldLibraryBlocks.SLATE_TILE.get())
                || state.is(WorldLibraryBlocks.WALNUT_PLANKS.get())
                || state.is(WorldLibraryBlocks.RUNE_FLOOR_LAMP.get())
                || state.is(WorldLibraryBlocks.SIGIL_FLOOR.get())
                || state.is(WorldLibraryBlocks.CARPET_INDIGO.get())
                || state.is(WorldLibraryBlocks.IVORY_STONE.get());
    }
}
