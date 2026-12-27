package dev.solarion;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;
import static dev.solarion.ForgingRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
final class ForgeGear {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Solarion.ID);
    static final List<RegistryObject<Item>> TROPHIES=List.of("magma_beast_fang","smith_spirit_ember","furnace_heart_core")
            .stream().map(id->ITEMS.register(id,()->new Item(new Item.Properties().fireResistant()))).toList();
    static final RegistryObject<Item> CATALYST=ITEMS.register("tempering_catalyst",()->new Item(new Item.Properties().fireResistant()));
    static final RegistryObject<Item> SHARD=ITEMS.register("volcano_slag_shard",()->new Item(new Item.Properties()));
    static final RegistryObject<Item> INGOT=ITEMS.register("forged_ember_ingot",()->new Item(new Item.Properties()));
    static final Map<String,RegistryObject<Item>> GEAR=new LinkedHashMap<>();
    static void register(IEventBus bus){
        GEAR.put("volcano_magma_blade",ITEMS.register("volcano_magma_blade",()->
                new SwordItem(Tiers.NETHERITE,DATA.bladeBonus(),DATA.bladeSpeed(),new Item.Properties().fireResistant())));
        GEAR.put("volcano_greathammer",ITEMS.register("volcano_greathammer",()->
                new SwordItem(Tiers.NETHERITE,DATA.hammerBonus(),DATA.hammerSpeed(),new Item.Properties().fireResistant())));
        for(var type:ArmorItem.Type.values()){
            String id="volcano_"+type.getName();
            GEAR.put(id,ITEMS.register(id,()->new ArmorItem(ArmorMaterials.NETHERITE,type,new Item.Properties().fireResistant()){
                @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,String variant){
                    return "solarion:textures/models/armor/volcano_armor_3d.png";
                }
                @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer){
                    consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions(){
                        @Override public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(
                                LivingEntity entity,ItemStack stack,EquipmentSlot slot,net.minecraft.client.model.HumanoidModel<?> original){
                            return VolcanoArmor.model(slot,original);
                        }
                    });
                }
            }));
        }
        if(!GEAR.keySet().containsAll(DATA.recipes().keySet()))throw new IllegalArgumentException("Unknown forge recipe");
        ITEMS.register(bus);
        ForgeMenu.MENUS.register(bus);
    }

    // Personal mailbox. Partial deposits remain in PlayerPersisted even with a full inventory.
    static void reward(ServerPlayer p,int layer){
        var state=Solarion.persisted(p).getCompound(ForgeProgress.KEY);
        state.putBoolean("trophy"+layer,true);
        state.putInt("pending",state.getInt("pending")+DATA.battles().get(layer).first());
        collect(p);
    }
    static void collect(ServerPlayer p){
        var state=Solarion.persisted(p).getCompound(ForgeProgress.KEY);
        for(int layer=0;layer<TROPHIES.size();layer++){
            if(!state.getBoolean("trophy"+layer))continue;
            var item=new ItemStack(TROPHIES.get(layer).get());
            if(p.getInventory().getFreeSlot()<0 && p.getInventory().getSlotWithRemainingSpace(item)<0)continue;
            if(p.getInventory().add(item))state.remove("trophy"+layer);
        }
        if(state.getInt("pending")<=0)return;
        var stack=new ItemStack(INGOT.get(),state.getInt("pending"));
        // Creative Inventory.add silently consumes overflow. Deposit only into known free space.
        for(var existing:p.getInventory().items){
            if(stack.isEmpty())break;
            if(!ItemStack.isSameItemSameTags(stack,existing))continue;
            int n=Math.min(stack.getCount(),existing.getMaxStackSize()-existing.getCount());
            if(n>0){existing.grow(n);stack.shrink(n);}
        }
        while(!stack.isEmpty() && p.getInventory().getFreeSlot()>=0)
            p.getInventory().setItem(p.getInventory().getFreeSlot(),stack.split(stack.getMaxStackSize()));
        p.getInventory().setChanged();
        state.putInt("pending",stack.getCount());
        if(!stack.isEmpty())p.sendSystemMessage(text("pending",stack.getCount()));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p)collect(p);
    }
    static void open(ServerPlayer sp,net.minecraft.core.BlockPos pos){
        collect(sp);
        if(ForgeProgress.stage(Solarion.persisted(sp))<3){
            sp.displayClientMessage(text("locked"),true);
            return;
        }
        sp.openMenu(new SimpleMenuProvider((id,inv,user)->new ForgeMenu(id,inv,pos),text("title")));
    }
    static Component text(String key,Object... args){return Component.translatable("forge.solarion."+key,args);}
    static String profile(ItemStack s){
        if(s.isEmpty() || s.getMaxStackSize()!=1)return "";
        if(s.getItem() instanceof ArmorItem)return "armor";
        if(s.getItem() instanceof ButterflyWand || s.getItem() instanceof SpellWand)return "magic";
        if(s.getItem() instanceof SwordItem || s.getItem() instanceof AxeItem)return "melee";
        return "";
    }
    static CompoundTag state(ItemStack s){
        return s.hasTag()?s.getTag().getCompound(ForgeProgress.KEY):new CompoundTag();
    }
    static int rank(ItemStack s){return Math.min(DATA.costs().size(),Math.max(0,state(s).getInt("rank")));}
    static List<String> selected(ItemStack s){
        var allowed=DATA.profiles().getOrDefault(profile(s),List.of());
        return state(s).getList("traits",Tag.TAG_STRING).stream().map(Tag::getAsString)
                .filter(allowed::contains).limit(DATA.sockets(rank(s))).toList();
    }
    static double bonus(ItemStack s,String key){
        if(!s.hasTag() || !s.getTag().contains(ForgeProgress.KEY))return 0;
        return Collections.frequency(selected(s),key)*DATA.traits().get(key);
    }
    static double power(ItemStack s){return 1+rank(s)*DATA.perRank()+bonus(s,"attack");}
    static int reduce(ItemStack s,String key,int base){
        return base<=0?base:Math.max(1,(int)Math.round(base*Math.pow(1-DATA.traits().get(key),Collections.frequency(selected(s),key))));
    }
    static ItemStack wand(Player p){
        return SpellWand.held(p)==p.getMainHandItem().getItem()?p.getMainHandItem():p.getOffhandItem();
    }
    @SubscribeEvent public static void tooltip(ItemTooltipEvent e){
        var s=e.getItemStack();
        if(rank(s)<=0)return;
        e.getToolTip().add(text("rank",rank(s),DATA.costs().size()).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        for(String key:selected(s))e.getToolTip().add(label(key));
    }
    static Component label(String key){return text(key,(int)Math.round(DATA.traits().get(key)*100));}

    @SubscribeEvent public static void armor(net.minecraftforge.event.ItemAttributeModifierEvent e){
        var s=e.getItemStack();
        if(s.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot()==e.getSlotType() && rank(s)>0)
            e.addModifier(Attributes.ARMOR,new AttributeModifier(UUID.nameUUIDFromBytes(("solarion.forge."+e.getSlotType())
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8)),"Solarion forging",rank(s)*DATA.armorPerRank(),AttributeModifier.Operation.ADDITION));
    }
    @SubscribeEvent public static void hit(LivingHurtEvent e){
        if(e.getEntity().level().isClientSide)return;
        double scale=1;
        if(e.getSource().getDirectEntity() instanceof ServerPlayer p && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)){
            if(profile(p.getMainHandItem()).equals("melee"))scale*=power(p.getMainHandItem());
            for(var armor:p.getArmorSlots())scale*=1+bonus(armor,"attack");
        }
        if(e.getEntity() instanceof ServerPlayer p && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)){
            for(var armor:p.getArmorSlots())scale*=1-bonus(armor,"defense");
            var hand=p.getMainHandItem();
            if(profile(hand).equals("melee"))scale*=1-bonus(hand,"defense");
        }
        if(scale!=1)e.setAmount((float)(e.getAmount()*scale));
    }
}
