package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Short-lived, non-saved emissive 3D VFX entity for crimson slashes, blood sigils, novas, and pillars. */
final class HereticVfxEntity extends Entity {
    static final int TYPE_SLASH_ARC = 0;
    static final int TYPE_BLOOD_SIGIL = 1;
    static final int TYPE_CRIMSON_NOVA = 2;
    static final int TYPE_SPAWN_PILLAR = 3;

    private static final EntityDataAccessor<Integer> VFX_TYPE =
            SynchedEntityData.defineId(HereticVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION =
            SynchedEntityData.defineId(HereticVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS =
            SynchedEntityData.defineId(HereticVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ANGLE_YAW =
            SynchedEntityData.defineId(HereticVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ANGLE_ROLL =
            SynchedEntityData.defineId(HereticVfxEntity.class, EntityDataSerializers.FLOAT);

    HereticVfxEntity(EntityType<? extends HereticVfxEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    int vfxType() { return entityData.get(VFX_TYPE); }
    int duration() { return entityData.get(DURATION); }
    float radius() { return entityData.get(RADIUS); }
    float angleYaw() { return entityData.get(ANGLE_YAW); }
    float angleRoll() { return entityData.get(ANGLE_ROLL); }

    private static void spawn(ServerLevel level, Vec3 pos, int type, int duration, float radius, float yaw, float roll) {
        var fx = HereticForest.VFX.get().create(level);
        if (fx == null) return;
        fx.setPos(pos);
        fx.entityData.set(VFX_TYPE, type);
        fx.entityData.set(DURATION, duration);
        fx.entityData.set(RADIUS, radius);
        fx.entityData.set(ANGLE_YAW, yaw);
        fx.entityData.set(ANGLE_ROLL, roll);
        level.addFreshEntity(fx);
    }

    static void spawnSlashArc(ServerLevel level, Vec3 pos, float yaw, float roll, float radius) {
        spawn(level, pos, TYPE_SLASH_ARC, 10, radius, yaw, roll);
    }

    static void spawnBloodSigil(ServerLevel level, Vec3 pos, float radius, int warningTicks) {
        spawn(level, pos, TYPE_BLOOD_SIGIL, warningTicks + 14, radius, 0f, 0f);
    }

    static void spawnCrimsonNova(ServerLevel level, Vec3 pos, float radius, int duration) {
        spawn(level, pos, TYPE_CRIMSON_NOVA, duration, radius, 0f, 0f);
    }

    static void spawnPillar(ServerLevel level, Vec3 pos, float radius, int duration) {
        spawn(level, pos, TYPE_SPAWN_PILLAR, duration, radius, 0f, 0f);
    }

    @Override protected void defineSynchedData() {
        entityData.define(VFX_TYPE, TYPE_SLASH_ARC);
        entityData.define(DURATION, 12);
        entityData.define(RADIUS, 2.5f);
        entityData.define(ANGLE_YAW, 0f);
        entityData.define(ANGLE_ROLL, 0f);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            int t = vfxType();
            if (t == TYPE_BLOOD_SIGIL || t == TYPE_SPAWN_PILLAR) {
                float r = radius();
                for (int i = 0; i < 2; i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    double dist = r * (0.4 + random.nextDouble() * 0.6);
                    level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                            getX() + Math.cos(a) * dist, getY() + 0.15 + random.nextDouble() * 0.5,
                            getZ() + Math.sin(a) * dist, 0, 0.09, 0);
                }
            }
        } else if (tickCount >= duration()) {
            discard();
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPickable() { return false; }
}
