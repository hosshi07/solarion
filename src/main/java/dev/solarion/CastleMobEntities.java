package dev.solarion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** All 7 custom entities for Elisabeth's Castle Step 2 (3 regular mobs + 4 Direct Lieutenants). */
final class CastleMobEntities {

    private abstract static class BaseCastleMob extends Monster {
        private static final EntityDataAccessor<Integer> ACTION =
                SynchedEntityData.defineId(BaseCastleMob.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS =
                SynchedEntityData.defineId(BaseCastleMob.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_DURATION =
                SynchedEntityData.defineId(BaseCastleMob.class, EntityDataSerializers.INT);

        BaseCastleMob(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            setPersistenceRequired();
        }

        int action() { return entityData.get(ACTION); }
        float actionProgress() {
            int dur = entityData.get(ACTION_DURATION);
            int rem = entityData.get(ACTION_TICKS);
            return (dur <= 0 || rem <= 0) ? 0f : Mth.clamp(1f - (float) rem / dur, 0f, 1f);
        }

        void startAction(int act, int duration) {
            entityData.set(ACTION, act);
            entityData.set(ACTION_DURATION, Math.max(1, duration));
            entityData.set(ACTION_TICKS, duration);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ACTION, 0);
            entityData.define(ACTION_TICKS, 0);
            entityData.define(ACTION_DURATION, 1);
        }

        @Override public void tick() {
            super.tick();
            if (!level().isClientSide) {
                int rem = entityData.get(ACTION_TICKS);
                if (rem > 0) {
                    entityData.set(ACTION_TICKS, rem - 1);
                    if (rem - 1 == 0) entityData.set(ACTION, 0);
                }
            }
        }

        @Override public boolean removeWhenFarAway(double dist) { return false; }
        @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
        @Override protected SoundEvent getHurtSound(DamageSource src) { return HereticForest.sound("heretic_hurt"); }
        @Override protected SoundEvent getDeathSound() { return HereticForest.sound("heretic_death"); }

        protected static AttributeSupplier buildAttrs(double hp, double dmg, double armor, double kb, double spd, double follow) {
            return createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, hp)
                    .add(Attributes.ATTACK_DAMAGE, dmg)
                    .add(Attributes.ARMOR, armor)
                    .add(Attributes.KNOCKBACK_RESISTANCE, kb)
                    .add(Attributes.MOVEMENT_SPEED, spd)
                    .add(Attributes.FOLLOW_RANGE, follow)
                    .build();
        }
    }

