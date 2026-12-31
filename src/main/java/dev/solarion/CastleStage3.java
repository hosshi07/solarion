package dev.solarion;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;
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
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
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
            new DustParticleOptions(new Vector3f(0.72f, 0.04f, 0.14f), 2.3f);
    private static final DustParticleOptions MIST_DARK_DUST =
            new DustParticleOptions(new Vector3f(0.28f, 0.02f, 0.06f), 2.6f);
    private static final DustParticleOptions CHARGE_DUST =
            new DustParticleOptions(new Vector3f(1.00f, 0.14f, 0.28f), 1.6f);

    private static final List<BloodSeaZone> ACTIVE_BLOOD_SEAS = new ArrayList<>();
    private static final List<PendingApocalypsePillar> ACTIVE_APOCALYPSE_PILLARS = new ArrayList<>();

    private static final class BloodSeaZone {
        final ResourceKey<Level> dimension;
        final UUID ownerId;
        final Vec3 center;
        final double radius;
        final float damage;
        final int intervalTicks;
        final float healRatio;
        int remainingTicks;
        int age;

        BloodSeaZone(ResourceKey<Level> dimension, UUID ownerId, Vec3 center,
                     double radius, float damage, int durationTicks, int intervalTicks, float healRatio) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.center = center;
            this.radius = radius;
            this.damage = damage;
            this.remainingTicks = durationTicks;
            this.intervalTicks = Math.max(2, intervalTicks);
            this.healRatio = healRatio;
        }
    }

    private static final class PendingApocalypsePillar {
        final ResourceKey<Level> dimension;
        final UUID ownerId;
        final Vec3 groundPos;
        final double radius;
        final double height;
        final float damage;
        final int warningTicks;
        int age;

        PendingApocalypsePillar(ResourceKey<Level> dimension, UUID ownerId, Vec3 groundPos,
                                double radius, double height, float damage, int warningTicks) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.groundPos = groundPos;
            this.radius = radius;
            this.height = height;
            this.damage = damage;
            this.warningTicks = Math.max(4, warningTicks);
        }
    }

    private static boolean isValidQueenTarget(Entity ownerEnt, LivingEntity target, UUID ownerId) {
        if (ownerEnt instanceof CastleMobEntities.RetainerAlly ally) return ally.canAttack(target);
        if (!target.isAlive() || target.getUUID().equals(ownerId)) return false;
        if (DebugItems.hostile(ownerEnt, target)) return true;
        if (target instanceof Player p) return !p.isSpectator() && !p.isCreative();
        return CastleMobEntities.isRetainerAlly(target);
    }

    static void spawnBloodSeaZone(ServerLevel level, LivingEntity owner, Vec3 center,
                                  double radius, float damage, int durationTicks, int intervalTicks, float healRatio) {
        ACTIVE_BLOOD_SEAS.add(new BloodSeaZone(level.dimension(), owner.getUUID(), center,
                radius, damage, durationTicks, intervalTicks, healRatio));
        HereticVfxEntity.spawnBloodSea(level, center, (float) radius, durationTicks);
    }

    static void spawnApocalypseStrike(ServerLevel level, LivingEntity owner, Vec3 groundPos,
                                      double radius, double height, float damage, int warningTicks) {
        ACTIVE_APOCALYPSE_PILLARS.add(new PendingApocalypsePillar(level.dimension(), owner.getUUID(),
                groundPos, radius, height, damage, warningTicks));
        HereticVfxEntity.spawnApocalypsePillar(level, groundPos, (float) radius, (float) height, warningTicks);
    }

    @SubscribeEvent public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();

        if (!ACTIVE_BLOOD_SEAS.isEmpty()) {
            var it = ACTIVE_BLOOD_SEAS.iterator();
            while (it.hasNext()) {
                var z = it.next();
                var level = server.getLevel(z.dimension);
                if (level == null || z.remainingTicks <= 0) {
                    it.remove();
                    continue;
                }
                z.age++;
                z.remainingTicks--;
                if (z.age % z.intervalTicks == 0) {
                    Entity ownerEnt = level.getEntity(z.ownerId);
                    DamageSource src = ownerEnt instanceof LivingEntity lo
                            ? level.damageSources().indirectMagic(lo, lo)
                            : level.damageSources().magic();
                    double rSq = z.radius * z.radius;
                    float totalDealt = 0f;
                    var box = new AABB(
                            z.center.x - z.radius, z.center.y - 1.5, z.center.z - z.radius,
                            z.center.x + z.radius, z.center.y + 3.0, z.center.z + z.radius);
                    for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                            e -> isValidQueenTarget(ownerEnt, e, z.ownerId))) {
                        double dx = target.getX() - z.center.x;
                        double dz = target.getZ() - z.center.z;
                        double dy = target.getY() - z.center.y;
                        if (dx * dx + dz * dz <= rSq && dy >= -1.5 && dy <= 2.6) {
                            float before = target.getHealth() + target.getAbsorptionAmount();
                            if (target.hurt(src, z.damage)) {
                                float after = target.getHealth() + target.getAbsorptionAmount();
                                float dealt = Math.max(0f, before - after);
                                totalDealt += dealt;
                                level.sendParticles(MIST_DUST,
                                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                                        6, 0.25, 0.35, 0.25, 0.05);
                                if (ownerEnt instanceof LivingEntity lo && lo.isAlive() && dealt > 0f) {
                                    Vec3 from = target.getBoundingBox().getCenter();
                                    Vec3 to = lo.getBoundingBox().getCenter();
                                    for (int s = 1; s <= 4; s++) {
                                        Vec3 p = from.lerp(to, s / 5.0);
                                        level.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                                                p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.02);
                                    }
                                }
                            }
                        }
                    }
                    if (totalDealt > 0f && ownerEnt instanceof LivingEntity lo && lo.isAlive()) {
                        lo.heal(totalDealt * z.healRatio);
                    }
                }
            }
        }

        if (!ACTIVE_APOCALYPSE_PILLARS.isEmpty()) {
            var it = ACTIVE_APOCALYPSE_PILLARS.iterator();
            while (it.hasNext()) {
                var p = it.next();
                var level = server.getLevel(p.dimension);
                if (level == null) {
                    it.remove();
                    continue;
                }
                p.age++;
                if (p.age < p.warningTicks) continue;

                Entity ownerEnt = level.getEntity(p.ownerId);
                DamageSource src = ownerEnt instanceof LivingEntity lo
                        ? level.damageSources().indirectMagic(lo, lo)
                        : level.damageSources().magic();
                double hitR = p.radius + 0.35;
                double hitRSq = hitR * hitR;
                var box = new AABB(
                        p.groundPos.x - hitR, p.groundPos.y - 1.0, p.groundPos.z - hitR,
                        p.groundPos.x + hitR, p.groundPos.y + p.height + 1.0, p.groundPos.z + hitR);
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                        e -> isValidQueenTarget(ownerEnt, e, p.ownerId))) {
                    double dx = target.getX() - p.groundPos.x;
                    double dz = target.getZ() - p.groundPos.z;
                    double dy = target.getY() - p.groundPos.y;
                    if (dx * dx + dz * dz <= hitRSq && dy >= -1.0 && dy <= p.height + 1.0) {
                        target.hurt(src, p.damage);
                    }
                }
                level.sendParticles(CHARGE_DUST, p.groundPos.x, p.groundPos.y + 0.6, p.groundPos.z,
                        8, 0.35, 0.8, 0.35, 0.08);
                float vol = Math.max(0.75f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 0.85f);
                level.playSound(null, p.groundPos.x, p.groundPos.y + 1.0, p.groundPos.z,
                        CastleMobs.sound("elisabeth_apocalypse_pillar"),
                        SoundSource.HOSTILE, vol, 0.90f + level.random.nextFloat() * 0.22f);
                it.remove();
            }
        }
    }

    static void resetCastleEffects(){
        ACTIVE_BLOOD_SEAS.removeIf(zone->zone.dimension==Castle.KEY);
        ACTIVE_APOCALYPSE_PILLARS.removeIf(pillar->pillar.dimension==Castle.KEY);
    }

    @SubscribeEvent public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_BLOOD_SEAS.clear();
        ACTIVE_APOCALYPSE_PILLARS.clear();
    }

    static int archTop(int x) {
        return 11 - Math.max(0, Math.abs(x) - 2);
    }

    static boolean isElisabethBossBarVisible(LivingEntity mob) {
        if (!(mob instanceof Elisabeth)) return true;
        var level = mob.level();
        if (level.dimension() != Castle.KEY) return true;
        var doors = level.getEntitiesOfClass(CastleGreatDoor.class,
                new AABB(-10, DOOR_BASE_Y - 6, DOOR_Z - 6, 10, DOOR_BASE_Y + 16, DOOR_Z + 6));
        if (doors.isEmpty()) return true;
        for (var door : doors) {
            if (door.doorState() != CastleGreatDoor.STATE_CLOSED) return true;
        }
        return false;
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
     * Queen Elisabeth — Blood Orb normal attack, travelling Crimson Mist form (invulnerable gliding mist
     * body with touch DoT, zero ground glow ring), Red Devil ultimate spear, Blood Sea (undulating AoE
     * lifesteal), Vampire Sword (5 sequential overhead gates firing glowing crimson blades), and Phase-2
     * Apocalypse (<=50% HP: mist-glides aloft near the Throne, unfolds massive multi-layer sky sigil,
     * and rains ~1-block-wide crimson pillars for 13 seconds).
     */
    interface ElisabethVisualMob extends GeoEntity {
        int actionTicks();
        int actionDuration();
        default boolean playerImage() { return false; }
        int action();
        float actionProgress();
        boolean isInMistForm();
    }

    static class Elisabeth extends Monster implements ElisabethVisualMob {
        private final AnimatableInstanceCache animationCache =
                GeckoLibUtil.createInstanceCache(this);

        @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
            return animationCache;
        }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            ElisabethMotion.register(this, controllers);
        }

        static final int ACTION_IDLE = 0;
        static final int ACTION_BLOOD_ORB = 1;
        static final int ACTION_MIST_TRAVEL = 2;
        static final int ACTION_MIST_VANISH = ACTION_MIST_TRAVEL;
        static final int ACTION_RED_DEVIL_CHARGE = 3;
        static final int ACTION_RED_DEVIL_THROW = 4;
        static final int ACTION_BLOOD_SEA = 5;
        static final int ACTION_VAMPIRE_SWORD = 6;
        static final int ACTION_APOCALYPSE_DEPLOY = 7;
        static final int ACTION_APOCALYPSE_RAIN = 8;
        static final int ACTION_RIFT_DESCENT = 9;

        private static final int FOLLOW_NONE = 0;
        private static final int FOLLOW_APOCALYPSE = 1;
        private static final int FOLLOW_LAND = 2;

        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(Elisabeth.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(Elisabeth.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(Elisabeth.class, EntityDataSerializers.INT);

        private int bloodOrbCd = 24;
        private int mistCd = 85;
        private int redDevilCd = 120;
        private int bloodSeaCd = 105;
        private int vampireSwordCd = 80;
        private int apocalypseCd = 0;
        private boolean apocalypseTriggered;

        private Vec3 mistStartPos;
        private Vec3 mistEndPos;
        private int mistFollowUp = FOLLOW_NONE;

        private Vec3 redDevilDir = new Vec3(0, 0, -1);
        private int gatesSpawned;
        private float maxGateDist;

        private static final class PendingSword {
            final Vec3 origin;
            int countdown;
            PendingSword(Vec3 origin, int countdown) {
                this.origin = origin;
                this.countdown = countdown;
            }
        }
        private final List<PendingSword> pendingSwords = new ArrayList<>();
        private int swordsConjured;

        private Vec3 apocalypseSigilCenter;
        private double apocalypseGroundY;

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

        @Override public int action() { return entityData.get(ACTION); }
        @Override public int actionTicks() { return entityData.get(ACTION_TICKS); }
        @Override public int actionDuration() { return Math.max(1, entityData.get(ACTION_DURATION)); }
        @Override public float actionProgress() { return Mth.clamp(actionTicks() / (float) actionDuration(), 0f, 1f); }
        @Override public boolean isInMistForm() { return action() == ACTION_MIST_TRAVEL; }
        boolean isVanishedInMist() { return isInMistForm(); }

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
            if (isInMistForm() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return true;
            }
            return super.isInvulnerableTo(source);
        }

        @Override public boolean hurt(DamageSource source, float amount) {
            if (isInMistForm() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return false;
            }
            return super.hurt(source, amount);
        }

        @Override public boolean isPickable() {
            return !isInMistForm() && super.isPickable();
        }

        @Override public void die(DamageSource source) {
            this.noPhysics = false;
            this.setNoGravity(false);
            this.pendingSwords.clear();
            super.die(source);
        }

        @Override public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            tag.putBoolean("apocalypseTriggered", apocalypseTriggered);
        }

        @Override public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            apocalypseTriggered = tag.getBoolean("apocalypseTriggered");
            this.noPhysics = false;
            this.setNoGravity(false);
            this.pendingSwords.clear();
            if (isInMistForm()) startAction(ACTION_IDLE, 1);
        }

        @Override protected void customServerAiStep() {
            super.customServerAiStep();
            if (!(level() instanceof ServerLevel sl)) return;
            var cfg = CastleMobs.CFG.elisabeth();

            if (bloodOrbCd > 0) bloodOrbCd--;
            if (mistCd > 0) mistCd--;
            if (redDevilCd > 0) redDevilCd--;
            if (bloodSeaCd > 0) bloodSeaCd--;
            if (vampireSwordCd > 0) vampireSwordCd--;
            if (apocalypseCd > 0) apocalypseCd--;

            var target = getTarget();
            // Advance any queued Vampire Swords even if Elisabeth switches state
            if (!pendingSwords.isEmpty()) {
                var sit = pendingSwords.iterator();
                while (sit.hasNext()) {
                    var ps = sit.next();
                    ps.countdown--;
                    if (ps.countdown <= 0) {
                        fireVampireSwordFrom(sl, ps.origin, target, cfg);
                        sit.remove();
                    }
                }
            }

            int curAction = action();
            if (curAction != ACTION_IDLE) {
                int t = actionTicks() + 1;
                entityData.set(ACTION_TICKS, t);
                getNavigation().stop();

                if (curAction == ACTION_MIST_TRAVEL) {
                    handleMistTravelTick(sl, target, t, cfg);
                    return;
                }
                if (curAction == ACTION_APOCALYPSE_DEPLOY) {
                    setDeltaMovement(Vec3.ZERO);
                    if (target != null && target.isAlive()) faceTarget(target);
                    if (t >= actionDuration()) {
                        startAction(ACTION_APOCALYPSE_RAIN, cfg.apocalypseDurationTicks());
                    }
                    return;
                }
                if (curAction == ACTION_APOCALYPSE_RAIN) {
                    setDeltaMovement(Vec3.ZERO);
                    handleApocalypseRainTick(sl, target, t, cfg);
                    return;
                }

                setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
                if (curAction == ACTION_BLOOD_ORB) {
                    if (target != null && target.isAlive()) faceTarget(target);
                    if (t == 6 && target != null && target.isAlive()) {
                        fireBloodOrb(sl, target, cfg);
                    }
                    if (t >= actionDuration()) startAction(ACTION_IDLE, 1);
                } else if (curAction == ACTION_RED_DEVIL_CHARGE) {
                    handleRedDevilChargeTick(sl, target, t, cfg);
                } else if (curAction == ACTION_RED_DEVIL_THROW) {
                    if (t >= actionDuration()) startAction(ACTION_IDLE, 1);
                } else if (curAction == ACTION_BLOOD_SEA) {
                    if (target != null && target.isAlive()) faceTarget(target);
                    if (t == cfg.bloodSeaWindupTicks()) {
                        Vec3 center = new Vec3(getX(), getY(), getZ());
                        spawnBloodSeaZone(sl, this, center, cfg.bloodSeaRadius(),
                                (float) cfg.bloodSeaDamage(), cfg.bloodSeaDurationTicks(),
                                cfg.bloodSeaIntervalTicks(), (float) cfg.bloodSeaHealRatio());
                        float vol = Math.max(1.3f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.45f);
                        sl.playSound(null, center.x, center.y + 0.5, center.z,
                                CastleMobs.sound("elisabeth_blood_sea"),
                                SoundSource.HOSTILE, vol, 0.96f);
                    }
                    if (t >= actionDuration()) startAction(ACTION_IDLE, 1);
                } else if (curAction == ACTION_VAMPIRE_SWORD) {
                    handleVampireSwordTick(sl, target, t, cfg);
                }
                return;
            }

            if (target == null || !target.isAlive()
                    || (target instanceof Player p && !DebugItems.hostile(this, p) && (p.isCreative() || p.isSpectator()))) {
                return;
            }
            faceTarget(target);
            double dist = distanceTo(target);
            boolean canSee = hasLineOfSight(target);

            // Phase 2 Ultimate: Apocalypse triggered at <= 50% HP!
            if (getHealth() / Math.max(1f, getMaxHealth()) <= cfg.apocalypseHpThreshold()
                    && (!apocalypseTriggered || apocalypseCd <= 0)) {
                beginApocalypseMistAscent(sl, cfg);
                return;
            }
            if (redDevilCd <= 0 && canSee && dist >= 4.0 && dist <= cfg.redDevilRange() - 4.0) {
                beginRedDevil(sl, target, cfg);
                return;
            }
            if (bloodSeaCd <= 0 && dist <= cfg.bloodSeaRadius() + 2.0) {
                startAction(ACTION_BLOOD_SEA, cfg.bloodSeaWindupTicks() + 18);
                bloodSeaCd = cfg.bloodSeaCooldownTicks();
                return;
            }
            if (vampireSwordCd <= 0 && canSee && dist >= 4.0 && dist <= cfg.vampireSwordRange() - 4.0) {
                beginVampireSword(cfg);
                return;
            }
            if (mistCd <= 0 && (dist < 6.5 || random.nextFloat() < 0.22f)) {
                Vec3 dest = pickSafeTeleportPos(sl, target, cfg);
                beginMistTravel(sl, dest, FOLLOW_NONE, cfg);
                mistCd = cfg.mistCooldownTicks();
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

        private void beginMistTravel(ServerLevel sl, Vec3 destination, int followUp, CastleMobsRules.ElisabethSpec cfg) {
            mistStartPos = position();
            mistEndPos = destination;
            mistFollowUp = followUp;
            this.noPhysics = true;
            this.setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
            // Burst enveloping mist particles around body (NO floor glow ring!)
            sl.sendParticles(MIST_DARK_DUST, getX(), getY() + 1.35, getZ(), 22, 0.55, 0.95, 0.55, 0.02);
            sl.sendParticles(MIST_DUST, getX(), getY() + 1.35, getZ(), 18, 0.50, 0.85, 0.50, 0.03);
            float vol = Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
            sl.playSound(null, getX(), getY() + 1.2, getZ(), CastleMobs.sound("elisabeth_mist_vanish"),
                    SoundSource.HOSTILE, vol, 0.96f + sl.random.nextFloat() * 0.08f);
            startAction(ACTION_MIST_TRAVEL, cfg.mistTravelTicks());
        }

        private void handleMistTravelTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            int dur = Math.max(1, actionDuration());
            float u = Mth.clamp(t / (float) dur, 0f, 1f);
            float smooth = u * u * (3f - 2f * u);
            Vec3 from = mistStartPos != null ? mistStartPos : position();
            Vec3 to = mistEndPos != null ? mistEndPos : position();
            Vec3 next = from.lerp(to, smooth);
            if (Math.abs(to.y - from.y) < 1.5) {
                next = next.add(0, Math.sin(u * Math.PI) * 0.25, 0);
            }
            setPos(next.x, next.y, next.z);
            setDeltaMovement(Vec3.ZERO);

            // Swirling crimson mist wake enveloping her moving silhouette
            for (int i = 0; i < 4; i++) {
                double ox = (sl.random.nextDouble() - 0.5) * 1.2;
                double oy = 0.25 + sl.random.nextDouble() * 2.25;
                double oz = (sl.random.nextDouble() - 0.5) * 1.2;
                sl.sendParticles(i % 2 == 0 ? MIST_DUST : MIST_DARK_DUST,
                        next.x + ox, next.y + oy, next.z + oz, 1, 0.14, 0.10, 0.14, 0.01);
            }
            if (t % 2 == 0) {
                sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        next.x, next.y + 1.3, next.z, 2, 0.55, 0.85, 0.55, 0.03);
            }

            // Continuous Chaos damage to any player/ally inside the moving crimson mist body!
            if (t % cfg.mistDamageIntervalTicks() == 0) {
                double r = cfg.mistBodyRadius();
                double rSq = r * r;
                DamageSource src = sl.damageSources().indirectMagic(this, this);
                var box = new AABB(next.x - r, next.y - 0.8, next.z - r, next.x + r, next.y + 2.9, next.z + r);
                for (LivingEntity victim : sl.getEntitiesOfClass(LivingEntity.class, box,
                        e -> isValidQueenTarget(this, e, getUUID()))) {
                    double dx = victim.getX() - next.x;
                    double dz = victim.getZ() - next.z;
                    double dy = victim.getY() - next.y;
                    if (dx * dx + dz * dz <= rSq && dy >= -0.8 && dy <= 2.9) {
                        victim.hurt(src, (float) cfg.mistTouchDamage());
                        sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                                victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(),
                                5, 0.25, 0.3, 0.25, 0.04);
                    }
                }
            }

            if (t >= dur) {
                setPos(to.x, to.y, to.z);
                mistStartPos = null;
                mistEndPos = null;
                if (target != null && target.isAlive()) {
                    double dx = target.getX() - getX();
                    double dz = target.getZ() - getZ();
                    float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
                    setYRot(yaw);
                    setYBodyRot(yaw);
                    setYHeadRot(yaw);
                }
                sl.sendParticles(MIST_DUST, to.x, to.y + 1.35, to.z, 26, 0.65, 0.95, 0.65, 0.04);
                sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), to.x, to.y + 1.35, to.z,
                        20, 0.55, 0.85, 0.55, 0.06);
                float vol = Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
                sl.playSound(null, to.x, to.y + 1.2, to.z, CastleMobs.sound("elisabeth_mist_appear"),
                        SoundSource.HOSTILE, vol, 0.98f + sl.random.nextFloat() * 0.08f);

                int nextStep = mistFollowUp;
                mistFollowUp = FOLLOW_NONE;
                if (nextStep == FOLLOW_APOCALYPSE) {
                    this.noPhysics = false;
                    this.setNoGravity(true);
                    beginApocalypseDeploy(sl, cfg);
                } else {
                    this.noPhysics = false;
                    this.setNoGravity(false);
                    startAction(ACTION_IDLE, 1);
                }
            }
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

        private void beginVampireSword(CastleMobsRules.ElisabethSpec cfg) {
            swordsConjured = 0;
            vampireSwordCd = cfg.vampireSwordCooldownTicks();
            int totalDur = cfg.vampireSwordWindupTicks()
                    + cfg.vampireSwordCount() * cfg.vampireSwordCircleIntervalTicks()
                    + cfg.vampireSwordDeployDelayTicks() + 10;
            startAction(ACTION_VAMPIRE_SWORD, totalDur);
        }

        private void handleVampireSwordTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            if (target != null && target.isAlive()) faceTarget(target);
            int total = cfg.vampireSwordCount();
            int startT = cfg.vampireSwordWindupTicks();
            int step = cfg.vampireSwordCircleIntervalTicks();
            if (swordsConjured < total && t >= startT + swordsConjured * step) {
                int i = swordsConjured;
                double rad = getYRot() * Mth.DEG_TO_RAD;
                Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad));
                Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
                float u = total <= 1 ? 0f : (i / (float) (total - 1)) * 2f - 1f;
                double sideOffset = u * 3.1;
                double heightOffset = 3.55 + (1.0 - u * u) * 1.15;
                Vec3 circlePos = position().add(right.scale(sideOffset)).add(fwd.scale(0.85)).add(0, heightOffset, 0);
                Vec3 aim = (target != null && target.isAlive())
                        ? target.getBoundingBox().getCenter().subtract(circlePos)
                        : fwd;
                if (aim.lengthSqr() < 1e-4) aim = fwd;
                aim = aim.normalize();
                float aimYaw = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0f;
                float aimPitch = (float) (-Math.asin(Mth.clamp(aim.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
                var pkt = new SigilStart("vampire_sword_gate", sl.getGameTime(), getId(),
                        circlePos, aimYaw, aimPitch, sl.random.nextLong());
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(circlePos) <= 80.0 * 80.0) {
                        PlayerSync.startCircle(sp, pkt);
                    }
                }
                float vol = Math.max(0.95f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.1f);
                sl.playSound(null, circlePos.x, circlePos.y, circlePos.z,
                        CastleMobs.sound("elisabeth_vampire_sword_cast"),
                        SoundSource.HOSTILE, vol, 0.88f + i * 0.08f);
                sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), circlePos.x, circlePos.y, circlePos.z,
                        10, 0.45, 0.45, 0.45, 0.04);
                pendingSwords.add(new PendingSword(circlePos, cfg.vampireSwordDeployDelayTicks()));
                swordsConjured++;
            }
            if (t >= actionDuration()) startAction(ACTION_IDLE, 1);
        }

        private void fireVampireSwordFrom(ServerLevel sl, Vec3 origin, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 aim = (target != null && target.isAlive())
                    ? target.getBoundingBox().getCenter().subtract(origin)
                    : getLookAngle();
            if (aim.lengthSqr() < 1e-4) aim = getLookAngle();
            aim = aim.normalize();
            CastleProjectile.fire(sl, this, CastleProjectile.KIND_VAMPIRE_SWORD, 0,
                    origin, aim, (float) cfg.vampireSwordDamage(), cfg.vampireSwordSpeed(),
                    Math.max(25, (int) Math.ceil(cfg.vampireSwordRange() / cfg.vampireSwordSpeed()) + 10),
                    0, false, cfg.vampireSwordRange(), 0.0);
            float vol = Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
            sl.playSound(null, origin.x, origin.y, origin.z,
                    CastleMobs.sound("elisabeth_vampire_sword_fire"),
                    SoundSource.HOSTILE, vol, 0.94f + sl.random.nextFloat() * 0.14f);
            sl.sendParticles(CHARGE_DUST, origin.x, origin.y, origin.z, 12, 0.35, 0.35, 0.35, 0.08);
        }

        private void beginApocalypseMistAscent(ServerLevel sl, CastleMobsRules.ElisabethSpec cfg) {
            apocalypseTriggered = true;
            apocalypseCd = cfg.apocalypseCooldownTicks();
            Vec3 hoverDest;
            if (sl.dimension() == Castle.KEY) {
                hoverDest = new Vec3(0.5, 99.5, 89.5);
                apocalypseGroundY = 93.0;
                apocalypseSigilCenter = new Vec3(0.5, 105.0, 81.5);
            } else {
                double safeY = getY() + cfg.apocalypseSkyHeight();
                var base = BlockPos.containing(getX(), getY() + 2, getZ());
                for (int dy = 2; dy <= Math.ceil(cfg.apocalypseSkyHeight()) + 1; dy++) {
                    if (!sl.getBlockState(base.offset(0, dy, 0)).getCollisionShape(sl, base.offset(0, dy, 0)).isEmpty()) {
                        safeY = Math.max(getY() + 2.5, base.getY() + dy - 2.6);
                        break;
                    }
                }
                hoverDest = new Vec3(getX(), safeY, getZ());
                apocalypseGroundY = getY();
                apocalypseSigilCenter = new Vec3(getX(), safeY + 5.2, getZ());
            }
            beginMistTravel(sl, hoverDest, FOLLOW_APOCALYPSE, cfg);
        }

        private void beginApocalypseDeploy(ServerLevel sl, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 sigilPos = apocalypseSigilCenter != null ? apocalypseSigilCenter : position().add(0, 5.2, 0);
            var pkt = new SigilStart("apocalypse_sky_sigil", sl.getGameTime(), getId(),
                    sigilPos, 0f, -90f, sl.random.nextLong());
            for (ServerPlayer sp : sl.players()) {
                if (sp.distanceToSqr(sigilPos) <= 120.0 * 120.0) {
                    PlayerSync.startCircle(sp, pkt);
                }
            }
            float vol = Math.max(1.5f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.65f);
            sl.playSound(null, sigilPos.x, sigilPos.y - 2.0, sigilPos.z,
                    CastleMobs.sound("elisabeth_apocalypse_deploy"),
                    SoundSource.HOSTILE, vol, 0.94f);
            sl.sendParticles(CHARGE_DUST, sigilPos.x, sigilPos.y - 1.5, sigilPos.z, 36, 4.5, 0.8, 4.5, 0.10);
            startAction(ACTION_APOCALYPSE_DEPLOY, cfg.apocalypseDeployTicks());
        }

        private void handleApocalypseRainTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            if (target != null && target.isAlive()) faceTarget(target);
            if (t % cfg.apocalypsePillarIntervalTicks() == 0) {
                Vec3 center = apocalypseSigilCenter != null ? apocalypseSigilCenter : position().add(0, 5.2, 0);
                double floorY = apocalypseGroundY;
                double areaR = cfg.apocalypseAreaRadius();
                double sx;
                double sz;
                boolean aimed = target != null && target.isAlive() && (t / cfg.apocalypsePillarIntervalTicks()) % 2 == 0;
                if (aimed) {
                    sx = target.getX() + (sl.random.nextDouble() - 0.5) * 3.0;
                    sz = target.getZ() + (sl.random.nextDouble() - 0.5) * 3.0;
                    floorY = sl.dimension() == Castle.KEY
                            ? ((Math.abs(sx) <= 5.5 && sz >= 90.5) ? 95.0 : 93.0)
                            : target.getY();
                } else {
                    double a = sl.random.nextDouble() * Math.PI * 2;
                    double d = areaR * Math.sqrt(sl.random.nextDouble());
                    sx = center.x + Math.cos(a) * d;
                    sz = center.z + Math.sin(a) * d;
                    if (sl.dimension() == Castle.KEY) {
                        sx = Mth.clamp(sx, -13.5, 13.5);
                        sz = Mth.clamp(sz, 64.5, 95.5);
                        floorY = (Math.abs(sx) <= 5.5 && sz >= 90.5) ? 95.0 : 93.0;
                    }
                }
                double height = Math.max(8.0, center.y - floorY);
                spawnApocalypseStrike(sl, this, new Vec3(sx, floorY, sz),
                        cfg.apocalypsePillarRadius(), height, (float) cfg.apocalypsePillarDamage(),
                        cfg.apocalypsePillarWarningTicks());
            }
            if (t >= actionDuration()) {
                Vec3 landPos = sl.dimension() == Castle.KEY
                        ? new Vec3(0.5, 95.0, 93.5)
                        : new Vec3(getX(), apocalypseGroundY, getZ());
                beginMistTravel(sl, landPos, FOLLOW_LAND, cfg);
            }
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

    /**
     * Summoned ally version of Queen Elisabeth (from 女王の髪飾り棺).
     * Identical stats and full 6-skill boss combat AI, NO top-of-screen Boss HP bar,
     * follows owner indefinitely until HP=0 or dismissed when transforming with 女王のバラ.
     */
    static final class ElisabethAlly extends CastleMobEntities.RetainerAlly implements ElisabethVisualMob {
        private final AnimatableInstanceCache animationCache =
                GeckoLibUtil.createInstanceCache(this);

        @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
            return animationCache;
        }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            ElisabethMotion.register(this, controllers);
        }

        @Override public int actionTicks() { return queenTicks(); }
        @Override public int actionDuration() { return queenDuration(); }

        private static final int FOLLOW_NONE = 0;
        private static final int FOLLOW_APOCALYPSE = 1;
        private static final int FOLLOW_LAND = 2;

        private static final EntityDataAccessor<Integer> QUEEN_ACTION =
                SynchedEntityData.defineId(ElisabethAlly.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> QUEEN_TICKS =
                SynchedEntityData.defineId(ElisabethAlly.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> QUEEN_DURATION =
                SynchedEntityData.defineId(ElisabethAlly.class, EntityDataSerializers.INT);

        private int bloodOrbCd = 20;
        private int mistCd = 80;
        private int redDevilCd = 95;
        private int bloodSeaCd = 95;
        private int vampireSwordCd = 70;
        private int apocalypseCd = 0;
        private boolean apocalypseTriggered;

        private Vec3 mistStartPos;
        private Vec3 mistEndPos;
        private int mistFollowUp = FOLLOW_NONE;
        private double descentStartY;
        private double descentTargetY;

        private Vec3 redDevilDir = new Vec3(0, 0, -1);
        private int gatesSpawned;
        private float maxGateDist;

        private static final class PendingSword {
            final Vec3 origin;
            int countdown;
            PendingSword(Vec3 origin, int countdown) {
                this.origin = origin;
                this.countdown = countdown;
            }
        }
        private final List<PendingSword> pendingSwords = new ArrayList<>();
        private int swordsConjured;
        private Vec3 apocalypseSigilCenter;
        private double apocalypseGroundY;

        ElisabethAlly(EntityType<? extends ElisabethAlly> type, Level level) {
            super(type, level);
        }

        @Override CastleRewards.RetainerKind retainerKind() { return CastleRewards.RetainerKind.ELISABETH; }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(QUEEN_ACTION, Elisabeth.ACTION_IDLE);
            entityData.define(QUEEN_TICKS, 0);
            entityData.define(QUEEN_DURATION, 1);
        }

        @Override public int action() { return entityData.get(QUEEN_ACTION); }
        int queenTicks() { return entityData.get(QUEEN_TICKS); }
        int queenDuration() { return Math.max(1, entityData.get(QUEEN_DURATION)); }
        @Override public float actionProgress() { return Mth.clamp(queenTicks() / (float) queenDuration(), 0f, 1f); }
        @Override public boolean isInMistForm() { return action() == Elisabeth.ACTION_MIST_TRAVEL; }

        boolean entering() { return action() == Elisabeth.ACTION_RIFT_DESCENT || isInMistForm(); }

        @Override void cancelOrderAttack() {
            super.cancelOrderAttack();
            pendingSwords.clear();
            mistFollowUp = FOLLOW_NONE;
            startQueenAction(Elisabeth.ACTION_IDLE, 1);
        }

        private void startQueenAction(int act, int duration) {
            entityData.set(QUEEN_ACTION, act);
            entityData.set(QUEEN_TICKS, 0);
            entityData.set(QUEEN_DURATION, Math.max(1, duration));
        }

        void beginRiftDescent(double targetGroundY) {
            this.descentStartY = getY();
            this.descentTargetY = targetGroundY;
            this.noPhysics = true;
            this.setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
            startQueenAction(Elisabeth.ACTION_RIFT_DESCENT, 32);
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.elisabeth();
            return buildAllyAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.15, 11.0f, 3.5f, false) {
                @Override public boolean canUse() { return action() == Elisabeth.ACTION_IDLE && super.canUse(); }
                @Override public boolean canContinueToUse() { return action() == Elisabeth.ACTION_IDLE && super.canContinueToUse(); }
            });
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.72) {
                @Override public boolean canUse() { return action() == Elisabeth.ACTION_IDLE && getTarget() == null && super.canUse(); }
            });
            super.registerGoals();
        }

        @Override public boolean isInvulnerableTo(DamageSource source) {
            if ((isInMistForm() || action() == Elisabeth.ACTION_RIFT_DESCENT)
                    && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return true;
            }
            return super.isInvulnerableTo(source);
        }

        @Override public boolean hurt(DamageSource source, float amount) {
            if ((isInMistForm() || action() == Elisabeth.ACTION_RIFT_DESCENT)
                    && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return false;
            }
            return super.hurt(source, amount);
        }

        @Override public boolean isPickable() {
            return !isInMistForm() && super.isPickable();
        }

        @Override public void die(DamageSource source) {
            this.noPhysics = false;
            this.setNoGravity(false);
            this.pendingSwords.clear();
            super.die(source);
        }

        @Override public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            tag.putBoolean("apocalypseTriggered", apocalypseTriggered);
        }

        @Override public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            apocalypseTriggered = tag.getBoolean("apocalypseTriggered");
            this.noPhysics = false;
            this.setNoGravity(false);
            this.pendingSwords.clear();
            if (isInMistForm() || action() == Elisabeth.ACTION_RIFT_DESCENT) {
                startQueenAction(Elisabeth.ACTION_IDLE, 1);
            }
        }

        @Override protected void customServerAiStep() {
            super.customServerAiStep();
            if (!(level() instanceof ServerLevel sl)) return;
            var cfg = CastleMobs.CFG.elisabeth();

            if (bloodOrbCd > 0) bloodOrbCd--;
            if (mistCd > 0) mistCd--;
            if (redDevilCd > 0) redDevilCd--;
            if (bloodSeaCd > 0) bloodSeaCd--;
            if (vampireSwordCd > 0) vampireSwordCd--;
            if (apocalypseCd > 0) apocalypseCd--;

            var target = getTarget();
            if (target != null && !canAttack(target)) {
                setTarget(null);
                target = null;
            }

            if (!pendingSwords.isEmpty()) {
                var sit = pendingSwords.iterator();
                while (sit.hasNext()) {
                    var ps = sit.next();
                    ps.countdown--;
                    if (ps.countdown <= 0) {
                        fireVampireSwordFrom(sl, ps.origin, target, cfg);
                        sit.remove();
                    }
                }
            }

            int curAction = action();
            if (curAction != Elisabeth.ACTION_IDLE) {
                int t = queenTicks() + 1;
                entityData.set(QUEEN_TICKS, t);
                getNavigation().stop();

                if (curAction == Elisabeth.ACTION_RIFT_DESCENT) {
                    int dur = Math.max(1, queenDuration());
                    float u = Mth.clamp(t / (float) dur, 0f, 1f);
                    float smooth = u * u * (3f - 2f * u);
                    double ny = Mth.lerp(smooth, descentStartY, descentTargetY);
                    setPos(getX(), ny, getZ());
                    setDeltaMovement(Vec3.ZERO);
                    if (t % 2 == 0) {
                        sl.sendParticles(MIST_DUST, getX(), getY() + 1.2, getZ(), 3, 0.55, 0.85, 0.55, 0.02);
                        sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), getX(), getY() + 1.4, getZ(), 2, 0.45, 0.6, 0.45, 0.02);
                    }
                    if (t >= dur) {
                        setPos(getX(), descentTargetY, getZ());
                        this.noPhysics = false;
                        this.setNoGravity(false);
                        sl.sendParticles(MIST_DUST, getX(), getY() + 0.4, getZ(), 24, 0.9, 0.3, 0.9, 0.05);
                        sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), getX(), getY() + 0.8, getZ(), 18, 0.7, 0.6, 0.7, 0.05);
                        sl.playSound(null, getX(), getY() + 1.0, getZ(), CastleMobs.sound("elisabeth_mist_appear"),
                                SoundSource.PLAYERS, Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.15f), 0.96f);
                        startQueenAction(Elisabeth.ACTION_IDLE, 1);
                    }
                    return;
                }
                if (curAction == Elisabeth.ACTION_MIST_TRAVEL) {
                    handleMistTravelTick(sl, target, t, cfg);
                    return;
                }
                if (curAction == Elisabeth.ACTION_APOCALYPSE_DEPLOY) {
                    setDeltaMovement(Vec3.ZERO);
                    if (target != null && target.isAlive()) faceTarget(target);
                    if (t >= queenDuration()) startQueenAction(Elisabeth.ACTION_APOCALYPSE_RAIN, cfg.apocalypseDurationTicks());
                    return;
                }
                if (curAction == Elisabeth.ACTION_APOCALYPSE_RAIN) {
                    setDeltaMovement(Vec3.ZERO);
                    handleApocalypseRainTick(sl, target, t, cfg);
                    return;
                }

                setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
                if (curAction == Elisabeth.ACTION_BLOOD_ORB) {
                    if (target != null && target.isAlive()) faceTarget(target);
                    if (t == 6 && target != null && target.isAlive()) fireBloodOrb(sl, target, cfg);
                    if (t >= queenDuration()) startQueenAction(Elisabeth.ACTION_IDLE, 1);
                } else if (curAction == Elisabeth.ACTION_RED_DEVIL_CHARGE) {
                    handleRedDevilChargeTick(sl, target, t, cfg);
                } else if (curAction == Elisabeth.ACTION_RED_DEVIL_THROW) {
                    if (t >= queenDuration()) startQueenAction(Elisabeth.ACTION_IDLE, 1);
                } else if (curAction == Elisabeth.ACTION_BLOOD_SEA) {
                    if (target != null && target.isAlive()) faceTarget(target);
                    if (t == cfg.bloodSeaWindupTicks()) {
                        Vec3 center = position();
                        spawnBloodSeaZone(sl, this, center, cfg.bloodSeaRadius(),
                                (float) cfg.bloodSeaDamage(), cfg.bloodSeaDurationTicks(),
                                cfg.bloodSeaIntervalTicks(), (float) cfg.bloodSeaHealRatio());
                        float vol = Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
                        sl.playSound(null, center.x, center.y + 0.5, center.z,
                                CastleMobs.sound("elisabeth_blood_sea"), SoundSource.PLAYERS, vol, 0.96f);
                    }
                    if (t >= queenDuration()) startQueenAction(Elisabeth.ACTION_IDLE, 1);
                } else if (curAction == Elisabeth.ACTION_VAMPIRE_SWORD) {
                    handleVampireSwordTick(sl, target, t, cfg);
                }
                return;
            }

            // Teleport near owner if left far behind while idle
            var owner = getOwner();
            if (owner != null && owner.level() == sl && distanceTo(owner) > 26.0) {
                double a = random.nextDouble() * Math.PI * 2;
                moveTo(owner.getX() + Math.cos(a) * 3.0, owner.getY() + 0.2, owner.getZ() + Math.sin(a) * 3.0,
                        getYRot(), getXRot());
                return;
            }

            if (target == null || !target.isAlive() || !canAttack(target)) return;
            faceTarget(target);
            double dist = distanceTo(target);
            boolean canSee = hasLineOfSight(target);

            if (getHealth() / Math.max(1f, getMaxHealth()) <= cfg.apocalypseHpThreshold()
                    && (!apocalypseTriggered || apocalypseCd <= 0)) {
                beginApocalypseMistAscent(sl, cfg);
                return;
            }
            if (redDevilCd <= 0 && canSee && dist >= 4.0 && dist <= cfg.redDevilRange() - 4.0) {
                beginRedDevil(sl, target, cfg);
                return;
            }
            if (bloodSeaCd <= 0 && dist <= cfg.bloodSeaRadius() + 2.0) {
                startQueenAction(Elisabeth.ACTION_BLOOD_SEA, cfg.bloodSeaWindupTicks() + 18);
                bloodSeaCd = cfg.bloodSeaCooldownTicks();
                return;
            }
            if (vampireSwordCd <= 0 && canSee && dist >= 4.0 && dist <= cfg.vampireSwordRange() - 4.0) {
                beginVampireSword(cfg);
                return;
            }
            if (mistCd <= 0 && (dist < 6.5 || random.nextFloat() < 0.22f)) {
                Vec3 dest = pickSafeTeleportPos(sl, target, cfg);
                beginMistTravel(sl, dest, FOLLOW_NONE, cfg);
                mistCd = cfg.mistCooldownTicks();
                return;
            }
            if (bloodOrbCd <= 0 && canSee && dist <= cfg.bloodOrbRange()) {
                startQueenAction(Elisabeth.ACTION_BLOOD_ORB, 14);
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
            float vol = Math.max(0.9f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.05f);
            sl.playSound(null, start.x, start.y, start.z, CastleMobs.sound("elisabeth_blood_orb"),
                    SoundSource.PLAYERS, vol, 0.94f + sl.random.nextFloat() * 0.14f);
            sl.sendParticles(CHARGE_DUST, start.x, start.y, start.z, 10, 0.22, 0.22, 0.22, 0.05);
        }

        private void beginMistTravel(ServerLevel sl, Vec3 destination, int followUp, CastleMobsRules.ElisabethSpec cfg) {
            mistStartPos = position();
            mistEndPos = destination;
            mistFollowUp = followUp;
            this.noPhysics = true;
            this.setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
            sl.sendParticles(MIST_DARK_DUST, getX(), getY() + 1.35, getZ(), 22, 0.55, 0.95, 0.55, 0.02);
            sl.sendParticles(MIST_DUST, getX(), getY() + 1.35, getZ(), 18, 0.50, 0.85, 0.50, 0.03);
            float vol = Math.max(0.95f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.15f);
            sl.playSound(null, getX(), getY() + 1.2, getZ(), CastleMobs.sound("elisabeth_mist_vanish"),
                    SoundSource.PLAYERS, vol, 0.96f + sl.random.nextFloat() * 0.08f);
            startQueenAction(Elisabeth.ACTION_MIST_TRAVEL, cfg.mistTravelTicks());
        }

        private void handleMistTravelTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            int dur = Math.max(1, queenDuration());
            float u = Mth.clamp(t / (float) dur, 0f, 1f);
            float smooth = u * u * (3f - 2f * u);
            Vec3 from = mistStartPos != null ? mistStartPos : position();
            Vec3 to = mistEndPos != null ? mistEndPos : position();
            Vec3 next = from.lerp(to, smooth);
            if (Math.abs(to.y - from.y) < 1.5) next = next.add(0, Math.sin(u * Math.PI) * 0.25, 0);
            setPos(next.x, next.y, next.z);
            setDeltaMovement(Vec3.ZERO);

            for (int i = 0; i < 4; i++) {
                double ox = (sl.random.nextDouble() - 0.5) * 1.2;
                double oy = 0.25 + sl.random.nextDouble() * 2.25;
                double oz = (sl.random.nextDouble() - 0.5) * 1.2;
                sl.sendParticles(i % 2 == 0 ? MIST_DUST : MIST_DARK_DUST,
                        next.x + ox, next.y + oy, next.z + oz, 1, 0.14, 0.10, 0.14, 0.01);
            }
            if (t % cfg.mistDamageIntervalTicks() == 0) {
                double r = cfg.mistBodyRadius();
                double rSq = r * r;
                DamageSource src = sl.damageSources().indirectMagic(this, this);
                var box = new AABB(next.x - r, next.y - 0.8, next.z - r, next.x + r, next.y + 2.9, next.z + r);
                for (LivingEntity victim : sl.getEntitiesOfClass(LivingEntity.class, box, this::canAttack)) {
                    double dx = victim.getX() - next.x;
                    double dz = victim.getZ() - next.z;
                    double dy = victim.getY() - next.y;
                    if (dx * dx + dz * dz <= rSq && dy >= -0.8 && dy <= 2.9) {
                        victim.hurt(src, (float) cfg.mistTouchDamage());
                    }
                }
            }
            if (t >= dur) {
                setPos(to.x, to.y, to.z);
                mistStartPos = null;
                mistEndPos = null;
                if (target != null && target.isAlive()) faceTarget(target);
                sl.sendParticles(MIST_DUST, to.x, to.y + 1.35, to.z, 26, 0.65, 0.95, 0.65, 0.04);
                sl.playSound(null, to.x, to.y + 1.2, to.z, CastleMobs.sound("elisabeth_mist_appear"),
                        SoundSource.PLAYERS, Math.max(0.95f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.15f), 1.0f);
                int nextStep = mistFollowUp;
                mistFollowUp = FOLLOW_NONE;
                if (nextStep == FOLLOW_APOCALYPSE) {
                    this.noPhysics = false;
                    this.setNoGravity(true);
                    beginApocalypseDeploy(sl, cfg);
                } else {
                    this.noPhysics = false;
                    this.setNoGravity(false);
                    startQueenAction(Elisabeth.ACTION_IDLE, 1);
                }
            }
        }

        private Vec3 pickSafeTeleportPos(ServerLevel sl, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            for (int i = 0; i < 16; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = Mth.lerp(random.nextDouble(), cfg.mistTeleportMinDist(), cfg.mistTeleportMaxDist());
                double cx = target.getX() + Math.cos(angle) * dist;
                double cz = target.getZ() + Math.sin(angle) * dist;
                if (Math.hypot(cx - getX(), cz - getZ()) < 4.0) continue;
                var foot = BlockPos.containing(cx, target.getY(), cz);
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

        private void beginVampireSword(CastleMobsRules.ElisabethSpec cfg) {
            swordsConjured = 0;
            vampireSwordCd = cfg.vampireSwordCooldownTicks();
            int totalDur = cfg.vampireSwordWindupTicks()
                    + cfg.vampireSwordCount() * cfg.vampireSwordCircleIntervalTicks()
                    + cfg.vampireSwordDeployDelayTicks() + 10;
            startQueenAction(Elisabeth.ACTION_VAMPIRE_SWORD, totalDur);
        }

        private void handleVampireSwordTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            if (target != null && target.isAlive()) faceTarget(target);
            int total = cfg.vampireSwordCount();
            int startT = cfg.vampireSwordWindupTicks();
            int step = cfg.vampireSwordCircleIntervalTicks();
            if (swordsConjured < total && t >= startT + swordsConjured * step) {
                int i = swordsConjured;
                double rad = getYRot() * Mth.DEG_TO_RAD;
                Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad));
                Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
                float u = total <= 1 ? 0f : (i / (float) (total - 1)) * 2f - 1f;
                Vec3 circlePos = position().add(right.scale(u * 3.1)).add(fwd.scale(0.85)).add(0, 3.55 + (1.0 - u * u) * 1.15, 0);
                Vec3 aim = (target != null && target.isAlive())
                        ? target.getBoundingBox().getCenter().subtract(circlePos) : fwd;
                if (aim.lengthSqr() < 1e-4) aim = fwd;
                aim = aim.normalize();
                var pkt = new SigilStart("vampire_sword_gate", sl.getGameTime(), getId(),
                        circlePos, (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0f,
                        (float) (-Math.asin(Mth.clamp(aim.y, -1.0, 1.0)) * Mth.RAD_TO_DEG), sl.random.nextLong());
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(circlePos) <= 80.0 * 80.0) PlayerSync.startCircle(sp, pkt);
                }
                sl.playSound(null, circlePos.x, circlePos.y, circlePos.z,
                        CastleMobs.sound("elisabeth_vampire_sword_cast"), SoundSource.PLAYERS,
                        Math.max(0.85f, MagicConfig.EFFECT_VOLUME.get().floatValue()), 0.88f + i * 0.08f);
                pendingSwords.add(new PendingSword(circlePos, cfg.vampireSwordDeployDelayTicks()));
                swordsConjured++;
            }
            if (t >= queenDuration()) startQueenAction(Elisabeth.ACTION_IDLE, 1);
        }

        private void fireVampireSwordFrom(ServerLevel sl, Vec3 origin, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 aim = (target != null && target.isAlive())
                    ? target.getBoundingBox().getCenter().subtract(origin) : getLookAngle();
            if (aim.lengthSqr() < 1e-4) aim = getLookAngle();
            aim = aim.normalize();
            CastleProjectile.fire(sl, this, CastleProjectile.KIND_VAMPIRE_SWORD, 0,
                    origin, aim, (float) cfg.vampireSwordDamage(), cfg.vampireSwordSpeed(),
                    Math.max(25, (int) Math.ceil(cfg.vampireSwordRange() / cfg.vampireSwordSpeed()) + 10),
                    0, false, cfg.vampireSwordRange(), 0.0);
            sl.playSound(null, origin.x, origin.y, origin.z,
                    CastleMobs.sound("elisabeth_vampire_sword_fire"), SoundSource.PLAYERS,
                    Math.max(0.95f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.15f), 0.96f);
        }

        private void beginApocalypseMistAscent(ServerLevel sl, CastleMobsRules.ElisabethSpec cfg) {
            apocalypseTriggered = true;
            apocalypseCd = cfg.apocalypseCooldownTicks();
            double safeY = getY() + cfg.apocalypseSkyHeight();
            var base = BlockPos.containing(getX(), getY() + 2, getZ());
            for (int dy = 2; dy <= Math.ceil(cfg.apocalypseSkyHeight()) + 1; dy++) {
                if (!sl.getBlockState(base.offset(0, dy, 0)).getCollisionShape(sl, base.offset(0, dy, 0)).isEmpty()) {
                    safeY = Math.max(getY() + 2.5, base.getY() + dy - 2.6);
                    break;
                }
            }
            apocalypseGroundY = getY();
            apocalypseSigilCenter = new Vec3(getX(), safeY + 5.2, getZ());
            beginMistTravel(sl, new Vec3(getX(), safeY, getZ()), FOLLOW_APOCALYPSE, cfg);
        }

        private void beginApocalypseDeploy(ServerLevel sl, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 sigilPos = apocalypseSigilCenter != null ? apocalypseSigilCenter : position().add(0, 5.2, 0);
            var pkt = new SigilStart("apocalypse_sky_sigil", sl.getGameTime(), getId(),
                    sigilPos, 0f, -90f, sl.random.nextLong());
            for (ServerPlayer sp : sl.players()) {
                if (sp.distanceToSqr(sigilPos) <= 120.0 * 120.0) PlayerSync.startCircle(sp, pkt);
            }
            sl.playSound(null, sigilPos.x, sigilPos.y - 2.0, sigilPos.z,
                    CastleMobs.sound("elisabeth_apocalypse_deploy"), SoundSource.PLAYERS,
                    Math.max(1.3f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.45f), 0.94f);
            startQueenAction(Elisabeth.ACTION_APOCALYPSE_DEPLOY, cfg.apocalypseDeployTicks());
        }

        private void handleApocalypseRainTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            if (target != null && target.isAlive()) faceTarget(target);
            if (t % cfg.apocalypsePillarIntervalTicks() == 0) {
                Vec3 center = apocalypseSigilCenter != null ? apocalypseSigilCenter : position().add(0, 5.2, 0);
                double floorY = apocalypseGroundY;
                double sx;
                double sz;
                if (target != null && target.isAlive() && (t / cfg.apocalypsePillarIntervalTicks()) % 2 == 0) {
                    sx = target.getX() + (sl.random.nextDouble() - 0.5) * 3.0;
                    sz = target.getZ() + (sl.random.nextDouble() - 0.5) * 3.0;
                    floorY = target.getY();
                } else {
                    double a = sl.random.nextDouble() * Math.PI * 2;
                    double d = cfg.apocalypseAreaRadius() * Math.sqrt(sl.random.nextDouble());
                    sx = center.x + Math.cos(a) * d;
                    sz = center.z + Math.sin(a) * d;
                }
                spawnApocalypseStrike(sl, this, new Vec3(sx, floorY, sz),
                        cfg.apocalypsePillarRadius(), Math.max(8.0, center.y - floorY),
                        (float) cfg.apocalypsePillarDamage(), cfg.apocalypsePillarWarningTicks());
            }
            if (t >= queenDuration()) {
                beginMistTravel(sl, new Vec3(getX(), apocalypseGroundY, getZ()), FOLLOW_LAND, cfg);
            }
        }

        private void beginRedDevil(ServerLevel sl, LivingEntity target, CastleMobsRules.ElisabethSpec cfg) {
            faceTarget(target);
            Vec3 start = handPos();
            Vec3 aim = target.getBoundingBox().getCenter().subtract(start);
            redDevilDir = aim.lengthSqr() > 1e-4 ? aim.normalize() : getLookAngle();
            gatesSpawned = 0;
            maxGateDist = (float) cfg.redDevilRange();
            startQueenAction(Elisabeth.ACTION_RED_DEVIL_CHARGE, cfg.redDevilChargeTicks());
            redDevilCd = cfg.redDevilCooldownTicks();
            sl.playSound(null, start.x, start.y, start.z, CastleMobs.sound("elisabeth_red_devil_charge"),
                    SoundSource.PLAYERS, Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f), 1.0f);
        }

        private void handleRedDevilChargeTick(ServerLevel sl, LivingEntity target, int t, CastleMobsRules.ElisabethSpec cfg) {
            Vec3 origin = handPos();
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
            if (t == 16) {
                var hit = sl.clip(new ClipContext(origin, origin.add(redDevilDir.scale(cfg.redDevilRange())),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                maxGateDist = hit.getType() != HitResult.Type.MISS
                        ? (float) Math.max(4.0, hit.getLocation().distanceTo(origin) - 0.8)
                        : (float) Math.min(28.0, cfg.redDevilRange());
            }
            int totalGates = cfg.redDevilGateCount();
            int firstGateTick = 17;
            int lastGateTick = Math.max(firstGateTick + 4, cfg.redDevilChargeTicks() - 6);
            int nextThreshold = firstGateTick + (gatesSpawned * (lastGateTick - firstGateTick)) / Math.max(1, totalGates - 1);
            if (gatesSpawned < totalGates && t >= nextThreshold) {
                float spacing = Math.min(4.8f, Math.max(2.4f, (maxGateDist - 2.2f) / Math.max(1, totalGates)));
                double distAlong = 2.4 + gatesSpawned * spacing;
                if (distAlong <= maxGateDist + 0.5) {
                    Vec3 gatePos = origin.add(redDevilDir.scale(distAlong));
                    var pkt = new SigilStart("red_devil_gate", sl.getGameTime(), getId(),
                            gatePos, (float) (Mth.atan2(redDevilDir.z, redDevilDir.x) * Mth.RAD_TO_DEG) - 90.0f,
                            (float) (-Math.asin(Mth.clamp(redDevilDir.y, -1.0, 1.0)) * Mth.RAD_TO_DEG), sl.random.nextLong());
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.distanceToSqr(gatePos) <= 80.0 * 80.0) PlayerSync.startCircle(sp, pkt);
                    }
                    sl.playSound(null, gatePos.x, gatePos.y, gatePos.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                            SoundSource.PLAYERS, 0.85f, 0.72f + gatesSpawned * 0.14f);
                }
                gatesSpawned++;
            }
            if (t >= cfg.redDevilChargeTicks()) {
                CastleProjectile.fireRedDevilSpear(sl, this, origin, redDevilDir,
                        (float) cfg.redDevilDamage(), cfg.redDevilSpearSpeed(),
                        Math.max(25, (int) Math.ceil(cfg.redDevilRange() / cfg.redDevilSpearSpeed()) + 10),
                        cfg.redDevilRange(), cfg.redDevilBlastRadius(), cfg.redDevilWaveRadius());
                sl.playSound(null, origin.x, origin.y, origin.z, CastleMobs.sound("elisabeth_red_devil_throw"),
                        SoundSource.PLAYERS, Math.max(1.2f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.35f), 1.0f);
                startQueenAction(Elisabeth.ACTION_RED_DEVIL_THROW, 18);
            }
        }

        @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
            return CastleMobs.CFG.elisabeth().eyeHeight();
        }
    }
}
