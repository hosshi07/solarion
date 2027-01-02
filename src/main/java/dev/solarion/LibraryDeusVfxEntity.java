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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Transient (noSave) gold & ice-cyan clockwork VFX + server-authoritative hazard entity
 * for the World Library rooftop Grand Boss 「デウス・エクス・マキナ」.
 */
final class LibraryDeusVfxEntity extends Entity {
    static final int TYPE_ORBITAL_BEAM = 1;
    static final int TYPE_JUDGMENT_PILLAR = 2;
    static final int TYPE_STAR_MINE = 3;
    static final int TYPE_SUMMON_BEAM = 4;
    static final int TYPE_PHASE_BURST = 5;

    private static final EntityDataAccessor<Integer> VFX_TYPE =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WINDUP =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> END_X =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> END_Y =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> END_Z =
            SynchedEntityData.defineId(LibraryDeusVfxEntity.class, EntityDataSerializers.FLOAT);

    private UUID ownerId;
    private float damage;
    private int activeTicks;
    private boolean shakeTriggered;
    private final Set<UUID> hitPlayers = new HashSet<>();

    LibraryDeusVfxEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static LibraryDeusVfxEntity spawn(ServerLevel sl, int vfxType, Vec3 pos, Vec3 endPos, LivingEntity owner,
                                      int windupTicks, int activeTicks, int fadeTicks, float radius, float damage) {
        LibraryDeusVfxEntity e = WorldLibraryEntities.DEUS_VFX.get().create(sl);
        if (e == null) return null;
        e.setPos(pos.x, pos.y, pos.z);
        e.ownerId = owner != null ? owner.getUUID() : null;
        e.damage = damage;
        e.activeTicks = Math.max(1, activeTicks);
        e.entityData.set(VFX_TYPE, vfxType);
        e.entityData.set(AGE, 0);
        e.entityData.set(WINDUP, Math.max(0, windupTicks));
        e.entityData.set(DURATION, Math.max(1, windupTicks + activeTicks + fadeTicks));
        e.entityData.set(RADIUS, radius);
        e.entityData.set(END_X, (float) endPos.x);
        e.entityData.set(END_Y, (float) endPos.y);
        e.entityData.set(END_Z, (float) endPos.z);
        sl.addFreshEntity(e);
        return e;
    }

    int vfxType() { return entityData.get(VFX_TYPE); }
    int ageTicks() { return entityData.get(AGE); }
    int durationTicks() { return Math.max(1, entityData.get(DURATION)); }
    int windupTicks() { return entityData.get(WINDUP); }
    float radius() { return entityData.get(RADIUS); }
    Vec3 endPos() { return new Vec3(entityData.get(END_X), entityData.get(END_Y), entityData.get(END_Z)); }

    @Override protected void defineSynchedData() {
        entityData.define(VFX_TYPE, TYPE_STAR_MINE);
        entityData.define(AGE, 0);
        entityData.define(DURATION, 24);
        entityData.define(WINDUP, 0);
        entityData.define(RADIUS, 3.0f);
        entityData.define(END_X, 0f);
        entityData.define(END_Y, 0f);
        entityData.define(END_Z, 0f);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(28.0, 28.0, 28.0);
    }

    @Override public void tick() {
        super.tick();
        int age = ageTicks();
        int dur = durationTicks();
        int windup = windupTicks();
        int type = vfxType();

        if (level().isClientSide) {
            if (!shakeTriggered && age >= windup) {
                if (type == TYPE_JUDGMENT_PILLAR) {
                    shakeTriggered = true;
                    LibraryDeusExMachinaClient.triggerCameraShake(position(), 0.75f);
                } else if (type == TYPE_PHASE_BURST) {
                    shakeTriggered = true;
                    LibraryDeusExMachinaClient.triggerCameraShake(position(), 1.65f);
                } else if (type == TYPE_STAR_MINE) {
                    shakeTriggered = true;
                    LibraryDeusExMachinaClient.triggerCameraShake(position(), 0.55f);
                }
            }
            return;
        }

        if (!(level() instanceof ServerLevel sl)) return;
        LivingEntity owner = ownerId != null && sl.getEntity(ownerId) instanceof LivingEntity le ? le : null;

        if (type == TYPE_JUDGMENT_PILLAR) {
            if (age == windup) {
                sl.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.8f, 1.15f);
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.8f, 0.72f);
            }
            if (age >= windup && age < windup + activeTicks) {
                float r = radius();
                AABB box = new AABB(getX() - r, getY() - 1.0, getZ() - r, getX() + r, getY() + 20.0, getZ() + r);
                for (Player p : sl.getEntitiesOfClass(Player.class, box, LibraryDeusVfxEntity::canHit)) {
                    if (hitPlayers.contains(p.getUUID())) continue;
                    if (Math.hypot(p.getX() - getX(), p.getZ() - getZ()) <= r) {
                        hitPlayers.add(p.getUUID());
                        p.hurt(owner != null ? damageSources().indirectMagic(this, owner) : damageSources().magic(), damage);
                        p.setDeltaMovement(p.getDeltaMovement().add(0, 0.45, 0));
                        p.hurtMarked = true;
                    }
                }
            }
        } else if (type == TYPE_STAR_MINE && age == windup) {
            float r = radius();
            sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.2f, 1.25f);
            AABB box = new AABB(getX() - r, getY() - r, getZ() - r, getX() + r, getY() + r, getZ() + r);
            for (Player p : sl.getEntitiesOfClass(Player.class, box, LibraryDeusVfxEntity::canHit)) {
                if (p.position().distanceTo(position()) <= r && hitPlayers.add(p.getUUID())) {
                    p.hurt(owner != null ? damageSources().indirectMagic(this, owner) : damageSources().magic(), damage);
                    Vec3 kb = p.position().subtract(position());
                    if (kb.lengthSqr() > 1e-4) kb = kb.normalize().scale(0.8);
                    p.setDeltaMovement(p.getDeltaMovement().add(kb.x, 0.35, kb.z));
                    p.hurtMarked = true;
                }
            }
        }

        if (age + 1 >= dur) {
            discard();
        } else {
            entityData.set(AGE, age + 1);
        }
    }

    static boolean canHit(Player p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }
}
