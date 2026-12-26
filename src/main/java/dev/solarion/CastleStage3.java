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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Elisabeth's Castle Stage 3:
 * - Indestructible, right-click-only 9x11 3F Great Door with dramatic swinging opening sequence.
 * - Queen Elisabeth boss combat behaviors (Blood Orb, Crimson Mist Teleport + DoT mist hazard,
 *   Red Devil Ultimate spear with sequential upright crimson magic circles, giant spherical explosion,
 *   wider shockwave ring, camera shake, and bespoke Stable Audio SFX).
 */
@Mod.EventBusSubscriber(modid = Solarion.ID)
final class CastleStage3 {
    static final int DOOR_Z = 61;
    static final int DOOR_BASE_Y = 93;
    static final int DOOR_HALF_W = 4;

    private static final DustParticleOptions MIST_DUST =
            new DustParticleOptions(new Vector3f(0.72f, 0.04f, 0.14f), 2.1f);
    private static final DustParticleOptions CHARGE_DUST =
            new DustParticleOptions(new Vector3f(1.00f, 0.14f, 0.28f), 1.6f);

    private static final List<MistHazard> ACTIVE_MISTS = new ArrayList<>();

    private static final class MistHazard {
        final ResourceKey<Level> dimension;
        final UUID ownerId;
        final Vec3 center;
        final double radius;
        final float damage;
        final int intervalTicks;
        int remainingTicks;
        int age;

