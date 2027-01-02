package dev.solarion;

import java.util.HashMap;

/** A derived view of the player. Ranks, points and evolution choices in the save stay untouched. */
record DebugBuild(int stage,PlayerData base,PlayerData view) {
    static final int MAX=-1;

    static DebugBuild create(int stage,PlayerData base,Growth.Rules rules){
        return new DebugBuild(stage,base,preview(base,stage,rules));
    }

    static PlayerData preview(PlayerData base,int stage,Growth.Rules rules){
        if(stage==0)return base;
        var ranks=new HashMap<>(base.passives());
        int value=rules.limit();
        for(var node:Growth.Node.values()){
            if(stage!=MAX && node.affinity==null)continue;
            if(stage!=MAX && node.tier==stage)value=rules.requirement(node);
            if(stage==MAX || node.tier<=stage)ranks.put(node.id,node.limit());
            else ranks.remove(node.id);
            ranks.remove(node.disabledKey);
        }
        return new PlayerData(base.level(),base.experience(),base.points(),
                stage==MAX?rules.limit():base.hp(),stage==MAX?rules.limit():base.mp(),
                value,value,value,value,ranks,base.evolutions());
    }
}
