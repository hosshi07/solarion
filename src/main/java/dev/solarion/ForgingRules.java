package dev.solarion;

import java.util.*;

record ForgingRules(List<Battle> battles,int reset,int shardsPerIngot,
                    Map<String,Integer> recipes,List<String> coreRecipes,
                    Map<String,Form> forms,int hearthCost,int fangDrop,double catalystDrop,int repeatCore,
                    int bladeBonus,int hammerBonus,float bladeSpeed,float hammerSpeed) {
    static final ForgingRules DATA=FormDefinitions.read("/solarion-forging.json",ForgingRules.class);
    record Battle(double health,int delay,int windup,int fastDelay,int fastWindup,float damage,double radius,
                  int respawn,int shards,int first){
        Battle {
            if(!(health>0 && health<1 && damage>0 && radius>0 && radius<=12) ||
                    delay<=windup || fastDelay<=fastWindup || windup<1 || fastWindup<1 || respawn<1 ||
                    shards<1 || shards>64 || first<1 || first>64) throw new IllegalArgumentException("Invalid forge battle");
        }
    }
    record Form(double attack,double power,double armor,int extraBlades,boolean diagonal,int igniteSeconds){
        Form {
            if(!(attack>=0 && power>=0 && armor>=0) || !Double.isFinite(attack+power+armor)
                    || extraBlades<0 || igniteSeconds<0)throw new IllegalArgumentException("Invalid furnace form");
        }
    }
    ForgingRules {
        coreRecipes=coreRecipes==null?List.of():List.copyOf(coreRecipes);
        if(!forms.keySet().equals(recipes.keySet()) || !recipes.keySet().equals(new HashSet<>(coreRecipes)) || hearthCost<1 || fangDrop<1 || repeatCore<1 || catalystDrop<0 || catalystDrop>1
                || battles.size()!=3 || shardsPerIngot<1 || shardsPerIngot>64 || reset<1 || reset>64
                || recipes.isEmpty() || recipes.values().stream().anyMatch(v->v<1 || v>64))
            throw new IllegalArgumentException("Invalid forge recipes");
    }
    boolean requiresCore(String id){
        return coreRecipes.contains(id);
    }
}
