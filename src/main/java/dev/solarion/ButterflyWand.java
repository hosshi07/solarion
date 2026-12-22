package dev.solarion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import static dev.solarion.MagicConfig.*;

final class ButterflyWand extends Item {
    ButterflyWand() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer server) || !player.isAlive() || player.isSpectator()
                || !stack.is(this)) return InteractionResultHolder.fail(stack);
        var state = MagicState.get(server);
        var ability = state.selected();
        long now = level.getGameTime();
        if (!state.guided()) return reject(server, stack, "guide");
        if (state.coolingDown(now)) return reject(server, stack, "cooldown");
        var price = MagicState.price(server,ability.cost());
        if (state.mana() < price.cost()) return reject(server, stack, "mana");
        if (ability == Ability.POLLEN_HEAL && player.getHealth() >= player.getMaxHealth())
            return reject(server, stack, "healthy");

        price.apply(server);
        Solarion.persisted(server).putBoolean("solarion_swift_"+ability,true);
        state.spend(now, price.cost(), MagicState.delay(ability.cooldown(),Solarion.get(server))).commit(server);
        Content.play(server,ability==Ability.LIGHT_ARROW ? "arrow" : "heal");
        switch (ability) {
            case LIGHT_ARROW -> shoot(server, hand);
            case POLLEN_HEAL -> {
                player.heal(HEAL.get().floatValue());
                server.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1,
                        player.getZ(), 18, .45, .55, .45, .02);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    private static InteractionResultHolder<ItemStack> reject(ServerPlayer player, ItemStack stack, String key) {
        player.displayClientMessage(Component.translatable("message.solarion." + key), true);
        return InteractionResultHolder.fail(stack);
    }

    private static void shoot(ServerPlayer player, InteractionHand hand) {
        var level = player.serverLevel();
        var start = player.getEyePosition();
        // Stop at the first solid block before looking for a target on this segment.
        var end = player.pick(RANGE.get(), 1, false).getLocation();
        var bounds = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1);
        var hit = ProjectileUtil.getEntityHitResult(player, start, end, bounds,
                entity -> entity instanceof LivingEntity && entity.isAlive() && entity.isPickable()
                        && !entity.isSpectator() && (!(entity instanceof Player other) || player.canHarmPlayer(other)),
                start.distanceToSqr(end));
        if (hit != null) {
            end = hit.getLocation();
            var target = (LivingEntity) hit.getEntity();
            double factor = Encounters.factor(target, PlayerData.Affinity.ORDER);
            if (factor > 0) target.hurt(player.damageSources().indirectMagic(player, player), (float) (DAMAGE.get() * factor * Passives.power(player)));
        }
        // Only the trail is offset toward the wand. Aim and collision use the eye ray.
        boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        var side = Vec3.directionFromRotation(0, player.getYRot() + (right ? 90 : -90));
        var origin = start.add(side.scale(.38)).add(0, -.25, 0);
        Vec3 ray = end.subtract(origin);
        int count = (int) Math.ceil(ray.length() * 3);
        // Keep the first particles away from the camera.
        for (int i = 4; i <= count; i++) {
            var p = origin.add(ray.scale((double) i / count));
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }
}
