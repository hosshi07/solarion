package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ServerLevelAccessor;

final class MeadowMob extends Monster implements RangedAttackMob {
    MeadowMob(EntityType<? extends MeadowMob> type, net.minecraft.world.level.Level level) {
        super(type, level);
    }

    String kind() { return EntityType.getKey(getType()).getPath(); }

    static AttributeSupplier attributes(Meadow.Foe spec) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, spec.hp())
                .add(Attributes.MOVEMENT_SPEED, spec.speed()).add(Attributes.ATTACK_DAMAGE, spec.damage())
                .add(Attributes.FOLLOW_RANGE, spec.follow()).build();
    }

    static boolean canSpawn(EntityType<MeadowMob> type, ServerLevelAccessor world, MobSpawnType reason,
                            BlockPos pos, RandomSource random) {
        return world.getLevel().isNight() && world.canSeeSky(pos)
                && checkAnyLightMonsterSpawnRules(type, world, reason, pos, random);
    }

    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() { return Content.sound(kind()); }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return Content.sound(kind());
    }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return Content.sound("shatter"); }
    @Override public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        Content.play(this,"claw");
        return super.doHurtTarget(target);
    }

    private int untilAttack;

    boolean preparingAttack(LivingEntity victim, int lead) {
        boolean ranged = "vesper".equals(kind());
        double range = ranged ? Meadow.SETTINGS.shootRange() : MagicConfig.MARK_MELEE.get();
        return Marking.inWindow(untilAttack, lead, distanceToSqr(victim), range) && hasLineOfSight(victim);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if ("vesper".equals(kind())) goalSelector.addGoal(1, new RangedAttackGoal(this, 1,
                Meadow.SETTINGS.shootInterval(), Meadow.SETTINGS.shootRange()) {
            // Both intervals are identical. Mirror the goal clock without altering its firing cadence.
            @Override public void start() { super.start(); untilAttack = 0; }
            @Override public void tick() {
                super.tick();
                if (untilAttack <= 0) untilAttack = Meadow.SETTINGS.shootInterval();
                else untilAttack--;
            }
        });
        else goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, false) {
            @Override public void tick() {
                super.tick();
                untilAttack = getTicksUntilNextAttack();
            }
        });
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, Meadow.SETTINGS.shootRange()));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void performRangedAttack(LivingEntity target, float distanceFactor) {
        untilAttack = Meadow.SETTINGS.shootInterval() + 1;
        if (!(level() instanceof ServerLevel world) || !hasLineOfSight(target)
                || distanceTo(target) > Meadow.SETTINGS.shootRange()) return;
        Content.play(this,"ray");
        var start = getEyePosition();
        var ray = target.getEyePosition().subtract(start);
        int count = (int) Math.ceil(ray.length() * 2);
        for (int i = 0; i < count; i++) {
            var p = start.add(ray.scale((double) i / count));
            world.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        target.hurt(damageSources().indirectMagic(this, this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
}
