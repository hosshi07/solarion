package dev.solarion;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

record BranchRules(List<Integer> costs,List<Integer> affinity,double natureRange,double natureDuration,
                   double spaceRange,double speed,int speedTicks,double healing,double buffDuration,
                   double supportRange,double pollenRadius,int debuffLevels,double debuffPower,double debuffDuration,
                   double hpDrain,double mpDrain,Nature nature,Space space,Order order,Chaos chaos) {
    record Nature(double radius,int life,int pulse,float damage,float heal,int slow,int rootAfter,int rootTicks,
                  int heartTicks,double heartRadius,float heartRatio,int terrainTicks,int waterDistance,int underground,
                  int high,float forestHeal,int forestMana,double waterSpeed,double swimSpeed,double caveArmor,
                  double miningSpeed,int waterMana,double coldDuration,double coldResistance,double heatResistance,double heatPower,
                  double fallReduction,double airSpeed,List<String> priority){}
    record Space(double chance,double side,double push,int delay,double reach,double width,float damage,
                 int chargeTicks,double behind){}
    record Order(int shieldTicks,float overflowCap,int protectionTicks,double resist,double guardRadius,
                 float guardThreshold,float guardAmount,int guardCooldown,double judgeRadius,double baseDamage,
                 double healScale,double buffScale,double judgeCap,int judgeCooldown){}
    record Chaos(int stacks,int markTicks,double blastRadius,float blastDamage,int debuffTicks,int slow,int weakness,
                 double mistSourceRange,double mistRadius,int mistTicks,double attackReduction,double damageTaken,double desperationPower,
                 double desperationDrain,int curseTicks,int curseInterval,double curseRatio,float bossCap,
                 double spread,float deathHp,int deathMp){}

    static final BranchRules DATA=load();

    BranchRules {
        if(nature.pulse<=0 || nature.terrainTicks<=0 || nature.heartTicks<=0 || nature.waterDistance<0
                || space.chargeTicks<=0 || space.chance<0 || space.chance>1 || chaos.curseInterval<=0
                || chaos.stacks<1 || chaos.bossCap<=0 || order.resist<0 || order.resist>1
                || nature.life<=0 || nature.rootTicks<=0 || nature.slow<1 || nature.rootAfter<0
                || nature.priority==null || nature.priority.size()!=6
                || !nature.priority.containsAll(List.of("heat","cold","water","cave","forest","sky"))
                || space.delay<0 || order.shieldTicks<=0 || order.protectionTicks<=0
                || order.guardCooldown<0 || order.judgeCooldown<0 || chaos.markTicks<=0
                || chaos.debuffTicks<=0 || chaos.curseTicks<=0 || chaos.mistTicks<=0
                || chaos.weakness<1 || chaos.slow<1
                || java.util.stream.DoubleStream.of(nature.heartRatio,nature.heatResistance,nature.coldResistance,
                nature.fallReduction,order.guardThreshold,chaos.attackReduction,chaos.curseRatio)
                .anyMatch(x->x<0 || x>1 || !Double.isFinite(x))
                || costs.size()!=6 || affinity.size()!=6 || costs.stream().anyMatch(i->i<=0)
                || affinity.stream().anyMatch(i->i<0 || i>100) || speedTicks<=0 || debuffLevels<0
                || java.util.stream.DoubleStream.of(natureRange,natureDuration,spaceRange,speed,healing,
                buffDuration,supportRange,pollenRadius,debuffPower,debuffDuration,hpDrain,mpDrain,
                nature.radius,nature.heartRadius,nature.damage,nature.heal,nature.forestHeal,nature.forestMana,
                nature.waterMana,nature.waterSpeed,nature.swimSpeed,nature.caveArmor,nature.miningSpeed,
                nature.coldDuration,nature.heatPower,nature.airSpeed,space.side,space.push,space.reach,space.width,
                space.damage,space.behind,order.overflowCap,order.guardRadius,order.guardAmount,order.judgeRadius,
                order.baseDamage,order.healScale,order.buffScale,order.judgeCap,chaos.blastRadius,chaos.blastDamage,
                chaos.mistSourceRange,chaos.mistRadius,chaos.damageTaken,chaos.desperationPower,chaos.desperationDrain,
                chaos.spread,chaos.deathHp,chaos.deathMp)
                .anyMatch(x->x<0 || !Double.isFinite(x))) throw new IllegalArgumentException("solarion-branches.json");
    }

    private static BranchRules load(){
        try(var in=new InputStreamReader(BranchRules.class.getResourceAsStream("/solarion-branches.json"),StandardCharsets.UTF_8)){
            return new Gson().fromJson(in,BranchRules.class);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
}
