package dev.solarion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

final class SkillCrystal extends Item {
    SkillCrystal() { super(new Properties()); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!stack.is(this) || stack.isEmpty() || !player.isAlive() || player.isSpectator())
            return InteractionResultHolder.fail(stack);
        if (player instanceof ServerPlayer server) {
            boolean large = stack.is(Meadow.LARGE.get());
            int amount = large ? Encounters.largePoints() : Encounters.crystalPoints();
            if (Solarion.get(server).points() > Integer.MAX_VALUE - amount) return InteractionResultHolder.fail(stack);
            Solarion.update(server, data -> data.addPoints(amount));
            stack.shrink(1);
            player.displayClientMessage(Component.translatable(large ? "message.solarion.large" : "message.solarion.crystal", amount), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
