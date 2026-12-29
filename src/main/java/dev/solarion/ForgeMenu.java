package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
    private static final String HELD="solarion_upgrade_input";
    final SimpleContainer input=new SimpleContainer(1);
    final Inventory inventory;
    private final BlockPos pos;
    static final int INPUT_X=21, INPUT_Y=46, BAG_X=13, BAG_Y=147, HOTBAR_Y=205;
    static final int TAB_UPGRADE=126, TAB_CRAFT=127;
    boolean crafting;
    static final int SMELT=0, RESET=1, UPGRADE=2, CHOOSE=3, MAKE=100;
    ForgeMenu(int id,Inventory inv,BlockPos pos){
        super(TYPE.get(),id);
        inventory=inv;
        this.pos=pos;
        // Vanilla may save the player before closing their menu on shutdown. Mirror the
        // private slot in the same player save as the inventory, never in the shared block.
        if(inv.player instanceof ServerPlayer sp)input.addListener(container->{
            var root=Solarion.persisted(sp);
            var stack=container.getItem(0);
            if(stack.isEmpty())root.remove(HELD);
            else root.put(HELD,stack.save(new net.minecraft.nbt.CompoundTag()));
        });
        addSlot(new Slot(input,0,INPUT_X,INPUT_Y){
            @Override public boolean isActive(){return !crafting;}
            @Override public boolean mayPlace(ItemStack s){return !crafting && !EquipmentUpgrades.track(s).isEmpty();}
        });
        for(int row=0;row<3;row++)for(int i=0;i<9;i++)
            addSlot(new Slot(inv,9+row*9+i,BAG_X+18*i,BAG_Y+18*row));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,BAG_X+18*i,HOTBAR_Y));
    }
    @Override public boolean stillValid(Player p){
        return pos==null || p==inventory.player && p.isAlive() && !p.isSpectator()
                && pos.closerToCenterThan(p.position(),8) && p.level().getBlockState(pos).is(VolcanoBlocks.BENCH.get())
                && p instanceof ServerPlayer sp && EquipmentUpgrades.accessible(sp);
    }
    static boolean recover(ServerPlayer p){
        var root=Solarion.persisted(p);
        if(!root.contains(HELD))return true;
        if(p.containerMenu instanceof ForgeMenu)return false;
        var stack=ItemStack.of(root.getCompound(HELD));
        int slot=p.getInventory().getFreeSlot();
        if(stack.isEmpty() || slot<0){
            p.displayClientMessage(text("full"),true);
            return false;
        }
        p.getInventory().setItem(slot,stack);
        root.remove(HELD);
        p.getInventory().setChanged();
        return true;
    }
    @Override public void removed(Player p){
        super.removed(p);
        if(!(p instanceof ServerPlayer sp))return;
        if(sp.hasDisconnected() && sp.isAlive()){
            // Saved mirror owns this stack until login. Never also drop it at logout.
            input.removeItemNoUpdate(0);
            return;
        }
        Solarion.persisted(sp).remove(HELD);
        clearContainer(p,input);
    }
    @Override public ItemStack quickMoveStack(Player p,int index){
        var slot=getSlot(index);
        var s=slot.getItem();
        var before=s.copy();
        if(s.isEmpty() || !slot.isActive())return ItemStack.EMPTY;
        boolean moved=crafting?(index<28?moveItemStackTo(s,28,37,false):moveItemStackTo(s,1,28,false))
                :(index==0?moveItemStackTo(s,1,37,true):moveItemStackTo(s,0,1,false));
        if(!moved)return ItemStack.EMPTY;
        if(s.isEmpty())slot.set(ItemStack.EMPTY);
        slot.setChanged();
        slot.onTake(p,s);
        return before;
    }
    static final List<String> RECIPES=List.copyOf(DATA.recipes().keySet());
    record Cost(Item item,int required,int available){}
    List<Cost> costs(UpgradeRules.Plan plan){
        var result=new ArrayList<Cost>();
        for(var entry:plan.materials().entrySet()){
            var key=net.minecraft.resources.ResourceLocation.tryParse(entry.getKey());
            Item item=ForgeRegistries.ITEMS.getValue(key);
            if(item==null || item==Items.AIR)return List.of();
            int count=0;
            for(var stack:inventory.items)if(stack.is(item))count+=stack.getCount();
            result.add(new Cost(item,entry.getValue(),count));
        }
        return result;
    }
    Component reason(UpgradeRules.Plan plan,int choice){
        if(plan.error()!=null)return text(plan.error());
        if(!plan.allowed(choice))return text("choose_first");
        var costs=costs(plan);
        if(costs.size()!=plan.materials().size())return text("changed");
        for(var cost:costs)if(cost.available<cost.required)
            return text("missing",cost.item.getDescription(),cost.required-cost.available);
        return null;
    }
    private boolean upgrade(ItemStack s,int choice){
        var plan=EquipmentUpgrades.plan(s);
        var reason=reason(plan,choice);
        if(reason!=null){
            inventory.player.displayClientMessage(reason,true);
            return false;
        }
        var result=s.copy();
        result.getOrCreateTag().put(UpgradeRules.KEY,UpgradeRules.apply(EquipmentUpgrades.state(s),plan,choice));
        // Stage every debit before changing any slot. All writes run in the same server packet.
        var changes=new LinkedHashMap<Integer,ItemStack>();
        for(var cost:costs(plan)){
            int remaining=cost.required;
            for(int i=0;i<inventory.items.size() && remaining>0;i++){
                var stack=changes.getOrDefault(i,inventory.items.get(i));
                if(stack.isEmpty() || !stack.is(cost.item))continue;
                int used=Math.min(stack.getCount(),remaining);
                var rest=stack.copy();
                rest.shrink(used);
                changes.put(i,rest.isEmpty()?ItemStack.EMPTY:rest);
                remaining-=used;
            }
            if(remaining>0)return false;
        }
        changes.forEach(inventory.items::set);
        input.setItem(0,result);
        inventory.setChanged();
        return true;
    }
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
        if(action==TAB_UPGRADE || action==TAB_CRAFT){
            crafting=action==TAB_CRAFT;
            return true;
        }
        var s=input.getItem(0);
        if(action==SMELT || action>=MAKE){
            if(action>=MAKE && (!crafting || action-MAKE>=RECIPES.size()))return false;
            boolean smelt=action==SMELT;
            String id=smelt?"":RECIPES.get(action-MAKE);
            Item result=smelt?INGOT.get():GEAR.get(id).get();
            var out=new ItemStack(result);
            if(inventory.getFreeSlot()<0 && inventory.getSlotWithRemainingSpace(out)<0){
                p.displayClientMessage(text("full"),true);
                return false;
            }
            int ingotCost=smelt?DATA.shardsPerIngot():DATA.recipes().get(id);
            boolean needCore=!smelt && DATA.requiresCore(id);
            if(needCore){
                Item coreItem=TROPHIES.get(2).get();
                int ingots=0,cores=0;
                for(var stack:inventory.items){
                    if(stack.is(INGOT.get()))ingots+=stack.getCount();
                    if(stack.is(coreItem))cores+=stack.getCount();
                }
                if(ingots<ingotCost){
                    inventory.player.displayClientMessage(text("missing",INGOT.get().getDescription(),ingotCost-ingots),true);
                    return false;
                }
                if(cores<1){
                    inventory.player.displayClientMessage(text("missing",coreItem.getDescription(),1),true);
                    return false;
                }
                pay(INGOT.get(),ingotCost);
                pay(coreItem,1);
            }else if(!pay(smelt?SHARD.get():INGOT.get(),ingotCost))return false;
            inventory.add(out);
        }else{
            if(crafting || s.isEmpty() || s.getCount()!=1 || EquipmentUpgrades.track(s).isEmpty())return false;
            if(action==RESET){
                if(selected(s).isEmpty() || !pay(INGOT.get(),DATA.reset()))return false;
                EquipmentUpgrades.state(s).remove("traits");
                input.setChanged();
            }else if(action<UPGRADE || !upgrade(s,action==UPGRADE?-1:action-CHOOSE))return false;
        }
        collect(sp);
        broadcastChanges();
        sp.playNotifySound(net.minecraft.sounds.SoundEvents.ANVIL_USE,net.minecraft.sounds.SoundSource.BLOCKS,.55f,1.15f);
        return true;
    }
}