    // -----------------------------------------------------------------------
    // 1. DARK KNIGHT (Regular — heavy armored greatsword knight)
    // -----------------------------------------------------------------------
    static final class DarkKnight extends BaseCastleMob {
        DarkKnight(EntityType<? extends DarkKnight> type, Level level) {
            super(type, level);
            xpReward = 26;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.regular().get("dark_knight");
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override public MobType getMobType() { return MobType.UNDEAD; }
        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.regular().get("dark_knight").eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.05, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.75));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 10f));
            goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                startAction(1, 14);
                CastleMobs.playSound(this, "dark_knight_slash");
                HereticVfxEntity.spawnSlashArc(server, getEyePosition().add(0, -0.4, 0).add(getLookAngle().scale(1.1)), getYRot(), -20f, 2.2f);
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.push(push.x * 0.45, 0.14, push.z * 0.45);
                }
            }
            return hit;
        }
    }

    // -----------------------------------------------------------------------
    // 2. EIMA (Regular — agile vampire maid with twin silver daggers)
    // -----------------------------------------------------------------------
    static final class Eima extends BaseCastleMob {
        private int throwCooldown = 45;

        Eima(EntityType<? extends Eima> type, Level level) {
            super(type, level);
            xpReward = 24;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.regular().get("eima");
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override public MobType getMobType() { return MobType.UNDEAD; }
        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.regular().get("eima").eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.85));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 12f));
            goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (!level().isClientSide && level() instanceof ServerLevel server) {
                var target = getTarget();
                if (target != null && target.isAlive() && --throwCooldown <= 0) {
                    double d = distanceTo(target);
                    if (d >= 4.0 && d <= 16.0 && hasLineOfSight(target)) {
                        throwCooldown = 62;
                        startAction(2, 12);
                        Vec3 dir = target.getEyePosition().subtract(getEyePosition());
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_EIMA_DAGGER, 0,
                                getEyePosition().add(dir.normalize().scale(0.6)), dir, 10.0f, 1.35, 36, 0, false);
                        CastleMobs.playSound(this, "eima_dagger");
                    } else {
                        throwCooldown = 14;
                    }
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit) {
                heal(2.5f);
                startAction(1, 10);
                CastleMobs.playSound(this, "eima_dagger");
            }
            return hit;
        }
    }

    // -----------------------------------------------------------------------
    // 3. ARCANE TOME (Regular — hovering enchanted grimoire opening to cast)
    // -----------------------------------------------------------------------
    static final class ArcaneTome extends BaseCastleMob {
        private static final EntityDataAccessor<Float> OPEN_AMOUNT =
                SynchedEntityData.defineId(ArcaneTome.class, EntityDataSerializers.FLOAT);
        private int castCooldown = 36;
        private int elementCycle;

        ArcaneTome(EntityType<? extends ArcaneTome> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 24;
        }

        float openAmount() { return entityData.get(OPEN_AMOUNT); }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.regular().get("arcane_tome");
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(OPEN_AMOUNT, 0.2f);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.regular().get("arcane_tome").eyeHeight();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.25f) {
                    level().addParticle(ParticleTypes.ENCHANT, getX(), getY() + 0.5, getZ(),
                            (random.nextDouble() - 0.5) * 0.4, 0.1, (random.nextDouble() - 0.5) * 0.4);
                }
                return;
            }
            // Hover gently ~1.3 blocks above nearby ground
            double targetY = findHoverY(this, 1.35);
            double dy = (targetY - getY()) * 0.14;
            var target = getTarget();
            Vec3 move = new Vec3(0, Mth.clamp(dy, -0.15, 0.15), 0);
            if (target != null && target.isAlive()) {
                getLookControl().setLookAt(target, 30f, 30f);
                double dist = distanceTo(target);
                Vec3 toTarget = target.position().subtract(position()).multiply(1, 0, 1);
                if (toTarget.lengthSqr() > 1e-4) {
                    toTarget = toTarget.normalize();
                    if (dist > 11.0) move = move.add(toTarget.scale(0.14));
                    else if (dist < 5.5) move = move.add(toTarget.scale(-0.10));
                    else move = move.add(new Vec3(-toTarget.z, 0, toTarget.x).scale(0.08 * Math.sin(tickCount * 0.05)));
                }
                float open = Math.min(1f, openAmount() + 0.09f);
                entityData.set(OPEN_AMOUNT, open);
                if (--castCooldown <= 0 && dist <= 20.0 && hasLineOfSight(target)) {
                    castCooldown = 48;
                    int el = elementCycle++ & 3;
                    startAction(1, 14);
                    if (level() instanceof ServerLevel server) {
                        Vec3 dir = target.getEyePosition().subtract(getEyePosition());
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_ARCANE_ORB, el,
                                getEyePosition().add(dir.normalize().scale(0.6)), dir, 11.0f, 1.15, 48, 55, false);
                    }
                    CastleMobs.playSound(this, "arcane_tome_cast");
                }
            } else {
                entityData.set(OPEN_AMOUNT, Math.max(0.15f, openAmount() - 0.05f));
            }
            setDeltaMovement(getDeltaMovement().scale(0.7).add(move));
        }
    }

    // -----------------------------------------------------------------------
    // 4. AGRA (Lieutenant #1 — floating Gothic witch with crimson-orb branch staff)
    // -----------------------------------------------------------------------
    static final class Agra extends BaseCastleMob {
        private static final EntityDataAccessor<Integer> ELEMENT =
                SynchedEntityData.defineId(Agra.class, EntityDataSerializers.INT);
        private static final DustParticleOptions[] ELEMENT_DUST = {
                new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.28f), 1.2f),
                new DustParticleOptions(new Vector3f(0.62f, 0.28f, 0.98f), 1.2f),
                new DustParticleOptions(new Vector3f(0.18f, 0.92f, 0.45f), 1.2f),
                new DustParticleOptions(new Vector3f(1.00f, 0.85f, 0.30f), 1.2f)
        };

        private int castCooldown = 36;
        private int cycle;
        private Vec3 pendingSigilPos;
        private int pendingSigilTimer;
        private int pendingSigilElement;

        Agra(EntityType<? extends Agra> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 140;
        }

        int element() { return entityData.get(ELEMENT); }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.agra();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(ELEMENT, 0);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.agra().eyeHeight();
        }

        @Override protected SoundEvent getDeathSound() { return CastleMobs.sound("castle_lieutenant_death"); }

        @Override protected void registerGoals() {
            goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 22f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.35f) {
                    int el = Mth.clamp(element(), 0, 3);
                    double a = tickCount * 0.14;
                    level().addParticle(ELEMENT_DUST[el],
                            getX() + Math.cos(a) * 0.9, getY() + 0.3 + random.nextDouble() * 1.4,
                            getZ() + Math.sin(a) * 0.9, 0, 0.03, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            var cfg = CastleMobs.CFG.agra();

            // Resolve pending multi-elemental floor sigil
            if (pendingSigilTimer > 0 && --pendingSigilTimer == 0 && pendingSigilPos != null) {
                float r = (float) cfg.sigilRadius();
                var box = new AABB(pendingSigilPos.x - r, pendingSigilPos.y - 1.5, pendingSigilPos.z - r,
                        pendingSigilPos.x + r, pendingSigilPos.y + 4.0, pendingSigilPos.z + r);
                for (var p : server.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                        e -> (e instanceof Player || DebugItems.hostile(this,e)) && e.isAlive() && !e.isSpectator() && e.position().subtract(pendingSigilPos).horizontalDistance() <= r)) {
                    p.hurt(damageSources().indirectMagic(this, this), (float) cfg.sigilDamage());
                    switch (pendingSigilElement) {
                        case 1 -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1));
                        case 2 -> {
                            p.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
                            HereticVfxEntity.briar(server, p, 1.4f, 2.0f, 36);
                        }
                        case 3 -> p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                        default -> p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 70, 0));
                    }
                }
                HereticVfxEntity.spawnCrimsonNova(server, pendingSigilPos.add(0, 0.3, 0), r, 12);
                pendingSigilPos = null;
            }

            // Gentle floating hover ~0.55 blocks above ground
            double dy = Mth.clamp((findHoverY(this, 0.55) - getY()) * 0.14, -0.15, 0.15);
            Vec3 move = new Vec3(0, dy, 0);
            var target = getTarget();
            if (target != null && target.isAlive()) {
                getLookControl().setLookAt(target, 30f, 30f);
                double dist = distanceTo(target);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) {
                    to = to.normalize();
                    if (dist > 13.0) move = move.add(to.scale(0.15));
                    else if (dist < 6.0) move = move.add(to.scale(-0.11));
                    else move = move.add(new Vec3(-to.z, 0, to.x).scale(0.10 * Math.cos(tickCount * 0.04)));
                }
                if (--castCooldown <= 0 && hasLineOfSight(target)) {
                    castCooldown = cfg.castCooldownTicks();
                    int el = cycle++ & 3;
                    entityData.set(ELEMENT, el);
                    startAction(el == 0 ? 2 : 1, 20);
                    CastleMobs.playSound(this, "agra_cast");
                    if (el == 0 || el == 2) {
                        // Chaos or Nature floor sigil
                        pendingSigilPos = target.position();
                        pendingSigilTimer = cfg.sigilWarningTicks();
                        pendingSigilElement = el;
                        HereticVfxEntity.spawnBloodSigil(server, pendingSigilPos, (float) cfg.sigilRadius(), cfg.sigilWarningTicks());
                    }
                    // Multi-orb elemental fan
                    Vec3 base = target.getEyePosition().subtract(getEyePosition()).normalize();
                    for (int i = -1; i <= 1; i++) {
                        Vec3 dir = base.yRot((float) Math.toRadians(i * 12));
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_ARCANE_ORB, el,
                                getEyePosition().add(dir.scale(0.8)), dir,
                                (float) cfg.orbDamage(), cfg.orbSpeed(), 50, 65, false);
                    }
                    if (el == 3) {
                        // Order radiant lance beam visual
                        HereticVfxEntity.lightArrow(server, getEyePosition(), target.getEyePosition(), true);
                        target.hurt(damageSources().indirectMagic(this, this), (float) (cfg.orbDamage() * 0.8));
                    }
                }
            }
            setDeltaMovement(getDeltaMovement().scale(0.72).add(move));
        }
    }

    // -----------------------------------------------------------------------
    // 5. SATARAT (Lieutenant #2 — sleek black cat with yellow eyes & illusions)
    // -----------------------------------------------------------------------
    static final class Satarat extends BaseCastleMob {
        private static final EntityDataAccessor<Boolean> IS_ILLUSION =
                SynchedEntityData.defineId(Satarat.class, EntityDataSerializers.BOOLEAN);

        private UUID realOwner;
        private int illusionCooldown = 90;
        private int slashCooldown;
        private final List<Satarat> clones = new ArrayList<>();

        Satarat(EntityType<? extends Satarat> type, Level level) {
            super(type, level);
            xpReward = 135;
        }

        boolean isIllusion() { return entityData.get(IS_ILLUSION); }

        void configureAsIllusion(Satarat owner) {
            entityData.set(IS_ILLUSION, true);
            realOwner = owner.getUUID();
            xpReward = 0;
            var hpAttr = getAttribute(Attributes.MAX_HEALTH);
            var dmgAttr = getAttribute(Attributes.ATTACK_DAMAGE);
            if (hpAttr != null) {
                hpAttr.setBaseValue(CastleMobs.CFG.satarat().cloneHp());
                setHealth((float) CastleMobs.CFG.satarat().cloneHp());
            }
            if (dmgAttr != null) dmgAttr.setBaseValue(CastleMobs.CFG.satarat().cloneDamage());
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.satarat();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(IS_ILLUSION, false);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.satarat().eyeHeight();
        }

        @Override public boolean shouldDropExperience() { return !isIllusion(); }
        @Override public boolean shouldDropLoot() { return !isIllusion(); }

        @Override protected SoundEvent getDeathSound() {
            return isIllusion() ? CastleMobs.sound("satarat_mirage") : CastleMobs.sound("castle_lieutenant_death");
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.9));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (!(level() instanceof ServerLevel server)) return;
            if (slashCooldown > 0) slashCooldown--;
            if (isIllusion()) {
                if (tickCount > 360 || (realOwner != null && !(server.getEntity(realOwner) instanceof Satarat r && r.isAlive()))) {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 10, 0.2, 0.2, 0.2, 0.02);
                    discard();
                }
                return;
            }
            clones.removeIf(c -> !c.isAlive() || c.isRemoved());
            var target = getTarget();
            var cfg = CastleMobs.CFG.satarat();
            if (target != null && target.isAlive() && --illusionCooldown <= 0 && clones.size() < cfg.maxClones()) {
                illusionCooldown = cfg.illusionCooldownTicks();
                startAction(2, 16);
                CastleMobs.playSound(this, "satarat_mirage");
                server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 16, 0.4, 0.3, 0.4, 0.04);
                int toSpawn = Math.min(2, cfg.maxClones() - clones.size());
                for (int i = 0; i < toSpawn; i++) {
                    var clone = CastleMobs.SATARAT.get().create(server);
                    if (clone == null) continue;
                    double a = random.nextDouble() * Math.PI * 2;
                    double rx = target.getX() + Math.cos(a) * 3.8;
                    double rz = target.getZ() + Math.sin(a) * 3.8;
                    clone.moveTo(rx, target.getY(), rz, random.nextFloat() * 360f, 0f);
                    clone.configureAsIllusion(this);
                    clone.setTarget(target);
                    if (server.addFreshEntity(clone)) {
                        clones.add(clone);
                        server.sendParticles(ParticleTypes.LARGE_SMOKE, rx, target.getY() + 0.4, rz, 12, 0.3, 0.3, 0.3, 0.03);
                    }
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (slashCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                slashCooldown = CastleMobs.CFG.satarat().slashCooldownTicks();
                startAction(1, 10);
                CastleMobs.playSound(this, "satarat_slash");
                HereticVfxEntity.spawnSlashArc(server, target.position().add(0, target.getBbHeight() * 0.5, 0),
                        getYRot(), random.nextBoolean() ? -26f : 26f, 1.9f);
            }
            return hit;
        }

        @Override public void die(DamageSource source) {
            super.die(source);
            if (!isIllusion() && level() instanceof ServerLevel server) {
                for (var clone : clones) {
                    if (clone.isAlive()) {
                        server.sendParticles(ParticleTypes.LARGE_SMOKE, clone.getX(), clone.getY() + 0.3, clone.getZ(),
                                12, 0.25, 0.25, 0.25, 0.03);
                        clone.discard();
                    }
                }
                clones.clear();
            }
        }

        @Override public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            if (tag.getBoolean("IsIllusion")) entityData.set(IS_ILLUSION, true);
        }

        @Override public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            if (isIllusion()) tag.putBoolean("IsIllusion", true);
        }
    }

    // -----------------------------------------------------------------------
    // 6. GUAPAL (Lieutenant #3 — legless flying Grim Reaper w/ purple-eye scythe)
    // -----------------------------------------------------------------------
    static final class Guapal extends BaseCastleMob {
        private int meleeCooldown;
        private int scytheCooldown = 36;
        private int curseCooldown = 140;

        Guapal(EntityType<? extends Guapal> type, Level level) {
            super(type, level);
            setNoGravity(true);
            xpReward = 155;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.guapal();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override public MobType getMobType() { return MobType.UNDEAD; }
        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.guapal().eyeHeight();
        }

        @Override protected SoundEvent getDeathSound() { return CastleMobs.sound("castle_lieutenant_death"); }

        @Override protected void registerGoals() {
            goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 24f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextFloat() < 0.3f) {
                    level().addParticle(ParticleTypes.WITCH,
                            getX() + (random.nextDouble() - 0.5) * 0.8,
                            getY() + 0.1 + random.nextDouble() * 1.4,
                            getZ() + (random.nextDouble() - 0.5) * 0.8, 0, -0.02, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            var cfg = CastleMobs.CFG.guapal();
            if (meleeCooldown > 0) meleeCooldown--;
            double desiredY = findHoverY(this, 1.35 + Math.sin(tickCount * 0.06) * 0.4);
            Vec3 move = new Vec3(0, Mth.clamp((desiredY - getY()) * 0.14, -0.18, 0.18), 0);

            var target = getTarget();
            if (target != null && target.isAlive()) {
                getLookControl().setLookAt(target, 35f, 35f);
                double dist = distanceTo(target);
                Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1e-4) {
                    to = to.normalize();
                    double orbit = Math.sin(tickCount * 0.05) * 0.14;
                    if (dist > 3.6) move = move.add(to.scale(0.19)).add(new Vec3(-to.z, 0, to.x).scale(orbit));
                    else move = move.add(new Vec3(-to.z, 0, to.x).scale(0.12));
                }
                // Close-range sweeping scythe cleave + debuffs
                if (dist <= 3.6 && meleeCooldown <= 0) {
                    meleeCooldown = cfg.meleeCooldownTicks();
                    startAction(1, 16);
                    target.hurt(damageSources().mobAttack(this), (float) cfg.damage());
                    if (cfg.debuffTicks() > 0) {
                        target.addEffect(new MobEffectInstance(MobEffects.WITHER, cfg.debuffTicks(), 0));
                        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, cfg.debuffTicks(), 0));
                    }
                    CastleMobs.playSound(this, "guapal_scythe");
                    HereticVfxEntity.spawnSlashArc(server, getEyePosition().add(0, -0.35, 0).add(getLookAngle().scale(1.2)),
                            getYRot(), -32f, 2.7f);
                }
                // Spinning purple glowing spectral scythe volley
                if (--scytheCooldown <= 0 && hasLineOfSight(target)) {
                    scytheCooldown = cfg.scytheCooldownTicks();
                    startAction(2, 18);
                    CastleMobs.playSound(this, "guapal_scythe");
                    Vec3 base = target.getEyePosition().subtract(getEyePosition()).normalize();
                    for (int i = -1; i <= 1; i++) {
                        Vec3 dir = base.yRot((float) Math.toRadians(i * 15));
                        CastleProjectile.fire(server, this, CastleProjectile.KIND_REAPER_SCYTHE, 0,
                                getEyePosition().add(dir.scale(0.9)), dir,
                                (float) cfg.scytheDamage(), cfg.scytheSpeed(), 56, cfg.debuffTicks(), false);
                    }
                }
                // Periodic curse aura debuff pulse
                if (--curseCooldown <= 0 && dist <= 12.0) {
                    curseCooldown = 160;
                    CastleMobs.playSound(this, "guapal_curse");
                    for (var p : server.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, getBoundingBox().inflate(10.0),
                            e -> (e instanceof Player || DebugItems.hostile(this,e)) && e.isAlive() && !e.isSpectator())) {
                        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, Math.max(40, cfg.debuffTicks() / 2), 0));
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(40, cfg.debuffTicks() / 2), 1));
                    }
                    server.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.0, getZ(), 28, 1.5, 1.0, 1.5, 0.08);
                }
            }
            setDeltaMovement(getDeltaMovement().scale(0.75).add(move));
        }
    }

    // -----------------------------------------------------------------------
    // 7. ABYSSAL DEMON (Lieutenant #4 — colossal horned demon of 2F East Crucible)
    // -----------------------------------------------------------------------
    static final class AbyssalDemon extends BaseCastleMob {
        private int slamCooldown;
        private int novaCooldown = 60;
        private int orbCooldown = 48;

        AbyssalDemon(EntityType<? extends AbyssalDemon> type, Level level) {
            super(type, level);
            xpReward = 175;
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.abyssalDemon();
            return buildAttrs(s.hp(), s.damage(), s.armor(), s.knockbackResistance(), s.speed(), s.follow());
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.abyssalDemon().eyeHeight();
        }

        @Override protected SoundEvent getDeathSound() { return CastleMobs.sound("castle_lieutenant_death"); }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.7));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 22f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
            var cfg = CastleMobs.CFG.abyssalDemon();
            if (slamCooldown > 0) slamCooldown--;
            var target = getTarget();
            if (target == null || !target.isAlive()) return;

            if (--novaCooldown <= 0 && distanceTo(target) <= cfg.novaRadius() + 2.0) {
                novaCooldown = cfg.novaCooldownTicks();
                startAction(2, 22);
                CastleMobs.playSound(this, "demon_slam");
                HereticVfxEntity.spawnCrimsonNova(server, position().add(0, 0.4, 0), (float) cfg.novaRadius(), 14);
                for (var p : server.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, getBoundingBox().inflate(cfg.novaRadius()),
                        e -> (e instanceof Player || DebugItems.hostile(this,e)) && e.isAlive() && !e.isSpectator())) {
                    p.hurt(damageSources().indirectMagic(this, this), (float) cfg.novaDamage());
                    Vec3 push = p.position().subtract(position()).multiply(1, 0, 1);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize();
                        p.push(push.x * 1.15, 0.42, push.z * 1.15);
                    }
                    p.setSecondsOnFire(3);
                }
            } else if (--orbCooldown <= 0 && distanceTo(target) >= 4.5 && hasLineOfSight(target)) {
                orbCooldown = 66;
                startAction(3, 18);
                CastleMobs.playSound(this, "demon_slam");
                Vec3 base = target.getEyePosition().subtract(getEyePosition()).normalize();
                for (int i = -1; i <= 1; i++) {
                    Vec3 dir = base.yRot((float) Math.toRadians(i * 14));
                    CastleProjectile.fire(server, this, CastleProjectile.KIND_DEMON_ORB, 0,
                            getEyePosition().add(dir.scale(1.1)), dir,
                            (float) cfg.orbDamage(), cfg.orbSpeed(), 54, 0, false);
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (slamCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                slamCooldown = CastleMobs.CFG.abyssalDemon().slamCooldownTicks();
                startAction(1, 16);
                CastleMobs.playSound(this, "demon_slam");
                HereticVfxEntity.spawnCrimsonNova(server, target.position().add(0, 0.3, 0), 3.0f, 10);
                Vec3 push = target.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1e-4) {
                    push = push.normalize();
                    target.push(push.x * 0.9, 0.3, push.z * 0.9);
                }
                target.setSecondsOnFire(3);
            }
            return hit;
        }
    }

    // -----------------------------------------------------------------------
    // 8. SATARAT ALLY (Summoned by 思い出の鈴 — identical stats, clones & slash VFX, never despawns)
    // -----------------------------------------------------------------------
    static final class SataratAlly extends TamableAnimal {
        private static final EntityDataAccessor<Boolean> IS_ILLUSION =
                SynchedEntityData.defineId(SataratAlly.class, EntityDataSerializers.BOOLEAN);

        private UUID mainAllyId;
        private int illusionCooldown = 90;
        private int slashCooldown;
        private final List<SataratAlly> clones = new ArrayList<>();

        SataratAlly(EntityType<? extends SataratAlly> type, Level level) {
            super(type, level);
            setPersistenceRequired();
            xpReward = 0;
        }

        boolean isIllusion() { return entityData.get(IS_ILLUSION); }

        void configureAsIllusion(SataratAlly main) {
            entityData.set(IS_ILLUSION, true);
            mainAllyId = main.getUUID();
            if (main.getOwnerUUID() != null) {
                setTame(true);
                setOwnerUUID(main.getOwnerUUID());
            }
            var hpAttr = getAttribute(Attributes.MAX_HEALTH);
            var dmgAttr = getAttribute(Attributes.ATTACK_DAMAGE);
            if (hpAttr != null) {
                hpAttr.setBaseValue(CastleMobs.CFG.satarat().cloneHp());
                setHealth((float) CastleMobs.CFG.satarat().cloneHp());
            }
            if (dmgAttr != null) dmgAttr.setBaseValue(CastleMobs.CFG.satarat().cloneDamage());
            setOrderedToSit(false);
        }

        static AttributeSupplier attributes() {
            var s = CastleMobs.CFG.satarat();
            return Mob.createMobAttributes()
                    .add(Attributes.MAX_HEALTH, s.hp())
                    .add(Attributes.ATTACK_DAMAGE, s.damage())
                    .add(Attributes.ARMOR, s.armor())
                    .add(Attributes.KNOCKBACK_RESISTANCE, s.knockbackResistance())
                    .add(Attributes.MOVEMENT_SPEED, s.speed())
                    .add(Attributes.FOLLOW_RANGE, s.follow())
                    .build();
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(IS_ILLUSION, false);
        }

        @Override protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
            return CastleMobs.CFG.satarat().eyeHeight();
        }

        @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
        @Override public boolean shouldDropExperience() { return false; }
        @Override public boolean shouldDropLoot() { return false; }

        @Override public net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
            return net.minecraft.world.InteractionResult.PASS;
        }

        @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
            return null;
        }

        @Override protected SoundEvent getDeathSound() {
            return isIllusion() ? CastleMobs.sound("satarat_mirage") : CastleMobs.sound("castle_lieutenant_death");
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
            goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.15, 10.0f, 3.0f, false) {
                @Override public boolean canUse() { return !isIllusion() && super.canUse(); }
                @Override public boolean canContinueToUse() { return !isIllusion() && super.canContinueToUse(); }
            });
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.9));
            goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                    e -> e instanceof net.minecraft.world.entity.monster.Enemy && canAttack(e)));
        }

        @Override public boolean canAttack(LivingEntity target) {
            if(DebugItems.hostile(this,target)) return true;
            if (target == this) return false;
            var owner = getOwner();
            if (owner != null) {
                if (target == owner || owner.isAlliedTo(target) || target.isAlliedTo(owner)) return false;
                if (target instanceof SataratAlly other && owner.getUUID().equals(other.getOwnerUUID())) return false;
                if (target instanceof FormSummon fs && owner.getUUID().equals(fs.getOwnerUUID())) return false;
            }
            if (target instanceof Player p && (owner == null || !(owner instanceof Player op) || !op.canHarmPlayer(p))) {
                return false;
            }
            return super.canAttack(target);
        }

        void clearClones(ServerLevel server) {
            for (var clone : clones) {
                if (clone.isAlive()) {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, clone.getX(), clone.getY() + 0.3, clone.getZ(),
                            12, 0.25, 0.25, 0.25, 0.03);
                    clone.discard();
                }
            }
            clones.clear();
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (!(level() instanceof ServerLevel server)) return;
            if (slashCooldown > 0) slashCooldown--;
            if (isIllusion()) {
                if (tickCount > 360 || (mainAllyId != null && !(server.getEntity(mainAllyId) instanceof SataratAlly r && r.isAlive()))) {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 10, 0.2, 0.2, 0.2, 0.02);
                    discard();
                }
                return;
            }
            CastleRewards.trackSataratAlly(this);
            clones.removeIf(c -> !c.isAlive() || c.isRemoved());
            var target = getTarget();
            var cfg = CastleMobs.CFG.satarat();
            if (target != null && target.isAlive() && --illusionCooldown <= 0 && clones.size() < cfg.maxClones()) {
                illusionCooldown = cfg.illusionCooldownTicks();
                CastleMobs.playSound(this, "satarat_mirage");
                server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 16, 0.4, 0.3, 0.4, 0.04);
                int toSpawn = Math.min(2, cfg.maxClones() - clones.size());
                for (int i = 0; i < toSpawn; i++) {
                    var clone = CastleMobs.SATARAT_ALLY.get().create(server);
                    if (clone == null) continue;
                    double a = random.nextDouble() * Math.PI * 2;
                    double rx = target.getX() + Math.cos(a) * 3.8;
                    double rz = target.getZ() + Math.sin(a) * 3.8;
                    clone.moveTo(rx, target.getY(), rz, random.nextFloat() * 360f, 0f);
                    clone.configureAsIllusion(this);
                    clone.setTarget(target);
                    if (server.addFreshEntity(clone)) {
                        clones.add(clone);
                        server.sendParticles(ParticleTypes.LARGE_SMOKE, rx, target.getY() + 0.4, rz, 12, 0.3, 0.3, 0.3, 0.03);
                    }
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target) {
            if (slashCooldown > 0) return false;
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                slashCooldown = CastleMobs.CFG.satarat().slashCooldownTicks();
                CastleMobs.playSound(this, "satarat_slash");
                HereticVfxEntity.spawnSlashArc(server, target.position().add(0, target.getBbHeight() * 0.5, 0),
                        getYRot(), random.nextBoolean() ? -26f : 26f, 1.9f);
            }
            return hit;
        }

        @Override public void die(DamageSource source) {
            if (isIllusion()) {
                setOwnerUUID(null);
            }
            super.die(source);
            if (level() instanceof ServerLevel server) {
                if (!isIllusion()) {
                    clearClones(server);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.4, getZ(), 24, 0.4, 0.4, 0.4, 0.05);
                    server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.4, getZ(), 16, 0.35, 0.35, 0.35, 0.05);
                    CastleRewards.onSataratAllyDied(this);
                } else {
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 12, 0.25, 0.25, 0.25, 0.03);
                }
            }
        }

        @Override public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            if (tag.getBoolean("IsIllusion")) {
                entityData.set(IS_ILLUSION, true);
                var hpAttr = getAttribute(Attributes.MAX_HEALTH);
                var dmgAttr = getAttribute(Attributes.ATTACK_DAMAGE);
                if (hpAttr != null) hpAttr.setBaseValue(CastleMobs.CFG.satarat().cloneHp());
                if (dmgAttr != null) dmgAttr.setBaseValue(CastleMobs.CFG.satarat().cloneDamage());
            }
            if (tag.hasUUID("MainAlly")) mainAllyId = tag.getUUID("MainAlly");
        }

        @Override public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            if (isIllusion()) tag.putBoolean("IsIllusion", true);
            if (mainAllyId != null) tag.putUUID("MainAlly", mainAllyId);
        }
    }

    private static double findHoverY(Mob mob, double clearance) {
        var pos = mob.blockPosition();
        for (int dy = 0; dy <= 8; dy++) {
            var check = pos.below(dy);
            if (!mob.level().isEmptyBlock(check)) {
                return check.getY() + 1.0 + clearance;
            }
        }
        return mob.getY();
    }
}
