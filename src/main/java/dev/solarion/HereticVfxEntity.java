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
    static final int TYPE_LIGHT_ARROW = 4;
    static final int TYPE_LIGHT_IMPACT = 5;
    static final int TYPE_POLLEN_BLOOM = 6;
    static final int TYPE_FLOWER_SWEEP = 7;
    static final int TYPE_BRIAR = 8;
    static final int TYPE_BRIAR_CAST = 9;
    static final int TYPE_REAPER_SWEEP = 10;
    static final int TYPE_HELLFIRE_LINE = 11;
    static final int TYPE_HELLFIRE_RADIAL = 12;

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
    private Entity follow;

    HereticVfxEntity(EntityType<? extends HereticVfxEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    int vfxType() { return entityData.get(VFX_TYPE); }
    int duration() { return entityData.get(DURATION); }
    float radius() { return entityData.get(RADIUS); }
    float angleYaw() { return entityData.get(ANGLE_YAW); }
    float angleRoll() { return entityData.get(ANGLE_ROLL); }

    private static HereticVfxEntity spawn(ServerLevel level, Vec3 pos, int type, int duration, float radius, float yaw, float roll) {
        var fx = HereticForest.VFX.get().create(level);
        if (fx == null) return null;
        fx.setPos(pos);
        fx.entityData.set(VFX_TYPE, type);
        fx.entityData.set(DURATION, duration);
        fx.entityData.set(RADIUS, radius);
        fx.entityData.set(ANGLE_YAW, yaw);
        fx.entityData.set(ANGLE_ROLL, roll);
        return level.addFreshEntity(fx)?fx:null;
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

    static void lightArrow(ServerLevel level, Vec3 start, Vec3 end, boolean impact) {
        Vec3 delta = end.subtract(start);
        spawn(level, start, TYPE_LIGHT_ARROW, 8, (float) delta.length(),
                (float) Math.toDegrees(Math.atan2(delta.x, delta.z)),
                (float) Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
        if (impact) spawn(level,end,TYPE_LIGHT_IMPACT,14,.85f,0,0);
    }

    static void pollen(ServerLevel level, Entity target) {
        var fx=spawn(level,target.position(),TYPE_POLLEN_BLOOM,28,1.75f,0,0);
        if(fx!=null) fx.follow=target;
    }

    static void flowerSweep(ServerLevel level, Vec3 pos, float yaw, float radius, float degrees) {
        spawn(level,pos,TYPE_FLOWER_SWEEP,10,radius,yaw,degrees);
    }

    static void briar(ServerLevel level, Entity target, float radius, float height, int duration) {
        var fx=spawn(level,target.position(),TYPE_BRIAR,Math.max(12,duration),radius,0,height);
        if(fx!=null) fx.follow=target;
    }

    static void briarCast(ServerLevel level,Vec3 from,Vec3 to) {
        var delta=to.subtract(from);
        spawn(level,from,TYPE_BRIAR_CAST,10,(float)delta.length(),
                (float)Math.toDegrees(Math.atan2(delta.x,delta.z)),
                (float)Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
    }

    static void spawnFollowingSigil(ServerLevel level, Entity caster, float radius, int duration) {
        var fx = spawn(level, caster.position().add(0, 0.08, 0), TYPE_BLOOD_SIGIL, Math.max(12, duration), radius, 0f, 0f);
        if (fx != null) fx.follow = caster;
    }

    static void reaperSweep(ServerLevel level, Vec3 pos, float yaw, float reach, float degrees) {
        spawn(level, pos, TYPE_REAPER_SWEEP, 14, reach, yaw, degrees);
    }

    static void hellfireLine(ServerLevel level, Vec3 pos, float yaw, float length, float width) {
        spawn(level, pos, TYPE_HELLFIRE_LINE, 14, length, yaw, width);
    }

    static void hellfireRadial(ServerLevel level, Vec3 pos, float radius) {
        spawn(level, pos, TYPE_HELLFIRE_RADIAL, 20, radius, 0f, 0f);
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
            } else if (t == TYPE_HELLFIRE_LINE || t == TYPE_HELLFIRE_RADIAL) {
                float r = radius();
                for (int i = 0; i < 3; i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    double dist = r * random.nextDouble();
                    level().addParticle(net.minecraft.core.particles.ParticleTypes.FLAME,
                            getX() + Math.cos(a) * dist, getY() + 0.2 + random.nextDouble() * 0.5,
                            getZ() + Math.sin(a) * dist, 0, 0.08, 0);
                }
            } else if (t == TYPE_REAPER_SWEEP && tickCount < 5) {
                float r = radius() * 0.85f;
                double yawRad = Math.toRadians(-angleYaw() + (random.nextDouble() - 0.5) * angleRoll());
                level().addParticle(net.minecraft.core.particles.ParticleTypes.WITCH,
                        getX() + Math.sin(yawRad) * r, getY() + (random.nextDouble() - 0.5) * 0.3,
                        getZ() + Math.cos(yawRad) * r, 0, 0.03, 0);
            }
        } else {
            if(vfxType()==TYPE_LIGHT_IMPACT && tickCount==2 && level() instanceof ServerLevel level)
                Content.playAt(level,position(),"wand_impact");
            if(follow!=null) {
                if(!follow.isAlive() || follow.level()!=level()) {discard();return;}
                setPos(follow.position());
            }
            if(tickCount >= duration()) discard();
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) {return distance<128*128;}
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(Math.max(2,radius()),Math.max(3,vfxType()==TYPE_BRIAR?angleRoll():radius()),Math.max(2,radius()));
    }
}
