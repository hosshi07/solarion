package dev.solarion;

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
        var data = Solarion.get(server);
        var affinity = ability.affinity();
        var price = AffinityScaling.price(server, affinity, ForgeGear.reduce(stack,"mana_cost",ability.cost()));
        if (state.mana() < price.cost()) return reject(server, stack, "mana");
        var allies=ability==Ability.POLLEN_HEAL ? pollenAllies(server,data,stack) : java.util.List.<LivingEntity>of();
        if (ability == Ability.POLLEN_HEAL && !player.isHurt() && allies.isEmpty() && !Growth.Node.ORDER3.active(data))
            return reject(server, stack, "healthy");

        price.apply(server);
        Solarion.persisted(server).putBoolean("solarion_swift_"+ability,true);
        state.spend(now, price.cost(), AffinityScaling.cooldownWithPassives(data, affinity, ForgeGear.reduce(stack,"cooldown",ability.cooldown()))).commit(server);
        Content.play(server,ability==Ability.LIGHT_ARROW ? "wand_release" : "pollen_bloom");
        switch (ability) {
            case LIGHT_ARROW -> shoot(server, hand);
            case POLLEN_HEAL -> {
                float amount=(float)(HEAL.get()*ForgeGear.power(stack)*AffinityScaling.power(data, affinity)*BranchEffects.healing(data));
                BranchRuntime.heal(server,server,amount);
                for(var ally:allies) BranchRuntime.heal(server,ally,amount);
                HereticVfxEntity.pollen(server.serverLevel(),player);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    private static java.util.List<LivingEntity> pollenAllies(ServerPlayer p,PlayerData data,ItemStack stack){
        if(!Growth.Node.ORDER2.active(data)) return java.util.List.of();
        double radius=(1+ForgeGear.bonus(stack,"range"))*BranchEffects.support(data,BranchRules.DATA.pollenRadius())*BranchEffects.reach(data,PlayerData.Affinity.NATURE);
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
                e->e!=p && e.isAlive() && !e.isSpectator() && (e.getHealth()<e.getMaxHealth() || Growth.Node.ORDER3.active(data)) && p.distanceToSqr(e)<=radius*radius
                        && BranchRuntime.ally(p,e) && p.hasLineOfSight(e));
    }

    private static InteractionResultHolder<ItemStack> reject(ServerPlayer player, ItemStack stack, String key) {
        player.displayClientMessage(Component.translatable("message.solarion." + key), true);
        return InteractionResultHolder.fail(stack);
    }

    private static void shoot(ServerPlayer player, InteractionHand hand) {
        var level = player.serverLevel();
        var data = Solarion.get(player);
        var start = player.getEyePosition();
        // Stop at the first solid block before looking for a target on this segment.
        var block = player.pick(RANGE.get() * (1+ForgeGear.bonus(player.getItemInHand(hand),"range")) * AffinityScaling.range(data, PlayerData.Affinity.ORDER), 1, false);
        var end = block.getLocation();
        var bounds = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1);
        var hit = ProjectileUtil.getEntityHitResult(player, start, end, bounds,
                entity -> entity instanceof LivingEntity && entity.isAlive() && entity.isPickable()
                        && !entity.isSpectator() && (!(entity instanceof Player other) || DebugItems.hostile(player,other) || player.canHarmPlayer(other)),
                start.distanceToSqr(end));
        if (hit != null) {
            end = hit.getLocation();
            var target = (LivingEntity) hit.getEntity();
            float dmg = AffinityScaling.damage(player, target, PlayerData.Affinity.ORDER, DAMAGE.get()*ForgeGear.power(player.getItemInHand(hand)));
            if (dmg > 0) target.hurt(player.damageSources().indirectMagic(player, player), dmg);
        }
        // Only the trail is offset toward the wand. Aim and collision use the eye ray.
        boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        var side = Vec3.directionFromRotation(0, player.getYRot() + (right ? 90 : -90));
        var origin = start.add(side.scale(.38)).add(0, -.25, 0);
        boolean impact = hit != null || block.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
        HereticVfxEntity.lightArrow(level,origin,end,impact);
    }
}