        MistHazard(ResourceKey<Level> dimension, UUID ownerId, Vec3 center,
                   double radius, float damage, int durationTicks, int intervalTicks) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.center = center;
            this.radius = radius;
            this.damage = damage;
            this.remainingTicks = durationTicks;
            this.intervalTicks = Math.max(2, intervalTicks);
        }
    }

    static void spawnMistHazard(ServerLevel level, LivingEntity owner, Vec3 center,
                                double radius, float damage, int durationTicks, int intervalTicks) {
        ACTIVE_MISTS.add(new MistHazard(level.dimension(), owner.getUUID(), center,
                radius, damage, durationTicks, intervalTicks));
        HereticVfxEntity.spawnCrimsonMist(level, center, (float) radius, durationTicks);
    }

    @SubscribeEvent public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE_MISTS.isEmpty()) return;
        var server = event.getServer();
        var it = ACTIVE_MISTS.iterator();
        while (it.hasNext()) {
            var h = it.next();
            var level = server.getLevel(h.dimension);
            if (level == null || h.remainingTicks <= 0) {
                it.remove();
                continue;
            }
            h.age++;
            h.remainingTicks--;
            if (h.age % 2 == 0) {
                for (int i = 0; i < 4; i++) {
                    double a = level.random.nextDouble() * Math.PI * 2;
                    double d = h.radius * Math.sqrt(level.random.nextDouble());
                    double px = h.center.x + Math.cos(a) * d;
                    double pz = h.center.z + Math.sin(a) * d;
                    double py = h.center.y + 0.25 + level.random.nextDouble() * 2.1;
                    level.sendParticles(MIST_DUST, px, py, pz, 1, 0.12, 0.08, 0.12, 0.01);
                    if (i == 0) {
                        level.sendParticles(HereticForest.CRIMSON_GLYPH.get(), px, py, pz, 1, 0.08, 0.08, 0.08, 0.02);
                    }
                }
            }
            if (h.age % h.intervalTicks == 0) {
                Entity ownerEnt = level.getEntity(h.ownerId);
                DamageSource src = ownerEnt instanceof LivingEntity lo
                        ? level.damageSources().indirectMagic(lo, lo)
                        : level.damageSources().magic();
                double rSq = h.radius * h.radius;
                var box = new AABB(
                        h.center.x - h.radius, h.center.y - 1.2, h.center.z - h.radius,
                        h.center.x + h.radius, h.center.y + 3.2, h.center.z + h.radius);
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> {
                    if (!e.isAlive() || e.getUUID().equals(h.ownerId)) return false;
                    if (DebugItems.hostile(ownerEnt,e)) return true;
                    if (e instanceof Player p) return !p.isSpectator() && !p.isCreative();
                    return e instanceof CastleMobEntities.SataratAlly;
                })) {
                    double dx = target.getX() - h.center.x;
                    double dz = target.getZ() - h.center.z;
                    double dy = Math.abs(target.getY() - h.center.y);
                    if (dx * dx + dz * dz <= rSq && dy <= 2.6) {
                        target.hurt(src, h.damage);
                        level.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                                target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                                5, 0.25, 0.3, 0.25, 0.04);
                    }
                }
            }
        }
    }

    @SubscribeEvent public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_MISTS.clear();
    }

    static int archTop(int x) {
        return 11 - Math.max(0, Math.abs(x) - 2);
    }

    static void clearArchToAir(ServerLevel level) {
        for (int x = -DOOR_HALF_W; x <= DOOR_HALF_W; x++) {
            int top = archTop(x);
            for (int dy = 0; dy < top; dy++) {
                var pos = new BlockPos(x, DOOR_BASE_Y + dy, DOOR_Z);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    /** Colossal 9x11 Gothic cathedral double door guarding the 3F Throne Room (Right-Click ONLY). */
    static final class CastleGreatDoor extends Entity {
        static final int STATE_CLOSED = 0;
        static final int STATE_OPENING = 1;
        static final int STATE_OPEN = 2;

        static final int SEAL_TICKS = 22;
        static final int BARRIER_CLEAR_TICK = 48;
        static final int SWING_END_TICK = 76;
        static final int OPEN_COMPLETE_TICK = 80;

        private static final EntityDataAccessor<Integer> STATE =
                SynchedEntityData.defineId(CastleGreatDoor.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ANIM_TICKS =
                SynchedEntityData.defineId(CastleGreatDoor.class, EntityDataSerializers.INT);

        private int prevAnimTicks;
        private boolean barriersVerified;

        CastleGreatDoor(EntityType<? extends CastleGreatDoor> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.setInvulnerable(true);
        }

        @Override protected void defineSynchedData() {
            this.entityData.define(STATE, STATE_CLOSED);
            this.entityData.define(ANIM_TICKS, 0);
        }

        int doorState() { return this.entityData.get(STATE); }
        int animTicks() { return this.entityData.get(ANIM_TICKS); }

        private float interpolatedTick(float partialTick) {
            int cur = animTicks();
            if (doorState() == STATE_OPEN) return OPEN_COMPLETE_TICK;
            if (doorState() == STATE_CLOSED) return 0f;
            return Mth.lerp(partialTick, prevAnimTicks, cur);
        }

        float openAngleDeg(float partialTick) {
            if (doorState() == STATE_OPEN) return 102f;
            if (doorState() == STATE_CLOSED) return 0f;
            float t = interpolatedTick(partialTick);
            if (t <= SEAL_TICKS) return 0f;
            float u = Mth.clamp((t - SEAL_TICKS) / (float) (SWING_END_TICK - SEAL_TICKS), 0f, 1f);
            float ease = u < 0.5f ? 4f * u * u * u : 1f - (float) Math.pow(-2f * u + 2f, 3) / 2f;
            return ease * 102f;
        }

        float sealGlow(float partialTick) {
            int st = doorState();
            if (st == STATE_OPEN) return 0.72f;
            if (st == STATE_CLOSED) {
                return 0.92f + 0.18f * Mth.sin((this.tickCount + partialTick) * 0.06f);
            }
            float t = interpolatedTick(partialTick);
            if (t < SEAL_TICKS) {
                float u = t / (float) SEAL_TICKS;
                return 1.0f + u * 1.4f;
            }
            float u = Mth.clamp((t - SEAL_TICKS) / (float) (OPEN_COMPLETE_TICK - SEAL_TICKS), 0f, 1f);
            return Mth.lerp(u, 2.2f, 0.75f);
        }

        float rumbleShake(float partialTick) {
            if (doorState() != STATE_OPENING) return 0f;
            float t = interpolatedTick(partialTick);
            if (t > SWING_END_TICK) return 0f;
            float env = t < SEAL_TICKS ? (t / SEAL_TICKS) : 1f - (t - SEAL_TICKS) / (SWING_END_TICK - SEAL_TICKS);
            return Mth.sin((t * 3.1f)) * 0.032f * env;
        }

        void placeBarriers(ServerLevel level) {
            var barrier = CastleBlocks.GREAT_DOOR_BARRIER.get().defaultBlockState();
            for (int x = -DOOR_HALF_W; x <= DOOR_HALF_W; x++) {
                int top = archTop(x);
                for (int dy = 0; dy < top; dy++) {
                    var pos = new BlockPos(x, DOOR_BASE_Y + dy, DOOR_Z);
                    var existing = level.getBlockState(pos);
                    if (existing.isAir() || existing.is(CastleBlocks.CRIMSON_VELVET_CARPET.get())
                            || existing.is(CastleBlocks.GREAT_DOOR_BARRIER.get())
                            || existing.is(Blocks.RED_CARPET)
                            || existing.is(CastleBlocks.OBSIDIAN_ASHLAR.get())
                            || existing.is(CastleBlocks.GILDED_OBSIDIAN_TRIM.get())) {
                        level.setBlock(pos, barrier, 3);
                    }
                }
            }
            barriersVerified = true;
        }

        void clearBarriers(ServerLevel level) {
            for (int x = -DOOR_HALF_W; x <= DOOR_HALF_W; x++) {
                int top = archTop(x);
                for (int dy = 0; dy < top; dy++) {
                    var pos = new BlockPos(x, DOOR_BASE_Y + dy, DOOR_Z);
                    if (level.getBlockState(pos).is(CastleBlocks.GREAT_DOOR_BARRIER.get())) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            for (int x = -2; x <= 2; x++) {
                var carpetPos = new BlockPos(x, DOOR_BASE_Y, DOOR_Z);
                if (level.isEmptyBlock(carpetPos)) {
                    level.setBlock(carpetPos, CastleBlocks.CRIMSON_VELVET_CARPET.get().defaultBlockState(), 3);
                }
            }
        }

        void triggerOpen(Player initiator) {
            if (!(level() instanceof ServerLevel sl) || doorState() != STATE_CLOSED) return;
            this.entityData.set(STATE, STATE_OPENING);
            this.entityData.set(ANIM_TICKS, 0);
            float vol = Math.max(1.2f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.4f);
            sl.playSound(null, getX(), getY() + 4.5, getZ(), SoundEvents.END_PORTAL_SPAWN,
                    SoundSource.BLOCKS, vol, 0.55f);
            sl.playSound(null, getX(), getY() + 3.0, getZ(), CastleMobs.sound("demon_slam"),
                    SoundSource.BLOCKS, vol, 0.55f);
            sl.playSound(null, getX(), getY() + 5.0, getZ(), HereticForest.sound("elder_vampire_sigil"),
                    SoundSource.BLOCKS, vol, 0.72f);
            for (int i = 0; i < 42; i++) {
                double py = getY() + 0.5 + sl.random.nextDouble() * 9.0;
                double px = getX() + (sl.random.nextDouble() - 0.5) * 1.2;
                sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), px, py, getZ() - 0.55,
                        1, 0.12, 0.08, 0.12, 0.04);
            }
        }

        void interactFromBlock(Player player) {
            if (!(level() instanceof ServerLevel sl)) return;
            int st = doorState();
            if (st == STATE_CLOSED) {
                triggerOpen(player);
            } else if (st == STATE_OPEN && player.isCreative() && player.isShiftKeyDown()) {
                this.entityData.set(STATE, STATE_CLOSED);
                this.entityData.set(ANIM_TICKS, 0);
                placeBarriers(sl);
                sl.playSound(null, getX(), getY() + 3.5, getZ(), SoundEvents.IRON_DOOR_CLOSE,
                        SoundSource.BLOCKS, 1.3f, 0.45f);
            }
        }

        @Override public InteractionResult interact(Player player, InteractionHand hand) {
            if (!level().isClientSide) {
                interactFromBlock(player);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override public void tick() {
            this.prevAnimTicks = this.animTicks();
            super.tick();
            if (!(level() instanceof ServerLevel sl)) return;

            int st = doorState();
            if (st == STATE_CLOSED) {
                if (!barriersVerified) {
                    placeBarriers(sl);
                }
                return;
            }

            if (st == STATE_OPENING) {
                int t = animTicks() + 1;
                this.entityData.set(ANIM_TICKS, t);

                if (t <= SEAL_TICKS) {
                    for (int i = 0; i < 6; i++) {
                        double py = getY() + 0.5 + sl.random.nextDouble() * 9.0;
                        double ox = (sl.random.nextDouble() - 0.5) * 0.6;
                        sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                                getX() + ox, py, getZ() - 0.55, 1, 0.05, 0.14, 0.05, 0.03);
                    }
                    if (t % 3 == 0) {
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                                getX() + (sl.random.nextDouble() - 0.5) * 0.5,
                                getY() + 4.8 + (sl.random.nextDouble() - 0.5) * 1.4,
                                getZ() - 0.6, 2, 0.18, 0.18, 0.08, 0.02);
                        sl.sendParticles(ParticleTypes.PORTAL,
                                getX(), getY() + 4.8, getZ() - 0.55, 6, 0.8, 2.2, 0.25, 0.18);
                    }
                }

                if (t == 22 || t == 36 || t == 50 || t == 64) {
                    float vol = Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.2f);
                    sl.playSound(null, getX(), getY() + 3.0, getZ(), SoundEvents.IRON_DOOR_OPEN,
                            SoundSource.BLOCKS, vol, 0.42f);
                    sl.playSound(null, getX(), getY() + 2.0, getZ(), SoundEvents.GRINDSTONE_USE,
                            SoundSource.BLOCKS, vol * 0.85f, 0.45f);
                }

                if (t > SEAL_TICKS && t <= SWING_END_TICK && t % 2 == 0) {
                    double rad = Math.toRadians(openAngleDeg(1f));
                    for (int side : new int[]{-1, 1}) {
                        double lx = getX() + side * 4.5 - side * Math.cos(rad) * (1.5 + sl.random.nextDouble() * 2.5);
                        double lz = getZ() + Math.sin(rad) * (1.5 + sl.random.nextDouble() * 2.5);
                        sl.sendParticles(ParticleTypes.LARGE_SMOKE, lx, getY() + 0.35 + sl.random.nextDouble() * 0.8, lz,
                                1, 0.15, 0.08, 0.15, 0.01);
                        if (t % 4 == 0) {
                            sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                                    lx, getY() + 1.5 + sl.random.nextDouble() * 6.5, lz,
                                    1, 0.2, 0.15, 0.2, 0.02);
                        }
                    }
                }

                if (t == BARRIER_CLEAR_TICK) {
                    clearBarriers(sl);
                }

                if (t == SWING_END_TICK) {
                    float vol = Math.max(1.2f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.3f);
                    sl.playSound(null, getX(), getY() + 3.0, getZ(), SoundEvents.ANVIL_LAND,
                            SoundSource.BLOCKS, vol * 0.8f, 0.48f);
                    sl.playSound(null, getX(), getY() + 6.0, getZ(), SoundEvents.BELL_RESONATE,
                            SoundSource.BLOCKS, vol, 0.55f);
                }

                if (t >= OPEN_COMPLETE_TICK) {
                    clearBarriers(sl);
                    this.entityData.set(STATE, STATE_OPEN);
                }
            }
        }

        @Override public boolean isInvulnerable() { return true; }
        @Override public boolean isInvulnerableTo(DamageSource source) { return true; }
        @Override public boolean hurt(DamageSource source, float amount) { return false; }
        @Override public boolean isPushable() { return false; }
        @Override public boolean isPickable() { return true; }
        @Override public boolean canBeCollidedWith() { return false; }
        @Override public boolean shouldRenderAtSqrDistance(double distanceSq) { return distanceSq < 128.0 * 128.0; }

        @Override public AABB getBoundingBoxForCulling() {
            return new AABB(getX() - 6.5, getY() - 0.5, getZ() - 2.0,
                    getX() + 6.5, getY() + 12.0, getZ() + 7.5);
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {
            int st = tag.getInt("state");
            this.entityData.set(STATE, st);
            this.entityData.set(ANIM_TICKS, tag.getInt("animTicks"));
            this.prevAnimTicks = this.animTicks();
            this.barriersVerified = false;
        }

        @Override protected void addAdditionalSaveData(CompoundTag tag) {
            tag.putInt("state", doorState());
            tag.putInt("animTicks", animTicks());
        }

        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }
    }

    /**
     * Queen Elisabeth — Blood Orb normal attack, Crimson Mist invulnerable teleport (with lingering DoT mist),
     * and Red Devil ultimate spear (charge + sequential upright red magic circles + giant sphere explosion
     * + wider circular shockwave + camera shake).
     */
    static final class Elisabeth extends Monster {
        static final int ACTION_IDLE = 0;
        static final int ACTION_BLOOD_ORB = 1;
        static final int ACTION_MIST_VANISH = 2;
        static final int ACTION_RED_DEVIL_CHARGE = 3;
        static final int ACTION_RED_DEVIL_THROW = 4;

        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(Elisabeth.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(Elisabeth.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(Elisabeth.class, EntityDataSerializers.INT);

        private int bloodOrbCd = 24;
        private int mistCd = 85;
        private int redDevilCd = 120;
        private Vec3 teleportDest;
        private Vec3 redDevilDir = new Vec3(0, 0, -1);
        private int gatesSpawned;
        private float maxGateDist;

        Elisabeth(EntityType<? extends Elisabeth> type, Level level) {
            super(type, level);
            this.xpReward = 0;
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION, ACTION_IDLE);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTION_DURATION, 1);
        }

        int action() { return entityData.get(ACTION); }
        int actionTicks() { return entityData.get(ACTION_TICKS); }
        int actionDuration() { return Math.max(1, entityData.get(ACTION_DURATION)); }
        float actionProgress() { return Mth.clamp(actionTicks() / (float) actionDuration(), 0f, 1f); }
        boolean isVanishedInMist() { return action() == ACTION_MIST_VANISH; }

        private void startAction(int act, int duration) {
            entityData.set(ACTION, act);
            entityData.set(ACTION_TICKS, 0);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
        }

        static AttributeSupplier.Builder attributesBuilder() {
            var s = CastleMobs.CFG.elisabeth();
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, s.hp())
                    .add(Attributes.ATTACK_DAMAGE, s.damage())
                    .add(Attributes.ARMOR, s.armor())
                    .add(Attributes.KNOCKBACK_RESISTANCE, s.knockbackResistance())
                    .add(Attributes.MOVEMENT_SPEED, s.speed())
                    .add(Attributes.FOLLOW_RANGE, s.follow());
        }

        static AttributeSupplier attributes() {
            return attributesBuilder().build();
        }

        @Override protected void registerGoals() {
            this.goalSelector.addGoal(0, new FloatGoal(this));
            this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 28.0f));
            this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
            this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
            this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                    e -> e instanceof Player p && !p.isCreative() && !p.isSpectator()
                            && (hasLineOfSight(p) || (level().dimension() == Castle.KEY && p.getZ() >= 62.0))));
        }

        @Override public boolean isInvulnerableTo(DamageSource source) {
            if (isVanishedInMist() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return true;
            }
            return super.isInvulnerableTo(source);
        }

        @Override public boolean hurt(DamageSource source, float amount) {
            if (isVanishedInMist() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return false;
            }
            return super.hurt(source, amount);
        }

        @Override public boolean isPickable() {
            return !isVanishedInMist() && super.isPickable();
        }

        @Override protected void customServerAiStep() {
            super.customServerAiStep();
            if (!(level() instanceof ServerLevel sl)) return;
            var cfg = CastleMobs.CFG.elisabeth();

            if (bloodOrbCd > 0) bloodOrbCd--;
            if (mistCd > 0) mistCd--;
            if (redDevilCd > 0) redDevilCd--;

            int curAction = action();
            if (curAction != ACTION_IDLE) {
                int t = actionTicks() + 1;
                entityData.set(ACTION_TICKS, t);
                getNavigation().stop();
                setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);

                var target = getTarget();
                if (curAction == ACTION_BLOOD_ORB) {
                    if (target != null && target.isAlive()) faceTarget(target);
                    if (t == 6 && target != null && target.isAlive()) {
                        fireBloodOrb(sl, target, cfg);
                    }
                    if (t >= actionDuration()) startAction(ACTION_IDLE, 1);
                } else if (curAction == ACTION_MIST_VANISH) {
                    if (t >= actionDuration()) {
                        finishMistTeleport(sl);
                        startAction(ACTION_IDLE, 1);
                    }
                } else if (curAction == ACTION_RED_DEVIL_CHARGE) {
                    handleRedDevilChargeTick(sl, target, t, cfg);
                } else if (curAction == ACTION_RED_DEVIL_THROW) {
                    if (t >= actionDuration()) startAction(ACTION_IDLE, 1);
                }
                return;
            }

            var target = getTarget();
            if (target == null || !target.isAlive()
                    || (target instanceof Player p && !DebugItems.hostile(this,p) && (p.isCreative() || p.isSpectator()))) {
                return;
            }
            faceTarget(target);
            double dist = distanceTo(target);
            boolean canSee = hasLineOfSight(target);

            if (redDevilCd <= 0 && canSee && dist >= 4.0 && dist <= cfg.redDevilRange() - 4.0) {
                beginRedDevil(sl, target, cfg);
                return;
            }
            if (mistCd <= 0 && (dist < 6.5 || random.nextFloat() < 0.22f)) {
                beginMistTeleport(sl, target, cfg);
                return;
            }
            if (bloodOrbCd <= 0 && canSee && dist <= cfg.bloodOrbRange()) {
                startAction(ACTION_BLOOD_ORB, 14);
                bloodOrbCd = cfg.bloodOrbCooldownTicks();
            }
        }

        private void faceTarget(LivingEntity target) {
            getLookControl().setLookAt(target, 30f, 30f);
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
            float nextYaw = Mth.approachDegrees(getYRot(), desiredYaw, 18.0f);
            setYRot(nextYaw);
            setYBodyRot(nextYaw);
            setYHeadRot(nextYaw);
        }

        private Vec3 handPos() {
            double rad = getYRot() * Mth.DEG_TO_RAD;
            Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad));
            Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
            return position().add(right.scale(0.58)).add(fwd.scale(0.45)).add(0, 1.95, 0);
        }

        private void fireBloodOrb(ServerLevel sl, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 start = handPos();
            Vec3 aim = target.getBoundingBox().getCenter().subtract(start);
            if (aim.lengthSqr() < 1e-4) aim = getLookAngle();
            aim = aim.normalize();
            CastleProjectile.fire(sl, this, CastleProjectile.KIND_BLOOD_ORB, 0,
                    start, aim, (float) cfg.bloodOrbDamage(), cfg.bloodOrbSpeed(),
                    Math.max(20, (int) Math.ceil(cfg.bloodOrbRange() / cfg.bloodOrbSpeed()) + 8),
                    0, false, cfg.bloodOrbRange(), 0.0);
            float vol = Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.15f);
            sl.playSound(null, start.x, start.y, start.z, CastleMobs.sound("elisabeth_blood_orb"),
                    SoundSource.HOSTILE, vol, 0.94f + sl.random.nextFloat() * 0.14f);
            sl.sendParticles(CHARGE_DUST, start.x, start.y, start.z, 10, 0.22, 0.22, 0.22, 0.05);
        }

        private void beginMistTeleport(ServerLevel sl, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 depart = position();
            teleportDest = pickSafeTeleportPos(sl, target, cfg);
            spawnMistHazard(sl, this, depart, cfg.mistHazardRadius(), (float) cfg.mistHazardDamage(),
                    cfg.mistHazardDurationTicks(), cfg.mistHazardIntervalTicks());
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, depart.x, depart.y + 1.2, depart.z,
                    22, 0.65, 0.85, 0.65, 0.03);
            sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), depart.x, depart.y + 1.3, depart.z,
                    24, 0.75, 0.95, 0.75, 0.07);
            float vol = Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
            sl.playSound(null, depart.x, depart.y + 1.2, depart.z, CastleMobs.sound("elisabeth_mist_vanish"),
                    SoundSource.HOSTILE, vol, 0.96f + sl.random.nextFloat() * 0.08f);
            mistCd = cfg.mistCooldownTicks();
            startAction(ACTION_MIST_VANISH, cfg.mistVanishTicks());
        }

        private void finishMistTeleport(ServerLevel sl) {
            Vec3 dest = teleportDest != null ? teleportDest : position();
            teleportTo(dest.x, dest.y, dest.z);
            teleportDest = null;
            var target = getTarget();
            if (target != null && target.isAlive()) {
                double dx = target.getX() - getX();
                double dz = target.getZ() - getZ();
                float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
                setYRot(yaw);
                setYBodyRot(yaw);
                setYHeadRot(yaw);
            }
            sl.sendParticles(MIST_DUST, dest.x, dest.y + 1.3, dest.z, 28, 0.75, 0.95, 0.75, 0.05);
            sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), dest.x, dest.y + 1.3, dest.z,
                    24, 0.65, 0.95, 0.65, 0.07);
            float vol = Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
            sl.playSound(null, dest.x, dest.y + 1.2, dest.z, CastleMobs.sound("elisabeth_mist_appear"),
                    SoundSource.HOSTILE, vol, 0.98f + sl.random.nextFloat() * 0.08f);
        }

        private Vec3 pickSafeTeleportPos(ServerLevel sl, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            boolean inCastle = sl.dimension() == Castle.KEY;
            for (int i = 0; i < 16; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = Mth.lerp(random.nextDouble(), cfg.mistTeleportMinDist(), cfg.mistTeleportMaxDist());
                double cx = target.getX() + Math.cos(angle) * dist;
                double cz = target.getZ() + Math.sin(angle) * dist;
                double cy = inCastle ? 93.0 : target.getY();
                if (inCastle) {
                    cx = Mth.clamp(cx, -13.0, 13.0);
                    cz = Mth.clamp(cz, 65.5, 95.0);
                    if (Math.abs(cx) <= 5.5 && cz >= 90.5) cy = 95.0;
                }
                if (Math.hypot(cx - getX(), cz - getZ()) < 4.0) continue;
                var foot = BlockPos.containing(cx, cy, cz);
                for (int dy = -2; dy <= 3; dy++) {
                    var check = foot.offset(0, dy, 0);
                    if (!sl.getBlockState(check.below()).getCollisionShape(sl, check.below()).isEmpty()
                            && sl.getBlockState(check).getCollisionShape(sl, check).isEmpty()
                            && sl.getBlockState(check.above()).getCollisionShape(sl, check.above()).isEmpty()
                            && sl.getBlockState(check.above(2)).getCollisionShape(sl, check.above(2)).isEmpty()) {
                        return new Vec3(check.getX() + 0.5, check.getY(), check.getZ() + 0.5);
                    }
                }
            }
            return position();
        }

        private void beginRedDevil(ServerLevel sl, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            faceTarget(target);
            Vec3 start = handPos();
            Vec3 aim = target.getBoundingBox().getCenter().subtract(start);
            redDevilDir = aim.lengthSqr() > 1e-4 ? aim.normalize() : getLookAngle();
            gatesSpawned = 0;
            maxGateDist = (float) cfg.redDevilRange();
            startAction(ACTION_RED_DEVIL_CHARGE, cfg.redDevilChargeTicks());
            redDevilCd = cfg.redDevilCooldownTicks();
            float vol = Math.max(1.3f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.45f);
            sl.playSound(null, start.x, start.y, start.z, CastleMobs.sound("elisabeth_red_devil_charge"),
                    SoundSource.HOSTILE, vol, 1.0f);
        }

        private void handleRedDevilChargeTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 origin = handPos();
            // Track target during early windup (ticks 1..16), then lock trajectory straight!
            if (t <= 16 && target != null && target.isAlive()) {
                faceTarget(target);
                Vec3 aim = target.getBoundingBox().getCenter().subtract(origin);
                if (aim.lengthSqr() > 1e-4) redDevilDir = aim.normalize();
            } else {
                float lockedYaw = (float) (Mth.atan2(redDevilDir.z, redDevilDir.x) * Mth.RAD_TO_DEG) - 90.0f;
                setYRot(lockedYaw);
                setYBodyRot(lockedYaw);
                setYHeadRot(lockedYaw);
            }

            // Compute ray distance to nearest wall right when locking trajectory
            if (t == 16) {
                var hit = sl.clip(new ClipContext(origin, origin.add(redDevilDir.scale(cfg.redDevilRange())),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                maxGateDist = hit.getType() != HitResult.Type.MISS
                        ? (float) Math.max(4.0, hit.getLocation().distanceTo(origin) - 0.8)
                        : (float) Math.min(28.0, cfg.redDevilRange());
            }

            // Swirling crimson charge particles around raised right hand spear
            for (int i = 0; i < 3; i++) {
                double a = (t * 0.65) + i * (Math.PI * 2 / 3);
                double r = 1.45 * (1.0 - 0.55 * (t / (float) cfg.redDevilChargeTicks()));
                sl.sendParticles(CHARGE_DUST,
                        origin.x + Math.cos(a) * r,
                        origin.y + Math.sin(a) * r * 0.6,
                        origin.z + Math.sin(a) * r,
                        1, 0, 0.02, 0, 0.02);
            }

            // Sequentially conjure upright vertical crimson magic circles along the spear's locked trajectory!
            int totalGates = cfg.redDevilGateCount();
            int firstGateTick = 17;
            int lastGateTick = Math.max(firstGateTick + 4, cfg.redDevilChargeTicks() - 6);
            int nextThreshold = firstGateTick + (gatesSpawned * (lastGateTick - firstGateTick)) / Math.max(1, totalGates - 1);
            if (gatesSpawned < totalGates && t >= nextThreshold) {
                float spacing = Math.min(4.8f, Math.max(2.4f, (maxGateDist - 2.2f) / Math.max(1, totalGates)));
                double distAlong = 2.4 + gatesSpawned * spacing;
                if (distAlong <= maxGateDist + 0.5) {
                    Vec3 gatePos = origin.add(redDevilDir.scale(distAlong));
                    float aimYaw = (float) (Mth.atan2(redDevilDir.z, redDevilDir.x) * Mth.RAD_TO_DEG) - 90.0f;
                    float aimPitch = (float) (-Math.asin(Mth.clamp(redDevilDir.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
                    var pkt = new SigilStart("red_devil_gate", sl.getGameTime(), getId(),
                            gatePos, aimYaw, aimPitch, sl.random.nextLong());
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.distanceToSqr(gatePos) <= 80.0 * 80.0) {
                            PlayerSync.startCircle(sp, pkt);
                        }
                    }
                    sl.playSound(null, gatePos.x, gatePos.y, gatePos.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                            SoundSource.HOSTILE, 0.9f, 0.72f + gatesSpawned * 0.14f);
                    sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), gatePos.x, gatePos.y, gatePos.z,
                            12, 0.65, 0.65, 0.65, 0.04);
                }
                gatesSpawned++;
            }

            if (t >= cfg.redDevilChargeTicks()) {
                CastleProjectile.fireRedDevilSpear(sl, this, origin, redDevilDir,
                        (float) cfg.redDevilDamage(), cfg.redDevilSpearSpeed(),
                        Math.max(25, (int) Math.ceil(cfg.redDevilRange() / cfg.redDevilSpearSpeed()) + 10),
                        cfg.redDevilRange(), cfg.redDevilBlastRadius(), cfg.redDevilWaveRadius());
                float vol = Math.max(1.4f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.55f);
                sl.playSound(null, origin.x, origin.y, origin.z, CastleMobs.sound("elisabeth_red_devil_throw"),
                        SoundSource.HOSTILE, vol, 1.0f);
                startAction(ACTION_RED_DEVIL_THROW, 18);
            }
        }

        @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
            return CastleMobs.CFG.elisabeth().eyeHeight();
        }

        @Override public boolean isPersistenceRequired() { return true; }
        @Override public boolean removeWhenFarAway(double distSq) { return false; }
    }
}
