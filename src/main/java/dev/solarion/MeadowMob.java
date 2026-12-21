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

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if ("vesper".equals(kind())) goalSelector.addGoal(1, new RangedAttackGoal(this, 1,
                Meadow.SETTINGS.shootInterval(), Meadow.SETTINGS.shootRange()));
        else goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, false));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, Meadow.SETTINGS.shootRange()));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void performRangedAttack(LivingEntity target, float distanceFactor) {
        if (!(level() instanceof ServerLevel world) || !hasLineOfSight(target)
                || distanceTo(target) > Meadow.SETTINGS.shootRange()) return;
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
