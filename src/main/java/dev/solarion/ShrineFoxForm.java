package dev.solarion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.UUID;

/**
 * Nine-Tailed Fox transformation content registered onto the EXISTING Form framework.
 * Zero edits to Form, FormDefinitions, FormBehaviors, FormClient, FormItem, or FormHud.
 */
final class ShrineFoxForm {
    static final String ID = "solarion:shrine_fox";
    private static final UUID SPEED_MOD = UUID.fromString("4d2f88c2-3b61-4a7d-9d4e-1f62b5a8e910");
    private static final DustParticleOptions FOXFIRE =
            new DustParticleOptions(new Vector3f(0.45f, 0.88f, 1.0f), 1.45f);
    private static final DustParticleOptions CRIMSON =
            new DustParticleOptions(new Vector3f(0.92f, 0.16f, 0.28f), 1.65f);

    static void register() {
        FormBehaviors.registerAction("solarion:shrine_fox_normal", ShrineFoxForm::normalClaw);
        FormBehaviors.registerAction("solarion:shrine_fox_foxfire", ShrineFoxForm::foxfire);
        FormBehaviors.registerAction("solarion:shrine_fox_clones", ShrineFoxForm::clones);
        FormBehaviors.registerAction("solarion:shrine_fox_illusion", ShrineFoxForm::illusion);
        FormBehaviors.registerAction("solarion:shrine_fox_tail_sweep", ShrineFoxForm::tailSweep);
        FormBehaviors.registerPart("solarion:shrine_fox_agility", ShrineFoxForm::agility);
        FormDefinitions.registerData(FormDefinitions.read("/solarion-shrine-fox-form.json", FormDefinitions.Spec.class));
    }

