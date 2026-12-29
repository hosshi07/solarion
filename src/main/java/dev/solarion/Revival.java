package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class Revival extends SavedData {
    record Seal(String boss,String item,String reset,List<String> sources,double chance,int radius,
                boolean consume,boolean localHistory) {
        Seal {
            if (sources.isEmpty() || radius<=0 || !Double.isFinite(chance) || chance<0 || chance>1)
                throw new IllegalArgumentException(item);
            sources=List.copyOf(sources);
        }
        boolean nearby(BlockPos a,BlockPos b){return a.closerThan(b,radius);}
        boolean ready(ServerLevel w,BlockPos pos) {
            return (!localHistory || state(w).find(this,pos)!=null) && RevivalSites.get(reset).ready(w,pos,this);
        }
    }
    interface Site {
        boolean ready(ServerLevel world,BlockPos pos,Seal seal);
        boolean reset(ServerPlayer player,Seal seal);
    }
    static final Seal[] DATA=FormDefinitions.read("/solarion-revival.json",Seal[].class);
    private static final Map<String,RegistryObject<Item>> ITEMS=new HashMap<>();
    static void register(DeferredRegister<Item> register) {
        for (var seal:DATA) {
            RevivalSites.get(seal.reset);
            ITEMS.put(seal.item,register.register(seal.item,()->new Token(seal)));
        }
    }

    // Encounters without their own arena save store a victory near the actual death position.
    private final CompoundTag victories;
    private Revival(CompoundTag tag){ victories=tag; }
    @Override public CompoundTag save(CompoundTag out){return out.merge(victories);}
    private static Revival state(ServerLevel w){
        return w.getDataStorage().computeIfAbsent(Revival::new,()->new Revival(new CompoundTag()),"solarion_revival");
    }
    private String find(Seal seal,BlockPos pos){
        var group=victories.getCompound(seal.boss);
        for(String key:group.getAllKeys()) if(seal.nearby(pos,BlockPos.of(group.getLong(key))))return key;
        return null;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void defeated(LivingDeathEvent event){
        var mob=event.getEntity();
        if (!(mob.level() instanceof ServerLevel w))return;
        String id=EntityType.getKey(mob.getType()).toString();
        for(var seal:DATA)if(id.equals(seal.boss)){
            state(w.getServer().overworld()).discover(seal);
            if(!seal.localHistory)continue;
            var state=state(w);
            var group=state.victories.getCompound(id);
            var old=state.find(seal,mob.blockPosition());
            if(old!=null)group.remove(old);
            group.putLong(mob.getStringUUID(),mob.blockPosition().asLong());
            state.victories.put(id,group);
            state.setDirty();
        }
    }

    // Keep the bestiary discovery even after a reset consumes the local victory.
    private void discover(Seal seal) {
        var known=victories.getCompound("discovered");
        if(known.getBoolean(seal.boss))return;
        known.putBoolean(seal.boss,true);
        victories.put("discovered",known);
        setDirty();
    }

    static void guideDrops(ServerLevel w,BlockPos pos,String id,CompoundTag entry) {
        for(var seal:DATA) {
            if(!seal.sources.contains(id) || seal.chance<=0)continue;
            var data=state(w.getServer().overworld());
            // Existing worlds may only have the arena's own defeat record.
            if(!data.victories.getCompound("discovered").getBoolean(seal.boss)) {
                if(data.victories.getCompound(seal.boss).isEmpty() && !seal.ready(w,pos))continue;
                data.discover(seal);
            }
            var item=ITEMS.get(seal.item).getId().toString();
            var drops=entry.getList("drops",Tag.TAG_STRING);
            var name=StringTag.valueOf(item);
            if(!drops.contains(name))drops.add(name);
            entry.put("drops",drops);
            var rates=entry.getCompound("rates");
            rates.putDouble(item,seal.chance);
            entry.put("rates",rates);
            entry.getCompound("boostable").remove(item);
        }
    }

    @SubscribeEvent public static void drops(LivingDropsEvent event){
        var mob=event.getEntity();
        if (!(mob.level() instanceof ServerLevel w) || !w.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return;
        String id=EntityType.getKey(mob.getType()).toString();
        for(var seal:DATA)if(seal.sources.contains(id) && seal.ready(w,mob.blockPosition())) {
            state(w.getServer().overworld()).discover(seal);
            if(w.random.nextDouble()<seal.chance)
                event.getDrops().add(new ItemEntity(w,mob.getX(),mob.getY(),mob.getZ(),ITEMS.get(seal.item).get().getDefaultInstance()));
        }
    }

    static boolean activate(ServerPlayer p, Seal seal) {
        var w=p.serverLevel();
        var pos=p.blockPosition();
        if(!p.isAlive() || p.isSpectator() || w.getDifficulty()==Difficulty.PEACEFUL || !seal.ready(w,pos))return false;
        if(!w.getEntitiesOfClass(LivingEntity.class,new AABB(pos).inflate(seal.radius),
                e->e.isAlive() && EntityType.getKey(e.getType()).toString().equals(seal.boss)).isEmpty())return false;
        String key=seal.localHistory?state(w).find(seal,pos):null;
        if(!RevivalSites.get(seal.reset).reset(p,seal))return false;
        state(w.getServer().overworld()).discover(seal);
        if(key!=null){
            var state=state(w);
            state.victories.getCompound(seal.boss).remove(key);
            state.setDirty();
        }
        return true;
    }

    private static final class Token extends Item {
        final Seal seal;
        Token(Seal seal){super(new Properties().rarity(Rarity.EPIC));this.seal=seal;}
        @Override public void appendHoverText(ItemStack stack,Level w,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("tooltip.solarion."+seal.item));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w, Player user, InteractionHand hand){
            var stack=user.getItemInHand(hand);
            if(user instanceof ServerPlayer p){
                if(!stack.is(this) || stack.isEmpty() || !activate(p,seal)){
                    user.displayClientMessage(Component.translatable("message.solarion.revival_locked"),true);
                    return InteractionResultHolder.fail(stack);
                }
                if(seal.consume && !user.getAbilities().instabuild)stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack,w.isClientSide);
        }
    }
}
