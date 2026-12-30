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
    static final RegistryObject<Item> HEARTH=ITEMS.register("smith_hearth",()->new Item(new Item.Properties().stacksTo(1).fireResistant()));
    static final RegistryObject<Item> CATALYST=ITEMS.register("tempering_catalyst",()->new Item(new Item.Properties().fireResistant()));
    static final RegistryObject<Item> SHARD=ITEMS.register("volcano_slag_shard",()->new Item(new Item.Properties()));
    static final RegistryObject<Item> INGOT=ITEMS.register("forged_ember_ingot",()->new Item(new Item.Properties()));
    static final Map<String,RegistryObject<Item>> GEAR=new LinkedHashMap<>();
    static void register(IEventBus bus){
        GEAR.put("volcano_magma_blade",ITEMS.register("volcano_magma_blade",VolcanoCoreWeapons.MagmaBladeItem::new));
        GEAR.put("volcano_greathammer",ITEMS.register("volcano_greathammer",VolcanoCoreWeapons.GreathammerItem::new));
        for(var type:ArmorItem.Type.values()){
            String id="volcano_"+type.getName();
            GEAR.put(id,ITEMS.register(id,()->new ArmorItem(ArmorMaterials.NETHERITE,type,new Item.Properties().fireResistant()){
                @Override public Component getName(ItemStack s){return FurnaceCore.name(s,super.getName(s));}
                @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,String variant){
                    return "solarion:textures/models/armor/volcano_armor_3d.png";
                }
                @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer){
                    consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions(){
                        @Override public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(
                                LivingEntity entity,ItemStack stack,EquipmentSlot slot,net.minecraft.client.model.HumanoidModel<?> original){
                            return VolcanoArmor.model(slot,original,core(stack));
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
        if(e.getEntity() instanceof ServerPlayer p){ForgeMenu.recover(p);collect(p);}
    }
    static void open(ServerPlayer sp,net.minecraft.core.BlockPos pos){
        if(!ForgeMenu.recover(sp))return;
        collect(sp);
        if(!EquipmentUpgrades.accessible(sp)){
            sp.displayClientMessage(text("locked"),true);
            return;
        }
        sp.openMenu(new SimpleMenuProvider((id,inv,user)->new ForgeMenu(id,inv,pos),text("title")));
    }
    static Component text(String key,Object... args){return Component.translatable("forge.solarion."+key,args);}
    static int rank(ItemStack s){return UpgradeRules.rank(EquipmentUpgrades.state(s));}
    static List<String> selected(ItemStack s){return UpgradeRules.selected(EquipmentUpgrades.state(s));}
    static double bonus(ItemStack s,String key){return EquipmentUpgrades.bonus(s,key);}
    static final String CORE="solarion_furnace_core";
    static boolean core(ItemStack s){
        if(!s.hasTag() || !s.getTag().getBoolean(CORE))return false;
        var id=ForgeRegistries.ITEMS.getKey(s.getItem());
        return id!=null && id.getNamespace().equals(Solarion.ID) && DATA.requiresCore(id.getPath());
    }
    static double power(ItemStack s){return 1+bonus(s,"ability")+FurnaceCore.form(s).power();}
    static double attack(ItemStack s){return 1+bonus(s,"attack")+FurnaceCore.form(s).attack();}
    static double worn(Player p,String key){
        double value=0;
        for(var piece:p.getArmorSlots())value+=bonus(piece,key);
        return value;
    }
    static double reach(ItemStack s){return 1+bonus(s,"range");}
    static int reduce(ItemStack s,String key,int base){
        return base<=0?base:Math.max(1,(int)Math.round(base*(1-bonus(s,key))));
    }
    static ItemStack wand(Player p){
        return SpellWand.held(p)==p.getMainHandItem().getItem()?p.getMainHandItem():p.getOffhandItem();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tooltip(ItemTooltipEvent e){
        var stack=e.getItemStack();
        if(attack(stack)!=1 && !(stack.getItem() instanceof ArmorItem))WeaponTooltip.melee(e);
        appendUpgrades(stack,e.getToolTip(),e.getEntity());
    }
    static void appendUpgrades(ItemStack s,List<Component> lines,Player player){
        if(s.is(HEARTH.get()))lines.add(text("reset_hint",DATA.reset()));
        if(core(s)){
            lines.add(text("core_title").copy().withStyle(net.minecraft.ChatFormatting.GOLD));
            for(var row:FurnaceCore.comparison(s,player))lines.add(row.copy().withStyle(net.minecraft.ChatFormatting.AQUA));
        }
        if(rank(s)<=0)return;
        lines.add(text("rank",rank(s),Allocation.DATA.limit()).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        var tag=EquipmentUpgrades.state(s);
        int old=UpgradeRules.rank(Allocation.legacy(tag));
        if(old>0){
            lines.add(text("legacy",old).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
            for(String key:UpgradeRules.STATS){
                double value=EquipmentUpgrades.legacyBonus(s,key);
                if(value>0 && !key.equals("armor") && !key.equals("attack"))lines.add(text(key,number(value*100))
                        .copy().withStyle(net.minecraft.ChatFormatting.GOLD));
            }
        }
        for(String key:Allocation.DATA.stats().keySet()){
            double amount=Allocation.DATA.bonus(tag,key);
            if(amount>0 && !key.equals("attack") && !key.equals("armor"))lines.add(label(key,amount).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }
    static String number(double value){
        return java.math.BigDecimal.valueOf(value).setScale(2,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    static boolean flat(String key){return key.equals("mp") || key.equals("hp");}
    static Component label(String key,double value){return text(key,number(flat(key)?value:value*100));}

    @SubscribeEvent public static void equipment(net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent e){
        if(e.getEntity() instanceof ServerPlayer p && e.getSlot().isArmor() && bonus(e.getFrom(),"mp")!=bonus(e.getTo(),"mp"))
            MagicState.get(p).commit(p);
    }
    @SubscribeEvent public static void armor(net.minecraftforge.event.ItemAttributeModifierEvent e){
        var s=e.getItemStack();
        if(!(s.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot()!=e.getSlotType() || !s.hasTag())return;
        double defense=FurnaceCore.armor(s,armor);
        if(defense>0){
            // Keep the original slot UUID so vanilla emits a single armor line.
            var base=e.getModifiers().get(Attributes.ARMOR).stream()
                    .filter(m->m.getOperation()==AttributeModifier.Operation.ADDITION).findFirst().orElse(null);
            if(base==null)modifier(e,Attributes.ARMOR,defense);
            else {
                e.removeModifier(Attributes.ARMOR,base);
                e.addModifier(Attributes.ARMOR,new AttributeModifier(base.getId(),base.getName(),
                        base.getAmount()+defense,base.getOperation()));
            }
        }
        modifier(e,Attributes.MAX_HEALTH,bonus(s,"hp"));
    }
    private static void modifier(net.minecraftforge.event.ItemAttributeModifierEvent e,Attribute attr,double value){
        if(value>0)e.addModifier(attr,new AttributeModifier(UUID.nameUUIDFromBytes(("solarion.forge."+attr.getDescriptionId()+e.getSlotType())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)),"Solarion forging",value,AttributeModifier.Operation.ADDITION));
    }
    // Physical skills keep their damage type and armor behavior, without a second melee multiplier.
    static final class SkillHit extends net.minecraft.world.damagesource.DamageSource {
        SkillHit(ServerPlayer p){super(p.damageSources().playerAttack(p).typeHolder(),p,p);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void retaliate(net.minecraftforge.event.entity.living.LivingDamageEvent e){FurnaceCore.retaliate(e);}
    @SubscribeEvent public static void hit(LivingHurtEvent e){
        if(e.getEntity().level().isClientSide)return;
        double scale=1;
        if(!(e.getSource() instanceof SkillHit) && e.getSource().getDirectEntity() instanceof ServerPlayer p && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)){
            var weapon=p.getMainHandItem();
            scale*=attack(weapon);
            for(var armor:p.getArmorSlots())scale*=1+bonus(armor,"attack");
        }
        if(e.getEntity() instanceof ServerPlayer p && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)){
            for(var armor:p.getArmorSlots())scale*=1-bonus(armor,"defense");
            var hand=p.getMainHandItem();
            if(!(hand.getItem() instanceof ArmorItem))scale*=1-bonus(hand,"defense");
        }
        if(scale!=1)e.setAmount((float)(e.getAmount()*scale));
        if(e.getSource().getEntity() instanceof ServerPlayer p)effects(p,e,true);
        if(e.getEntity() instanceof ServerPlayer p)effects(p,e,false);
    }
    private static void effects(ServerPlayer player,LivingHurtEvent event,boolean attacking){
        for(var slot:EquipmentSlot.values())if(slot!=EquipmentSlot.OFFHAND)
            EquipmentUpgrades.trigger(player,slot,event,attacking);
    }
}
