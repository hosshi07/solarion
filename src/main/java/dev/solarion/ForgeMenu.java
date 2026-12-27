package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.*;
import static dev.solarion.ForgeGear.*;
import static dev.solarion.ForgingRules.DATA;

final class ForgeMenu extends AbstractContainerMenu {
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,Solarion.ID);
    static final RegistryObject<MenuType<ForgeMenu>> TYPE=MENUS.register("forge_upgrade",()->
            new MenuType<>((id,inv)->new ForgeMenu(id,inv,null),FeatureFlags.DEFAULT_FLAGS));
    final SimpleContainer input=new SimpleContainer(1);
    final Inventory inventory;
    private final BlockPos pos;
    static final int SMELT=0, RESET=1, UPGRADE=2, CHOOSE=3, MAKE=100;
    ForgeMenu(int id,Inventory inv,BlockPos pos){
        super(TYPE.get(),id);
        inventory=inv;
        this.pos=pos;
        addSlot(new Slot(input,0,45,36){
            @Override public boolean mayPlace(ItemStack s){return !profile(s).isEmpty();}
        });
        for(int row=0;row<3;row++)for(int i=0;i<9;i++)
            addSlot(new Slot(inv,9+row*9+i,17+18*i,102+18*row));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,17+18*i,160));
    }
    @Override public boolean stillValid(Player p){
        return pos==null || p==inventory.player && p.isAlive() && !p.isSpectator()
                && pos.closerToCenterThan(p.position(),8) && p.level().getBlockState(pos).is(VolcanoBlocks.BENCH.get())
                && p instanceof ServerPlayer sp && ForgeProgress.stage(Solarion.persisted(sp))==3;
    }
    @Override public void removed(Player p){
        super.removed(p);
        if(!p.level().isClientSide)clearContainer(p,input);
    }
    @Override public ItemStack quickMoveStack(Player p,int index){
        var slot=getSlot(index);
        var s=slot.getItem();
        var before=s.copy();
        if(s.isEmpty() || !(index==0?moveItemStackTo(s,1,37,true):moveItemStackTo(s,0,1,false)))return ItemStack.EMPTY;
        if(s.isEmpty())slot.set(ItemStack.EMPTY);
        slot.setChanged();
        slot.onTake(p,s);
        return before;
    }
    static List<String> choices(ItemStack s){
        return s.isEmpty()?List.copyOf(DATA.recipes().keySet()):DATA.profiles().getOrDefault(profile(s),List.of());
    }
    static boolean pending(ItemStack s){return selected(s).size()<DATA.sockets(rank(s));}
    private boolean pay(Item item,int cost){
        int available=0;
        for(var s:inventory.items)if(s.is(item))available+=s.getCount();
        if(available<cost){
            inventory.player.displayClientMessage(text("missing",item.getDescription(),cost-available),true);
            return false;
        }
        for(var s:inventory.items)if(s.is(item)){
            int n=Math.min(s.getCount(),cost);
            s.shrink(n);
            cost-=n;
            if(cost==0)break;
        }
        inventory.setChanged();
        return true;
    }
    @Override public boolean clickMenuButton(Player p,int action){
        if(!(p instanceof ServerPlayer sp) || p.containerMenu!=this || !stillValid(p) || !getCarried().isEmpty())return false;
        var s=input.getItem(0);
        var options=choices(s);
        int rank=rank(s);
        if(action==SMELT || action>=MAKE){
            if(action>=MAKE && (!s.isEmpty() || action-MAKE>=options.size()))return false;
            boolean smelt=action==SMELT;
            String id=smelt?"":options.get(action-MAKE);
            Item result=smelt?INGOT.get():GEAR.get(id).get();
            var out=new ItemStack(result);
            if(inventory.getFreeSlot()<0 && inventory.getSlotWithRemainingSpace(out)<0){
                p.displayClientMessage(text("full"),true);
                return false;
            }
            if(!pay(smelt?SHARD.get():INGOT.get(),smelt?DATA.shardsPerIngot():DATA.recipes().get(id)))return false;
            inventory.add(out);
        }else{
            if(options.isEmpty() || s.isEmpty() || s.getCount()!=1)return false;
            var tag=state(s);
            if(action==RESET){
                if(selected(s).isEmpty() || !pay(INGOT.get(),DATA.reset()))return false;
                tag.remove("traits");
            }else if(action==UPGRADE){
                if(pending(s) || rank>=DATA.costs().size() || !pay(INGOT.get(),DATA.costs().get(rank)))return false;
                tag.putInt("rank",rank+1);
            }else{
                if(!pending(s) || action<CHOOSE || action-CHOOSE>=options.size())return false;
                var list=new ListTag();
                for(String value:selected(s))list.add(StringTag.valueOf(value));
                list.add(StringTag.valueOf(options.get(action-CHOOSE)));
                tag.put("traits",list);
            }
            s.getOrCreateTag().put(ForgeProgress.KEY,tag);
            input.setChanged();
        }
        collect(sp);
        broadcastChanges();
        sp.playNotifySound(net.minecraft.sounds.SoundEvents.ANVIL_USE,net.minecraft.sounds.SoundSource.BLOCKS,.55f,1.15f);
        return true;
    }
}
