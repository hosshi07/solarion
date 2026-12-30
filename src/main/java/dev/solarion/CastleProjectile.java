package dev.solarion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Custom projectiles for Elisabeth's Castle mobs, lieutenants, and player reward weapons. */
final class CastleProjectile extends ThrowableProjectile {
    static final int KIND_EIMA_DAGGER = 0;
    static final int KIND_ARCANE_ORB = 1;
    static final int KIND_REAPER_SCYTHE = 2;
    static final int KIND_DEMON_ORB = 3;
    static final int KIND_DARK_SLASH = 4;
    static final int KIND_BLOOD_ARROW = 5;
    static final int KIND_BLOOD_ORB = 6;
    static final int KIND_RED_DEVIL_SPEAR = 7;
    static final int KIND_VAMPIRE_SWORD = 8;
    static final int KIND_DEMON_LORD_SPEAR = 9;
    static final int KIND_FEATHER_BLADE = 10;
    static final int KIND_LAW_ORB = 11;
    static final int KIND_LIGHT_WAVE = 12;

    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ELEMENT =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> WALL_PIERCE =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> EMBEDDED_TARGET_ID =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EMBED_PULSE =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SPEAR_YAW =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SPEAR_PITCH =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.FLOAT);

    private static final DustParticleOptions[] ELEMENT_TRAILS = {
            new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.28f), 1.1f), // Chaos Crimson
            new DustParticleOptions(new Vector3f(0.62f, 0.28f, 0.98f), 1.1f), // Space Violet
            new DustParticleOptions(new Vector3f(0.18f, 0.92f, 0.45f), 1.1f), // Nature Emerald
            new DustParticleOptions(new Vector3f(1.00f, 0.85f, 0.30f), 1.1f)  // Order Gold
    };
    private static final DustParticleOptions SCYTHE_TRAIL =
            new DustParticleOptions(new Vector3f(0.72f, 0.25f, 0.98f), 1.25f);
    private static final DustParticleOptions DARK_SLASH_TRAIL =
            new DustParticleOptions(new Vector3f(0.92f, 0.28f, 0.72f), 1.2f);
    private static final DustParticleOptions BLOOD_ARROW_TRAIL =
            new DustParticleOptions(new Vector3f(0.86f, 0.06f, 0.16f), 1.15f);
    private static final DustParticleOptions BLOOD_ORB_TRAIL =
            new DustParticleOptions(new Vector3f(0.92f, 0.06f, 0.18f), 1.45f);
    private static final DustParticleOptions VAMPIRE_SWORD_TRAIL =
            new DustParticleOptions(new Vector3f(1.00f, 0.14f, 0.28f), 1.35f);
    private static final DustParticleOptions RED_DEVIL_TRAIL =
            new DustParticleOptions(new Vector3f(1.00f, 0.16f, 0.30f), 1.9f);
    private static final DustParticleOptions DEMON_TRAIL =
            new DustParticleOptions(new Vector3f(1.0f, 0.22f, 0.08f), 1.3f);
    private static final DustParticleOptions LAW_GOLD_TRAIL =
            new DustParticleOptions(new Vector3f(0.98f, 0.87f, 0.44f), 1.25f);

    private int maxTicks = 55;
    private int debuffTicks = 100;
    private boolean playerOwned;
    private double maxRange;
    private double aoeRadius;
    private double waveRadius;
    private double traveled;
    private boolean boomerang;
    private boolean returning;
    private int boomerangOutTicks = 14;
    private double boomerangSpeed = 1.25;
    private final Set<UUID> pierced = new HashSet<>();

    // Demon Lord's Spear homing & embedded lifesteal DoT state
    private UUID lockedTargetId;
    private float spearDotDamage;
    private float spearFinalDamage;
    private int spearIntervalTicks = 16;
    private float spearHealRatio = 0.40f;
    private double spearArmorReduction = 0.45;
    private double spearDmgMult = 1.25;
    private double spearSpeed = 2.65;
    private int embedTicks;
    private int pulsesDone;
    private int deadLingerTicks;
    private Vec3 embedOffset = Vec3.ZERO;

    CastleProjectile(EntityType<? extends CastleProjectile> type, Level level) {
        super(type, level);
    }

    int kind() { return entityData.get(KIND); }
    int element() { return entityData.get(ELEMENT); }
    boolean wallPiercing() { return entityData.get(WALL_PIERCE); }
    int embeddedTargetId() { return entityData.get(EMBEDDED_TARGET_ID); }
    int embedPulse() { return entityData.get(EMBED_PULSE); }
    float spearYaw() { return entityData.get(SPEAR_YAW); }
    float spearPitch() { return entityData.get(SPEAR_PITCH); }

    static void fire(ServerLevel level, LivingEntity shooter, int kind, int element,
                     Vec3 start, Vec3 dir, float damage, double speed, int maxTicks,
                     int debuffTicks, boolean playerOwned) {
        fire(level, shooter, kind, element, start, dir, damage, speed, maxTicks, debuffTicks, playerOwned, 0.0, 0.0);
    }

    static void fire(ServerLevel level, LivingEntity shooter, int kind, int element,
                     Vec3 start, Vec3 dir, float damage, double speed, int maxTicks,
                     int debuffTicks, boolean playerOwned, double maxRange) {
        fire(level, shooter, kind, element, start, dir, damage, speed, maxTicks, debuffTicks, playerOwned, maxRange, 0.0);
    }

    static void fire(ServerLevel level, LivingEntity shooter, int kind, int element,
                     Vec3 start, Vec3 dir, float damage, double speed, int maxTicks,
                     int debuffTicks, boolean playerOwned, double maxRange, double aoeRadius) {
        fire(level, shooter, kind, element, start, dir, damage, speed, maxTicks, debuffTicks,
                playerOwned, maxRange, aoeRadius, 1.0);
    }

    // Snapshot the casting weapon. A later hand change must not overwrite the bleed.
    private double bleedPower = 1.0;

    static void fire(ServerLevel level, LivingEntity shooter, int kind, int element,
                     Vec3 start, Vec3 dir, float damage, double speed, int maxTicks,
                     int debuffTicks, boolean playerOwned, double maxRange, double aoeRadius, double bleedPower) {

        var proj = CastleMobs.PROJECTILE.get().create(level);
        if (proj == null) return;
        proj.setOwner(shooter);
        proj.entityData.set(KIND, kind);
        proj.entityData.set(ELEMENT, element);
        proj.entityData.set(DAMAGE, damage);
        boolean wallPierce = playerOwned && kind == KIND_REAPER_SCYTHE;
        proj.entityData.set(WALL_PIERCE, wallPierce);
        proj.noPhysics = wallPierce;
        proj.maxTicks = maxTicks;
        proj.debuffTicks = debuffTicks;
        proj.playerOwned = playerOwned;
        proj.maxRange = maxRange;
        proj.bleedPower = bleedPower;
        proj.aoeRadius = aoeRadius;
        proj.setPos(start);
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        proj.shoot(norm.x, norm.y, norm.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    static void fireBoomerangScythe(ServerLevel level, LivingEntity shooter, Vec3 start, Vec3 dir,
                                     float damage, double speed, int outTicks, int debuffTicks) {
        var proj = CastleMobs.PROJECTILE.get().create(level);
        if (proj == null) return;
        proj.setOwner(shooter);
        proj.entityData.set(KIND, KIND_REAPER_SCYTHE);
        proj.entityData.set(ELEMENT, 0);
        proj.entityData.set(DAMAGE, damage);
        proj.entityData.set(WALL_PIERCE, true);
        proj.noPhysics = true;
        proj.playerOwned = false;
        proj.boomerang = true;
        proj.returning = false;
        proj.boomerangOutTicks = Math.max(6, outTicks);
        proj.boomerangSpeed = Math.max(0.5, speed);
        proj.maxTicks = proj.boomerangOutTicks * 2 + 22;
        proj.debuffTicks = debuffTicks;
        proj.maxRange = 48.0;
        proj.setPos(start);
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        proj.shoot(norm.x, norm.y, norm.z, (float) proj.boomerangSpeed, 0.0f);
        level.addFreshEntity(proj);
    }

    static void fireRedDevilSpear(ServerLevel level, LivingEntity shooter, Vec3 start, Vec3 dir,
                                  float damage, double speed, int maxTicks, double maxRange,
                                  double blastRadius, double visualWaveRadius) {
        fireRedDevilSpear(level, shooter, start, dir, damage, speed, maxTicks, maxRange,
                blastRadius, visualWaveRadius, false);
    }

    static void fireRedDevilSpear(ServerLevel level, LivingEntity shooter, Vec3 start, Vec3 dir,
                                  float damage, double speed, int maxTicks, double maxRange,
                                  double blastRadius, double visualWaveRadius, boolean playerOwned) {
        var proj = CastleMobs.PROJECTILE.get().create(level);
        if (proj == null) return;
        proj.setOwner(shooter);
        proj.entityData.set(KIND, KIND_RED_DEVIL_SPEAR);
        proj.entityData.set(ELEMENT, 0);
        proj.entityData.set(DAMAGE, damage);
        proj.entityData.set(WALL_PIERCE, false);
        proj.noPhysics = true;
        proj.maxTicks = maxTicks;
        proj.debuffTicks = 0;
        proj.playerOwned = playerOwned;
        proj.maxRange = maxRange;
        proj.aoeRadius = blastRadius;
        proj.waveRadius = visualWaveRadius;
        proj.setPos(start);
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        proj.shoot(norm.x, norm.y, norm.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    static void fireDemonLordSpear(ServerLevel level, LivingEntity shooter, Vec3 start, Vec3 dir,
                                   UUID lockedTargetId, float impactDamage, float dotDamage, float finalDamage,
                                   int intervalTicks, float healRatio, int debuffTicks,
                                   double armorReduction, double dmgMult, double speed, double maxRange) {
        var proj = CastleMobs.PROJECTILE.get().create(level);
        if (proj == null) return;
        proj.setOwner(shooter);
        proj.entityData.set(KIND, KIND_DEMON_LORD_SPEAR);
        proj.entityData.set(ELEMENT, 0);
        proj.entityData.set(DAMAGE, impactDamage);
        proj.entityData.set(WALL_PIERCE, true);
        proj.entityData.set(EMBEDDED_TARGET_ID, -1);
        proj.entityData.set(EMBED_PULSE, 0);
        proj.noPhysics = true;
        proj.playerOwned = true;
        proj.lockedTargetId = lockedTargetId;
        proj.spearDotDamage = dotDamage;
        proj.spearFinalDamage = finalDamage;
        proj.spearIntervalTicks = Math.max(4, intervalTicks);
        proj.spearHealRatio = healRatio;
        proj.debuffTicks = Math.max(20, debuffTicks);
        proj.spearArmorReduction = armorReduction;
        proj.spearDmgMult = dmgMult;
        proj.spearSpeed = speed;
        proj.maxRange = maxRange;
        proj.maxTicks = Math.max(50, (int) Math.ceil(maxRange / Math.max(0.5, speed)) + 30);
        proj.setPos(start);
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        proj.setSpearAngles(norm);
        proj.shoot(norm.x, norm.y, norm.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    private void setSpearAngles(Vec3 dir) {
        float h = (float) dir.horizontalDistance();
        float yaw = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
        float pitch = (float) Math.toDegrees(Math.atan2(dir.y, h));
        entityData.set(SPEAR_YAW, yaw);
        entityData.set(SPEAR_PITCH, pitch);
    }

    @Override protected void defineSynchedData() {
        entityData.define(KIND, KIND_ARCANE_ORB);
        entityData.define(ELEMENT, 0);
        entityData.define(DAMAGE, 12.0f);
        entityData.define(WALL_PIERCE, false);
        entityData.define(EMBEDDED_TARGET_ID, -1);
        entityData.define(EMBED_PULSE, 0);
        entityData.define(SPEAR_YAW, 0f);
        entityData.define(SPEAR_PITCH, 0f);
    }

    @Override public boolean isNoGravity() { return true; }
    @Override protected float getGravity() { return 0.0f; }

    @Override public void tick() {
        if (kind() == KIND_DEMON_LORD_SPEAR) {
            tickDemonLordSpear();
            return;
        }
        if (kind() == KIND_FEATHER_BLADE) {
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            Vec3 newPos = oldPos.add(vel);
            if (level().isClientSide) {
                setPos(newPos);
                level().addParticle(VAMPIRE_SWORD_TRAIL, getX(), getY(), getZ(), 0, 0.01, 0);
                if (tickCount % 2 == 0) level().addParticle(HereticForest.CRIMSON_GLYPH.get(), getX(), getY(), getZ(), 0, 0.02, 0);
                return;
            }
            var hitBlock = level().clip(new net.minecraft.world.level.ClipContext(
                    oldPos, newPos, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            Vec3 endPos = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? hitBlock.getLocation() : newPos;
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, endPos).inflate(0.65, 0.55, 0.65);
                var spOwner = (playerOwned && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) ? sp : null;
                DamageSource src = spOwner != null
                        ? bypassCooldownMagic(spOwner)
                        : (getOwner() instanceof LivingEntity lo ? damageSources().indirectMagic(this, lo) : damageSources().magic());
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity)) {
                    if (!pierced.add(target.getUUID())) continue;
                    float dmg = spOwner != null
                            ? AffinityScaling.damage(spOwner, target, PlayerData.Affinity.CHAOS, entityData.get(DAMAGE))
                            : entityData.get(DAMAGE);
                    if (dmg > 0f && BranchEffects.chaos(getOwner(),target,src,dmg)) {
                        if (spOwner != null) {
                            var rw = CastleMobs.CFG.rewards();
                            CastleRewards.applyCrimsonBleed(target, spOwner, (float) (rw.crimsonFanBleedDamage() * bleedPower),
                                    rw.crimsonFanBleedTicks(), rw.crimsonFanBleedIntervalTicks());
                        }
                        server.sendParticles(VAMPIRE_SWORD_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                                target.getZ(), 10, 0.3, 0.3, 0.3, 0.06);
                    }
                }
                if (hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    server.sendParticles(VAMPIRE_SWORD_TRAIL, endPos.x, endPos.y, endPos.z, 8, 0.2, 0.2, 0.2, 0.05);
                    discard();
                    return;
                }
            }
            setPos(endPos);
            traveled += vel.length();
            double limit = maxRange > 0 ? maxRange : 30.0;
            if (traveled >= limit || tickCount >= maxTicks) discard();
            return;
        }
        if (kind() == KIND_BLOOD_ORB) {
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            Vec3 newPos = oldPos.add(vel);
            if (level().isClientSide) {
                setPos(newPos);
                level().addParticle(BLOOD_ORB_TRAIL, getX(), getY(), getZ(), 0, 0.01, 0);
                if (tickCount % 2 == 0) level().addParticle(HereticForest.CRIMSON_GLYPH.get(), getX(), getY(), getZ(), 0, 0.02, 0);
                return;
            }
            var hitBlock = level().clip(new net.minecraft.world.level.ClipContext(
                    oldPos, newPos, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            Vec3 endPos = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? hitBlock.getLocation() : newPos;
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, endPos).inflate(0.55);
                var hits = server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity);
                if (!hits.isEmpty()) {
                    var target = hits.get(0);
                    float dmg = entityData.get(DAMAGE);
                    DamageSource src;
                    if (playerOwned && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) {
                        dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(sp));
                        src = bypassCooldownMagic(sp);
                    } else {
                        src = getOwner() instanceof LivingEntity lo
                                ? damageSources().indirectMagic(this, lo)
                                : damageSources().magic();
                    }
                    if (dmg > 0f) {
                        float before = target.getHealth() + target.getAbsorptionAmount();
                        if (BranchEffects.chaos(getOwner(),target,src,dmg) && playerOwned && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) {
                            float dealt = Math.max(0f, before - (target.getHealth() + target.getAbsorptionAmount()));
                            QueensRoseForm.onQueenHit(sp, target, dealt);
                        }
                    }
                    server.sendParticles(BLOOD_ORB_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                            target.getZ(), 16, 0.35, 0.35, 0.35, 0.08);
                    server.sendParticles(HereticForest.CRIMSON_GLYPH.get(), target.getX(), target.getY() + target.getBbHeight() * 0.5,
                            target.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
                    discard();
                    return;
                }
                if (hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    server.sendParticles(BLOOD_ORB_TRAIL, endPos.x, endPos.y, endPos.z, 12, 0.25, 0.25, 0.25, 0.06);
                    discard();
                    return;
                }
            }
            setPos(endPos);
            traveled += vel.length();
            double limit = maxRange > 0 ? maxRange : 34.0;
            if (traveled >= limit || tickCount >= maxTicks) discard();
            return;
        }
        if (kind() == KIND_VAMPIRE_SWORD) {
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            Vec3 newPos = oldPos.add(vel);
            if (level().isClientSide) {
                setPos(newPos);
                for (int i = 0; i < 2; i++) {
                    Vec3 p = oldPos.lerp(newPos, i * 0.5);
                    level().addParticle(VAMPIRE_SWORD_TRAIL, p.x, p.y, p.z, 0, 0.01, 0);
                }
                if (tickCount % 2 == 0) {
                    level().addParticle(HereticForest.CRIMSON_GLYPH.get(), getX(), getY(), getZ(), 0, 0.02, 0);
                }
                return;
            }
            var hitBlock = level().clip(new net.minecraft.world.level.ClipContext(
                    oldPos, newPos, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            Vec3 endPos = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? hitBlock.getLocation() : newPos;
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, endPos).inflate(0.62);
                var hits = server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity);
                if (!hits.isEmpty()) {
                    var target = hits.get(0);
                    float dmg = entityData.get(DAMAGE);
                    DamageSource src;
                    if (playerOwned && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) {
                        dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(sp));
                        src = bypassCooldownMagic(sp);
                    } else {
                        src = getOwner() instanceof LivingEntity lo
                                ? damageSources().indirectMagic(this, lo)
                                : damageSources().magic();
                    }
                    if (dmg > 0f) {
                        float before = target.getHealth() + target.getAbsorptionAmount();
                        if (BranchEffects.chaos(getOwner(),target,src,dmg) && playerOwned && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) {
                            float dealt = Math.max(0f, before - (target.getHealth() + target.getAbsorptionAmount()));
                            QueensRoseForm.onQueenHit(sp, target, dealt);
                        }
                    }
                    server.sendParticles(VAMPIRE_SWORD_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                            target.getZ(), 18, 0.4, 0.4, 0.4, 0.10);
                    server.sendParticles(HereticForest.CRIMSON_GLYPH.get(), target.getX(), target.getY() + target.getBbHeight() * 0.5,
                            target.getZ(), 12, 0.35, 0.35, 0.35, 0.08);
                    discard();
                    return;
                }
                if (hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    server.sendParticles(VAMPIRE_SWORD_TRAIL, endPos.x, endPos.y, endPos.z, 12, 0.28, 0.28, 0.28, 0.08);
                    discard();
                    return;
                }
            }
            setPos(endPos);
            traveled += vel.length();
            double limit = maxRange > 0 ? maxRange : 42.0;
            if (traveled >= limit || tickCount >= maxTicks) discard();
            return;
        }
        if (kind() == KIND_RED_DEVIL_SPEAR) {
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            Vec3 newPos = oldPos.add(vel);
            if (level().isClientSide) {
                setPos(newPos);
                for (int i = 0; i < 3; i++) {
                    double frac = i / 3.0;
                    Vec3 p = oldPos.lerp(newPos, frac);
                    level().addParticle(RED_DEVIL_TRAIL, p.x, p.y, p.z, 0, 0.015, 0);
                    if (i == 0) level().addParticle(HereticForest.CRIMSON_GLYPH.get(), p.x, p.y, p.z, 0, 0.03, 0);
                }
                return;
            }
            var hitBlock = level().clip(new net.minecraft.world.level.ClipContext(
                    oldPos, newPos, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            Vec3 endPos = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? hitBlock.getLocation() : newPos;
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, endPos).inflate(0.85);
                var hits = server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity);
                if (!hits.isEmpty()) {
                    detonateRedDevil(server, hits.get(0).getBoundingBox().getCenter());
                    discard();
                    return;
                }
                if (hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    detonateRedDevil(server, endPos);
                    discard();
                    return;
                }
                traveled += vel.length();
                double limit = maxRange > 0 ? maxRange : 44.0;
                if (traveled >= limit || tickCount >= maxTicks) {
                    detonateRedDevil(server, endPos);
                    discard();
                    return;
                }
            }
            setPos(endPos);
            return;
        }
        if (kind() == KIND_BLOOD_ARROW) {
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            Vec3 newPos = oldPos.add(vel);
            if (level().isClientSide) {
                setPos(newPos);
                level().addParticle(BLOOD_ARROW_TRAIL, getX(), getY(), getZ(), 0, 0.01, 0);
                if (tickCount % 2 == 0) level().addParticle(HereticForest.CRIMSON_GLYPH.get(), getX(), getY(), getZ(), 0, 0.01, 0);
                return;
            }
            var hitBlock = level().clip(new net.minecraft.world.level.ClipContext(
                    oldPos, newPos, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            Vec3 endPos = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? hitBlock.getLocation() : newPos;
            boolean hitEntity = false;
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, endPos).inflate(0.45);
                var candidates = server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity);
                if (!candidates.isEmpty()) {
                    hitEntity = true;
                    endPos = candidates.get(0).getBoundingBox().getCenter();
                }
                if (hitEntity || hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    detonateBloodArrow(server, endPos);
                    discard();
                    return;
                }
            }
            setPos(endPos);
            traveled += vel.length();
            double limit = maxRange > 0 ? maxRange : 52.0;
            if (traveled >= limit || tickCount >= maxTicks) discard();
            return;
        }
        if (kind() == KIND_DARK_SLASH || kind() == KIND_LIGHT_WAVE) {
            boolean isLight = kind() == KIND_LIGHT_WAVE;
            DustParticleOptions trail = isLight ? LAW_GOLD_TRAIL : DARK_SLASH_TRAIL;
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            Vec3 newPos = oldPos.add(vel);
            if (level().isClientSide) {
                if (tickCount == 1 && !isLight) {
                    net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                            net.minecraftforge.api.distmarker.Dist.CLIENT,
                            () -> () -> HereticVfxClient.playDarkKnightSlash(this));
                }
                setPos(newPos);
                Vec3 dir = vel.lengthSqr() > 1e-6 ? vel.normalize() : new Vec3(0, 0, 1);
                Vec3 right = new Vec3(-dir.z, 0, dir.x);
                if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);
                else right = right.normalize();
                for (int i = -1; i <= 1; i++) {
                    Vec3 p = newPos.add(right.scale(i * 0.65));
                    level().addParticle(trail, p.x, p.y, p.z, 0, 0.015, 0);
                }
                if (tickCount % 2 == 0) level().addParticle(isLight ? ParticleTypes.END_ROD : ParticleTypes.WITCH, getX(), getY(), getZ(), 0, 0.02, 0);
                return;
            }
            var hitBlock = level().clip(new net.minecraft.world.level.ClipContext(
                    oldPos, newPos, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            Vec3 endPos = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? hitBlock.getLocation() : newPos;
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, endPos).inflate(1.15, 0.65, 1.15);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity)) {
                    if (pierced.add(target.getUUID())) {
                        if (isLight) hitLightWaveTarget(server, target);
                        else hitDarkSlashTarget(server, target);
                    }
                }
                if (hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    server.sendParticles(trail, endPos.x, endPos.y, endPos.z, 10, 0.3, 0.25, 0.3, 0.05);
                    discard();
                    return;
                }
            }
            setPos(endPos);
            traveled += vel.length();
            double limit = maxRange > 0 ? maxRange : 16.0;
            if (traveled >= limit || tickCount >= maxTicks) discard();
            return;
        }
        if (wallPiercing()) {
            // Completely bypass block & entity stopping: straight horizontal spinning 3D scythe piercing walls & foes!
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            if (boomerang && !level().isClientSide) {
                if (!returning) {
                    if (tickCount >= boomerangOutTicks - 4 && tickCount < boomerangOutTicks) {
                        vel = vel.scale(0.84);
                        setDeltaMovement(vel);
                    }
                    if (tickCount >= boomerangOutTicks) {
                        returning = true;
                        pierced.clear();
                    }
                }
                if (returning) {
                    if (getOwner() instanceof LivingEntity owner && owner.isAlive()) {
                        Vec3 toOwner = owner.getBoundingBox().getCenter().subtract(oldPos);
                        if (toOwner.lengthSqr() <= 2.56) {
                            discard();
                            return;
                        }
                        vel = toOwner.normalize().scale(boomerangSpeed * 1.15);
                        setDeltaMovement(vel);
                    } else {
                        discard();
                        return;
                    }
                }
            }
            Vec3 newPos = oldPos.add(vel);
            setPos(newPos);
            if (level().isClientSide) {
                for (int i = 0; i < 3; i++) {
                    double a = (tickCount * 1.1) + i * (Math.PI * 2 / 3);
                    level().addParticle(SCYTHE_TRAIL,
                            getX() + Math.cos(a) * 0.95, getY() + 0.12, getZ() + Math.sin(a) * 0.95,
                            0, 0.02, 0);
                }
                level().addParticle(ParticleTypes.WITCH, getX(), getY() + 0.1, getZ(), 0, 0.02, 0);
                return;
            }
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, newPos).inflate(1.25, 0.75, 1.25);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity)) {
                    if (pierced.add(target.getUUID())) hitReaperTarget(server, target);
                }
            }
            traveled += vel.length();
            double limit = maxRange > 0 ? maxRange : 34.0;
            if ((!boomerang && traveled >= limit) || tickCount >= maxTicks) discard();
            return;
        }
        super.tick();
        if (level().isClientSide) {
            int k = kind();
            if (k == KIND_REAPER_SCYTHE) {
                for (int i = 0; i < 2; i++) {
                    double a = (tickCount * 0.9) + i * Math.PI;
                    level().addParticle(SCYTHE_TRAIL,
                            getX() + Math.cos(a) * 0.5, getY() + 0.15, getZ() + Math.sin(a) * 0.5,
                            0, 0.02, 0);
                }
                if (tickCount % 2 == 0) {
                    level().addParticle(ParticleTypes.WITCH, getX(), getY() + 0.1, getZ(), 0, 0.02, 0);
                }
            } else if (k == KIND_DEMON_ORB) {
                level().addParticle(DEMON_TRAIL, getX(), getY(), getZ(), 0, 0.02, 0);
                level().addParticle(HereticForest.CRIMSON_GLYPH.get(), getX(), getY(), getZ(), 0, 0.03, 0);
            } else if (k == KIND_ARCANE_ORB) {
                int el = Mth.clamp(element(), 0, ELEMENT_TRAILS.length - 1);
                level().addParticle(ELEMENT_TRAILS[el], getX(), getY(), getZ(), 0, 0.015, 0);
            } else {
                level().addParticle(HereticForest.CRIMSON_GLYPH.get(), getX(), getY(), getZ(), 0, 0.01, 0);
            }
            return;
        }
        if (tickCount >= maxTicks) discard();
    }

    private void tickDemonLordSpear() {
        baseTick();
        int embId = embeddedTargetId();
        if (embId >= 0) {
            var targetEnt = level().getEntity(embId);
            if (level().isClientSide) {
                if (targetEnt instanceof LivingEntity le && le.isAlive()) {
                    setPos(le.getX(), le.getY() + le.getBbHeight() * 0.55, le.getZ());
                    if (tickCount % 2 == 0) {
                        level().addParticle(RED_DEVIL_TRAIL, getX(), getY(), getZ(), 0, 0.03, 0);
                        level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                                getX() + (random.nextDouble() - 0.5) * 0.8,
                                getY() + (random.nextDouble() - 0.5) * 0.8,
                                getZ() + (random.nextDouble() - 0.5) * 0.8, 0, 0.05, 0);
                    }
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            if (!(targetEnt instanceof LivingEntity target) || !target.isAlive()) {
                deadLingerTicks++;
                if (deadLingerTicks >= 6) discard();
                return;
            }
            setPos(target.position().add(embedOffset));
            embedTicks++;
            if (embedTicks >= (pulsesDone + 1) * spearIntervalTicks) {
                pulsesDone++;
                entityData.set(EMBED_PULSE, pulsesDone);
                boolean finalPulse = pulsesDone >= 3;
                float baseDmg = finalPulse ? spearFinalDamage : spearDotDamage;
                var owner = getOwner();
                float dmg = baseDmg;
                if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
                    dmg = AffinityScaling.damage(sp, target, PlayerData.Affinity.CHAOS, baseDmg);
                }
                float dealt = 0f;
                if (dmg > 0f) {
                    float before = target.getHealth() + target.getAbsorptionAmount();
                    var src = bypassCooldownMagic(owner);
                    if (BranchEffects.chaos(getOwner(),target,src,dmg)) {
                        float after = target.getHealth() + target.getAbsorptionAmount();
                        dealt = Math.max(0f, before - after);
                    }
                }
                if (dealt > 0f && owner instanceof LivingEntity lo && lo.isAlive()) {
                    lo.heal(dealt * spearHealRatio);
                    HereticVfxEntity.spawnBloodSiphon(server, target.getBoundingBox().getCenter(),
                            lo.getBoundingBox().getCenter());
                }
                float vol = Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * (finalPulse ? 1.55f : 1.15f));
                if (finalPulse) {
                    HereticVfxEntity.spawnSpearFinalBurst(server, target.getBoundingBox().getCenter(), 4.2f);
                    server.sendParticles(RED_DEVIL_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.55,
                            target.getZ(), 28, 0.9, 0.8, 0.9, 0.14);
                    server.sendParticles(HereticForest.CRIMSON_GLYPH.get(), target.getX(), target.getY() + target.getBbHeight() * 0.55,
                            target.getZ(), 32, 1.0, 0.9, 1.0, 0.16);
                    server.playSound(null, target.getX(), target.getY() + 1.0, target.getZ(),
                            CastleMobs.sound("demon_lord_spear_burst"),
                            net.minecraft.sounds.SoundSource.PLAYERS, vol, 0.98f);
                    if (target.isAlive()) {
                        target.addEffect(BranchEffects.debuff(getOwner(),MobEffects.MOVEMENT_SLOWDOWN, debuffTicks, 1));
                        target.addEffect(BranchEffects.debuff(getOwner(),MobEffects.WEAKNESS, debuffTicks, 1));
                        var data=BranchEffects.caster(owner);
                        CastleRewards.applySpearArmorShred(target,server,spearArmorReduction*BranchEffects.curse(data),
                                1+(spearDmgMult-1)*BranchEffects.curse(data),
                                BranchEffects.duration(data,PlayerData.Affinity.CHAOS,debuffTicks));
                    }
                    discard();
                } else {
                    HereticVfxEntity.spawnCrimsonNova(server, target.position().add(0, 0.35, 0), 2.3f, 10);
                    server.sendParticles(RED_DEVIL_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.55,
                            target.getZ(), 14, 0.45, 0.45, 0.45, 0.08);
                    server.playSound(null, target.getX(), target.getY() + 1.0, target.getZ(),
                            CastleMobs.sound("demon_lord_spear_drain"),
                            net.minecraft.sounds.SoundSource.PLAYERS, vol, 0.92f + pulsesDone * 0.10f);
                }
            }
            return;
        }

        // Flying wall-piercing homing phase
        Vec3 oldPos = position();
        Vec3 vel = getDeltaMovement();
        if (level().isClientSide) {
            Vec3 newPos = oldPos.add(vel);
            setPos(newPos);
            for (int i = 0; i < 3; i++) {
                Vec3 p = oldPos.lerp(newPos, i / 3.0);
                level().addParticle(RED_DEVIL_TRAIL, p.x, p.y, p.z, 0, 0.015, 0);
                if (i == 0) level().addParticle(HereticForest.CRIMSON_GLYPH.get(), p.x, p.y, p.z, 0, 0.025, 0);
            }
            return;
        }
        if (!(level() instanceof ServerLevel server)) return;

        LivingEntity locked = null;
        if (lockedTargetId != null) {
            var ent = server.getEntity(lockedTargetId);
            if (ent instanceof LivingEntity le && le.isAlive() && canHitEntity(le)) {
                locked = le;
            } else {
                lockedTargetId = null;
            }
        }
        if (locked == null) {
            // Dynamically acquire nearest valid enemy within 6.5m of spear trajectory
            var scanBox = getBoundingBox().inflate(6.5);
            locked = server.getEntitiesOfClass(LivingEntity.class, scanBox, this::canHitEntity).stream()
                    .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(this)))
                    .orElse(null);
            if (locked != null) lockedTargetId = locked.getUUID();
        }
        if (locked != null) {
            Vec3 toTarget = locked.getBoundingBox().getCenter().subtract(oldPos);
            double dist = toTarget.length();
            if (dist <= spearSpeed + 1.05) {
                impaleTarget(server, locked);
                return;
            }
            Vec3 desiredDir = toTarget.normalize();
            vel = desiredDir.scale(spearSpeed);
            setDeltaMovement(vel);
            setSpearAngles(desiredDir);
        }

        Vec3 newPos = oldPos.add(vel);
        var hitBox = new net.minecraft.world.phys.AABB(oldPos, newPos).inflate(0.95);
        var hits = server.getEntitiesOfClass(LivingEntity.class, hitBox, this::canHitEntity);
        if (!hits.isEmpty()) {
            impaleTarget(server, hits.get(0));
            return;
        }
        setPos(newPos);
        traveled += vel.length();
        double limit = maxRange > 0 ? maxRange * 1.45 : 68.0;
        if (traveled >= limit || tickCount >= maxTicks) discard();
    }

    private DamageSource bypassCooldownMagic(Entity owner) {
        DamageSource base = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        return new DamageSource(base.typeHolder(), this, owner) {
            @Override public boolean is(net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> tag) {
                return tag == net.minecraft.tags.DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
            }
        };
    }

    private void impaleTarget(ServerLevel server, LivingEntity target) {
        Vec3 center = target.getBoundingBox().getCenter();
        this.embedOffset = center.subtract(target.position());
        setPos(center);
        setDeltaMovement(Vec3.ZERO);
        this.entityData.set(EMBEDDED_TARGET_ID, target.getId());
        this.entityData.set(EMBED_PULSE, 0);
        this.embedTicks = 0;
        this.pulsesDone = 0;

        var owner = getOwner();
        float dmg = entityData.get(DAMAGE);
        if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
            dmg = AffinityScaling.damage(sp, target, PlayerData.Affinity.CHAOS, dmg);
        }
        if (dmg > 0f) {
            BranchEffects.chaos(owner,target,bypassCooldownMagic(owner),dmg);
        }
        HereticVfxEntity.spawnCrimsonNova(server, target.position().add(0, 0.35, 0), 3.0f, 12);
        server.sendParticles(RED_DEVIL_TRAIL, center.x, center.y, center.z, 22, 0.55, 0.55, 0.55, 0.12);
        server.sendParticles(HereticForest.CRIMSON_GLYPH.get(), center.x, center.y, center.z, 18, 0.50, 0.50, 0.50, 0.10);
        float vol = Math.max(1.25f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.4f);
        server.playSound(null, center.x, center.y, center.z,
                CastleMobs.sound("demon_lord_spear_impale"),
                net.minecraft.sounds.SoundSource.PLAYERS, vol, 0.96f);
    }

    private void detonateRedDevil(ServerLevel server, Vec3 center) {
        var cfg = CastleMobs.CFG.elisabeth();
        double r = aoeRadius > 0 ? aoeRadius : cfg.redDevilBlastRadius();
        double wr = waveRadius > 0 ? waveRadius : cfg.redDevilWaveRadius();
        double rSq = r * r;
        float baseDmg = entityData.get(DAMAGE);
        var owner = getOwner();
        net.minecraft.server.level.ServerPlayer spOwner = (playerOwned && owner instanceof net.minecraft.server.level.ServerPlayer sp) ? sp : null;
        DamageSource src = spOwner != null
                ? bypassCooldownMagic(spOwner)
                : (owner instanceof LivingEntity lo
                        ? damageSources().indirectMagic(this, lo)
                        : damageSources().magic());
        var box = new net.minecraft.world.phys.AABB(
                center.x - r, center.y - r, center.z - r,
                center.x + r, center.y + r, center.z + r);
        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box,
                e -> canHitEntity(e) && e.getBoundingBox().getCenter().distanceToSqr(center) <= rSq)) {
            float dmg = spOwner != null
                    ? baseDmg * (float) (Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(spOwner))
                    : baseDmg;
            if (dmg <= 0f) continue;
            float before = target.getHealth() + target.getAbsorptionAmount();
            if (BranchEffects.chaos(getOwner(),target,src,dmg)) {
                if (spOwner != null) {
                    float dealt = Math.max(0f, before - (target.getHealth() + target.getAbsorptionAmount()));
                    QueensRoseForm.onQueenHit(spOwner, target, dealt);
                }
                Vec3 push = target.position().subtract(center).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.knockback(1.15, -push.x, -push.z);
                }
            }
        }
        HereticVfxEntity.spawnRedDevilExplosion(server, center, (float) r, (float) wr);
        server.sendParticles(RED_DEVIL_TRAIL, center.x, center.y, center.z, 48, r * 0.45, r * 0.40, r * 0.45, 0.14);
        server.sendParticles(HereticForest.CRIMSON_GLYPH.get(), center.x, center.y, center.z, 54, r * 0.50, r * 0.45, r * 0.50, 0.18);
        server.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, 36, r * 0.40, r * 0.35, r * 0.40, 0.12);
        server.sendParticles(ParticleTypes.LAVA, center.x, center.y, center.z, 22, r * 0.30, r * 0.25, r * 0.30, 0.10);
        float vol = Math.max(1.8f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 2.0f);
        server.playSound(null, center.x, center.y, center.z, CastleMobs.sound("elisabeth_red_devil_impact"),
                spOwner != null ? net.minecraft.sounds.SoundSource.PLAYERS : net.minecraft.sounds.SoundSource.HOSTILE,
                vol, 0.96f);
    }

    private void detonateBloodArrow(ServerLevel server, Vec3 center) {
        var owner = getOwner();
        double r = aoeRadius > 0 ? aoeRadius : CastleMobs.CFG.rewards().kurenaiBowRadius();
        double rSq = r * r;
        float baseDmg = entityData.get(DAMAGE);
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        var box = new net.minecraft.world.phys.AABB(
                center.x - r, center.y - r, center.z - r,
                center.x + r, center.y + r, center.z + r);
        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box,
                e -> canHitEntity(e) && e.getBoundingBox().getCenter().distanceToSqr(center) <= rSq)) {
            float dmg = baseDmg;
            if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
                dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(sp));
            }
            if (dmg > 0f && BranchEffects.chaos(getOwner(),target,src,dmg)) {
                Vec3 push = target.position().subtract(center).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.knockback(0.65, -push.x, -push.z);
                }
            }
        }
        HereticVfxEntity.kurenaiShockwave(server, center, (float) r);
        server.playSound(null, center.x, center.y, center.z,
                HereticForest.sound("elder_vampire_nova"), net.minecraft.sounds.SoundSource.PLAYERS,
                MagicConfig.EFFECT_VOLUME.get().floatValue(), 1.25f);
    }

    private void hitLightWaveTarget(ServerLevel server, LivingEntity target) {
        var owner = getOwner();
        float dmg = entityData.get(DAMAGE);
        if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
            dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.ORDER) * Passives.power(sp));
        }
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        if (dmg > 0f && target.hurt(src, dmg)) {
            server.sendParticles(LAW_GOLD_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                    12, 0.35, 0.35, 0.35, 0.05);
        }
    }

    private void hitDarkSlashTarget(ServerLevel server, LivingEntity target) {
        var owner = getOwner();
        float dmg = entityData.get(DAMAGE);
        if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
            dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(sp));
        }
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        if (BranchEffects.chaos(getOwner(),target,src,dmg)) {
            server.sendParticles(DARK_SLASH_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                    14, 0.35, 0.35, 0.35, 0.06);
        }
    }

    private void hitReaperTarget(ServerLevel server, LivingEntity target) {
        var owner = getOwner();
        float dmg = entityData.get(DAMAGE);
        if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
            dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(sp));
        }
        if (playerOwned && target.getMobType() == net.minecraft.world.entity.MobType.UNDEAD) {
            dmg *= (float) CastleMobs.CFG.rewards().guapalScytheUndeadMultiplier();
        }
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        if (BranchEffects.chaos(getOwner(),target,src,dmg)) {
            if (debuffTicks > 0) {
                target.addEffect(BranchEffects.debuff(getOwner(),MobEffects.WITHER, debuffTicks, 0));
                target.addEffect(BranchEffects.debuff(getOwner(),MobEffects.WEAKNESS, debuffTicks, 0));
                if (!playerOwned) {
                    target.addEffect(BranchEffects.debuff(owner,MobEffects.MOVEMENT_SLOWDOWN, Math.max(40, debuffTicks / 2), 1));
                    target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, Math.max(40, debuffTicks / 2), 0));
                }
            }
            server.sendParticles(SCYTHE_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                    16, 0.4, 0.4, 0.4, 0.07);
        }
    }

    @Override protected boolean canHitEntity(Entity target) {
        if (target == getOwner() || !(target instanceof LivingEntity living)) return false;
        if (playerOwned && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) {
            return FormBehaviors.validTarget(sp, living);
        }
        if (DebugItems.hostile(getOwner(),target)) return true;
        if (getOwner() instanceof LivingEntity lo && LawTempleEntities.areNaturalEnemies(lo, living)) return true;
        if (getOwner() instanceof CastleMobEntities.RetainerAlly ally) {
            return ally.canAttack(living);
        }
        if (getOwner() instanceof Enemy) {
            if (living instanceof Player p) return !p.isSpectator() && !p.isCreative();
            return CastleMobEntities.isRetainerAlly(living);
        }
        return super.canHitEntity(target);
    }

    @Override protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide || !(hit.getEntity() instanceof LivingEntity target)) return;
        var owner = getOwner();
        float dmg = entityData.get(DAMAGE);
        if (playerOwned && owner instanceof net.minecraft.server.level.ServerPlayer sp && target.getMobType() == net.minecraft.world.entity.MobType.UNDEAD
                && kind() == KIND_REAPER_SCYTHE) {
            dmg *= (float) CastleMobs.CFG.rewards().guapalScytheUndeadMultiplier();
        }
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        int k = kind();
        boolean hurt;
        if (k == KIND_REAPER_SCYTHE) {
            hurt = BranchEffects.chaos(owner, target, src, dmg);
        } else if (k == KIND_LAW_ORB && playerOwned && owner instanceof net.minecraft.server.level.ServerPlayer sp) {
            float scaled = AffinityScaling.damage(sp, target, PlayerData.Affinity.ORDER, dmg);
            hurt = scaled > 0f && BranchEffects.hurt(sp, PlayerData.Affinity.ORDER, target, src, scaled);
        } else {
            hurt = target.hurt(src, dmg);
        }
        if (hurt && level() instanceof ServerLevel server) {
            if (k == KIND_LAW_ORB) {
                server.sendParticles(LAW_GOLD_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                        target.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
            } else if (k == KIND_EIMA_DAGGER && owner instanceof LivingEntity lo) {
                lo.heal(2.5f);
            } else if (k == KIND_REAPER_SCYTHE) {
                if (debuffTicks > 0) {
                    target.addEffect(BranchEffects.debuff(getOwner(),MobEffects.WITHER, debuffTicks, 0));
                    target.addEffect(BranchEffects.debuff(getOwner(),MobEffects.WEAKNESS, debuffTicks, 0));
                    target.addEffect(BranchEffects.debuff(owner,MobEffects.MOVEMENT_SLOWDOWN, Math.max(40, debuffTicks / 2), 1));
                    if (!playerOwned) target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, Math.max(40, debuffTicks / 2), 0));
                }
                server.sendParticles(SCYTHE_TRAIL, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        14, 0.35, 0.35, 0.35, 0.06);
                if (!playerOwned) discard();
                return; // Player-thrown Guapal scythe pierces through multiple foes!
            } else if (k == KIND_DEMON_ORB) {
                HereticVfxEntity.spawnCrimsonNova(server, target.position().add(0, 0.4, 0), 2.8f, 10);
                for (LivingEntity splash : server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2.5),
                        e -> e != target && canHitEntity(e))) {
                    splash.hurt(src, dmg * 0.55f);
                }
                target.setSecondsOnFire(3);
            } else if (k == KIND_ARCANE_ORB) {
                switch (element()) {
                    case 1 -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 1));
                    case 2 -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 65, 0));
                    case 3 -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
                    default -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 55, 0));
                }
            }
        }
        discard();
    }

    @Override protected void onHitBlock(BlockHitResult hit) {
        if (wallPiercing()) return;
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            if (kind() == KIND_DEMON_ORB) {
                HereticVfxEntity.spawnCrimsonNova(server, hit.getLocation(), 2.2f, 8);
            } else if (kind() == KIND_REAPER_SCYTHE) {
                server.sendParticles(SCYTHE_TRAIL, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z,
                        8, 0.25, 0.25, 0.25, 0.05);
            }
            discard();
        }
    }
}
