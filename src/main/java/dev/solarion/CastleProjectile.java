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

/** Custom projectiles for Elisabeth's Castle mobs, lieutenants, and player reward weapons. */
final class CastleProjectile extends ThrowableProjectile {
    static final int KIND_EIMA_DAGGER = 0;
    static final int KIND_ARCANE_ORB = 1;
    static final int KIND_REAPER_SCYTHE = 2;
    static final int KIND_DEMON_ORB = 3;

    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ELEMENT =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(CastleProjectile.class, EntityDataSerializers.FLOAT);

    private static final DustParticleOptions[] ELEMENT_TRAILS = {
            new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.28f), 1.1f), // Chaos Crimson
            new DustParticleOptions(new Vector3f(0.62f, 0.28f, 0.98f), 1.1f), // Space Violet
            new DustParticleOptions(new Vector3f(0.18f, 0.92f, 0.45f), 1.1f), // Nature Emerald
            new DustParticleOptions(new Vector3f(1.00f, 0.85f, 0.30f), 1.1f)  // Order Gold
    };
    private static final DustParticleOptions SCYTHE_TRAIL =
            new DustParticleOptions(new Vector3f(0.72f, 0.25f, 0.98f), 1.25f);
    private static final DustParticleOptions DEMON_TRAIL =
            new DustParticleOptions(new Vector3f(1.0f, 0.22f, 0.08f), 1.3f);

    private int maxTicks = 55;
    private int debuffTicks = 100;
    private boolean playerOwned;

    CastleProjectile(EntityType<? extends CastleProjectile> type, Level level) {
        super(type, level);
    }

    int kind() { return entityData.get(KIND); }
    int element() { return entityData.get(ELEMENT); }

    static void fire(ServerLevel level, LivingEntity shooter, int kind, int element,
                     Vec3 start, Vec3 dir, float damage, double speed, int maxTicks,
                     int debuffTicks, boolean playerOwned) {
        var proj = CastleMobs.PROJECTILE.get().create(level);
        if (proj == null) return;
        proj.setOwner(shooter);
        proj.entityData.set(KIND, kind);
        proj.entityData.set(ELEMENT, element);
        proj.entityData.set(DAMAGE, damage);
        proj.maxTicks = maxTicks;
        proj.debuffTicks = debuffTicks;
        proj.playerOwned = playerOwned;
        proj.setPos(start);
        Vec3 norm = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        proj.shoot(norm.x, norm.y, norm.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    @Override protected void defineSynchedData() {
        entityData.define(KIND, KIND_ARCANE_ORB);
        entityData.define(ELEMENT, 0);
        entityData.define(DAMAGE, 12.0f);
    }

    @Override public boolean isNoGravity() { return true; }
    @Override protected float getGravity() { return 0.0f; }

    @Override public void tick() {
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

    @Override protected boolean canHitEntity(Entity target) {
        if (target == getOwner() || !(target instanceof LivingEntity living)) return false;
        if (playerOwned && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) {
            return FormBehaviors.validTarget(sp, living);
        }
        if (getOwner() instanceof Enemy) {
            return living instanceof Player && !living.isSpectator();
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
