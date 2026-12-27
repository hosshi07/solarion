package dev.solarion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;

/** Content-side registration for the Noble Blood transformation, skills, and Ghoul familiar. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class NobleBloodForm {
    static final String ID = "solarion:noble_vampire";
    private static final double SIGIL_RADIUS = 3.2;
    private static final int SIGIL_WARNING_TICKS = 20;
    private static final UUID VAMPIRE_DASH_MOD = UUID.fromString("6f4b8e2c-9a14-4d7e-8c3b-2e5f1a9d4c71");

    private static final WeakHashMap<ServerPlayer, Boolean> SLASH_SIDE = new WeakHashMap<>();
    private static final List<PendingSigil> PENDING_SIGILS = new ArrayList<>();

    private static final class PendingSigil {
        final Form.Session session;
        final FormDefinitions.Skill skill;
        final FormConfig.Skill stats;
        final Vec3 pos;
        final double radius;
        int ticks;

        PendingSigil(Form.Session session, FormDefinitions.Skill skill, FormConfig.Skill stats,
                     Vec3 pos, double radius, int ticks) {
            this.session = session;
            this.skill = skill;
            this.stats = stats;
            this.pos = pos;
            this.radius = radius;
            this.ticks = ticks;
        }
    }

    static FormDefinitions.Spec loadSpec() {
        return FormDefinitions.read("/solarion-noble-blood-form.json", FormDefinitions.Spec.class);
    }

    static Vec3 clampFallVelocity(Vec3 velocity, double minFallY) {
        return velocity.y < minFallY ? new Vec3(velocity.x, minFallY, velocity.z) : velocity;
    }

    private static final java.util.concurrent.atomic.AtomicBoolean DEFINITIONS_REGISTERED = new java.util.concurrent.atomic.AtomicBoolean();

    static void registerDefinitions() {
        if (!DEFINITIONS_REGISTERED.compareAndSet(false, true)) return;
        FormBehaviors.registerAction("solarion:vampire_slash", NobleBloodForm::vampireSlash);
        FormBehaviors.registerAction("solarion:vampire_knife", NobleBloodForm::vampireKnife);
        FormBehaviors.registerAction("solarion:blood_moon_sigil", NobleBloodForm::bloodMoonSigil);
        FormBehaviors.registerPart("solarion:vial_chime",(session,part,event,target,amount)->{
            if(event==FormBehaviors.Event.REFILL) HereticForest.playSound(session.player,"noble_blood_refill");
        });
        FormBehaviors.registerPart("solarion:vampire_dash_float", NobleBloodForm::vampireDash);
        FormDefinitions.registerData(loadSpec());
    }

    private static void vampireDash(Form.Session s, FormDefinitions.Part part, FormBehaviors.Event event,
                                    LivingEntity target, float amount) {
        if (event != FormBehaviors.Event.MOVE && event != FormBehaviors.Event.END) return;
        var p = s.player;
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        boolean running = event == FormBehaviors.Event.MOVE && p.isSprinting() && !p.isInWaterOrBubble()
                && !p.isInLava() && !p.isFallFlying() && !p.isPassenger() && !p.getAbilities().flying;
        if (running) {
            if (speed.getModifier(VAMPIRE_DASH_MOD) == null) {
                speed.addTransientModifier(new AttributeModifier(VAMPIRE_DASH_MOD, "noble blood dash",
                        Math.max(0, part.value()), AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            p.setMaxUpStep(Math.max(s.originalStep, (float) part.tertiary()));
            if (!p.onGround()) p.fallDistance = 0f;
            s.fire(FormBehaviors.Event.DASH, null, 0);
        } else {
            speed.removeModifier(VAMPIRE_DASH_MOD);
            p.setMaxUpStep(s.originalStep);
        }
    }

    private static boolean vampireSlash(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var player = s.player;
        var server = player.serverLevel();
        boolean right = !SLASH_SIDE.getOrDefault(player, false);
        SLASH_SIDE.put(player, right);

        Vec3 look = player.getLookAngle().normalize();
        Vec3 arcPos = player.getEyePosition().add(0, -0.35, 0).add(look.scale(1.2));
        HereticVfxEntity.spawnSlashArc(server, arcPos, player.getYRot(), right ? -24f : 24f, 2.35f);

        double reach = stats.range() + 0.6;
        Vec3 horizLook = look.multiply(1, 0, 1).normalize();
        if (horizLook.lengthSqr() < 1e-4) horizLook = Vec3.directionFromRotation(0, player.getYRot());
        for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach),
                e -> FormBehaviors.validTarget(player, e) && player.distanceTo(e) <= reach)) {
            Vec3 delta = hit.position().subtract(player.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() > 1e-4 && delta.normalize().dot(horizLook) < 0.2) continue;
            s.hit(hit, skill, stats, false);
            for (int i = 0; i < 10; i++) {
                server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        hit.getX() + (server.random.nextDouble() - 0.5) * 0.6,
                        hit.getY() + hit.getBbHeight() * 0.55 + (server.random.nextDouble() - 0.5) * 0.4,
                        hit.getZ() + (server.random.nextDouble() - 0.5) * 0.6,
                        1, (server.random.nextDouble() - 0.5) * 0.12, 0.06, (server.random.nextDouble() - 0.5) * 0.12, 0.05);
            }
        }
        return true;
    }

    private static boolean vampireKnife(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var player = s.player;
        var server = player.serverLevel();
        Vec3 baseDir = player.getLookAngle().normalize();
        int count = skill.count();
        float spreadDeg = 10f;
        var volley = new HereticProjectile.KnifeVolley(s,skill,stats);
        for (int i = 0; i < count; i++) {
            float offset = count == 1 ? 0f : (i - (count - 1) * 0.5f) * spreadDeg;
            Vec3 dir = baseDir.yRot((float) Math.toRadians(offset));
            HereticProjectile.fireVampireKnife(server, volley, dir, stats.range(), skill.speed());
        }
        server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                player.getX(), player.getY() + 1.4, player.getZ(), 14, 0.5, 0.5, 0.5, 0.06);
        return true;
    }

    private static boolean bloodMoonSigil(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var player = s.player;
        var server = player.serverLevel();
        double range = stats.range();
        double minCos = Math.cos(Math.toRadians(skill.aimDegrees()));
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();

        LivingEntity best = server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                e -> FormBehaviors.validTarget(player, e) && player.distanceToSqr(e) <= range * range && player.hasLineOfSight(e))
                .stream()
                .filter(e -> e.getEyePosition().subtract(eye).normalize().dot(look) >= minCos)
                .max(Comparator.comparingDouble(e -> e.getEyePosition().subtract(eye).normalize().dot(look)))
                .orElse(null);
        if (best == null) return false;

        Vec3 pos = best.position();
        double radius = SIGIL_RADIUS * AffinityScaling.range(Solarion.get(player), skill.affinity());
        HereticVfxEntity.spawnBloodSigil(server, pos, (float) radius, SIGIL_WARNING_TICKS);
        PENDING_SIGILS.add(new PendingSigil(s, skill, stats, pos, radius, SIGIL_WARNING_TICKS));
        return true;
    }

    @SubscribeEvent public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_SIGILS.isEmpty()) return;
        var it = PENDING_SIGILS.iterator();
        while (it.hasNext()) {
            var sigil = it.next();
            var player = sigil.session.player;
            if (!Form.active(player) || !player.isAlive()) {
                it.remove();
                continue;
            }
            if (--sigil.ticks > 0) continue;
            it.remove();
            var server = player.serverLevel();
            var pos = sigil.pos;
            double r = sigil.radius;
            AABB box = new AABB(pos.x - r, pos.y - 1.5, pos.z - r,
                    pos.x + r, pos.y + 4.5, pos.z + r);
            for (LivingEntity hit : server.getEntitiesOfClass(LivingEntity.class, box,
                    e -> FormBehaviors.validTarget(player, e)
                            && e.position().subtract(pos).horizontalDistance() <= r)) {
                sigil.session.hit(hit, sigil.skill, sigil.stats, true);
                if (hit.isAlive()) hit.addEffect(BranchEffects.debuff(player,MobEffects.WEAKNESS,40,0));
            }
            for (int i = 0; i < 24; i++) {
                double a = (Math.PI * 2 * i) / 24.0;
                server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        pos.x + Math.cos(a) * r * 0.75,
                        pos.y + 0.3 + server.random.nextDouble() * 3.5,
                        pos.z + Math.sin(a) * r * 0.75,
                        1, 0, 0.22, 0, 0.08);
            }
            HereticVfxEntity.spawnCrimsonNova(server, pos.add(0, 0.3, 0), (float) r, 12);
        }
    }

    static final class NobleBloodItem extends FormItem {
        NobleBloodItem() {
            super(ID);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.noble_blood"));
            super.appendHoverText(stack, level, lines, flag);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            int before = charge(stack);
            var result = super.use(level, player, hand);
            if (!level.isClientSide && result.getResult().consumesAction() && charge(stack) > before) {
                HereticForest.playSound(player, "noble_blood_refill");
            }
            return result;
        }
    }

    static final class GhoulFamiliar extends FormSummon {
        private static final DustParticleOptions ROT_DUST =
                new DustParticleOptions(new Vector3f(0.45f, 0.56f, 0.36f), 1.0f);

        GhoulFamiliar(EntityType<? extends FormSummon> type, Level level) {
            super(type, level);
        }

        static AttributeSupplier attributes() {
            return createMobAttributes()
                    .add(Attributes.MAX_HEALTH, 28.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.34)
                    .add(Attributes.ATTACK_DAMAGE, 7.0)
                    .add(Attributes.FOLLOW_RANGE, 24.0)
                    .build();
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(1, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
            goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.15, 7.0f, 2.0f, false));
            goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.95));
            goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
            goalSelector.addGoal(6, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
                    e -> e != this && canAttack(e)));
        }

        @Override protected SoundEvent getAmbientSound() {
            return HereticForest.sound("ghoul_ambient");
        }

        @Override protected SoundEvent getHurtSound(DamageSource source) {
            return HereticForest.sound("heretic_hurt");
        }

        @Override protected SoundEvent getDeathSound() {
            return HereticForest.sound("heretic_death");
        }

        @Override public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit && level() instanceof ServerLevel server) {
                HereticForest.playSound(this, "ghoul_attack");
                server.sendParticles(ROT_DUST,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        8, 0.3, 0.3, 0.3, 0.03);
                server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        5, 0.25, 0.25, 0.25, 0.04);
            }
            return hit;
        }
    }
}
