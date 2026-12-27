package dev.solarion;

import java.util.*;

record ForgingRules(List<Battle> battles,List<Integer> costs,List<Integer> milestones,int reset,int shardsPerIngot,
                    double perRank,double armorPerRank,Map<String,Double> traits,Map<String,List<String>> profiles,
                    Map<String,Integer> recipes,int bladeBonus,int hammerBonus,float bladeSpeed,float hammerSpeed) {
    static final ForgingRules DATA=FormDefinitions.read("/solarion-forging.json",ForgingRules.class);
    record Battle(double health,int delay,int windup,int fastDelay,int fastWindup,float damage,double radius,
                  int respawn,int shards,int first){
        Battle {
            if(!(health>0 && health<1 && damage>0 && radius>0 && radius<=12) ||
                    delay<=windup || fastDelay<=fastWindup || windup<1 || fastWindup<1 || respawn<1 ||
                    shards<1 || shards>64 || first<1 || first>64) throw new IllegalArgumentException("Invalid forge battle");
        }
    }
    ForgingRules {
        if(battles.size()!=3 || costs.isEmpty() || costs.stream().anyMatch(v->v<1 || v>64)
                || !milestones.equals(milestones.stream().distinct().sorted().toList())
                || milestones.stream().anyMatch(i->i<1 || i>costs.size()) || shardsPerIngot<1 || shardsPerIngot>64 || reset<1 || reset>64
                || !(perRank>0 && armorPerRank>0) || recipes.isEmpty() || recipes.values().stream().anyMatch(v->v<1 || v>64)
                || !traits.keySet().equals(Set.of("attack","defense","range","mana_cost","cooldown"))
                || traits.values().stream().anyMatch(v->!(v>0 && v<1))
                || !profiles.keySet().containsAll(List.of("melee","armor","magic"))
                || profiles.values().stream().anyMatch(v->v.isEmpty() || !traits.keySet().containsAll(v)))
            throw new IllegalArgumentException("Invalid forge upgrade rules");
    }
    int sockets(int rank){return (int)milestones.stream().filter(i->rank>=i).count();}
}