    // Normal attack: sweeping spirit-claw strike
    private static boolean normalClaw(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        ServerPlayer p = session.player;
        ServerLevel sl = p.serverLevel();
        Vec3 start = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        AABB box = p.getBoundingBox().expandTowards(look.scale(stats.range())).inflate(1.3);
        boolean hitAny = false;
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box, t -> FormBehaviors.validTarget(p, t))) {
            Vec3 to = target.getEyePosition().subtract(start).normalize();
            if (to.dot(look) < 0.32 && target.distanceToSqr(p) > 4.5) continue;
            session.hit(target, skill, stats, false);
            hitAny = true;
            sl.sendParticles(FOXFIRE, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                    8, 0.35, 0.35, 0.35, 0.05);
        }
        Vec3 tip = start.add(look.scale(2.4));
        sl.sendParticles(FOXFIRE, tip.x, tip.y, tip.z, 10, 0.65, 0.35, 0.65, 0.04);
        sl.playSound(null, p.blockPosition(), ShrineDungeon.SFX_FOXFIRE.get(), SoundSource.PLAYERS, 0.7f, 1.3f);
        return hitAny || true;
    }

    // Skill 1: Foxfire (狐火) — fan of 5 homing cyan spirit flames
    private static boolean foxfire(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        ServerPlayer p = session.player;
        ServerLevel sl = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        LivingEntity locked = sl.getEntitiesOfClass(LivingEntity.class,
                        p.getBoundingBox().inflate(stats.range()), t -> FormBehaviors.validTarget(p, t))
                .stream()
                .filter(t -> t.getEyePosition().subtract(eye).normalize().dot(look) > 0.65)
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(p)))
                .orElse(null);

        for (int i = 0; i < skill.count(); i++) {
            float yawOff = (i - (skill.count() - 1) * 0.5f) * 0.22f;
            Vec3 dir = look.yRot(yawOff).normalize();
            ShrineEntities.ShrineFoxfireOrb orb = ShrineDungeon.FOXFIRE_ORB.get().create(sl);
            if (orb != null) {
                orb.launch(p, locked, eye.add(dir.scale(0.8)), dir.scale(skill.speed()), (float) stats.damage(), true);
                sl.addFreshEntity(orb);
            }
        }
        sl.playSound(null, p.blockPosition(), ShrineDungeon.SFX_FOXFIRE.get(), SoundSource.PLAYERS, 1.15f, 1.05f);
        return true;
    }

    // Skill 2: Clones (分身) — summon spectral fox allies extending FormSummon (cleaned up automatically when form ends!)
    private static boolean clones(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        ServerPlayer p = session.player;
        ServerLevel sl = p.serverLevel();
        session.summons.removeIf(s -> s == null || !s.isAlive());
        if (session.summons.size() >= 4) return false;
        int toSpawn = Math.min(skill.count(), 4 - session.summons.size());
        boolean spawned = false;
        for (int i = 0; i < toSpawn; i++) {
            double ang = (i == 0 ? 1 : -1) * Math.PI * 0.48 + p.getYRot() * Mth.DEG_TO_RAD;
            ShrineFoxAllyEntity ally = ShrineDungeon.FOX_ALLY.get().create(sl);
            if (ally != null) {
                double sx = p.getX() + Math.cos(ang) * 2.2;
                double sz = p.getZ() + Math.sin(ang) * 2.2;
                ally.moveTo(sx, p.getY(), sz, p.getYRot(), 0f);
                ally.setTame(true);
                ally.setOwnerUUID(p.getUUID());
                ally.setOrderedToSit(false);
                var dmgAttr = ally.getAttribute(Attributes.ATTACK_DAMAGE);
                if (dmgAttr != null) dmgAttr.setBaseValue(stats.damage());
                if (sl.addFreshEntity(ally)) {
                    session.summons.add(ally);
                    session.fire(FormBehaviors.Event.SUMMON, ally, 0);
                    sl.sendParticles(FOXFIRE, sx, p.getY() + 0.9, sz, 16, 0.5, 0.6, 0.5, 0.05);
                    spawned = true;
                }
            }
        }
        if (spawned) {
            sl.playSound(null, p.blockPosition(), ShrineDungeon.SFX_FOX_ROAR.get(), SoundSource.PLAYERS, 1.0f, 1.28f);
        }
        return spawned;
    }

    // Skill 3: Illusion (幻術) — hypnotic crimson fox-eye sigil AoE at crosshair/target
    static final double ILLUSION_RADIUS=4.6;
    static final int ILLUSION_TICKS=100;
    static final int GLOW_TICKS=120;
    private static boolean illusion(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        ServerPlayer p = session.player;
        ServerLevel sl = p.serverLevel();
        Vec3 hit = p.pick(stats.range(), 1.0f, false).getLocation();
        double radius = ILLUSION_RADIUS;
        sl.playSound(null, p.blockPosition(), ShrineDungeon.SFX_SEAL_BREAK.get(), SoundSource.PLAYERS, 1.2f, 1.15f);
        for (ServerPlayer viewer : sl.players()) {
            if (viewer.distanceToSqr(hit) <= 56.0 * 56.0) {
                PlayerSync.startCircle(viewer, new SigilStart(
                        "shrine_illusion_sigil", sl.getGameTime(), -1,
                        hit.add(0, 0.25, 0), 0f, -90f, sl.random.nextLong()));
            }
        }
        sl.sendParticles(CRIMSON, hit.x, hit.y + 0.8, hit.z, 26, radius * 0.5, 0.7, radius * 0.5, 0.08);
        AABB area = new AABB(hit, hit).inflate(radius, 3.0, radius);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, t -> FormBehaviors.validTarget(p, t))) {
            session.hit(target, skill, stats, true);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ILLUSION_TICKS, 1));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ILLUSION_TICKS, 0));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0));
        }
        return true;
    }

    // Skill 4: Tail Sweep (尾の範囲攻撃) — wide 360° 9-tail shockwave burst
    private static boolean tailSweep(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        ServerPlayer p = session.player;
        ServerLevel sl = p.serverLevel();
        double radius = stats.range();
        sl.playSound(null, p.blockPosition(), ShrineDungeon.SFX_TAIL_SWEEP.get(), SoundSource.PLAYERS, 1.35f, 1.0f);
        for (ServerPlayer viewer : sl.players()) {
            if (viewer.distanceToSqr(p.position()) <= 56.0 * 56.0) {
                PlayerSync.startCircle(viewer, new SigilStart(
                        "shrine_tail_sweep_sigil", sl.getGameTime(), p.getId(),
                        p.position().add(0, 0.35, 0), 0f, -90f, sl.random.nextLong()));
            }
        }
        sl.sendParticles(FOXFIRE, p.getX(), p.getY() + 0.85, p.getZ(), 30, radius * 0.55, 0.45, radius * 0.55, 0.14);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY() + 0.8, p.getZ(), 22, radius * 0.45, 0.35, radius * 0.45, 0.1);
        AABB area = p.getBoundingBox().inflate(radius, 2.2, radius);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, t -> FormBehaviors.validTarget(p, t))) {
            session.hit(target, skill, stats, false);
            Vec3 push = target.position().subtract(p.position()).normalize().scale(1.15);
            target.setDeltaMovement(push.x, 0.42, push.z);
            target.hurtMarked = true;
        }
        return true;
    }

    // Passive agility part: fast fox stride & automatic cleanup on END
    private static void agility(Form.Session session, FormDefinitions.Part part,
                                FormBehaviors.Event event, LivingEntity target, float amount) {
        var speedAttr = session.player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr == null) return;
        if (event == FormBehaviors.Event.START) {
            if (speedAttr.getModifier(SPEED_MOD) == null) {
                speedAttr.addTransientModifier(new AttributeModifier(
                        SPEED_MOD, "solarion_shrine_fox_speed", part.value(),
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        } else if (event == FormBehaviors.Event.END) {
            speedAttr.removeModifier(SPEED_MOD);
            session.player.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE,
                    session.player.getX(), session.player.getY() + 0.9, session.player.getZ(),
                    16, 0.6, 0.6, 0.6, 0.04);
        }
    }

    /** Spectral fox ally extending FormSummon — automatically removed in smoke when transformation ends. */
    static final class ShrineFoxAllyEntity extends FormSummon implements ShrineNineTailsMotion.FoxVisual {
        private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

        ShrineFoxAllyEntity(EntityType<? extends Wolf> type, Level level) {
            super(type, level);
        }

        @Override public int foxAction() { return 0; }
        @Override public int foxActionElapsed() { return 0; }
        @Override public int foxActionDuration() { return 1; }
        @Override public boolean isSpectralFox() { return true; }
        @Override public float foxRenderScale() { return 1.12f; }

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            ShrineNineTailsMotion.register(this, controllers);
        }

        @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
            return animCache;
        }

        static AttributeSupplier attributes() {
            return Wolf.createAttributes()
                    .add(Attributes.MAX_HEALTH, 36.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.34)
                    .add(Attributes.ATTACK_DAMAGE, 10.0)
                    .build();
        }

        @Override public void remove(RemovalReason reason) {
            if (!level().isClientSide && level() instanceof ServerLevel sl
                    && (reason == RemovalReason.DISCARDED || reason == RemovalReason.KILLED)) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8, getZ(), 10, 0.4, 0.4, 0.4, 0.03);
            }
            super.remove(reason);
        }
    }

    private ShrineFoxForm() {}
}
