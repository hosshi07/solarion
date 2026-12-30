package dev.solarion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class HereticProjectile extends ThrowableProjectile {
    static final int KIND_SILVER_BULLET = 0;
    static final int KIND_CRIMSON_LANCE = 1;
    static final int KIND_VAMPIRE_KNIFE = 2;

    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(HereticProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(HereticProjectile.class, EntityDataSerializers.FLOAT);

    private static final DustParticleOptions CRIMSON_TRAIL =
            new DustParticleOptions(new Vector3f(0.95f, 0.08f, 0.22f), 1.05f);
    private int maxTicks = 40;
    private KnifeVolley volley;
    private double homingRange = 50.0;

    HereticProjectile(EntityType<? extends HereticProjectile> type, Level level) {
        super(type, level);
    }

    int kind() {
        return entityData.get(KIND);
    }

    static boolean fireSilverBullet(ServerLevel level, LivingEntity shooter, net.minecraft.world.item.ItemStack weapon) {
        var cfg = HereticForest.SETTINGS.gear();
        var proj = HereticForest.PROJECTILE.get().create(level);
        if (proj == null) return false;
        double power = 1.0;
        double reach = 1.0;
        if (shooter instanceof net.minecraft.server.level.ServerPlayer sp) {
            var data = Solarion.get(sp);
            power = AffinityScaling.power(data, PlayerData.Affinity.ORDER);
            reach = AffinityScaling.range(data, PlayerData.Affinity.ORDER);
        }
        proj.setOwner(shooter);
        proj.entityData.set(KIND, KIND_SILVER_BULLET);
        proj.entityData.set(DAMAGE, (float) (cfg.silverBulletDamage() * power * ForgeGear.power(weapon)));
        proj.maxTicks = Math.max(1, (int) Math.round(cfg.silverBulletMaxTicks() * reach * ForgeGear.reach(weapon)));
        Vec3 eye = shooter.getEyePosition().add(0, -0.1, 0);
        Vec3 look = shooter.getLookAngle().normalize();
        proj.setPos(eye.add(look.scale(0.65)));
        proj.shoot(look.x, look.y, look.z, (float) cfg.silverBulletSpeed(), 0.2f);
        return level.addFreshEntity(proj);
    }

    static void fireCrimsonLance(ServerLevel level, LivingEntity shooter, Vec3 dir, float damage, double speed) {
        var proj = HereticForest.PROJECTILE.get().create(level);
        if (proj == null) return;
        proj.setOwner(shooter);
        proj.entityData.set(KIND, KIND_CRIMSON_LANCE);
        proj.entityData.set(DAMAGE, damage);
        proj.maxTicks = 48;
        Vec3 start = shooter.getEyePosition().add(0, -0.25, 0).add(dir.normalize().scale(0.7));
        proj.setPos(start);
        proj.shoot(dir.x, dir.y, dir.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    /** Shared only by projectiles spawned by one cast. Never clear the target's global hurt timer. */
    static final class KnifeVolley {
        private final Form.Session session;
        private final FormDefinitions.Skill skill;
        private final FormConfig.Skill stats;
        private final java.util.Set<java.util.UUID> hitTargets = new java.util.HashSet<>();

        KnifeVolley(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats) {
            this.session=session;
            this.skill=skill;
            this.stats=stats;
        }

        void strike(HereticProjectile knife, LivingEntity target) {
            var source=knife.damageSources().indirectMagic(knife,session.player);
            if(hitTargets.contains(target.getUUID())) {
                source=new DamageSource(source.typeHolder(),knife,session.player) {
                    @Override public boolean is(TagKey<DamageType> tag) {
                        return tag==DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
                    }
                };
            }
            if(session.hit(target,skill,stats,source)) hitTargets.add(target.getUUID());
        }
    }

    static void fireVampireKnife(ServerLevel level, KnifeVolley volley, Vec3 dir, double maxRange, double speed) {
        var proj = HereticForest.PROJECTILE.get().create(level);
        if (proj == null) return;
        var session=volley.session;
        proj.setOwner(session.player);
        proj.volley = volley;
        proj.homingRange = maxRange;
        proj.entityData.set(KIND, KIND_VAMPIRE_KNIFE);
        proj.entityData.set(DAMAGE, (float) volley.stats.damage());
        proj.maxTicks = Math.max(25, (int) Math.ceil(maxRange / Math.max(0.25, speed)) + 16);
        Vec3 start = session.player.getEyePosition().add(0, -0.2, 0).add(dir.normalize().scale(0.65));
        proj.setPos(start);
        proj.shoot(dir.x, dir.y, dir.z, (float) speed, 0.0f);
        level.addFreshEntity(proj);
    }

    @Override protected void defineSynchedData() {
        entityData.define(KIND, KIND_SILVER_BULLET);
        entityData.define(DAMAGE, 10.0f);
    }

    @Override protected float getGravity() {
        return 0.0f;
    }

    @Override protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target)) return false;
        Entity owner = getOwner();
        if (target == owner) return false;
        if (DebugItems.hostile(owner,target)) return true;
        if (kind() == KIND_CRIMSON_LANCE && owner instanceof ElderVampire
                && target instanceof LivingEntity living && HereticGear.isUndead(living)) {
            return false;
        }
        if (kind() == KIND_VAMPIRE_KNIFE && owner instanceof net.minecraft.server.level.ServerPlayer sp
                && target instanceof LivingEntity living) {
            return FormBehaviors.validTarget(sp, living);
        }
        return true;
    }

    private void steerKnife(ServerLevel server) {
        var owner = volley.session.player;
        double search = Math.min(20.0, homingRange);
        var candidates = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(search),
                e -> FormBehaviors.validTarget(owner, e));
        LivingEntity target = candidates.stream()
                .filter(e -> e instanceof Enemy)
                .min(java.util.Comparator.comparingDouble(this::distanceToSqr))
                .orElseGet(() -> candidates.stream()
                        .min(java.util.Comparator.comparingDouble(this::distanceToSqr))
                        .orElse(null));
        if (target != null) {
            Vec3 current = getDeltaMovement();
            double speed = Math.max(0.6, current.length());
            Vec3 delta = target.getBoundingBox().getCenter().subtract(position());
            // Keep the fan at range, but finish turning before the next segment crosses the target.
            double turn = Math.max(0.24, speed / Math.max(speed, delta.length() - speed));
            Vec3 blended = current.normalize().lerp(delta.normalize(), turn).normalize().scale(speed);
            setDeltaMovement(blended);
        }
    }

    @Override public void tick() {
        if (!level().isClientSide && kind()==KIND_VAMPIRE_KNIFE
                && (volley==null || !volley.session.current() || volley.session.player.level()!=level())) {
            discard();
            return;
        }
        if(kind()==KIND_VAMPIRE_KNIFE && level() instanceof ServerLevel server) steerKnife(server);
        super.tick();
        if (level().isClientSide) {
            Vec3 pos = position();
            if (kind() == KIND_SILVER_BULLET) {
                level().addParticle(HereticForest.SILVER_SPARK.get(), pos.x, pos.y, pos.z, 0, 0, 0);
                if (tickCount % 2 == 0) {
                    level().addParticle(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z,
                            (random.nextDouble() - 0.5) * 0.04, (random.nextDouble() - 0.5) * 0.04,
                            (random.nextDouble() - 0.5) * 0.04);
                }
            } else if (kind() == KIND_VAMPIRE_KNIFE) {
                level().addParticle(CRIMSON_TRAIL, pos.x, pos.y, pos.z, 0, 0, 0);
                if (tickCount % 2 == 0) {
                    level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                            pos.x + (random.nextDouble() - 0.5) * 0.14,
                            pos.y + (random.nextDouble() - 0.5) * 0.14,
                            pos.z + (random.nextDouble() - 0.5) * 0.14, 0, 0, 0);
                }
            } else {
                double angle = tickCount * 0.9;
                double r = 0.18;
                level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                        pos.x + Math.cos(angle) * r, pos.y + Math.sin(angle) * r, pos.z + Math.cos(angle + 1.5) * r,
                        0, 0.01, 0);
                level().addParticle(CRIMSON_TRAIL, pos.x, pos.y, pos.z, 0, 0, 0);
            }
        } else {
            if (tickCount > maxTicks) discard();
        }
    }

    @Override protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel server)) return;
        Entity target = result.getEntity();
        Entity owner = getOwner();
        float damage = entityData.get(DAMAGE);

        if (kind() == KIND_SILVER_BULLET) {
            boolean undead = target instanceof LivingEntity living && HereticGear.isUndead(living);
            if (undead) damage *= (float) HereticForest.SETTINGS.gear().silverBulletUndeadMultiplier();
            if (owner instanceof net.minecraft.server.level.ServerPlayer sp && target instanceof LivingEntity living) {
                damage *= (float) (Encounters.factor(living, PlayerData.Affinity.ORDER) * Passives.power(sp));
            }
            if (damage > 0f) target.hurt(damageSources().indirectMagic(this, owner != null ? owner : this), damage);
            if (undead) {
                HereticGear.emitSilverSpark(server, target);
            } else {
                server.sendParticles(HereticForest.SILVER_SPARK.get(),
                        getX(), getY(), getZ(), 10, 0.25, 0.25, 0.25, 0.08);
            }
        } else if (kind() == KIND_VAMPIRE_KNIFE) {
            if (target instanceof LivingEntity living && volley != null && volley.session.current())
                volley.strike(this,living);
            for (int i = 0; i < 12; i++) {
                double a = (Math.PI * 2 * i) / 12.0;
                server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        getX() + Math.cos(a) * 0.28, getY() + (random.nextDouble() - 0.5) * 0.35,
                        getZ() + Math.sin(a) * 0.28, 1, Math.cos(a) * 0.12, 0.04, Math.sin(a) * 0.12, 0.05);
            }
        } else {
            boolean hurt = target.hurt(damageSources().indirectMagic(this, owner != null ? owner : this), damage);
            for (int i = 0; i < 16; i++) {
                double a = (Math.PI * 2 * i) / 16.0;
                server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        getX() + Math.cos(a) * 0.35, getY() + (random.nextDouble() - 0.5) * 0.4,
                        getZ() + Math.sin(a) * 0.35, 1, Math.cos(a) * 0.14, 0.04, Math.sin(a) * 0.14, 0.05);
            }
            HereticVfxEntity.spawnCrimsonNova(server, position(), 1.4f, 8);
            if (hurt && owner instanceof ElderVampire elder && elder.isAlive()) {
                float healAmt = (float) HereticForest.SETTINGS.elderVampire().lanceHeal();
                if (healAmt > 0 && elder.getHealth() < elder.getMaxHealth()) {
                    elder.heal(healAmt);
                    server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                            elder.getX(), elder.getY() + 1.3, elder.getZ(), 10, 0.35, 0.5, 0.35, 0.04);
                }
            }
        }
        discard();
    }

    @Override protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level() instanceof ServerLevel server) {
            if (kind() == KIND_SILVER_BULLET) {
                server.sendParticles(HereticForest.SILVER_SPARK.get(),
                        getX(), getY(), getZ(), 8, 0.18, 0.18, 0.18, 0.05);
            } else {
                server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        getX(), getY(), getZ(), 10, 0.2, 0.2, 0.2, 0.04);
            }
            discard();
        }
    }
}
