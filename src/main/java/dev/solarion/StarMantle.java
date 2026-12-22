package dev.solarion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

import static dev.solarion.FormConfig.*;

final class StarMantle extends Item {
    private static final String KEY = "SolarionCharge";

    StarMantle() {
        super(new Properties().stacksTo(1));
    }

    static int charge(ItemStack stack) {
        return stack.hasTag() ? Math.max(0, Math.min(CAPACITY.get(), stack.getTag().getInt(KEY))) : 0;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        if (!(owner instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || (HELD.get() && !selected) || player.tickCount % INTERVAL.get() != 0 || Form.active(player)) return;
        int current = charge(stack);
        if (current < CAPACITY.get()) stack.getOrCreateTag().putInt(KEY,
                (int) Math.min(CAPACITY.get(), (long) current + Passives.increased(stack.getOrCreateTag(),
                        "SolarionCarry",CHARGE.get(),Growth.Node.CHARGE.value(Solarion.get(player)))));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * charge(stack) / CAPACITY.get()); }
    @Override public int getBarColor(ItemStack stack) { return charge(stack) >= cost() ? 0xffd879 : 0x65ebcf; }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("form.solarion.charge", charge(stack), CAPACITY.get(), cost()));
        lines.add(Component.translatable(HELD.get() ? "form.solarion.held" : "form.solarion.carried"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer server) || !player.isAlive() || player.isSpectator()
                || Form.active(server) || !stack.is(this)) return InteractionResultHolder.fail(stack);
        int remaining = charge(stack) - cost();
        if (remaining < 0) {
            player.displayClientMessage(Component.translatable("form.solarion.charge", charge(stack), CAPACITY.get(), cost()), true);
            return InteractionResultHolder.fail(stack);
        }
        stack.getOrCreateTag().putInt(KEY, remaining);
        Form.start(server);
        return InteractionResultHolder.consume(stack);
    }
}
