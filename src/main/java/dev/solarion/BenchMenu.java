package dev.solarion;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class BenchMenu extends AbstractContainerMenu {
    final ContainerData data;
    private final MagicBench.Station bench;
    // Keep the inventory indices stable for existing stations, quick moves and network sync.
    static final int[] X={31,68,109,150};
    static final int[] Y={38,26,62,26};

    BenchMenu(int id,Inventory inventory){this(id,inventory,null);}
    BenchMenu(int id,Inventory inventory,MagicBench.Station station){
        super(MagicBench.MENU.get(),id);
        bench=station;
        var items=station==null?new SimpleContainer(4):station.items;
        data=station==null?new SimpleContainerData(5):new ContainerData(){
            public int getCount(){return 5;}
            public void set(int index,int value){}
            public int get(int index){
                return switch(index){
                    case 0->station.fuel;
                    case 1->MagicBench.RULES.capacity();
                    case 2->station.progress;
                    case 3->station.duration;
                    default->station.status.ordinal();
                };
            }
        };
        addDataSlots(data);
        for(int i=0;i<4;i++){
            final int index=i;
            addSlot(new Slot(items,i,X[i],Y[i]){
                @Override public boolean mayPlace(ItemStack stack){
                    return MagicBench.RULES.accepts(index,MagicBench.id(stack),
                            MagicBench.id(items.getItem(1)),MagicBench.id(items.getItem(2)));
                }
            });
        }
        for(int row=0;row<3;row++) for(int col=0;col<9;col++)
            addSlot(new Slot(inventory,9+row*9+col,17+col*18,102+row*18));
        for(int i=0;i<9;i++) addSlot(new Slot(inventory,i,17+i*18,160));
    }

    @Override public boolean stillValid(Player player){
        return bench==null || !bench.isRemoved() && player.level()==bench.getLevel()
                && player.level().getBlockEntity(bench.getBlockPos())==bench
                && player.distanceToSqr(bench.getBlockPos().getCenter())<=64;
    }

    @Override public ItemStack quickMoveStack(Player player,int index){
        if(!stillValid(player) || index<0 || index>=slots.size()) return ItemStack.EMPTY;
        var slot=getSlot(index);
        var stack=slot.getItem();
        if(stack.isEmpty()) return ItemStack.EMPTY;
        var copy=stack.copy();
        if(index<4){
            if(!moveItemStackTo(stack,4,40,true)) return ItemStack.EMPTY;
        }else{
            int dst=MagicBench.RULES.destination(MagicBench.id(stack),
                    MagicBench.id(getSlot(1).getItem()),MagicBench.id(getSlot(2).getItem()));
            if(dst<0 || !getSlot(dst).mayPlace(stack) || !moveItemStackTo(stack,dst,dst+1,false)) return ItemStack.EMPTY;
        }
        if(stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player,stack);
        return copy;
    }
}
