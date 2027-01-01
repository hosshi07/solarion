package dev.solarion;

import java.util.List;
import net.minecraft.core.BlockPos;

record UnderwaterRules(List<String> sources,int margin,String drop,double chance,int amount,
                       int drinkTicks,List<Effect> effects,double swimBonus, double attack, double health, double speed, double knockback,
                       List<String> first,List<String> legacyArmor,List<String> rematch) {
    static final UnderwaterRules DATA=FormDefinitions.read("/solarion-underwater.json",UnderwaterRules.class);
    record Effect(String id,int ticks,int amplifier) {}

    UnderwaterRules {
        if (margin<0 || !(chance>=0 && chance<=1) || amount<1 || amount>64 || drinkTicks<=0
                || effects.isEmpty() || effects.stream().anyMatch(e->e.ticks<=0 || e.amplifier<0)
                || attack<=0 || health<=0 || speed<=0 || knockback<=0 || !(swimBonus>0) || first.isEmpty()
                || !first.containsAll(legacyArmor) || first.size()>36 || rematch.size()>36)
            throw new IllegalArgumentException("Invalid underwater settings");
    }

    boolean nearby(DeepSeaRules.Area area,BlockPos pos,int seaLevel) {
        if (area==null || pos.getY()>=seaLevel || pos.getY()<area.center().getY()-area.halfHeight()) return false;
        return area.inside(pos) || Math.hypot(pos.getX()-area.center().getX(),pos.getZ()-area.center().getZ())<=area.radius()+margin;
    }

    static AbilityCatalog.Basic blade() {
        return AbilityCatalog.DATA.items().get("solarion:tide_blade").skills().get(0);
    }

    static int bladeDamage() {
        double power=blade().power();
        if (power!=Math.rint(power) || power<1) throw new IllegalArgumentException("Invalid sword power");
        return (int)power;
    }
}
