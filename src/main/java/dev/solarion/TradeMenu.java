package dev.solarion;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.*;
import static dev.solarion.TradeCatalog.DATA;

/** Rows keep their indices for the lifetime of this session, even after selling out. */
final class TradeMenu extends AbstractContainerMenu {
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,Solarion.ID);
    static final RegistryObject<MenuType<TradeMenu>> TYPE=MENUS.register("trade",()->IForgeMenuType.create(TradeMenu::new));
    record Price(int buy,int sell){}
    final String merchant;
    final List<Price> prices;
    final Inventory inventory;
    private final List<TradeCatalog.Offer> rows;
    private final ContainerData remaining;

    private TradeMenu(int id,Inventory inv,FriendlyByteBuf data){
        this(id,inv,data.readUtf(),data.readList(b->new Price(b.readVarInt(),b.readVarInt())),List.of());
    }
    private TradeMenu(int id,Inventory inv,String merchant,List<Price> prices,List<TradeCatalog.Offer> rows){
        super(TYPE.get(),id);
        this.inventory=inv;
        this.merchant=merchant;
        this.prices=prices;
        this.rows=rows;
        remaining=new SimpleContainerData(prices.size());
        addDataSlots(remaining);
        var display=new SimpleContainer(prices.size());
        for(int i=0;i<prices.size();i++){
            if(inv.player instanceof ServerPlayer p){
                display.setItem(i,rows.get(i).stack());
                updateStock(p,i);
            }
            hidden(display,i);
        }
        // Keep inventory slots synchronized, without exposing a second movable inventory.
        for(int i=0;i<inv.items.size();i++)hidden(inv,i);
    }
    private void hidden(Container container,int index){
        addSlot(new Slot(container,index,-1000,-1000){
            @Override public boolean isActive(){return false;}
            @Override public boolean mayPickup(Player p){return false;}
            @Override public boolean mayPlace(ItemStack s){return false;}
        });
    }
    ItemStack goods(int i){return getSlot(i).getItem();}
    int stock(int i){return remaining.get(i);}
    private void updateStock(ServerPlayer p,int i){
        var o=rows.get(i);
        int left=o.stock()<0?-1:o.stock()-TradeCatalog.state(p).getCompound("used").getInt(o.id());
        remaining.set(i,DATA.available(p,o)?Math.min(Short.MAX_VALUE,left):0);
    }
    private static boolean near(ServerPlayer p,String id){
        if(p.level().dimension()!=Level.OVERWORLD || !p.isAlive() || p.isSpectator())return false;
        var pos=TradeTown.position(p.serverLevel(),id);
        return pos!=null && pos.closerToCenterThan(p.position(),DATA.reach());
    }
    static boolean open(ServerPlayer p,String id){
        if(!near(p,id) || DATA.merchants().stream().noneMatch(m->m.id().equals(id)))return false;
        var rows=DATA.offers().stream().filter(o->o.merchant().equals(id) && DATA.available(p,o) && !o.stack().isEmpty()).toList();
        var prices=rows.stream().map(o->new Price(o.price(),o.buyback())).toList();
        NetworkHooks.openScreen(p,new SimpleMenuProvider((n,inv,user)->new TradeMenu(n,inv,id,prices,rows),
                Component.translatable("trade.solarion."+id)),buf->{
            buf.writeUtf(id);
            buf.writeCollection(prices,(b,v)->{b.writeVarInt(v.buy());b.writeVarInt(v.sell());});
        });
        return true;
    }
    @Override public boolean stillValid(Player p){
        return inventory.player==p && (!(p instanceof ServerPlayer sp) || near(sp,merchant));
    }
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public void clicked(int slot,int button,ClickType type,Player p){
        if(!(p instanceof ServerPlayer sp) || !stillValid(p) || type!=ClickType.PICKUP || slot<0
                || slot>=rows.size() || (button!=0 && button!=1) || !getCarried().isEmpty())return;
        if(!DATA.exchange(sp,rows.get(slot),button==1))
            p.displayClientMessage(Component.translatable("trade.solarion.unavailable"),true);
        updateStock(sp,slot);
        broadcastChanges();
    }
}
