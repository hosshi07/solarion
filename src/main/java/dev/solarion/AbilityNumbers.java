package dev.solarion;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import dev.solarion.PlayerData.Affinity;
import dev.solarion.SpellBook.Spell;

/** The same cast parameters are used on both sides. A preview never spends the fractional credit. */
final class AbilityNumbers {
    private AbilityNumbers() {}

    static MagicState.Price price(PlayerData data,int credit,ItemStack gear,Affinity affinity,int mana) {
        int reduced=ForgeGear.reduce(gear,"mana_cost",mana);
        return MagicState.price(AffinityScaling.mana(data,affinity,reduced),data,credit);
    }

    static int cooldown(PlayerData data,ItemStack gear,Affinity affinity,int ticks) {
        return AffinityScaling.cooldownWithPassives(data,affinity,ForgeGear.reduce(gear,"cooldown",ticks));
    }

    static double arrowRange(PlayerData data,ItemStack gear) {
        return MagicConfig.RANGE.get()*(1+ForgeGear.bonus(gear,"range"))*AffinityScaling.range(data,Affinity.ORDER);
    }

    static double pollenRadius(PlayerData data,ItemStack gear) {
        if(!Growth.Node.ORDER2.active(data))return 0;
        return (1+ForgeGear.bonus(gear,"range"))*BranchEffects.support(data,BranchRules.DATA.pollenRadius())
                *BranchEffects.reach(data,Affinity.NATURE);
    }

    static float healing(PlayerData data,ItemStack gear,Affinity affinity) {
        return (float)(MagicConfig.HEAL.get()*(1+EquipmentUpgrades.legacyBonus(gear,"attack"))*AffinityScaling.power(data,affinity)*BranchEffects.healing(data));
    }

    static float hit(double power,double factor,double passive) {
        return (float)(power*factor*passive);
    }

    static double spellPower(PlayerData data,ItemStack gear,Spell s) {
        double multiplier=gear.getItem() instanceof SpellWand wand && s==wand.book.normal()
                ?ForgeGear.attack(gear):s.damage()>0?ForgeGear.power(gear):1+EquipmentUpgrades.legacyBonus(gear,"attack");
        return AffinityScaling.power(data,s.affinity())*multiplier;
    }

    static double spellReach(PlayerData data,ItemStack gear,Spell s) {
        return AffinityScaling.range(data,s.affinity())*(1+ForgeGear.bonus(gear,"range"));
    }

    static double nebulaRadius(PlayerData data,ItemStack gear,Spell s) {
        return net.minecraft.util.Mth.clamp(s.radius()*spellReach(data,gear,s),s.radius(),
                AstralWeaponsRules.DATA.galaxia().maxHypernovaRadius());
    }

    static double boltWidth(PlayerData data,Spell s) {
        return s.width()*BranchEffects.reach(data,s.affinity());
    }

    static double laserWidth(PlayerData data,Spell s,double rangeScale) {
        return s.width()*Math.sqrt(rangeScale*BranchEffects.reach(data,s.affinity()));
    }

    static int duration(Player p,PlayerData data,Spell s) {
        if(s.kind()==SpellBook.Kind.BARRIER)
            return BranchEffects.buff(data,BranchEffects.duration(data,s.affinity(),s.duration()));
        return s.affinity()==Affinity.NATURE?BranchEffects.natureDuration(p,data,s.duration()):s.duration();
    }
}
