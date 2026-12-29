package dev.solarion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import static dev.solarion.Growth.Node.*;
import static dev.solarion.PlayerData.Affinity;
import static dev.solarion.BranchRules.DATA;

final class BranchEffects {
    private static final String CREDIT="solarion_chaos_mp_fraction";

    static double reach(PlayerData d,Affinity affinity){
        if(affinity==Affinity.NATURE && NATURE.active(d)) return 1+DATA.natureRange();
        if(affinity==Affinity.SPACE && SPACE.active(d)) return 1+DATA.spaceRange();
        return 1;
    }

    static int duration(PlayerData d,Affinity affinity,int ticks){
        if(affinity==Affinity.NATURE && NATURE2.active(d)) return extend(ticks,DATA.natureDuration());
        if(affinity==Affinity.CHAOS && CHAOS.active(d)) return extend(ticks,DATA.debuffDuration());
        return ticks;
    }

    private static int extend(int ticks,double increase){
        return ticks<=0?ticks:(int)Math.ceil(ticks*(1+increase));
    }

    static int natureDuration(net.minecraft.world.entity.player.Player p,PlayerData d,int ticks){
        int base=duration(d,Affinity.NATURE,ticks);
        return (p instanceof ServerPlayer || NATURE5.active(d)) && BranchRuntime.climate(p,"cold")
                ?extend(base,DATA.nature().coldDuration()):base;
    }

    static int buff(PlayerData d,int ticks){
        return ORDER2.active(d)?extend(ticks,DATA.buffDuration()):ticks;
    }

    static double healing(PlayerData d){return ORDER.active(d)?1+DATA.healing():1;}

    static double support(PlayerData d,double radius){
        return ORDER2.active(d)?radius*(1+DATA.supportRange()):radius;
    }

    static PlayerData caster(Entity owner){
        return owner instanceof ServerPlayer p?Solarion.get(p):null;
    }

    static double curse(PlayerData d){return CHAOS.active(d)?1+DATA.debuffPower():1;}

    static MobEffectInstance debuff(Entity owner,MobEffect effect,int ticks,int amplifier){
        var d=caster(owner);
        return new MobEffectInstance(effect,duration(d,Affinity.CHAOS,ticks),
                amplifier+(CHAOS.active(d)?DATA.debuffLevels():0));
    }

    static boolean hurt(ServerPlayer p,Affinity affinity,LivingEntity target,DamageSource source,float damage){
        if(affinity==Affinity.CHAOS)return chaos(p,target,source,damage);
        if(affinity==Affinity.NATURE && BranchRuntime.climate(p,"heat"))damage*=1+DATA.nature().heatPower();
        boolean result=target.hurt(source,damage);
        if(result)BranchRuntime.hit(p,affinity,target);
        return result;
    }

    // Count only health actually removed by this hit, never overkill, shields or rejected attacks.
    static boolean chaos(Entity owner,LivingEntity target,DamageSource source,float damage){
        if(owner instanceof ServerPlayer caster)
            damage*=BranchRuntime.desperation(caster,DATA.chaos().desperationPower());
        float before=target.getHealth();
        if(!target.hurt(source,damage)) return false;
        float dealt=before-target.getHealth();
        if(dealt>0 && owner instanceof ServerPlayer p && p!=target && p.isAlive()
                && p.level()==target.level() && CHAOS2.active(Solarion.get(p))){
            BranchRuntime.hit(p,Affinity.CHAOS,target);
            dealt*=BranchRuntime.desperation(p,DATA.chaos().desperationDrain());
            if(p.isHurt()) p.heal((float)(dealt*DATA.hpDrain()));
            var tag=Solarion.persisted(p);
            var magic=MagicState.get(p);
            int capacity=MagicState.capacity(p);
            if(magic.mana()<capacity){
                double credit=tag.getDouble(CREDIT)+dealt*DATA.mpDrain();
                int whole=(int)credit;
                tag.putDouble(CREDIT,credit-whole);
                if(whole>0) magic.recharge(whole,capacity).commit(p);
            }
        }
        return true;
    }
}
