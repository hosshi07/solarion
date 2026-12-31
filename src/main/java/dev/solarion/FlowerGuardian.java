package dev.solarion;

import com.google.gson.Gson;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class FlowerGuardian extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> MOTION_ATTACK =
            SynchedEntityData.defineId(FlowerGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOTION_TICK =
            SynchedEntityData.defineId(FlowerGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOTION_WINDUP =
            SynchedEntityData.defineId(FlowerGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOTION_DURATION =
            SynchedEntityData.defineId(FlowerGuardian.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private int followThrough;
    record Settings(double health, float width, float height, double reach, int warning, int recovery, double vertical,
                    double rootRadius, float rootDamage, int rootTicks, double vineLength, double vineWidth, double knockback,
                    float vineDamage, double pollenRadius, float pollenDamage, int pollenTicks) {}
    static final Settings RULES;
    static {
        try (var in = FlowerGuardian.class.getResourceAsStream("/solarion-guardian.json")) {
            RULES = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Settings.class);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static boolean summon(ServerLevel server, net.minecraft.world.entity.player.Player player, net.minecraft.core.BlockPos pos) {
            var mob = Meadow.GUARDIAN.get().create(server);
            if (mob == null || server.getDifficulty() == Difficulty.PEACEFUL ||
                    !server.getBlockState(pos.below()).isFaceSturdy(server, pos.below(), net.minecraft.core.Direction.UP))
                return false;
            mob.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, player.getYRot() + 180, 0);
            if (!server.noCollision(mob) || !server.isUnobstructed(mob) ||
                    !server.getEntitiesOfClass(FlowerGuardian.class, mob.getBoundingBox().inflate(RULES.reach())).isEmpty()
                    || !server.addFreshEntity(mob)) return false;
            return true;
    }

    static final class Seed extends Item {
        Seed() { super(new Properties()); }

        @Override public InteractionResult useOn(UseOnContext context) {
            var level = context.getLevel();
            var player = context.getPlayer();
            if (player == null || player.isSpectator()) return InteractionResult.FAIL;
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            var pos = context.getClickedPos().above();
            if (!summon(server,player,pos)) return reject(player);
            if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
            return InteractionResult.CONSUME;
        }

        private InteractionResult reject(net.minecraft.world.entity.player.Player player) {
            player.displayClientMessage(Component.translatable("message.solarion.seed"), true);
            return InteractionResult.FAIL;
        }
    }

    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() { return Content.sound("guardian"); }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return Content.sound("briar");
    }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return Content.sound("guardian"); }

    boolean repeatLoot;
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PINK,
            BossEvent.BossBarOverlay.PROGRESS);
    private enum Attack { ROOTS, VINES, POLLEN }
    private Attack attack = Attack.ROOTS;
    private int rest = RULES.recovery(), winding;
    private Vec3 aim, direction;

    boolean tracking(ServerPlayer p) { return bar.getPlayers().contains(p); }
    java.util.UUID barId() { return bar.getId(); }
    boolean preparingAttack() { return winding > 0; }
    int motionAttack() { return entityData.get(MOTION_ATTACK); }
    int motionTick() { return entityData.get(MOTION_TICK); }
    int motionWindup() { return entityData.get(MOTION_WINDUP); }
    int motionDuration() { return entityData.get(MOTION_DURATION); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        int windup = Math.max(1, RULES.warning());
        int follow = Math.max(4, Math.min(RULES.recovery(), 18));
        entityData.define(MOTION_ATTACK, 0);
        entityData.define(MOTION_TICK, 0);
        entityData.define(MOTION_WINDUP, windup);
        entityData.define(MOTION_DURATION, windup + follow);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        FlowerGuardianMotion.register(this, controllers);
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    FlowerGuardian(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        // Keep the tracking set used by navigation without sending a second, vanilla bar.
        if(BossBars.theme(this)!=null) bar.setVisible(false);
        setPersistenceRequired();
    }

    static AttributeSupplier attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, RULES.health())
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, RULES.reach()).build();
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }
    @Override public boolean isPushable() { return false; }

    private boolean eligible(net.minecraft.world.entity.LivingEntity player) {
        if(DebugItems.hostile(this,player)) return distanceTo(player)<=RULES.reach() && hasLineOfSight(player);
        if(!(player instanceof ServerPlayer)) return false;
        return player.isAlive() && !((ServerPlayer)player).isCreative() && !player.isSpectator()
                && distanceTo(player) <= RULES.reach() && hasLineOfSight(player);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        // Display-only follow-through playback ticks down during recovery without altering AI timing.
        if (isDeadOrDying()) {
            followThrough = 0;
            entityData.set(MOTION_ATTACK, 0);
            entityData.set(MOTION_TICK, 0);
        } else if (followThrough > 0) {
            if (--followThrough <= 0) {
                entityData.set(MOTION_ATTACK, 0);
                entityData.set(MOTION_TICK, 0);
            } else {
                entityData.set(MOTION_TICK, Math.min(entityData.get(MOTION_DURATION), entityData.get(MOTION_TICK) + 1));
            }
        }
        var world = (ServerLevel) level();
        if (rest > 0) { rest--; return; }
        var candidates=java.util.stream.Stream.concat(DebugItems.opponents(this).stream(),world.players().stream())
                .distinct().filter(this::eligible).toList();
        if (winding == 0) {
            var target = candidates.stream()
                    .min(java.util.Comparator.comparingDouble(p -> distanceToSqr(p))).orElse(null);
            if (target == null) return;
            aim = target.position();
            direction = aim.subtract(position()).multiply(1, 0, 1).normalize();
            if (direction.lengthSqr() == 0) direction = new Vec3(0, 0, 1);
            winding = RULES.warning();
            int windup = Math.max(1, RULES.warning());
            int follow = Math.max(4, Math.min(RULES.recovery(), 18));
            followThrough = 0;
            entityData.set(MOTION_WINDUP, windup);
            entityData.set(MOTION_DURATION, windup + follow);
            entityData.set(MOTION_ATTACK, attack.ordinal() + 1);
            entityData.set(MOTION_TICK, 0);
            Content.play(this,"pulse");
            for (var p : world.players()) if (eligible(p))
                p.displayClientMessage(Component.translatable("message.solarion." +
                        attack.name().toLowerCase(java.util.Locale.ROOT)), true);
        }
        getLookControl().setLookAt(aim.x, aim.y, aim.z);
        if (winding % 5 == 0) outline(world);
        int nextWind = --winding;
        entityData.set(MOTION_TICK, Math.max(0, entityData.get(MOTION_WINDUP) - nextWind));
        if (nextWind > 0) return;
        followThrough = Math.max(4, entityData.get(MOTION_DURATION) - entityData.get(MOTION_WINDUP));
        for (var p : candidates) {
            var delta = p.position().subtract(attack == Attack.ROOTS ? aim : position());
            if (Math.abs(delta.y) > RULES.vertical()) continue;
            double forward = delta.dot(direction);
            double side = delta.x * direction.z - delta.z * direction.x;
            switch (attack) {
                case ROOTS -> {
                    if (delta.horizontalDistance() <= RULES.rootRadius() &&
                            p.hurt(damageSources().mobAttack(this), RULES.rootDamage()))
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RULES.rootTicks()));
                }
                case VINES -> {
                    if (forward >= 0 && forward <= RULES.vineLength() && Math.abs(side) <= RULES.vineWidth()
                            && p.hurt(damageSources().mobAttack(this), RULES.vineDamage()))
                        p.knockback(RULES.knockback(), -direction.x, -direction.z);
                }
                case POLLEN -> {
                    if (delta.horizontalDistance() <= RULES.pollenRadius() &&
                            p.hurt(damageSources().indirectMagic(this, this), RULES.pollenDamage()))
                        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, RULES.pollenTicks()));
                }
            }
        }
        Content.play(this,attack.name().toLowerCase(java.util.Locale.ROOT));
        impact(world);
        attack = Attack.values()[(attack.ordinal() + 1) % Attack.values().length];
        rest = RULES.recovery();
    }

    private void impact(ServerLevel world) {
        outline(world);
        var green = new DustParticleOptions(new Vector3f(.21f, .64f, .12f), 2);
        switch (attack) {
            case ROOTS -> {
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    for (int j = 0; j < 7; j++) {
                        double radius = RULES.rootRadius() * (1 - j / 9.0);
                        world.sendParticles(green, aim.x + radius * Math.cos(angle), aim.y + j * .32,
                                aim.z + radius * Math.sin(angle), 2, .06, .08, .06, 0);
                    }
                }
            }
            case VINES -> {
                for (int i = 0; i < 48; i++) {
                    double side = Math.sin(i * .35) * RULES.vineWidth();
                    var point = position().add(direction.scale(i * RULES.vineLength() / 48));
                    world.sendParticles(green, point.x + direction.z * side, point.y + .9,
                            point.z - direction.x * side, 3, .1, .1, .1, 0);
                }
            }
            case POLLEN -> world.sendParticles(ParticleTypes.FALLING_NECTAR, getX(), getY() + 2, getZ(),
                    220, RULES.pollenRadius() / 2, 1, RULES.pollenRadius() / 2, 0);
        }
    }

    // Draw the same locked area during wind-up and on impact. No block changes.
    private void outline(ServerLevel world) {
        var color = switch (attack) {
            case ROOTS -> new Vector3f(.35f, 1, .15f);
            case VINES -> new Vector3f(1, .18f, .48f);
            case POLLEN -> new Vector3f(1, .85f, .15f);
        };
        var dust = new DustParticleOptions(color, 1.6f);
        for (int i = 0; i < 48; i++) {
            Vec3 point;
            if (attack == Attack.VINES) {
                double side = (i % 2 == 0 ? 1 : -1) * RULES.vineWidth();
                point = position().add(direction.scale((i / 2) * RULES.vineLength() / 23))
                        .add(direction.z * side, 0, -direction.x * side);
            } else {
                double angle = i * Math.PI / 24;
                double radius = attack == Attack.ROOTS ? RULES.rootRadius() : RULES.pollenRadius();
                point = (attack == Attack.ROOTS ? aim : position()).add(Math.cos(angle)*radius, 0, Math.sin(angle)*radius);
            }
            if (winding > 0) world.sendParticles(dust, point.x, point.y + .3, point.z, 1, 0, 0, 0, 0);
            else world.sendParticles(attack == Attack.POLLEN ? ParticleTypes.FALLING_NECTAR : ParticleTypes.HAPPY_VILLAGER,
                    point.x, point.y + 1, point.z, 4, .2, .8, .2, .04);
        }
    }
}
