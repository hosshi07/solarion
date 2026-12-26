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

    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ELEMENT =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> WALL_PIERCE =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.BOOLEAN);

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

    private int maxTicks = 55;
    private int debuffTicks = 100;
    private boolean playerOwned;
    private double maxRange;
    private double aoeRadius;
    private double waveRadius;
    private double traveled;
    private final Set<UUID> pierced = new HashSet<>();

    CastleProjectile(EntityType<? extends CastleProjectile> type, Level level) {
        super(type, level);
    }

    int kind() { return entityData.get(KIND); }
    int element() { return entityData.get(ELEMENT); }
    boolean wallPiercing() { return entityData.get(WALL_PIERCE); }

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
        proj.aoeRadius = aoeRadius;
        proj.setPos(start);
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        proj.shoot(norm.x, norm.y, norm.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    static void fireRedDevilSpear(ServerLevel level, LivingEntity shooter, Vec3 start, Vec3 dir,
                                  float damage, double speed, int maxTicks, double maxRange,
                                  double blastRadius, double visualWaveRadius) {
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
        proj.playerOwned = false;
        proj.maxRange = maxRange;
        proj.aoeRadius = blastRadius;
        proj.waveRadius = visualWaveRadius;
        proj.setPos(start);
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        proj.shoot(norm.x, norm.y, norm.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    @Override protected void defineSynchedData() {
        entityData.define(KIND, KIND_ARCANE_ORB);
        entityData.define(ELEMENT, 0);
        entityData.define(DAMAGE, 12.0f);
        entityData.define(WALL_PIERCE, false);
    }

    @Override public boolean isNoGravity() { return true; }
    @Override protected float getGravity() { return 0.0f; }

    @Override public void tick() {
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
                    DamageSource src = getOwner() instanceof LivingEntity lo
                            ? damageSources().indirectMagic(this, lo)
                            : damageSources().magic();
                    target.hurt(src, entityData.get(DAMAGE));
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
                    DamageSource src = getOwner() instanceof LivingEntity lo
                            ? damageSources().indirectMagic(this, lo)
                            : damageSources().magic();
                    target.hurt(src, entityData.get(DAMAGE));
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
        if (kind() == KIND_DARK_SLASH) {
            baseTick();
            Vec3 oldPos = position();
            Vec3 vel = getDeltaMovement();
            Vec3 newPos = oldPos.add(vel);
            if (level().isClientSide) {
                if (tickCount == 1) {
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
                    level().addParticle(DARK_SLASH_TRAIL, p.x, p.y, p.z, 0, 0.015, 0);
                }
                if (tickCount % 2 == 0) level().addParticle(ParticleTypes.WITCH, getX(), getY(), getZ(), 0, 0.02, 0);
                return;
            }
            var hitBlock = level().clip(new net.minecraft.world.level.ClipContext(
                    oldPos, newPos, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            Vec3 endPos = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? hitBlock.getLocation() : newPos;
            if (level() instanceof ServerLevel server) {
                var box = new net.minecraft.world.phys.AABB(oldPos, endPos).inflate(1.15, 0.55, 1.15);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box, this::canHitEntity)) {
                    if (pierced.add(target.getUUID())) hitDarkSlashTarget(server, target);
                }
                if (hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    server.sendParticles(DARK_SLASH_TRAIL, endPos.x, endPos.y, endPos.z, 10, 0.3, 0.25, 0.3, 0.05);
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
            if (traveled >= limit || tickCount >= maxTicks) discard();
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

    private void detonateRedDevil(ServerLevel server, Vec3 center) {
        var cfg = CastleMobs.CFG.elisabeth();
        double r = aoeRadius > 0 ? aoeRadius : cfg.redDevilBlastRadius();
        double wr = waveRadius > 0 ? waveRadius : cfg.redDevilWaveRadius();
        double rSq = r * r;
        float dmg = entityData.get(DAMAGE);
        var owner = getOwner();
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        var box = new net.minecraft.world.phys.AABB(
                center.x - r, center.y - r, center.z - r,
                center.x + r, center.y + r, center.z + r);
        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box,
                e -> canHitEntity(e) && e.getBoundingBox().getCenter().distanceToSqr(center) <= rSq)) {
            if (target.hurt(src, dmg)) {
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
                net.minecraft.sounds.SoundSource.HOSTILE, vol, 0.96f);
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
            if (dmg > 0f && target.hurt(src, dmg)) {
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

    private void hitDarkSlashTarget(ServerLevel server, LivingEntity target) {
        var owner = getOwner();
        float dmg = entityData.get(DAMAGE);
        if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
            dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(sp));
        }
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        if (target.hurt(src, dmg)) {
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
        if (target.getMobType() == net.minecraft.world.entity.MobType.UNDEAD) {
            dmg *= (float) CastleMobs.CFG.rewards().guapalScytheUndeadMultiplier();
        }
        DamageSource src = owner instanceof LivingEntity lo
                ? damageSources().indirectMagic(this, lo)
                : damageSources().magic();
        if (target.hurt(src, dmg)) {
            if (debuffTicks > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, debuffTicks, 0));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, debuffTicks, 0));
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
        if (getOwner() instanceof Enemy) {
            if (living instanceof Player p) return !p.isSpectator() && !p.isCreative();
            return living instanceof CastleMobEntities.SataratAlly;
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
        boolean hurt = target.hurt(src, dmg);
        int k = kind();
        if (hurt && level() instanceof ServerLevel server) {
            if (k == KIND_EIMA_DAGGER && owner instanceof LivingEntity lo) {
                lo.heal(2.5f);
            } else if (k == KIND_REAPER_SCYTHE) {
                if (debuffTicks > 0) {
                    target.addEffect(new MobEffectInstance(MobEffects.WITHER, debuffTicks, 0));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, debuffTicks, 0));
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(40, debuffTicks / 2), 1));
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
