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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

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
    static final int TYPE_KURENAI_SHOCKWAVE = 13;
    static final int TYPE_RED_CRYSTAL_PRISON = 14;
    static final int TYPE_DEMON_PILLAR = 15;
    static final int TYPE_VIOLET_LIGHTNING = 16;
    static final int TYPE_CRIMSON_MIST = 17;
    static final int TYPE_RED_DEVIL_EXPLOSION = 18;
    static final int TYPE_BLOOD_SEA = 19;
    static final int TYPE_APOCALYPSE_PILLAR = 20;
    static final int TYPE_SPEAR_FINAL_BURST = 21;
    static final int TYPE_BLOOD_SIPHON = 22;
    static final int TYPE_WING_SURGE = 23;
    static final int TYPE_FAN_SWEEP = 24;
    static final int TYPE_LAW_SLASH = 25;
    static final int TYPE_LAW_HEAL = 26;
    static final int TYPE_LAW_PILLAR = 27;
    static final int TYPE_SPACE_RIFT = 28;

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
    private float pillarDamage;
    private java.util.UUID pillarOwner;
    private int pillarStrikeTick;
    private boolean pillarStruck;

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

    static void kurenaiShockwave(ServerLevel level, Vec3 pos, float radius) {
        spawn(level, pos, TYPE_KURENAI_SHOCKWAVE, 14, radius, 0f, 0f);
    }

    static void redCrystalPrison(ServerLevel level, Entity target, int duration) {
        var fx = spawn(level, target.position(), TYPE_RED_CRYSTAL_PRISON, Math.max(10, duration),
                Math.max(0.55f, target.getBbWidth() * 0.72f), 0f, Math.max(1.2f, target.getBbHeight() * 1.15f));
        if (fx != null) fx.follow = target;
    }

    static void demonPillar(ServerLevel level, Vec3 groundPos, float radius, float height) {
        spawn(level, groundPos, TYPE_DEMON_PILLAR, 24, radius, 0f, height);
    }

    static void violetLightningArc(ServerLevel level, Vec3 from, Vec3 to, boolean skyBolt) {
        Vec3 delta = to.subtract(from);
        float len = Math.max(0.2f, (float) delta.length());
        float yaw = (float) Math.toDegrees(Math.atan2(delta.x, delta.z));
        float pitch = (float) Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        spawn(level, from, TYPE_VIOLET_LIGHTNING, skyBolt ? 10 : 8, len, yaw, pitch);
    }

    static void spawnCrimsonMist(ServerLevel level, Vec3 pos, float radius, int durationTicks) {
        spawn(level, pos, TYPE_CRIMSON_MIST, Math.max(12, durationTicks), radius, 0f, 0f);
    }

    static void spawnRedDevilExplosion(ServerLevel level, Vec3 pos, float blastRadius, float waveRadius) {
        spawn(level, pos, TYPE_RED_DEVIL_EXPLOSION, 36, blastRadius, 0f, waveRadius);
    }

    static void spawnBloodSea(ServerLevel level, Vec3 pos, float radius, int durationTicks) {
        spawn(level, pos, TYPE_BLOOD_SEA, Math.max(20, durationTicks), radius, 0f, 0f);
    }

    static void spawnApocalypsePillar(ServerLevel level, Vec3 groundPos, float radius, float height, int warningTicks) {
        spawn(level, groundPos, TYPE_APOCALYPSE_PILLAR, Math.max(12, warningTicks) + 16,
                radius, (float) warningTicks, height);
    }

    static void spawnSpearFinalBurst(ServerLevel level, Vec3 pos, float radius) {
        spawn(level, pos, TYPE_SPEAR_FINAL_BURST, 26, radius, 0f, 0f);
    }

    static void spawnBloodSiphon(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        spawn(level, from, TYPE_BLOOD_SIPHON, 10, Math.max(0.4f, (float) delta.length()),
                (float) Math.toDegrees(Math.atan2(delta.x, delta.z)),
                (float) Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
    }

    static void spawnWingSurge(ServerLevel level, Vec3 pos, float yaw, float radius) {
        spawn(level, pos, TYPE_WING_SURGE, 18, radius, yaw, 0f);
    }

    static void spawnFanSweep(ServerLevel level, Vec3 pos, float yaw, float radius, float degrees) {
        spawn(level, pos, TYPE_FAN_SWEEP, 12, radius, yaw, degrees);
    }

    static void spawnLawSlash(ServerLevel level, Vec3 pos, float yaw, float radius) {
        spawn(level, pos, TYPE_LAW_SLASH, 10, radius, yaw, 0f);
    }

    static void spawnLawHeal(ServerLevel level, Vec3 pos, float radius) {
        spawn(level, pos, TYPE_LAW_HEAL, 16, radius, 0f, 0f);
    }

    static final float LAW_PILLAR_HEIGHT = 10.5f;

    static void spawnLawPillar(ServerLevel level, Vec3 groundPos, float radius, int warningTicks,
                               float damage, java.util.UUID ownerId) {
        var fx = spawn(level, groundPos, TYPE_LAW_PILLAR, Math.max(12, warningTicks) + 18,
                radius, (float) warningTicks, LAW_PILLAR_HEIGHT);
        if (fx != null) {
            fx.pillarDamage = damage;
            fx.pillarOwner = ownerId;
            fx.pillarStrikeTick = Math.max(8, warningTicks);
        }
    }

    static void spawnSpaceRift(ServerLevel level, Vec3 pos, float radius, int duration) {
        spawn(level, pos, TYPE_SPACE_RIFT, duration, radius, 0f, 0f);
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
            } else if (t == TYPE_REAPER_SWEEP || t == TYPE_HELLFIRE_LINE || t == TYPE_HELLFIRE_RADIAL
                    || t == TYPE_KURENAI_SHOCKWAVE || t == TYPE_LAW_SLASH || t == TYPE_LAW_HEAL) {
                if (tickCount == 1) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HereticVfxClient.playPixelVfx(this));
                }
            } else if (t == TYPE_LAW_PILLAR) {
                int warn = Math.max(8, Math.round(angleYaw()));
                if (tickCount == warn) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HereticVfxClient.playPixelVfx(this));
                }
                if (tickCount >= warn && tickCount <= warn + 10) {
                    float r = radius() * 0.85f;
                    for (int i = 0; i < 3; i++) {
                        double a = random.nextDouble() * Math.PI * 2;
                        level().addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                                getX() + Math.cos(a) * r, getY() + 0.15 + random.nextDouble() * 3.0,
                                getZ() + Math.sin(a) * r, 0, 0.16, 0);
                    }
                }
            } else if (t == TYPE_RED_CRYSTAL_PRISON) {
                float r = radius() * 1.15f;
                float h = angleRoll();
                if (tickCount % 2 == 0) {
                    double a = random.nextDouble() * Math.PI * 2;
                    double dist = r * (0.65 + random.nextDouble() * 0.55);
                    level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                            getX() + Math.cos(a) * dist, getY() + 0.15 + random.nextDouble() * h,
                            getZ() + Math.sin(a) * dist, 0, 0.05, 0);
                }
            } else if (t == TYPE_RED_DEVIL_EXPLOSION) {
                if (tickCount == 1) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CastleStage3Client.triggerCameraShake(
                            position(), (float) CastleMobs.CFG.elisabeth().redDevilCameraShake()));
                }
                if (tickCount <= 12) {
                    float r = radius() * (0.25f + 0.75f * tickCount / 12f);
                    for (int i = 0; i < 6; i++) {
                        double a = random.nextDouble() * Math.PI * 2;
                        double e = (random.nextDouble() - 0.35) * Math.PI;
                        double dist = r * (0.35 + random.nextDouble() * 0.65);
                        double ox = Math.cos(a) * Math.cos(e) * dist;
                        double oy = Math.sin(e) * dist;
                        double oz = Math.sin(a) * Math.cos(e) * dist;
                        level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                                getX() + ox, getY() + oy, getZ() + oz,
                                ox * 0.08, oy * 0.08 + 0.04, oz * 0.08);
                    }
                }
            } else if (t == TYPE_CRIMSON_MIST) {
                float r = radius();
                for (int i = 0; i < 3; i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    double dist = r * Math.sqrt(random.nextDouble());
                    level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                            getX() + Math.cos(a) * dist, getY() + 0.25 + random.nextDouble() * 1.9,
                            getZ() + Math.sin(a) * dist, 0, 0.03, 0);
                }
            } else if (t == TYPE_BLOOD_SEA) {
                float r = radius();
                int count = tickCount < 14 ? 8 : 5;
                for (int i = 0; i < count; i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    double dist = r * Math.sqrt(random.nextDouble());
                    level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                            getX() + Math.cos(a) * dist, getY() + 0.12 + random.nextDouble() * 0.65,
                            getZ() + Math.sin(a) * dist, 0, 0.06 + random.nextDouble() * 0.08, 0);
                }
            } else if (t == TYPE_APOCALYPSE_PILLAR) {
                int warn = Math.max(4, Math.round(angleYaw()));
                if (tickCount >= warn && tickCount <= warn + 10) {
                    float r = radius() * 0.9f;
                    for (int i = 0; i < 3; i++) {
                        double a = random.nextDouble() * Math.PI * 2;
                        level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                                getX() + Math.cos(a) * r, getY() + 0.15 + random.nextDouble() * 2.2,
                                getZ() + Math.sin(a) * r, Math.cos(a) * 0.08, 0.14, Math.sin(a) * 0.08);
                    }
                }
            } else if (t == TYPE_SPEAR_FINAL_BURST) {
                if (tickCount == 1) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                            CastleStage3Client.triggerCameraShake(position(), 0.95f));
                }
                if (tickCount <= 10) {
                    float r = radius() * (0.25f + 0.75f * tickCount / 10f);
                    for (int i = 0; i < 5; i++) {
                        double a = random.nextDouble() * Math.PI * 2;
                        double e = (random.nextDouble() - 0.35) * Math.PI;
                        double dist = r * (0.4 + random.nextDouble() * 0.6);
                        level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                                getX() + Math.cos(a) * Math.cos(e) * dist,
                                getY() + Math.sin(e) * dist,
                                getZ() + Math.sin(a) * Math.cos(e) * dist,
                                Math.cos(a) * 0.12, 0.08, Math.sin(a) * 0.12);
                    }
                }
            } else if (t == TYPE_DEMON_PILLAR) {
                if (tickCount == 1) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HereticVfxClient.playDemonPillarImpact(this));
                }
                if (tickCount <= 16) {
                    float r = radius() * 0.85f;
                    float h = angleRoll();
                    for (int i = 0; i < 3; i++) {
                        double a = random.nextDouble() * Math.PI * 2;
                        double dist = r * random.nextDouble();
                        level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                                getX() + Math.cos(a) * dist, getY() + 0.2 + random.nextDouble() * h,
                                getZ() + Math.sin(a) * dist, 0, 0.16, 0);
                    }
                }
            }
        } else {
            if(vfxType()==TYPE_LIGHT_IMPACT && tickCount==2 && level() instanceof ServerLevel level)
                Content.playAt(level,position(),"wand_impact");
            if (vfxType() == TYPE_LAW_PILLAR && !pillarStruck && tickCount >= pillarStrikeTick && level() instanceof ServerLevel server) {
                pillarStruck = true;
                double r = Math.max(1.2, radius());
                var caster = pillarOwner != null ? server.getEntity(pillarOwner) : null;
                var src = caster instanceof net.minecraft.world.entity.LivingEntity lo
                        ? damageSources().indirectMagic(this, lo) : damageSources().magic();
                var box = new net.minecraft.world.phys.AABB(getX() - r, getY() - 1.5, getZ() - r,
                        getX() + r, getY() + 6.5, getZ() + r);
                for (var victim : server.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                        e -> e.isAlive())) {
                    if (caster instanceof net.minecraft.server.level.ServerPlayer sp) {
                        if (!FormBehaviors.validTarget(sp, victim)
                                || Math.hypot(victim.getX() - getX(), victim.getZ() - getZ()) > r) continue;
                        float scaled = AffinityScaling.damage(sp, victim, PlayerData.Affinity.ORDER, pillarDamage);
                        if (scaled > 0f) BranchEffects.hurt(sp, PlayerData.Affinity.ORDER, victim, src, scaled);
                        continue;
                    }
                    if (victim instanceof LawTempleEntities.LawAngelMob) continue;
                    if (victim instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())) continue;
                    if (caster instanceof LawTempleEntities.ArchangelBoss boss && boss.isAlive()
                            && !boss.isAlliedTo(victim) && Math.hypot(victim.getX() - getX(), victim.getZ() - getZ()) <= r)
                        victim.hurt(src, pillarDamage);
                }
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        getX(), getY() + 1.5, getZ(), 28, r * 0.45, 2.5, r * 0.45, 0.08);
                server.playSound(null, getX(), getY() + 1.0, getZ(),
                        net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER,
                        net.minecraft.sounds.SoundSource.HOSTILE, 0.65f, 1.55f);
            }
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
        int t = vfxType();
        if (t == TYPE_VIOLET_LIGHTNING) {
            float r = Math.max(4f, radius());
            return getBoundingBox().inflate(r, r, r);
        }
        if (t == TYPE_RED_DEVIL_EXPLOSION) {
            float r = Math.max(radius(), angleRoll()) + 2.5f;
            return getBoundingBox().inflate(r, Math.max(6f, radius() + 2f), r);
        }
        if (t == TYPE_CRIMSON_MIST) {
            float r = radius() + 2.0f;
            return getBoundingBox().inflate(r, 4.0, r);
        }
        if (t == TYPE_BLOOD_SEA) {
            float r = radius() + 2.5f;
            return getBoundingBox().inflate(r, 3.5, r);
        }
        if (t == TYPE_APOCALYPSE_PILLAR) {
            float r = radius() + 2.0f;
            return getBoundingBox().inflate(r, Math.max(4f, angleRoll() + 3.0f), r);
        }
        if (t == TYPE_SPEAR_FINAL_BURST) {
            float r = radius() + 2.5f;
            return getBoundingBox().inflate(r, r + 1.5f, r);
        }
        if (t == TYPE_BLOOD_SIPHON || t == TYPE_SPACE_RIFT) {
            float r = Math.max(3.0f, radius() + 1.5f);
            return getBoundingBox().inflate(r, t == TYPE_SPACE_RIFT ? r + 2.5f : r, r);
        }
        float h = (t == TYPE_BRIAR || t == TYPE_DEMON_PILLAR) ? angleRoll() : radius();
        return getBoundingBox().inflate(Math.max(2,radius()),Math.max(3,h),Math.max(2,radius()));
    }
}
