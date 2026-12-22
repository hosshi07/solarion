package dev.solarion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

final class GuidingPetal extends Item {
    GuidingPetal() { super(new Properties()); }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("map.solarion.petal_hint"));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (player.isSpectator() || !player.isAlive()) return InteractionResultHolder.fail(stack);
        if (player instanceof ServerPlayer p) {
            if (Form.active(p)) return InteractionResultHolder.fail(stack);
            Navigation.usePetal(p);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
