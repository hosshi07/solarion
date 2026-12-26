package dev.solarion;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/**
 * Elisabeth's Castle Stage 3 (Part 1):
 * - Indestructible, keyless 9x10 3F Great Door with dramatic swinging opening sequence.
 * - Queen Elisabeth entity (model & regal presence only; boss AI/rewards follow in next step).
 */
final class CastleStage3 {
    static final int DOOR_Z = 61;
    static final int DOOR_BASE_Y = 93;
    static final int DOOR_HALF_W = 4;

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

    /** Colossal 9x10 Gothic cathedral double door guarding the 3F Throne Room. */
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

        /** Smooth inward hinge swing angle in degrees (0° closed -> 102° wide open into Throne Room). */
        float openAngleDeg(float partialTick) {
            if (doorState() == STATE_OPEN) return 102f;
            if (doorState() == STATE_CLOSED) return 0f;
            float t = interpolatedTick(partialTick);
            if (t <= SEAL_TICKS) return 0f;
            float u = Mth.clamp((t - SEAL_TICKS) / (float) (SWING_END_TICK - SEAL_TICKS), 0f, 1f);
            float ease = u < 0.5f ? 4f * u * u * u : 1f - (float) Math.pow(-2f * u + 2f, 3) / 2f;
            return ease * 102f;
        }

        /** Crimson Blood-Moon emblem glow pulse intensity (1.0 resting -> 2.4 flare before parting). */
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

        /** Subtle dramatic stone vibration offset while the seal breaks and massive leaves begin moving. */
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
                if (this.tickCount % 5 == 0) {
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.isSpectator()) continue;
                        if (Math.abs(sp.getX() - getX()) <= 4.5
                                && sp.getY() >= getY() - 0.5 && sp.getY() <= getY() + 4.0
                                && sp.getZ() >= getZ() - 7.5 && sp.getZ() <= getZ() - 0.5) {
                            triggerOpen(sp);
                            break;
                        }
                    }
                }
                return;
            }

            if (st == STATE_OPENING) {
                int t = animTicks() + 1;
                this.entityData.set(ANIM_TICKS, t);

                // Phase 1: crimson seal flares and rises along the vertical central seam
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

                // Phase 2: massive twin leaves grind inward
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
     * Queen Elisabeth — model & regal presence only for Stage 3 Part 1.
     * Boss combat AI, attacks, boss bar, and drops will be added after visual approval.
     */
    static final class Elisabeth extends Monster {
        Elisabeth(EntityType<? extends Elisabeth> type, Level level) {
            super(type, level);
            this.xpReward = 0;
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
            this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 24.0f));
            this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
        }

        @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
            return CastleMobs.CFG.elisabeth().eyeHeight();
        }

        @Override public boolean isPersistenceRequired() { return true; }
        @Override public boolean removeWhenFarAway(double distSq) { return false; }
    }
}
