package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class HereticMob extends Monster implements RangedAttackMob {
    private static final DustParticleOptions CRIMSON_DUST = new DustParticleOptions(new Vector3f(0.78f, 0.07f, 0.16f), 1.25f);
    private static final DustParticleOptions VOLT_DUST = new DustParticleOptions(new Vector3f(0.62f, 0.88f, 1.0f), 1.15f);
    private static final DustParticleOptions ROT_DUST = new DustParticleOptions(new Vector3f(0.45f, 0.56f, 0.36f), 1.1f);
    private static final DustParticleOptions CLAW_DUST = new DustParticleOptions(new Vector3f(0.88f, 0.18f, 0.22f), 1.05f);

    private int castAnimTicks;
    private int attackAnimTicks;

    HereticMob(EntityType<? extends HereticMob> type, Level level) {
        super(type, level);
    }

    String kind() {
        return EntityType.getKey(getType()).getPath();
    }

    int attackAnimTicks() {
        return attackAnimTicks;
    }

    int castAnimTicks() {
        return castAnimTicks;
    }

    static AttributeSupplier attributes(HereticForestRules.FoeSettings spec) {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, spec.hp())
                .add(Attributes.ATTACK_DAMAGE, spec.damage())
                .add(Attributes.ARMOR, spec.armor())
                .add(Attributes.KNOCKBACK_RESISTANCE, spec.knockbackResistance())
                .add(Attributes.MOVEMENT_SPEED, spec.speed())
                .add(Attributes.FOLLOW_RANGE, spec.follow())
                .build();
    }

    static boolean canSpawn(EntityType<HereticMob> type, ServerLevelAccessor world, MobSpawnType reason,
                            BlockPos pos, RandomSource random) {
        if (!checkAnyLightMonsterSpawnRules(type, world, reason, pos, random)) return false;
        if (world.getLevel().isNight()) return true;
        int blockLight = world.getBrightness(LightLayer.BLOCK, pos);
        int skyLight = world.getBrightness(LightLayer.SKY, pos);
        return blockLight <= HereticForest.SETTINGS.mobBehavior().daySpawnMaxLight() && skyLight <= 12;
    }

    @Override public MobType getMobType() {
        return "werewolf".equals(kind()) ? MobType.UNDEFINED : MobType.UNDEAD;
    }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        var spec = HereticForest.SETTINGS.foes().get(kind());
        return spec != null ? spec.eyeHeight() : super.getStandingEyeHeight(pose, size);
    }

    @Override protected SoundEvent getAmbientSound() {
        return switch (kind()) {
            case "frankenstein" -> HereticForest.sound("frankenstein_ambient");
            case "werewolf" -> HereticForest.sound("werewolf_ambient");
            case "vampire" -> HereticForest.sound("vampire_ambient");
            default -> HereticForest.sound("ghoul_ambient");
        };
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return HereticForest.sound("heretic_hurt");
    }

    @Override protected SoundEvent getDeathSound() {
        return HereticForest.sound("heretic_death");
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == 4) {
            attackAnimTicks = 12;
            swing(InteractionHand.MAIN_HAND);
        } else if (id == 61) {
            castAnimTicks = 16;
            swing(InteractionHand.MAIN_HAND);
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override public void aiStep() {
        super.aiStep();
        if (attackAnimTicks > 0) attackAnimTicks--;
        if (castAnimTicks > 0) castAnimTicks--;

        if (level().isClientSide) {
            var behavior = HereticForest.SETTINGS.mobBehavior();
            String k = kind();
            if ("frankenstein".equals(k) && random.nextDouble() < behavior.sparkChance()) {
                double side = random.nextBoolean() ? 0.36 : -0.36;
                float rad = yBodyRot * Mth.DEG_TO_RAD;
                double ox = Math.cos(rad) * side;
                double oz = Math.sin(rad) * side;
                level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                        getX() + ox, getY() + getBbHeight() * 0.78, getZ() + oz,
                        (random.nextDouble() - 0.5) * 0.08, 0.04, (random.nextDouble() - 0.5) * 0.08);
            } else if ("vampire".equals(k) && (isAggressive() || getDeltaMovement().horizontalDistanceSqr() > 0.002)
                    && random.nextDouble() < 0.25) {
                level().addParticle(ParticleTypes.SMOKE,
                        getX() + (random.nextDouble() - 0.5) * 0.5,
                        getY() + 0.15 + random.nextDouble() * 0.6,
                        getZ() + (random.nextDouble() - 0.5) * 0.5,
                        0, 0.02, 0);
            } else if ("ghoul".equals(k) && random.nextDouble() < 0.07) {
                level().addParticle(ROT_DUST,
                        getX() + (random.nextDouble() - 0.5) * 0.45,
                        getY() + 0.5 + random.nextDouble() * 0.6,
                        getZ() + (random.nextDouble() - 0.5) * 0.45,
                        0, 0.015, 0);
            }
        }
    }

    @Override public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, (byte) 4);
        boolean hit = super.doHurtTarget(target);
        if (!hit || !(level() instanceof ServerLevel world)) return hit;

        var behavior = HereticForest.SETTINGS.mobBehavior();
        String k = kind();
        if ("frankenstein".equals(k)) {
            HereticForest.playSound(this, "frankenstein_attack");
            if (target instanceof LivingEntity living) {
                Vec3 push = living.position().subtract(position()).normalize();
                living.knockback(behavior.frankensteinKnockback(), -push.x, -push.z);
            }
            for (int i = 0; i < 14; i++) {
                double a = (Math.PI * 2 * i) / 14.0;
                world.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        target.getX() + Math.cos(a) * 0.55, target.getY() + 0.8 + random.nextDouble() * 0.6,
                        target.getZ() + Math.sin(a) * 0.55, 1, 0.15, 0.15, 0.15, 0.08);
            }
            world.sendParticles(VOLT_DUST, target.getX(), target.getY() + 1.0, target.getZ(), 10, 0.45, 0.4, 0.45, 0.04);
            world.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 0.2, target.getZ(), 8, 0.5, 0.1, 0.5, 0.05);
        } else if ("werewolf".equals(k)) {
            HereticForest.playSound(this, "werewolf_attack");
            world.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 2, 0.25, 0.15, 0.25, 0);
            world.sendParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 10, 0.35, 0.35, 0.35, 0.15);
            world.sendParticles(CLAW_DUST,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 8, 0.3, 0.3, 0.3, 0.04);
        } else if ("ghoul".equals(k)) {
            HereticForest.playSound(this, "ghoul_attack");
            if (target instanceof LivingEntity living && behavior.ghoulWeaknessTicks() > 0) {
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, behavior.ghoulWeaknessTicks(), 0));
            }
            world.sendParticles(ROT_DUST,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 12, 0.35, 0.35, 0.35, 0.03);
            world.sendParticles(ParticleTypes.SMOKE,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 6, 0.25, 0.25, 0.25, 0.02);
        }
        return true;
    }

    @Override protected void registerGoals() {
        var behavior = HereticForest.SETTINGS.mobBehavior();
        goalSelector.addGoal(0, new FloatGoal(this));
        if ("vampire".equals(kind())) {
            goalSelector.addGoal(1, new RangedAttackGoal(this, 1.05,
                    behavior.vampireShootInterval(), behavior.vampireShootRange()));
        } else {
            double meleeSpeed = "werewolf".equals(kind()) ? 1.2 : 1.0;
            goalSelector.addGoal(1, new MeleeAttackGoal(this, meleeSpeed, false));
        }
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.9));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, behavior.vampireShootRange()));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void performRangedAttack(LivingEntity target, float distanceFactor) {
        var behavior = HereticForest.SETTINGS.mobBehavior();
        if (!(level() instanceof ServerLevel world) || !hasLineOfSight(target)
                || distanceTo(target) > behavior.vampireShootRange()) return;

        level().broadcastEntityEvent(this, (byte) 61);
        HereticForest.playSound(this, "vampire_cast");

        Vec3 start = getEyePosition().add(0, -0.15, 0);
        Vec3 end = target.getEyePosition().add(0, -0.2, 0);
        Vec3 ray = end.subtract(start);
        Vec3 dir = ray.normalize();
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(dir).normalize();

        int steps = Math.max(10, (int) Math.ceil(ray.length() * 3.0));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double angle = t * Math.PI * 5.0;
            double radius = 0.22 * Math.sin(t * Math.PI);
            Vec3 p = start.add(ray.scale(t))
                    .add(side.scale(Math.cos(angle) * radius))
                    .add(up.scale(Math.sin(angle) * radius));
            world.sendParticles(CRIMSON_DUST, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            if (i % 3 == 0) {
                world.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.01);
            }
        }

        boolean hurt = target.hurt(damageSources().indirectMagic(this, this),
                (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (hurt) {
            world.sendParticles(CRIMSON_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                    14, 0.35, 0.4, 0.35, 0.05);
            if (behavior.vampireHealAmount() > 0 && getHealth() < getMaxHealth()) {
                heal(behavior.vampireHealAmount());
                world.sendParticles(CRIMSON_DUST, getX(), getY() + 1.2, getZ(), 8, 0.35, 0.4, 0.35, 0.04);
            }
        }
    }
}
