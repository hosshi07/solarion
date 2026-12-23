package dev.solarion;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.List;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class FlowerBox extends Item {
    FlowerBox() { super(new Properties().stacksTo(1)); }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("box.solarion.place",PetalRules.DATA.bloomTicks()/20));
        lines.add(Component.translatable("box.solarion.quick"));
    }

    // Intercept the main hand before food, blocks or tools act when the box is in the off hand.
    private static void quick(PlayerInteractEvent e) {
        var p=e.getEntity();
        if (p.isSpectator() || !p.isShiftKeyDown() || e.getHand()!=InteractionHand.MAIN_HAND) return;
        boolean main=p.getMainHandItem().is(Meadow.BOX.get());
        if (!main && !p.getOffhandItem().is(Meadow.BOX.get())) return;
        if (p instanceof ServerPlayer server && !Form.active(server))
            FlowerMenu.deposit(server,main ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        e.setCancellationResult(InteractionResult.sidedSuccess(p.level().isClientSide));
        e.setCanceled(true);
    }
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock e) { quick(e); }
    @SubscribeEvent public static void air(PlayerInteractEvent.RightClickItem e) { quick(e); }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        var level=ctx.getLevel();
        var pos=ctx.getClickedPos().relative(ctx.getClickedFace());
        Player player=ctx.getPlayer();
        if (player==null || player.isSpectator() || player.isShiftKeyDown() || !level.isInWorldBounds(pos)
                || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP))
            return InteractionResult.FAIL;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (Form.active(p) || !level.mayInteract(p,pos)) return InteractionResult.FAIL;
        var bloom=Meadow.STORAGE.get().create(level);
        if (bloom==null) return InteractionResult.FAIL;
        bloom.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        if (!bloom.inRange(p) || !level.noCollision(bloom) || !level.getWorldBorder().isWithinBounds(bloom.getBoundingBox()))
            return InteractionResult.FAIL;
        return bloom.place(p) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
}
