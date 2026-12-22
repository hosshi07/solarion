package dev.solarion;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class FlowerMenu extends AbstractContainerMenu {
    static final int SIZE=6;
    private static final String KEY="solarion_flower_storage";
    private static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,Solarion.ID);
    static final RegistryObject<MenuType<FlowerMenu>> TYPE=MENUS.register("flower_box",()->
            new MenuType<>((id,inv)->new FlowerMenu(id,inv,null),FeatureFlags.DEFAULT_FLAGS));
    static void register(IEventBus bus) { MENUS.register(bus); }

    private final StorageBloom flower;
    private final SimpleContainer items;
    private final ServerPlayer owner;

    private static SimpleContainer load(ServerPlayer p) {
        var slots=new SimpleContainer(SIZE);
        if (p==null) return slots;
        var list=NonNullList.withSize(SIZE,ItemStack.EMPTY);
        ContainerHelper.loadAllItems(Solarion.persisted(p).getCompound(KEY),list);
        for (int i=0;i<SIZE;i++) slots.setItem(i,list.get(i));
        slots.addListener(container->save(p,container));
        return slots;
    }

    private static void save(ServerPlayer p,Container items) {
        var list=NonNullList.withSize(SIZE,ItemStack.EMPTY);
        for (int i=0;i<SIZE;i++) list.set(i,items.getItem(i));
        Solarion.persisted(p).put(KEY,ContainerHelper.saveAllItems(new CompoundTag(),list));
    }

    static void deposit(ServerPlayer p,InteractionHand hand) {
        var stack=p.getItemInHand(hand);
        if (stack.isEmpty() || stack.is(Meadow.BOX.get()) || p.containerMenu!=p.inventoryMenu) return;
        var slots=load(p);
        for (int i=0;i<SIZE;i++) {
            if (!slots.getItem(i).isEmpty()) continue;
            slots.setItem(i,stack.copy());
            p.setItemInHand(hand,ItemStack.EMPTY);
            p.displayClientMessage(Component.translatable("message.solarion.stored",stack.getHoverName()),true);
            return;
        }
        p.displayClientMessage(Component.translatable("message.solarion.storage_full"),true);
    }

    FlowerMenu(int id,Inventory inventory,StorageBloom flower) {
        super(TYPE.get(),id);
        this.flower=flower;
        owner=inventory.player instanceof ServerPlayer p?p:null;
        items=load(owner);
        for (int i=0;i<SIZE;i++) addSlot(new Slot(items,i,26+i*22,25));
        for (int row=0;row<3;row++) for (int col=0;col<9;col++)
            addSlot(new Slot(inventory,col+row*9+9,8+col*18,66+row*18));
        for (int i=0;i<9;i++) addSlot(new Slot(inventory,i,8+i*18,124));
    }

    @Override public boolean stillValid(Player player) {
        return flower==null ? player.level().isClientSide : owner==player && flower.valid(player);
    }

    @Override public ItemStack quickMoveStack(Player player,int index) {
        if (!stillValid(player) || index<0 || index>=slots.size()) return ItemStack.EMPTY;
        var slot=slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack=slot.getItem();
        var original=stack.copy();
        if (index<SIZE ? !moveItemStackTo(stack,SIZE,slots.size(),true) : !moveItemStackTo(stack,0,SIZE,false))
            return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player,stack);
        return original;
    }

    @Override public void removed(Player player) {
        if (owner!=null) save(owner,items);
        super.removed(player);
    }
}
