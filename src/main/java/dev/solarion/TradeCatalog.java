package dev.solarion;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

record TradeCatalog(int minDistance,int maxDistance,int width,int depth,int attempts,int waitTicks,
                    int relief,int reach,List<Merchant> merchants,List<Offer> offers,Map<String,Group> books){
    static final TradeCatalog DATA=FormDefinitions.read("/solarion-emerald-trade.json",TradeCatalog.class);
    static final String BOOK_ID="solarionTradeBook";
    record Merchant(String id,int x,int z){}
    record Group(List<String> wins,List<String> journal,List<String> recipes){
        Group {
            if(journal.isEmpty() && recipes.isEmpty())throw new IllegalArgumentException("Empty trade book");
            recipes.forEach(id->Objects.requireNonNull(ResourceLocation.tryParse(id)));
        }
    }
    record Offer(String id,String merchant,String item,String book,int count,int price,int buyback,int stock,List<String> wins){
        Offer {
            if(id.isBlank() || count<1 || count>EmeraldCounts.LIMIT || price<0 || buyback<0 || price+((long)buyback)==0
                    || price>EmeraldCounts.LIMIT || buyback>EmeraldCounts.LIMIT || stock< -1
                    || item.isEmpty()==book.isEmpty() || !book.isEmpty() && (count!=1 || buyback!=0)
                    || price>0 && buyback>price || item.equals("minecraft:emerald") || item.equals("solarion:trade_recipe_book"))
                throw new IllegalArgumentException("Invalid trade "+id);
            if(!item.isEmpty() && (ResourceLocation.tryParse(item)==null || !item.contains(":")))
                throw new IllegalArgumentException("Missing namespaced trade item "+item);
        }
        ItemStack stack(){
            if(!book.isEmpty()){
                var result=new ItemStack(Magic.TRADE_BOOK.get());
                result.getOrCreateTag().putString(BOOK_ID,book);
                return result;
            }
            var type=ForgeRegistries.ITEMS.getValue(Objects.requireNonNull(ResourceLocation.tryParse(item)));
            if(type==null || type==Items.AIR)return ItemStack.EMPTY;
            var result=new ItemStack(type,count);
            return count<=result.getMaxStackSize()?result:ItemStack.EMPTY;
        }
    }
    TradeCatalog {
        if(minDistance<1 || maxDistance<minDistance || maxDistance>4096 || width<1 || depth<1 || width>128
                || depth>128 || attempts<1 || attempts>256 || waitTicks<1 || relief<0 || reach<1 || reach>8)
            throw new IllegalArgumentException("Invalid trade town bounds");
        var ids=new HashSet<String>();var coordinates=new HashSet<String>();
        for(var m:merchants)if(m.id.isBlank() || !ids.add(m.id) || !coordinates.add(m.x+":"+m.z)
                || Math.abs((long)m.x)>width/2 || Math.abs((long)m.z)>depth/2)
            throw new IllegalArgumentException("Invalid trade anchor "+m.id);
        // Compare unit prices across different pack sizes and merchants.
        for(var sale:offers)if(sale.buyback>0)for(var source:offers)
            if(source.price>0 && sale.item.equals(source.item) && (long)sale.buyback*source.count>(long)source.price*sale.count)
                throw new IllegalArgumentException("Trade arbitrage "+sale.id+" / "+source.id);
        var products=new HashSet<String>();
        for(var o:offers)if(!ids.contains(o.merchant) || !products.add(o.id)
                || !o.book.isEmpty() && !books.containsKey(o.book))throw new IllegalArgumentException("Invalid offer "+o.id);
    }

    boolean requiresBook(String id){
        return books.values().stream().anyMatch(group->group.journal.contains(id));
    }

    private static CompoundTag section(CompoundTag parent,String name){
        if(!parent.contains(name))parent.put(name,new CompoundTag());
        return parent.getCompound(name);
    }
    static CompoundTag state(ServerPlayer p){return section(Solarion.persisted(p),"solarionTrade");}
    private static boolean meets(ServerPlayer p,List<String> conditions){
        return TradeWins.meets(p,conditions);
    }
    private boolean readable(ServerPlayer p,String key){
        var group=books.get(key);
        if(group==null || !meets(p,group.wins) || state(p).getCompound("books").getBoolean(key))return false;
        var known=Guide.book(Solarion.persisted(p)).getCompound(CraftJournal.RECIPES);
        var manager=p.server.getRecipeManager();
        if(!group.journal.stream().allMatch(CraftJournal.BY_ID::containsKey) ||
                group.recipes.stream().anyMatch(id->manager.byKey(ResourceLocation.tryParse(id)).isEmpty()))return false;
        return group.journal.stream().anyMatch(id->!known.contains(id)) ||
                group.recipes.stream().anyMatch(id->!p.getRecipeBook().contains(ResourceLocation.tryParse(id)));
    }
    boolean available(ServerPlayer p,Offer o){
        var state=state(p);
        var open=section(state,"unlocked");
        if(!meets(p,o.wins) || TownChart.known(p,o.item())
                || o.item().equals("solarion:chart_shrine") && AbandonedShrine.searchFailed(p.server.overworld()))return false;
        if(!open.getBoolean(o.id)){
            open.putBoolean(o.id,true);
        }
        return (o.stock<0 || state.getCompound("used").getInt(o.id)<o.stock)
                && (o.book.isEmpty() || readable(p,o.book));
    }
    boolean exchange(ServerPlayer p,Offer o,boolean sell){
        if(!p.isAlive() || p.isSpectator() || !offers.contains(o) || !available(p,o))return false;
        int amount=sell?o.buyback:o.price;
        var goods=o.stack();
        if(amount<=0 || goods.isEmpty())return false;
        var money=new ItemStack(Items.EMERALD,amount);
        var slots=p.getInventory().items;
        var plan=plan(slots,sell?goods:money,sell?money:goods);
        if(plan.isEmpty())return false;
        for(int i=0;i<slots.size();i++)if(!ItemStack.matches(slots.get(i),plan.get(i)))slots.set(i,plan.get(i));
        if(o.stock>=0){
            var used=section(state(p),"used");
            used.putInt(o.id,used.getInt(o.id)+1);
        }
        p.getInventory().setChanged();
        CraftJournal.scan(p);
        return true;
    }
    // Simulate first. A failed purchase must never spill items or debit a partial payment.
    static List<ItemStack> plan(List<ItemStack> inventory,ItemStack cost,ItemStack reward){
        if(cost.isEmpty() || reward.isEmpty())return List.of();
        // Do not rely on spending the final emerald to make space.
        int room=0;
        for(var slot:inventory){
            if(slot.isEmpty())room+=reward.getMaxStackSize();
            else if(ItemStack.isSameItemSameTags(slot,reward))room+=Math.max(0,slot.getMaxStackSize()-slot.getCount());
            if(room>=reward.getCount())break;
        }
        if(room<reward.getCount())return List.of();
        var copy=inventory.stream().map(ItemStack::copy).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        int left=cost.getCount();
        for(var s:copy)if(ItemStack.isSameItemSameTags(s,cost)){
            int take=Math.min(left,s.getCount());s.shrink(take);left-=take;
            if(left==0)break;
        }
        if(left!=0)return List.of();
        left=reward.getCount();
        for(var s:copy)if(ItemStack.isSameItemSameTags(s,reward)){
            int put=Math.min(left,Math.max(0,s.getMaxStackSize()-s.getCount()));
            s.grow(put);left-=put;
        }
        for(int i=0;left>0 && i<copy.size();i++)if(copy.get(i).isEmpty()){
            int put=Math.min(left,reward.getMaxStackSize());
            copy.set(i,reward.copyWithCount(put));left-=put;
        }
        return left==0?copy:List.of();
    }
    boolean learn(ServerPlayer p,ItemStack stack){
        if(stack.isEmpty() || !p.isAlive() || p.isSpectator() || !stack.is(Magic.TRADE_BOOK.get()) || !stack.hasTag())return false;
        var key=stack.getTag().getString(BOOK_ID);
        if(!readable(p,key))return false;
        var group=books.get(key);
        var known=section(Guide.book(Solarion.persisted(p)),CraftJournal.RECIPES);
        boolean added=false;
        for(var id:group.journal)if(!known.contains(id)){known.put(id,new CompoundTag());added=true;}
        var recipes=group.recipes.stream().<net.minecraft.world.item.crafting.Recipe<?>>map(id->p.server.getRecipeManager().byKey(ResourceLocation.tryParse(id)).orElseThrow()).toList();
        if((recipes.isEmpty() || p.awardRecipes(recipes)==0) && !added)return false;
        section(state(p),"books").putBoolean(key,true);
        stack.shrink(1);
        if(added)CraftJournal.notifyPlayer(p);
        return true;
    }
    static final class Book extends Item {
        Book(){super(new Properties().stacksTo(1));}
        @Override public Component getName(ItemStack stack){
            if(stack.hasTag() && stack.getTag().contains(BOOK_ID))
                return Component.translatable("trade.solarion.book."+stack.getTag().getString(BOOK_ID));
            return super.getName(stack);
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player user,InteractionHand hand){
            var stack=user.getItemInHand(hand);
            if(user instanceof ServerPlayer p && !DATA.learn(p,stack)){
                p.displayClientMessage(Component.translatable("trade.solarion.unavailable"),true);
                return InteractionResultHolder.fail(stack);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
        }
    }
}
