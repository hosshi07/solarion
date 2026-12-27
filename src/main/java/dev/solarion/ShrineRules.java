package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

record ShrineRules(int minDistance,int maxDistance,int attempts,int chunkWait,int maxRelief,int interval,
                   int activation,int approach,int hallRadius,int hallHeight,int reach,int leash,
                   int ordinaryRespawn,int recoveryTicks,int revivalTicks,boolean personalFirst,
                   List<Integer> hall,List<Integer> chest,List<List<Integer>> shrines,List<Integer> boss,
                   List<List<Integer>> patrol,List<String> guardians,String bossType,List<String> ordinary,
                   Reward first,Reward repeat){
    static final ShrineRules DATA=FormDefinitions.read("/solarion-abandoned-shrine.json",ShrineRules.class);
    record Reward(String item,int count){
        Reward {
            if(ResourceLocation.tryParse(item)==null || count<1 || count>64)throw new IllegalArgumentException("Shrine reward");
        }
    }
    ShrineRules {
        if(minDistance<=activation || maxDistance<minDistance || maxDistance>4096 || attempts<1 || attempts>256 ||
                interval<1 || chunkWait<=interval || maxRelief<0 || approach<=hallRadius || activation<approach ||
                hallRadius<1 || hallHeight<2 || reach<1 || leash<1 || ordinaryRespawn<interval || recoveryTicks<interval || revivalTicks<interval ||
                shrines.size()!=3 || guardians.size()!=3 || patrol.size()!=ordinary.size() || first==null || repeat==null)
            throw new IllegalArgumentException("Invalid shrine dimensions or timings");
        var positions=new HashSet<List<Integer>>();
        for(var group:List.of(List.of(hall,chest,boss,List.of(0,0)),shrines,patrol))for(var point:group){
            if(point.size()!=2 || !positions.add(point) || Math.hypot(point.get(0),point.get(1))>=Math.min(activation,64))
                throw new IllegalArgumentException("Invalid shrine position");
        }
        for(var group:List.of(guardians,ordinary,List.of(bossType)))for(var id:group)
            if(ResourceLocation.tryParse(id)==null)throw new IllegalArgumentException("Invalid shrine entity "+id);
    }
    BlockPos candidate(BlockPos spawn,long seed,int attempt){
        var random=new Random(seed);
        double angle=random.nextDouble()*Math.PI*2 + attempt*Math.PI*(3-Math.sqrt(5));
        double radius=minDistance+(maxDistance-minDistance)*(attempt+.5)/attempts;
        return spawn.offset((int)Math.round(radius*Math.cos(angle)),0,(int)Math.round(radius*Math.sin(angle)));
    }
}
