package dev.solarion;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Transient (noSave) 3D abyssal violet-light VFX & server-authoritative hazard entity
 * spawned by DeepSeaWhaleEntity and DeepSeaAbyssOrbEntity.
 */
final class DeepSeaWhaleVfxEntity extends Entity {
    static final int TYPE_RUSH_CORRIDOR = 1;
    static final int TYPE_TAIL_ARC = 2;
    static final int TYPE_ROAR_WAVE = 3;
    static final int TYPE_LIGHT_PILLAR = 4;
    static final int TYPE_MAELSTROM = 5;
    static final int TYPE_ORB_BURST = 6;

    private static final EntityDataAccessor<Integer> VFX_TYPE =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WINDUP =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LENGTH =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DIR_X =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DIR_Y =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DIR_Z =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> YAW_DEG =
            SynchedEntityData.defineId(DeepSeaWhaleVfxEntity.class, EntityDataSerializers.FLOAT);

    private UUID ownerId;
    private float damage;
    private float knockback;
    private float pullRadius;
    private float pullStrength;
    private int activeTicks;
    private boolean shakeTriggered;
    private final Set<UUID> hitPlayers = new HashSet<>();

    DeepSeaWhaleVfxEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static DeepSeaWhaleVfxEntity spawn(
            ServerLevel sl, int vfxType, Vec3 pos, LivingEntity owner,
            int windupTicks, int activeTicks, int fadeTicks,
            float radius, float length, float height, Vec3 dir, float yawDeg,
            float damage, float knockback, float pullRadius, float pullStrength
    ) {
        DeepSeaWhaleVfxEntity e = DeepSeaEntities.DEEP_SEA_WHALE_VFX.get().create(sl);
        if (e == null) return null;
        e.setPos(pos.x, pos.y, pos.z);
        e.ownerId = owner != null ? owner.getUUID() : null;
        e.damage = damage;
        e.knockback = knockback;
        e.pullRadius = pullRadius;
        e.pullStrength = pullStrength;
        e.activeTicks = Math.max(1, activeTicks);
        e.entityData.set(VFX_TYPE, vfxType);
        e.entityData.set(AGE, 0);
        e.entityData.set(WINDUP, Math.max(0, windupTicks));
        e.entityData.set(DURATION, Math.max(1, windupTicks + activeTicks + fadeTicks));
        e.entityData.set(RADIUS, radius);
        e.entityData.set(LENGTH, length);
        e.entityData.set(HEIGHT, height);
        Vec3 n = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, -1);
        e.entityData.set(DIR_X, (float) n.x);
        e.entityData.set(DIR_Y, (float) n.y);
        e.entityData.set(DIR_Z, (float) n.z);
        e.entityData.set(YAW_DEG, yawDeg);
        sl.addFreshEntity(e);
        return e;
    }

    int vfxType() { return entityData.get(VFX_TYPE); }
    int ageTicks() { return entityData.get(AGE); }
    int durationTicks() { return Math.max(1, entityData.get(DURATION)); }
    int windupTicks() { return entityData.get(WINDUP); }
    float radius() { return entityData.get(RADIUS); }
    float length() { return entityData.get(LENGTH); }
    float height() { return entityData.get(HEIGHT); }
    Vec3 dir() { return new Vec3(entityData.get(DIR_X), entityData.get(DIR_Y), entityData.get(DIR_Z)); }
    float yawDeg() { return entityData.get(YAW_DEG); }

    @Override protected void defineSynchedData() {
        entityData.define(VFX_TYPE, TYPE_ORB_BURST);
        entityData.define(AGE, 0);
        entityData.define(DURATION, 20);
        entityData.define(WINDUP, 0);
        entityData.define(RADIUS, 4.0f);
        entityData.define(LENGTH, 10.0f);
        entityData.define(HEIGHT, 8.0f);
        entityData.define(DIR_X, 0.0f);
        entityData.define(DIR_Y, 0.0f);
        entityData.define(DIR_Z, -1.0f);
        entityData.define(YAW_DEG, 0.0f);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    /** Prevent large underwater pillars, rings, and corridors from frustum-culling early. */
    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(32.0, 32.0, 32.0);
    }

    @Override public void tick() {
        super.tick();
        int age = ageTicks();
        int dur = durationTicks();
        int windup = windupTicks();
        int type = vfxType();

        if (level().isClientSide) {
            if (!shakeTriggered && age >= windup) {
                if (type == TYPE_LIGHT_PILLAR) {
                    shakeTriggered = true;
                    DeepSeaWhaleVfxClient.triggerCameraShake(position(), 0.9f);
                } else if (type == TYPE_MAELSTROM) {
                    shakeTriggered = true;
                    DeepSeaWhaleVfxClient.triggerCameraShake(position(), 1.85f);
                } else if (type == TYPE_ROAR_WAVE) {
                    shakeTriggered = true;
                    DeepSeaWhaleVfxClient.triggerCameraShake(position(), 1.35f);
                }
            }
            return;
        }

        if (!(level() instanceof ServerLevel sl)) return;

        LivingEntity owner = ownerId != null && sl.getEntity(ownerId) instanceof LivingEntity le ? le : null;

        if (type == TYPE_LIGHT_PILLAR) {
            if (age == windup) {
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2.2f, 0.62f);
                sl.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.4f, 0.80f);
            }
            if (age >= windup && age < windup + activeTicks) {
                float r = radius();
                float h = height();
                AABB box = new AABB(getX() - r, getY() - 2.0, getZ() - r, getX() + r, getY() + h, getZ() + r);
                for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, box, e -> DebugItems.combatTarget(owner,e))) {
                    if (hitPlayers.contains(p.getUUID())) continue;
                    double hd = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
                    if (hd <= r) {
                        hitPlayers.add(p.getUUID());
                        p.hurt(owner != null ? damageSources().indirectMagic(this, owner) : damageSources().magic(), damage);
                        Vec3 out = new Vec3(p.getX() - getX(), 0, p.getZ() - getZ());
                        if (out.lengthSqr() > 1e-4) out = out.normalize().scale(knockback * 0.45);
                        p.setDeltaMovement(p.getDeltaMovement().add(out.x, knockback * 0.65, out.z));
                        p.hurtMarked = true;
                    }
                }
            }
        } else if (type == TYPE_MAELSTROM) {
            if (age < windup) {
                float pr = Math.max(radius(), pullRadius);
                AABB pullBox = new AABB(getX() - pr, getY() - pr * 0.65, getZ() - pr,
                        getX() + pr, getY() + pr * 0.65, getZ() + pr);
                for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, pullBox, e -> DebugItems.combatTarget(owner,e))) {
                    Vec3 toCenter = position().subtract(p.position());
                    double dist = toCenter.length();
                    if (dist > 2.2 && dist <= pr) {
                        Vec3 pull = toCenter.scale(pullStrength / dist);
                        p.setDeltaMovement(p.getDeltaMovement().add(pull.x, pull.y * 0.65, pull.z));
                        p.hurtMarked = true;
                    }
                }
            } else if (age == windup) {
                sl.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.4f, 0.48f);
                sl.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.HOSTILE, 1.8f, 0.62f);
                float r = radius();
                AABB burstBox = new AABB(getX() - r, getY() - r, getZ() - r, getX() + r, getY() + r, getZ() + r);
                for (LivingEntity p : sl.getEntitiesOfClass(LivingEntity.class, burstBox, e -> DebugItems.combatTarget(owner,e))) {
                    double dist = p.position().distanceTo(position());
                    if (dist <= r && hitPlayers.add(p.getUUID())) {
                        p.hurt(owner != null ? damageSources().indirectMagic(this, owner) : damageSources().magic(), damage);
                        Vec3 out = p.position().subtract(position());
                        if (out.lengthSqr() > 1e-4) out = out.normalize().scale(knockback);
                        else out = new Vec3(0, 0.6, 0);
                        p.setDeltaMovement(p.getDeltaMovement().add(out.x, Math.max(0.45, out.y * 0.5), out.z));
                        p.hurtMarked = true;
                    }
                }
            }
        }

        if (age + 1 >= dur) {
            discard();
        } else {
            entityData.set(AGE, age + 1);
        }
    }
}
