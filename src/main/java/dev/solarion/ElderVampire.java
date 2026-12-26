package dev.solarion;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** HP-barless mini-boss roaming the Heretic Forest: white slicked-back aristocratic Elder Vampire. */
final class ElderVampire extends Monster {
    static final int ACTION_IDLE = 0;
    static final int ACTION_SLASH_RIGHT = 1;
    static final int ACTION_SLASH_LEFT = 2;
    static final int ACTION_CAST_LANCE = 3;
    static final int ACTION_CAST_SIGIL = 4;
    static final int ACTION_CAST_NOVA = 5;

    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(ElderVampire.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICKS =
            SynchedEntityData.defineId(ElderVampire.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_DURATION =
            SynchedEntityData.defineId(ElderVampire.class, EntityDataSerializers.INT);

    private int slashCooldown;
    private int magicCooldown = 30;
    private boolean nextRightSlash = true;
    private int magicCycle;

    // Pending blood sigil strike
    private Vec3 pendingSigilPos;
    private int pendingSigilTimer;

    ElderVampire(EntityType<? extends ElderVampire> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 45;
    }

    int action() { return entityData.get(ACTION); }
    float actionProgress() {
        int dur = entityData.get(ACTION_DURATION);
        int rem = entityData.get(ACTION_TICKS);
        if (dur <= 0 || rem <= 0) return 0f;
        return Mth.clamp(1f - (float) rem / dur, 0f, 1f);
    }

    static AttributeSupplier attributes() {
        var cfg = HereticForest.SETTINGS.elderVampire();
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, cfg.hp())
                .add(Attributes.ATTACK_DAMAGE, cfg.damage())
                .add(Attributes.ARMOR, cfg.armor())
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance())
                .add(Attributes.MOVEMENT_SPEED, cfg.speed())
                .add(Attributes.FOLLOW_RANGE, cfg.follow())
                .build();
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, ACTION_IDLE);
        entityData.define(ACTION_TICKS, 0);
        entityData.define(ACTION_DURATION, 1);
    }

    @Override public MobType getMobType() {
        return MobType.UNDEAD;
    }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return HereticForest.SETTINGS.elderVampire().eyeHeight();
    }

    @Override protected SoundEvent getAmbientSound() {
        return HereticForest.sound("elder_vampire_ambient");
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return HereticForest.sound("heretic_hurt");
    }

    @Override protected SoundEvent getDeathSound() {
        return HereticForest.sound("elder_vampire_death");
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.85));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void startAction(int action, int duration) {
        entityData.set(ACTION, action);
        entityData.set(ACTION_DURATION, duration);
        entityData.set(ACTION_TICKS, duration);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            if (random.nextDouble() < (action() != ACTION_IDLE ? 0.35 : 0.1)) {
                level().addParticle(HereticForest.CRIMSON_GLYPH.get(),
                        getX() + (random.nextDouble() - 0.5) * 0.85,
                        getY() + 0.15 + random.nextDouble() * 1.15,
                        getZ() + (random.nextDouble() - 0.5) * 0.85,
                        0, 0.035, 0);
            }
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var server = (ServerLevel) level();
        var cfg = HereticForest.SETTINGS.elderVampire();

        if (slashCooldown > 0) slashCooldown--;
        if (magicCooldown > 0) magicCooldown--;

        int rem = entityData.get(ACTION_TICKS);
        if (rem > 0) {
            rem--;
            entityData.set(ACTION_TICKS, rem);
            if (rem == 0) entityData.set(ACTION, ACTION_IDLE);
        }

        // Resolve delayed crimson sigil pillar detonation
        if (pendingSigilPos != null && --pendingSigilTimer <= 0) {
            detonateSigil(server, pendingSigilPos, cfg);
            pendingSigilPos = null;
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || target.isSpectator()) return;

        getLookControl().setLookAt(target, 30f, 30f);
        double dist = distanceTo(target);
        boolean sees = hasLineOfSight(target);

        if (dist > cfg.meleeReach() * 0.82 && action() == ACTION_IDLE) {
            getNavigation().moveTo(target, 1.05);
        } else if (dist <= cfg.meleeReach() * 0.72) {
            getNavigation().stop();
        }

        if (action() != ACTION_IDLE) return;

        // Prioritize magic variety when off cooldown
        if (magicCooldown <= 0 && sees && dist <= cfg.follow()) {
            magicCooldown = cfg.magicCooldownTicks();
            int choice;
            if (dist <= 4.4 && magicCycle % 2 == 0) {
                choice = ACTION_CAST_NOVA;
            } else {
                choice = (magicCycle % 3 == 1) ? ACTION_CAST_SIGIL : ACTION_CAST_LANCE;
            }
            magicCycle++;

            switch (choice) {
                case ACTION_CAST_LANCE -> castLanceVolley(server, target, cfg);
                case ACTION_CAST_SIGIL -> castBloodSigil(server, target, cfg);
                default -> castCrimsonNova(server, cfg);
            }
            return;
        }

        // Close-quarters crimson claw slash
        if (slashCooldown <= 0 && sees && dist <= cfg.meleeReach()) {
            performSlash(server, target, cfg);
        }
    }

    private void performSlash(ServerLevel server, LivingEntity target, HereticForestRules.ElderVampireSettings cfg) {
        boolean right = nextRightSlash;
        nextRightSlash = !nextRightSlash;
        startAction(right ? ACTION_SLASH_RIGHT : ACTION_SLASH_LEFT, 12);
        slashCooldown = cfg.slashCooldownTicks();

        Vec3 look = target.getEyePosition().subtract(getEyePosition()).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        Vec3 arcPos = getEyePosition().add(0, -0.35, 0).add(look.scale(1.15));
        HereticVfxEntity.spawnSlashArc(server, arcPos, yaw, right ? -24f : 24f, 2.3f);
        HereticForest.playSound(this, "elder_vampire_slash");

        double reach = cfg.meleeReach() + 0.6;
        for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach),
                e -> e != this && e.isAlive() && (DebugItems.hostile(this,e) || !HereticGear.isUndead(e)) && distanceTo(e) <= reach)) {
            Vec3 delta = hit.position().subtract(position()).multiply(1, 0, 1).normalize();
            if (delta.dot(look.multiply(1, 0, 1).normalize()) >= 0.2) {
                hit.hurt(damageSources().mobAttack(this), (float) cfg.damage());
                for (int i = 0; i < 10; i++) {
                    server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                            hit.getX() + (random.nextDouble() - 0.5) * 0.6,
                            hit.getY() + hit.getBbHeight() * 0.55 + (random.nextDouble() - 0.5) * 0.4,
                            hit.getZ() + (random.nextDouble() - 0.5) * 0.6,
                            1, (random.nextDouble() - 0.5) * 0.12, 0.06, (random.nextDouble() - 0.5) * 0.12, 0.05);
                }
            }
        }
    }

    private void castLanceVolley(ServerLevel server, LivingEntity target, HereticForestRules.ElderVampireSettings cfg) {
        startAction(ACTION_CAST_LANCE, 18);
        HereticForest.playSound(this, "elder_vampire_lance");

        Vec3 baseDir = target.getEyePosition().add(0, -0.2, 0).subtract(getEyePosition().add(0, -0.25, 0)).normalize();
        int count = cfg.lanceCount();
        float spread = 12f;
        for (int i = 0; i < count; i++) {
            float offsetDeg = count == 1 ? 0f : (i - (count - 1) * 0.5f) * spread;
            Vec3 dir = baseDir.yRot((float) Math.toRadians(offsetDeg));
            HereticProjectile.fireCrimsonLance(server, this, dir, (float) cfg.lanceDamage(), cfg.lanceSpeed());
        }
        server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                getX(), getY() + 1.4, getZ(), 14, 0.55, 0.55, 0.55, 0.06);
    }

    private void castBloodSigil(ServerLevel server, LivingEntity target, HereticForestRules.ElderVampireSettings cfg) {
        startAction(ACTION_CAST_SIGIL, cfg.sigilWarningTicks() + 6);
        Vec3 pos = target.position();
        pendingSigilPos = pos;
        pendingSigilTimer = cfg.sigilWarningTicks();
        HereticVfxEntity.spawnBloodSigil(server, pos, (float) cfg.sigilRadius(), cfg.sigilWarningTicks());
        HereticForest.playSound(this, "elder_vampire_sigil");
    }

    private void detonateSigil(ServerLevel server, Vec3 pos, HereticForestRules.ElderVampireSettings cfg) {
        double r = cfg.sigilRadius();
        AABB box = new AABB(pos.x - r, pos.y - 1.5, pos.z - r, pos.x + r, pos.y + 4.5, pos.z + r);
        for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && (DebugItems.hostile(this,e) || !HereticGear.isUndead(e))
                        && e.position().subtract(pos).horizontalDistance() <= r)) {
            if (hit.hurt(damageSources().indirectMagic(this, this), (float) cfg.sigilDamage())) {
                hit.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0));
            }
        }
        for (int i = 0; i < 24; i++) {
            double a = (Math.PI * 2 * i) / 24.0;
            server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                    pos.x + Math.cos(a) * r * 0.75, pos.y + 0.3 + random.nextDouble() * 3.5,
                    pos.z + Math.sin(a) * r * 0.75, 1, 0, 0.22, 0, 0.08);
        }
        HereticVfxEntity.spawnCrimsonNova(server, pos.add(0, 0.3, 0), (float) r, 12);
    }

    private void castCrimsonNova(ServerLevel server, HereticForestRules.ElderVampireSettings cfg) {
        startAction(ACTION_CAST_NOVA, 18);
        HereticForest.playSound(this, "elder_vampire_nova");
        HereticVfxEntity.spawnCrimsonNova(server, position().add(0, 0.9, 0), (float) cfg.novaRadius(), 14);

        double r = cfg.novaRadius();
        for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r),
                e -> e != this && e.isAlive() && (DebugItems.hostile(this,e) || !HereticGear.isUndead(e)) && distanceTo(e) <= r)) {
            if (hit.hurt(damageSources().indirectMagic(this, this), (float) cfg.novaDamage())) {
                Vec3 push = hit.position().subtract(position()).normalize();
                hit.knockback(cfg.novaKnockback(), -push.x, -push.z);
            }
        }
        for (int i = 0; i < 28; i++) {
            double a = (Math.PI * 2 * i) / 28.0;
            server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                    getX() + Math.cos(a) * 1.2, getY() + 1.0, getZ() + Math.sin(a) * 1.2,
                    1, Math.cos(a) * 0.32, 0.04, Math.sin(a) * 0.32, 0.14);
        }
    }
}
