package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/** Role-distinct Angels (Judgment, Prayer, Support, Guardian) and the Archangel Boss for Law Temple. */
final class LawTempleEntities {
    private LawTempleEntities() {}

    static boolean areNaturalEnemies(LivingEntity a, LivingEntity b) {
        if (a == null || b == null || a == b) return false;
        boolean aAngel = a instanceof LawAngelMob;
        boolean bAngel = b instanceof LawAngelMob;
        if (aAngel && b.getMobType() == net.minecraft.world.entity.MobType.UNDEAD && !bAngel) return true;
        return bAngel && a.getMobType() == net.minecraft.world.entity.MobType.UNDEAD && !aAngel;
    }

    static AttributeSupplier.Builder angelAttributes(double hp, double armor, double speed,
                                                     double attack, double kbRes) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, hp)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.KNOCKBACK_RESISTANCE, kbRes)
                .add(Attributes.FOLLOW_RANGE, 36.0);
    }

    abstract static class LawAngelMob extends Monster {
        private static final EntityDataAccessor<Integer> ATTACK_ANIM =
                SynchedEntityData.defineId(LawAngelMob.class, EntityDataSerializers.INT);
        private BlockPos home;

        LawAngelMob(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            xpReward = 25;
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ATTACK_ANIM, 0);
        }

        void setHome(BlockPos pos) {
            home=pos;
            getPersistentData().putLong("lawHome",pos.asLong());
        }
        BlockPos home() { return home; }
        int attackAnimTicks() { return entityData.get(ATTACK_ANIM); }
        void triggerAttackAnim(int ticks) { entityData.set(ATTACK_ANIM, ticks); }

        @Override public boolean isAlliedTo(Entity entity) {
            return entity instanceof LawAngelMob || super.isAlliedTo(entity);
        }

        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) {
            return false;
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide) {
                if(home==null && getPersistentData().contains("lawHome"))home=BlockPos.of(getPersistentData().getLong("lawHome"));
                int anim = attackAnimTicks();
                if (anim > 0) entityData.set(ATTACK_ANIM, anim - 1);
                if(home!=null && isAlive() && tickCount%10==0 &&
                        !position().closerThan(Vec3.atCenterOf(home),LawTempleContent.CFG.spawner().tether())){
                    getNavigation().stop();
                    setTarget(null);
                    teleportTo(home.getX()+.5,home.getY(),home.getZ()+.5);
                    setDeltaMovement(Vec3.ZERO);
                }
            } else if (tickCount % 6 == 0 && random.nextFloat() < 0.55f) {
                level().addParticle(ParticleTypes.END_ROD,
                        getX() + (random.nextDouble() - 0.5) * 0.9,
                        getY() + 0.5 + random.nextDouble() * 1.4,
                        getZ() + (random.nextDouble() - 0.5) * 0.9,
                        0, 0.015, 0);
            }
        }

        protected void sendSigilNearby(String style, Vec3 pos, float yaw, float pitch) {
            if (!(level() instanceof ServerLevel server)) return;
            var pkt = new SigilStart(style, server.getGameTime(), getId(), pos, yaw, pitch, random.nextInt());
            for (var p : server.players()) {
                if (p.position().closerThan(pos, 52)) PlayerSync.startCircle(p, pkt);
            }
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.85));
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
            goalSelector.addGoal(8, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this, LawAngelMob.class));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
            targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class, 10, true, false,
                    e -> e.getMobType() == net.minecraft.world.entity.MobType.UNDEAD && !(e instanceof LawAngelMob)));
        }
    }

    // -----------------------------------------------------------------------
    // 1. 審判型エンジェル (Spear Melee + Lunging Dash)
    // -----------------------------------------------------------------------
    static final class JudgmentAngel extends LawAngelMob {
        private int lungeCd = 35;

        JudgmentAngel(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        @Override protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (lungeCd > 0) lungeCd--;
            LivingEntity target = getTarget();
            if (target != null && target.isAlive() && lungeCd <= 0) {
                double dist = distanceTo(target);
                var cfg = LawTempleContent.CFG.judgment();
                if (dist >= cfg.minRange() && dist <= cfg.maxRange() && hasLineOfSight(target)) {
                    lungeCd = cfg.lungeCooldownTicks();
                    triggerAttackAnim(14);
                    Vec3 dir = target.getEyePosition().subtract(getEyePosition()).normalize();
                    setDeltaMovement(dir.x * cfg.lungeSpeed(), 0.24, dir.z * cfg.lungeSpeed());
                    hurtMarked = true;
                    if (level() instanceof ServerLevel server) {
                        HereticVfxEntity.spawnLawSlash(server, getEyePosition().add(0, -0.2, 0), getYRot(), 3.2f);
                        server.playSound(null, getX(), getY() + 1.0, getZ(),
                                SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 0.75f, 1.35f);
                    }
                    if (dist <= cfg.hitRange()) {
                        target.hurt(damageSources().mobAttack(this), (float) cfg.lungeDamage());
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 2. 祈祷型エンジェル (Ranged Order Orb Volley with Casting Sigil)
    // -----------------------------------------------------------------------
    static final class PrayerAngel extends LawAngelMob {
        private int castCd = 40;

        PrayerAngel(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (castCd > 0) castCd--;
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            getLookControl().setLookAt(target, 30f, 30f);
            var cfg = LawTempleContent.CFG.prayer();
            double dist = distanceTo(target);
            if (dist < cfg.preferredRange() - 4.0) {
                Vec3 away = position().subtract(target.position()).normalize();
                getMoveControl().setWantedPosition(getX() + away.x * 4, getY(), getZ() + away.z * 4, 1.0);
            } else if (dist > cfg.preferredRange() + 4.0) {
                getNavigation().moveTo(target, 1.0);
            } else {
                getNavigation().stop();
            }
            if (castCd <= 0 && dist <= cfg.castRange() && hasLineOfSight(target) && level() instanceof ServerLevel server) {
                castCd = cfg.castCooldownTicks();
                triggerAttackAnim(16);
                Vec3 origin = getEyePosition().add(getLookAngle().scale(0.8));
                Vec3 baseDir = target.getBoundingBox().getCenter().subtract(origin).normalize();
                sendSigilNearby("law_prayer_sigil", origin, getYRot(), 0f);
                int count = Math.max(1, cfg.orbCount());
                float spread = (float) cfg.orbSpreadDeg();
                for (int i = 0; i < count; i++) {
                    float yawOff = count == 1 ? 0f : -spread * 0.5f + spread * i / (count - 1);
                    Vec3 d = baseDir.yRot((float) Math.toRadians(yawOff)).normalize();
                    CastleProjectile.fire(server, this, CastleProjectile.KIND_LAW_ORB, 3,
                            origin, d, (float) cfg.orbDamage(), cfg.orbSpeed(), 60, 0, false, 30.0);
                }
                server.playSound(null, getX(), getY() + 1.2, getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.9f, 1.35f);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 3. 支援型エンジェル (Heals Wounded Angels + Keeps Distance + Defensive Orb)
    // -----------------------------------------------------------------------
    static final class SupportAngel extends LawAngelMob {
        private int healCd = 45;
        private int orbCd = 70;

        SupportAngel(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            if (healCd > 0) healCd--;
            if (orbCd > 0) orbCd--;
            var cfg = LawTempleContent.CFG.support();
            if (healCd <= 0) {
                List<LawAngelMob> wounded = server.getEntitiesOfClass(LawAngelMob.class,
                        getBoundingBox().inflate(cfg.healRadius()),
                        m -> m.isAlive() && isAlliedTo(m) && hasLineOfSight(m) && distanceTo(m)<=cfg.healRadius() && m.getHealth() < m.getMaxHealth() - 1.0f);
                if (!wounded.isEmpty()) {
                    wounded.sort(Comparator.comparingDouble(m -> m.getHealth() / m.getMaxHealth()));
                    LawAngelMob ally = wounded.get(0);
                    ally.heal((float) cfg.healAmount());
                    healCd = cfg.healCooldownTicks();
                    triggerAttackAnim(18);
                    HereticVfxEntity.spawnLawHeal(server, ally.position().add(0, 0.15, 0), 2.2f);
                    server.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1.1, ally.getZ(),
                            14, 0.45, 0.7, 0.45, 0.04);
                    server.playSound(null, ally.getX(), ally.getY() + 1.0, ally.getZ(),
                            SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 0.85f, 1.6f);
                }
            }
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) {
                getLookControl().setLookAt(target, 30f, 30f);
                double dist = distanceTo(target);
                if (dist < 7.0) {
                    Vec3 away = position().subtract(target.position()).normalize();
                    getMoveControl().setWantedPosition(getX() + away.x * 5, getY(), getZ() + away.z * 5, 1.1);
                }
                if (orbCd <= 0 && dist <= cfg.orbRange() && hasLineOfSight(target)) {
                    orbCd = cfg.orbCooldownTicks();
                    triggerAttackAnim(12);
                    Vec3 origin = getEyePosition().add(getLookAngle().scale(0.6));
                    Vec3 dir = target.getBoundingBox().getCenter().subtract(origin).normalize();
                    CastleProjectile.fire(server, this, CastleProjectile.KIND_LAW_ORB, 3,
                            origin, dir, (float) cfg.orbDamage(), cfg.orbSpeed(), 55, 0, false, 24.0);
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 4. 守護型エンジェル (Heavy Frontline Tank + Shield Guard + Shield Bash)
    // -----------------------------------------------------------------------
    static final class GuardianAngel extends LawAngelMob {
        private static final EntityDataAccessor<Boolean> GUARDING =
                SynchedEntityData.defineId(GuardianAngel.class, EntityDataSerializers.BOOLEAN);
        private int bashCd = 50;

        GuardianAngel(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(GUARDING, true);
        }

        boolean isGuarding() { return entityData.get(GUARDING); }

        @Override protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        }

        @Override public boolean hurt(DamageSource src, float amount) {
            if (isGuarding() && src.getEntity() != null) {
                Vec3 toSrc = src.getEntity().position().subtract(position()).multiply(1, 0, 1);
                Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
                if (toSrc.lengthSqr() > 1e-4 && toSrc.normalize().dot(fwd) > 0.25) {
                    amount *= (float) (1.0 - LawTempleContent.CFG.guardian().guardFrontReduction());
                    if (level() instanceof ServerLevel server) {
                        server.playSound(null, getX(), getY() + 1.1, getZ(),
                                SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.7f, 1.15f);
                    }
                }
            }
            return super.hurt(src, amount);
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (bashCd > 0) bashCd--;
            LivingEntity target = getTarget();
            entityData.set(GUARDING, attackAnimTicks() <= 4);
            if (target != null && target.isAlive() && bashCd <= 0 && distanceTo(target) <= LawTempleContent.CFG.guardian().bashRange() && hasLineOfSight(target)) {
                var cfg = LawTempleContent.CFG.guardian();
                bashCd = cfg.bashCooldownTicks();
                triggerAttackAnim(16);
                target.hurt(damageSources().mobAttack(this), (float) (cfg.attackDamage() * cfg.bashMultiplier()));
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.knockback(cfg.bashKnockback(), -push.x, -push.z);
                }
                if (level() instanceof ServerLevel server) {
                    HereticVfxEntity.spawnLawSlash(server, getEyePosition().add(0, -0.35, 0), getYRot(), 3.0f);
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 5. 大天使 / Archangel (Towering Boss with 3 Telegraphed Order Skills)
    // -----------------------------------------------------------------------
    static final class ArchangelBoss extends LawAngelMob {
        private static final EntityDataAccessor<Integer> SKILL =
                SynchedEntityData.defineId(ArchangelBoss.class, EntityDataSerializers.INT);
        private int cleaveCd = 45;
        private int orbCd = 70;
        private int pillarCd = 110;

        ArchangelBoss(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            xpReward = 250;
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(SKILL, 0);
        }

        int activeSkill() { return entityData.get(SKILL); }

        @Override protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.05, true));
        }

        @Override public void die(DamageSource cause) {
            super.die(cause);
            if (level() instanceof ServerLevel server) {

                server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.8, getZ(), 48, 1.6, 2.0, 1.6, 0.12);
                server.playSound(null, getX(), getY() + 1.5, getZ(),
                        SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.HOSTILE, 1.2f, 1.05f);
            }
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            if (cleaveCd > 0) cleaveCd--;
            if (orbCd > 0) orbCd--;
            if (pillarCd > 0) pillarCd--;
            if (attackAnimTicks() <= 0 && activeSkill() != 0) entityData.set(SKILL, 0);

            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            getLookControl().setLookAt(target, 35f, 35f);
            var cfg = LawTempleContent.CFG.archangel();
            var state=getPersistentData();
            if(!state.getBoolean("lawEnraged") && getHealth()<=getMaxHealth()*cfg.phaseThreshold()){
                state.putBoolean("lawEnraged",true);
                sendSigilNearby("law_halo_ambient",position(),0,-90);
                for(var p:server.players())if(p.distanceTo(this)<=LawTempleContent.CFG.spawner().activeRange())
                    LawTemple.message(p,"law_phase");
                pillarCd=0;
            }
            boolean phase2=state.getBoolean("lawEnraged");
            double dist = distanceTo(target);

            // Skill 3: Sacred Law Pillars (vertical golden judgment columns)
            if (pillarCd <= 0 && dist <= cfg.pillarRange() && hasLineOfSight(target)) {
                pillarCd = phase2 ? (int) (cfg.pillarCooldownTicks() * cfg.pillarRate()) : cfg.pillarCooldownTicks();
                entityData.set(SKILL, 3);
                triggerAttackAnim(24);
                int count = phase2 ? cfg.pillarCount() + cfg.extraPillars() : cfg.pillarCount();
                for (int i = 0; i < count; i++) {
                    double ox = i == 0 ? 0.0 : (random.nextDouble() - 0.5) * 9.0;
                    double oz = i == 0 ? 0.0 : (random.nextDouble() - 0.5) * 9.0;
                    Vec3 ground = new Vec3(target.getX() + ox, target.getY() + 0.05, target.getZ() + oz);
                    sendSigilNearby("law_judgment_pillar", ground.add(0, HereticVfxEntity.LAW_PILLAR_HEIGHT, 0), 0f, -90f);
                    sendSigilNearby("law_judgment_pillar_base", ground.add(0, 0.08, 0), 0f, -90f);
                    HereticVfxEntity.spawnLawPillar(server, ground, (float) cfg.pillarRadius(),
                            cfg.pillarWarningTicks(), (float) cfg.pillarDamage(), getUUID());
                }
                server.playSound(null, getX(), getY() + 2.0, getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.3f, 1.25f);
                return;
            }

            // Skill 2: Seraphic Orb Choir (7-orb fan barrage)
            if (orbCd <= 0 && dist <= cfg.orbRange() && hasLineOfSight(target)) {
                orbCd = phase2 ? (int) (cfg.orbCooldownTicks() * cfg.orbRate()) : cfg.orbCooldownTicks();
                entityData.set(SKILL, 2);
                triggerAttackAnim(20);
                Vec3 origin = getEyePosition().add(getLookAngle().scale(1.1));
                Vec3 baseDir = target.getBoundingBox().getCenter().subtract(origin).normalize();
                sendSigilNearby("law_prayer_sigil", origin.add(0, 0.5, 0), getYRot(), 0f);
                int count = Math.max(3, cfg.orbCount());
                float spread = (float) cfg.orbSpreadDeg();
                for (int i = 0; i < count; i++) {
                    float yawOff = -spread * 0.5f + spread * i / (count - 1);
                    Vec3 d = baseDir.yRot((float) Math.toRadians(yawOff)).normalize();
                    CastleProjectile.fire(server, this, CastleProjectile.KIND_LAW_ORB, 3,
                            origin, d, (float) cfg.orbDamage(), cfg.orbSpeed(), 70, 0, false, 36.0);
                }
                server.playSound(null, getX(), getY() + 2.0, getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.25f, 0.9f);
                return;
            }

            // Skill 1: Radiant Greatsword Cleave (3-way golden crescent wave)
            if (cleaveCd <= 0 && dist <= cfg.cleaveRange() && hasLineOfSight(target)) {
                cleaveCd = phase2 ? (int) (cfg.cleaveCooldownTicks() * cfg.cleaveRate()) : cfg.cleaveCooldownTicks();
                entityData.set(SKILL, 1);
                triggerAttackAnim(18);
                Vec3 origin = getEyePosition().add(0, -0.4, 0);
                Vec3 fwd = target.getBoundingBox().getCenter().subtract(origin).normalize();
                HereticVfxEntity.spawnLawSlash(server, origin, getYRot(), 5.0f);
                for (float yawOff : new float[]{(float)-cfg.waveAngle(), 0f, (float)cfg.waveAngle()}) {
                    Vec3 d = fwd.yRot((float) Math.toRadians(yawOff)).normalize();
                    CastleProjectile.fire(server, this, CastleProjectile.KIND_LIGHT_WAVE, 3,
                            origin.add(d.scale(1.2)), d, (float) cfg.cleaveWaveDamage(), cfg.waveSpeed(), 48, 0, false,
                            cfg.cleaveWaveRange(), 0.0);
                }
                server.playSound(null, getX(), getY() + 1.5, getZ(),
                        SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.2f, 1.1f);
            }
        }
    }
}
