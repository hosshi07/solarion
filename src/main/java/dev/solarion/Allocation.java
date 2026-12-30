package dev.solarion;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;

/** New points coexist with legacy milestones. Rank counts both kinds. */
record Allocation(int limit,int perStat,String ingot,List<Integer> ingots,List<Integer> materials,
                  List<String> weapon,List<String> armor,Map<String,Stat> stats) {
    record Stat(double value,String material){}
    static final Allocation DATA=FormDefinitions.read("/solarion-allocation.json",Allocation.class);
    Allocation {
        if(limit<1 || perStat<1 || perStat>limit || ingots.size()!=perStat || materials.size()!=perStat
                || ResourceLocation.tryParse(ingot)==null || !stats.keySet().containsAll(weapon)
                || !stats.keySet().containsAll(armor))throw new IllegalArgumentException("Invalid forge allocation");
        for(int i=0;i<perStat;i++)
            if(ingots.get(i)<1 || materials.get(i)<1 || i>0 && (ingots.get(i)<=ingots.get(i-1)
                    || materials.get(i)<=materials.get(i-1)))throw new IllegalArgumentException("Invalid forge costs");
        for(var stat:stats.values())if(!(stat.value>0) || !Double.isFinite(stat.value)
                || ResourceLocation.tryParse(stat.material)==null || ingot.equals(stat.material))
            throw new IllegalArgumentException("Invalid forge stat");
    }
    static ListTag points(CompoundTag tag){return tag.getList("points",Tag.TAG_STRING);}
    static int count(CompoundTag tag,String key){
        return Collections.frequency(points(tag),StringTag.valueOf(key));
    }
    static CompoundTag legacy(CompoundTag tag){
        if(!tag.contains("points"))return tag;
        var old=tag.copy();
        old.putInt("rank",Math.max(0,UpgradeRules.rank(tag)-points(tag).size()));
        old.remove("points");
        return old;
    }
    double bonus(CompoundTag tag,String key){
        var stat=stats.get(key);
        return stat==null?0:stat.value*Math.min(perStat,count(tag,key));
    }
    UpgradeRules.Plan plan(CompoundTag tag,List<String> options,int index){
        int rank=UpgradeRules.rank(tag);
        var costs=new LinkedHashMap<String,Integer>();
        String error=options.isEmpty()?"unsupported":rank>=limit?"max":null;
        if(error==null && index>=0 && index<options.size()){
            String key=options.get(index);
            int n=count(tag,key)+Collections.frequency(UpgradeRules.selected(tag),key);
            if(n>=perStat)error="stat_max";
            else {
                costs.put(ingot,ingots.get(n));
                costs.put(stats.get(key).material,materials.get(n));
            }
        }
        return new UpgradeRules.Plan(rank,error==null?rank+1:rank,options,costs,error);
    }
    static CompoundTag apply(CompoundTag tag,UpgradeRules.Plan plan,int index){
        if(!plan.allowed(index) || plan.materials().isEmpty())throw new IllegalArgumentException("Invalid allocation");
        var result=tag.copy();
        var list=points(result);
        list.add(StringTag.valueOf(plan.choices().get(index)));
        result.put("points",list);
        result.putInt("rank",plan.target());
        return result;
    }
}
