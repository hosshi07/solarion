package dev.solarion;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Integration hooks. Register during common setup, before any menus open. */
public final class EquipmentUpgrades {
    private EquipmentUpgrades(){}
    private static Predicate<ServerPlayer> access=p->true;
    private static final Map<String,Effect> effects=new HashMap<>();
    private static final Map<String,Predicate<Item>> kinds=new LinkedHashMap<>();
    static {
        registerKind("armor",i->i instanceof ArmorItem);
        registerKind("wand",i->i instanceof SpellWand);
        registerKind("sword",i->i instanceof SwordItem);
        registerKind("axe",i->i instanceof AxeItem);
    }
    public static void registerKind(String id,Predicate<Item> match){
        if(kinds.putIfAbsent(id,match)!=null)throw new IllegalArgumentException(id);
    }
    public static void accessWhen(Predicate<ServerPlayer> gate){access=Objects.requireNonNull(gate);}
    static boolean accessible(ServerPlayer p){return access.test(p);}
    public interface Effect {
        void onHurt(ServerPlayer wearer,EquipmentSlot slot,ItemStack stack,LivingHurtEvent event,boolean attacking);
    }
    public static void registerEffect(String id,Effect effect){
        if(effects.putIfAbsent(id,effect)!=null)throw new IllegalArgumentException(id);
    }
    static List<UpgradeRules.Step> track(ItemStack stack){
        if(stack.isEmpty() || stack.getMaxStackSize()!=1)return List.of();
        var item=stack.getItem();
        String kind="";
        for(var entry:kinds.entrySet())if(entry.getValue().test(item)){kind=entry.getKey();break;}
        return UpgradeRules.DATA.resolve(String.valueOf(ForgeRegistries.ITEMS.getKey(item)),kind);
    }
    static CompoundTag state(ItemStack s){
        return s.hasTag()?s.getTag().getCompound(UpgradeRules.KEY):new CompoundTag();
    }
    static List<String> options(ItemStack s){
        var item=s.getItem();
        if(s.isEmpty() || s.getMaxStackSize()!=1 || item instanceof FormItem)return List.of();
        if(item instanceof ArmorItem)return Allocation.DATA.armor();
        if(item instanceof Katana || item instanceof SpellWand || item instanceof ButterflyWand
                || item instanceof VolcanoCoreWeapons.GreathammerItem
                || item instanceof WorldLibraryWeapons.ZapinatorItem
                || item instanceof WorldLibraryArsenal.QuillRapierItem
                || item instanceof WorldLibraryArsenal.AstrolabeStaffItem)
            return Allocation.DATA.weapon();
        if(item instanceof LawTempleAngelGear.AngelicStaffItem)return List.of("attack","mana_cost","cooldown","range");
        if(item instanceof CastleRewards.DemonLordSpearItem)return List.of("attack","ability","cooldown","range");
        if(item instanceof DebugItems.AbilityItem && !(item instanceof LawTempleAngelGear.AngelFeatherCharmItem))
            return Allocation.DATA.weapon();
        if(item instanceof ProjectileWeaponItem || item instanceof TridentItem || !track(s).isEmpty()
                || item instanceof HereticGear.SilverKnifeItem || item instanceof HereticGear.FangClawsItem
                || s.getAttributeModifiers(EquipmentSlot.MAINHAND).containsKey(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE))
            return List.of("attack");
        return List.of();
    }
    static UpgradeRules.Plan plan(ItemStack s,int choice){
        return Allocation.DATA.plan(state(s),options(s),choice);
    }
    static double legacyBonus(ItemStack s,String key){
        var tag=Allocation.legacy(state(s));
        return UpgradeRules.rank(tag)==0?0:UpgradeRules.DATA.bonus(track(s),tag,key);
    }
    public static double bonus(ItemStack s,String key){
        if(!s.hasTag() || !s.getTag().contains(UpgradeRules.KEY))return 0;
        return legacyBonus(s,key.equals("ability")?"attack":key)+Allocation.DATA.bonus(state(s),key);
    }
    static void trigger(ServerPlayer p,EquipmentSlot slot,LivingHurtEvent e,boolean attacking){
        var stack=p.getItemBySlot(slot);
        if(!stack.hasTag() || !stack.getTag().contains(UpgradeRules.KEY))return;
        var tag=Allocation.legacy(state(stack));
        var choices=UpgradeRules.selected(tag);
        var steps=track(stack);
        int index=0;
        for(int i=0;i<Math.min(steps.size(),UpgradeRules.rank(tag)) && index<choices.size();i++){
            var allowed=steps.get(i).choices();
            if(allowed.isEmpty())continue;
            String key=choices.get(index++);
            if(!allowed.contains(key))continue;
            var effect=effects.get(UpgradeRules.DATA.traits().get(key).effect());
            if(effect!=null)effect.onHurt(p,slot,stack,e,attacking);
        }
    }
}
