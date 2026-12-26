package dev.solarion;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class WhiteBoxMenu extends AbstractContainerMenu {
    static final int ROWS = 2;
    static final int COLS = 9;
    static final int SIZE = ROWS * COLS;
    static final String KEY = "solarion_white_box_storage";

    private final WhiteBoxEntity box;
    private final SimpleContainer items;
    private final ServerPlayer owner;

    private static SimpleContainer load(ServerPlayer p) {
        var slots = new SimpleContainer(SIZE);
        if (p == null) return slots;
        var list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(Solarion.persisted(p).getCompound(KEY), list);
        for (int i = 0; i < SIZE; i++) slots.setItem(i, list.get(i));
        slots.addListener(container -> save(p, container));
        return slots;
    }

    private static void save(ServerPlayer p, Container items) {
        var list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        for (int i = 0; i < SIZE; i++) list.set(i, items.getItem(i));
        Solarion.persisted(p).put(KEY, ContainerHelper.saveAllItems(new CompoundTag(), list));
    }

    static void deposit(ServerPlayer p, InteractionHand hand) {
        var stack = p.getItemInHand(hand);
        if (stack.isEmpty() || stack.is(WhiteBox.ITEM.get()) || p.containerMenu != p.inventoryMenu) return;
        var name = stack.getHoverName().copy();
        var slots = load(p);
        boolean movedAny = false;
        // First merge into matching non-full stacks
        for (int i = 0; i < SIZE && !stack.isEmpty(); i++) {
            var existing = slots.getItem(i);
            if (existing.isEmpty() || !ItemStack.isSameItemSameTags(existing, stack)) continue;
            int room = existing.getMaxStackSize() - existing.getCount();
            if (room <= 0) continue;
            int take = Math.min(room, stack.getCount());
            existing.grow(take);
            stack.shrink(take);
            movedAny = true;
        }
        // Then fill empty slots
        for (int i = 0; i < SIZE && !stack.isEmpty(); i++) {
            if (!slots.getItem(i).isEmpty()) continue;
            slots.setItem(i, stack.copy());
            stack.setCount(0);
            movedAny = true;
        }
        if (movedAny) {
            save(p, slots);
            p.setItemInHand(hand, stack.isEmpty() ? ItemStack.EMPTY : stack);
            p.displayClientMessage(Component.translatable("message.solarion.white_box_stored", name), true);
        } else {
            p.displayClientMessage(Component.translatable("message.solarion.white_box_full"), true);
        }
    }

    WhiteBoxMenu(int id, Inventory inventory, WhiteBoxEntity box) {
        super(WhiteBox.MENU.get(), id);
        this.box = box;
        this.owner = inventory.player instanceof ServerPlayer p ? p : null;
        this.items = load(owner);
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                addSlot(new Slot(items, col + row * COLS, 8 + col * 18, 25 + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 81 + row * 18));
            }
        }
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(inventory, i, 8 + i * 18, 139));
        }
    }

    @Override public boolean stillValid(Player player) {
        return box == null ? player.level().isClientSide : owner == player && box.valid(player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        if (index < SIZE ? !moveItemStackTo(stack, SIZE, slots.size(), true)
                : !moveItemStackTo(stack, 0, SIZE, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override public void removed(Player player) {
        if (owner != null) save(owner, items);
        super.removed(player);
    }
}
