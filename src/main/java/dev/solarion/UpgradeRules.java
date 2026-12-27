package dev.solarion;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;

/** Each track is an ordered list of deltas. Non-empty choices make that step a milestone. */
record UpgradeRules(Map<String,String> kinds,Map<String,String> items,Map<String,Trait> traits,
                    Map<String,List<Step>> tracks) {
    record Trait(Map<String,Double> stats,int icon,String effect){}
    record Step(Map<String,Integer> materials,Map<String,Double> stats,List<String> choices){}
    record Plan(int rank,int target,List<String> choices,Map<String,Integer> materials,String error){
        boolean needsChoice(){return !choices.isEmpty();}
        boolean allowed(int index){
            return error==null && (needsChoice()?index>=0 && index<choices.size():index==-1);
        }
    }
    static final String KEY="solarion_volcano_forge"; // Original stack NBT, independent of player progress.
    static final List<String> STATS=List.of("attack","armor","defense","mana_cost","cooldown","range");
    static final UpgradeRules DATA=load();
    private static UpgradeRules load(){
        try{
            var rules=FormDefinitions.read("/solarion-equipment-upgrades.json",UpgradeRules.class);
            Objects.requireNonNull(rules.kinds);
            Objects.requireNonNull(rules.items);
            Objects.requireNonNull(rules.traits);
            rules.tracks.entrySet().removeIf(e->{
                if(rules.valid(e.getValue()))return false;
                Solarion.LOGGER.warn("Disabled invalid upgrade track {}",e.getKey());
                return true;
            });
            return rules;
        }catch(RuntimeException ex){
            Solarion.LOGGER.error("Equipment upgrades disabled; stack records preserved",ex);
            return new UpgradeRules(Map.of(),Map.of(),Map.of(),Map.of());
        }
    }
    private boolean validStats(Map<String,Double> stats){
        return stats!=null && stats.entrySet().stream().allMatch(e->STATS.contains(e.getKey()) && e.getValue()!=null
                && Double.isFinite(e.getValue()) && e.getValue()>=0 &&
                (!reduction(e.getKey()) && !"defense".equals(e.getKey()) || e.getValue()<1));
    }
    private boolean valid(List<Step> track){
        if(track==null || track.isEmpty())return false;
        for(var step:track){
            if(step==null || !validStats(step.stats) || step.materials==null || step.materials.isEmpty()
                    || step.choices==null || step.choices.size()>ForgeMenu.MAKE-ForgeMenu.CHOOSE)return false;
            for(var cost:step.materials.entrySet())
                if(ResourceLocation.tryParse(cost.getKey())==null || !cost.getKey().contains(":")
                        || cost.getValue()==null || cost.getValue()<1)return false;
            for(String key:step.choices){
                var t=traits.get(key);
                if(t==null || !validStats(t.stats) || t.icon<0 || t.icon>=STATS.size()-1)return false;
            }
        }
        return true;
    }
    List<Step> resolve(String item,String kind){
        return tracks.getOrDefault(items.getOrDefault(item,kinds.getOrDefault(kind,"")),List.of());
    }
    static int rank(CompoundTag tag){return Math.max(0,tag.getInt("rank"));}
    static List<String> selected(CompoundTag tag){
        return tag.getList("traits",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
    }
    static Plan plan(List<Step> track,CompoundTag tag){
        int rank=rank(tag);
        var choices=selected(tag);
        var blocked=new Plan(rank,rank,List.of(),Map.of(),"changed");
        if(track.isEmpty())return new Plan(rank,rank,List.of(),Map.of(),"unsupported");
        if(rank>track.size())return blocked;
        int slot=0;
        for(int i=0;i<rank;i++){
            var step=track.get(i);
            if(step.choices.isEmpty())continue;
            // Old saves and paid resets may already have bought a milestone without choosing.
            if(slot==choices.size())return new Plan(rank,rank,step.choices,Map.of(),null);
            if(!step.choices.contains(choices.get(slot++)))return blocked;
        }
        if(slot!=choices.size())return blocked;
        if(rank==track.size())return new Plan(rank,rank,List.of(),Map.of(),"max");
        var next=track.get(rank);
        return new Plan(rank,rank+1,next.choices,next.materials,null);
    }
    static CompoundTag apply(CompoundTag original,Plan plan,int index){
        if(!plan.allowed(index))throw new IllegalArgumentException("Invalid upgrade selection");
        var result=original.copy();
        result.putInt("rank",plan.target);
        if(plan.needsChoice()){
            var list=result.getList("traits",Tag.TAG_STRING);
            list.add(StringTag.valueOf(plan.choices.get(index)));
            result.put("traits",list);
        }
        return result;
    }
    private static boolean reduction(String key){return key.equals("mana_cost") || key.equals("cooldown");}
    private static double combine(String key,double current,double delta){
        return reduction(key)?1-(1-current)*(1-delta):current+delta;
    }
    double bonus(List<Step> track,CompoundTag tag,String key){
        double value=0;
        var chosen=selected(tag);
        int slot=0;
        for(int i=0;i<Math.min(rank(tag),track.size());i++){
            var step=track.get(i);
            value=combine(key,value,step.stats.getOrDefault(key,0d));
            if(step.choices.isEmpty() || slot>=chosen.size())continue;
            var choice=chosen.get(slot++);
            if(step.choices.contains(choice))
                value=combine(key,value,traits.get(choice).stats.getOrDefault(key,0d));
        }
        return key.equals("defense")?Math.min(1,value):value;
    }
}
