package dev.solarion;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.entity.MobType;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

/** Stack-specific values, before target defenses. Do not modify cached vanilla translations. */
final class WeaponTooltip {
    private WeaponTooltip(){}
    private static final double PLAYER_ATTACK=net.minecraft.world.entity.player.Player.createAttributes()
            .build().getBaseValue(Attributes.ATTACK_DAMAGE);
    static void melee(ItemTooltipEvent event){
        var s=event.getItemStack();
        var value=Component.translatable("attribute.modifier.equals.0",
                ForgeGear.number(baseAttack(s,event.getEntity())*ForgeGear.attack(s)),Component.translatable(Attributes.ATTACK_DAMAGE.getDescriptionId()))
                .withStyle(ChatFormatting.DARK_GREEN);
        List<Component> lines=event.getToolTip();
        for(int i=0;i<lines.size();i++){
            if(isAttack(lines.get(i))){
                lines.set(i,Component.literal(" ").append(value));
                return;
            }
        }
        lines.add(value);
    }
    static double baseAttack(ItemStack s,net.minecraft.world.entity.player.Player p){
        var attr=Attributes.ATTACK_DAMAGE;
        double base=p==null?PLAYER_ATTACK:p.getAttributeBaseValue(attr);
        var mod=s.getAttributeModifiers(EquipmentSlot.MAINHAND).get(attr);
        for(var m:mod)if(m.getOperation()==net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION)
            base+=m.getAmount();
        base+=EnchantmentHelper.getDamageBonus(s,MobType.UNDEFINED);
        if(s.getItem() instanceof SpellWand wand && wand.book.normal()!=null)base=wand.book.normal().damage();
        return base;
    }
    private static boolean isAttack(Component line){
        if(line.getContents() instanceof TranslatableContents t && t.getKey().startsWith("attribute.modifier.")
                && t.getArgs().length==2 && t.getArgs()[1] instanceof Component name
                && name.getContents() instanceof TranslatableContents a
                && a.getKey().equals(Attributes.ATTACK_DAMAGE.getDescriptionId()))return true;
        return line.getSiblings().stream().anyMatch(WeaponTooltip::isAttack);
    }
    static String power(ItemStack stack,double base){return ForgeGear.number(base*ForgeGear.power(stack));}
    static String reach(ItemStack stack,double base){return ForgeGear.number(base*ForgeGear.reach(stack));}
    static String cooldown(ItemStack stack,int ticks){
        return ForgeGear.number((double)ForgeGear.reduce(stack,"cooldown",ticks)/net.minecraft.SharedConstants.TICKS_PER_SECOND);
    }
    static int mana(ItemStack stack,int base){return ForgeGear.reduce(stack,"mana_cost",base);}
    static void extra(List<Component> lines,ItemStack stack,String key,Object... args){
        if(ForgeGear.rank(stack)>0 || ForgeGear.core(stack))
            lines.add(ForgeGear.text(key,args).copy().withStyle(ChatFormatting.AQUA));
    }
}
