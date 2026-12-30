package dev.solarion;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.solarion.ForgeGear.*;

/** The original item and the old furnace flag remain the source of truth on both sides. */
final class FurnaceCore {
    private FurnaceCore(){}
    private static final ForgingRules.Form NONE=new ForgingRules.Form(0,0,0,0,false,0);
    static ForgingRules.Form form(ItemStack s){
        if(!core(s))return NONE;
        var key=ForgeRegistries.ITEMS.getKey(s.getItem());
        return key!=null && key.getNamespace().equals(Solarion.ID)
                ?ForgingRules.DATA.forms().getOrDefault(key.getPath(),NONE):NONE;
    }
    static ItemStack transform(ItemStack input){
        var out=input.copy();
        out.getOrCreateTag().putBoolean(CORE,true);
        return out;
    }
    static Component name(ItemStack s,Component base){
        return core(s)?text("core_name",base).copy().withStyle(style->style.withColor(0xffb650)):base;
    }
    static int blades(ItemStack s){return VolcanoCoreWeapons.DATA.blade().armsRainCount()+form(s).extraBlades();}
    static int directions(ItemStack s){return form(s).diagonal()?8:4;}
    static double armor(ItemStack s,ArmorItem armor){
        return EquipmentUpgrades.legacyBonus(s,"armor")
                +armor.getDefense()*(Allocation.DATA.bonus(EquipmentUpgrades.state(s),"armor")+form(s).armor());
    }
    private static Component change(String stat,double before,double after){
        return text("transition",text("change."+stat),number(before),number(after));
    }
    static List<Component> comparison(ItemStack out,net.minecraft.world.entity.player.Player player){
        var before=out.copy();
        before.removeTagKey(CORE);
        var f=form(out);
        if(out.getItem() instanceof ArmorItem a){
            return List.of(change("armor",a.getDefense()+armor(before,a),a.getDefense()+armor(out,a)),
                    change("burn",0,f.igniteSeconds()),text("retaliate"));
        }
        double base=WeaponTooltip.baseAttack(before,player);
        var rows=new ArrayList<Component>();
        rows.add(change("attack",base*attack(before),base*attack(out)));
        if(out.getItem() instanceof SpellWand wand){
            var rain=wand.book.skills().stream().filter(s->s.id().equals("arms_rain")).findFirst().orElseThrow();
            rows.add(change("rain",rain.damage()*power(before),rain.damage()*power(out)));
            rows.add(change("blades",blades(before),blades(out)));
        }else{
            var hammer=VolcanoCoreWeapons.DATA.hammer();
            rows.add(change("blast",hammer.attackDamage()*attack(before),hammer.attackDamage()*attack(out)));
            rows.add(change("eruption",hammer.eruptionDamage()*power(before),hammer.eruptionDamage()*power(out)));
            rows.add(change("directions",directions(before),directions(out)));
        }
        return rows;
    }
    static void flash(ServerPlayer p,Vec3 center,String style){
        var packet=new SigilStart(style,p.level().getGameTime(),-1,center,0f,-90f,p.serverLevel().random.nextLong());
        PlayerSync.startCircle(p,packet);
    }
    static void retaliate(LivingDamageEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p) || e.getAmount()<=0
                || !(e.getSource().getDirectEntity() instanceof LivingEntity attacker)
                || attacker!=e.getSource().getEntity() || attacker.fireImmune() || !BranchRuntime.enemy(p,attacker))return;
        var f=form(p.getItemBySlot(EquipmentSlot.CHEST));
        if(f.igniteSeconds()<=0)return;
        attacker.setSecondsOnFire(f.igniteSeconds());
        flash(p,p.position().add(0,.12,0),"core_guard");
    }
}
