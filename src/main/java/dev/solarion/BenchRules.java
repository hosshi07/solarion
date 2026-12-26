package dev.solarion;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

record BenchRules(int capacity,Map<String,Integer> fuels,List<Recipe> recipes) {
    static final BenchRules DATA=load();

    record Recipe(String type,String input,String option,String output,int energy,int ticks,int count) {
        Recipe(String type,String input,String option,String output,int energy,int ticks) {
            this(type,input,option,output,energy,ticks,1);
        }
        int outputCount() { return count==0 ? 1 : count; }
        String key() { return input+"|"+option+"|"+output+"|"+outputCount()+"|"+energy+"|"+ticks+"|"+type; }
    }

    BenchRules {
        fuels=Map.copyOf(fuels);
        recipes=List.copyOf(recipes);
        if(capacity<1 || capacity>32767 || fuels.isEmpty()) throw new IllegalArgumentException("capacity");
        int max=Collections.max(fuels.values());
        if(Collections.min(fuels.values())<1 || max>capacity) throw new IllegalArgumentException("fuel");
        var seen=new HashSet<String>();
        for(var r:recipes) {
            // Never require a partial fuel item to reach a recipe's threshold.
            if(r.energy<1 || r.energy>capacity-max+1 || r.ticks<1 || r.ticks>32767
                    || r.outputCount()<1 || r.outputCount()>64
                    || r.input==null || r.output==null || r.type==null
                    || !seen.add(r.input+"|"+r.option)) throw new IllegalArgumentException(r.key());
        }
    }

    static BenchRules load() {
        try(var in=new InputStreamReader(BenchRules.class.getResourceAsStream("/solarion-workbench.json"),StandardCharsets.UTF_8)){
            return new Gson().fromJson(in,BenchRules.class);
        } catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    Recipe match(String input,String option) {
        for(var r:recipes) if(r.input.equals(input) && Objects.equals(option,r.option)) return r;
        return null;
    }
    boolean accepts(int slot,String id,String input,String option) {
        if(id==null) return false;
        return switch(slot) {
            case 0 -> fuels.containsKey(id);
            case 1 -> recipes.stream().anyMatch(r -> id.equals(r.input)
                    && (option==null || option.equals(r.option)));
            case 2 -> recipes.stream().anyMatch(r -> id.equals(r.option)
                    && (input==null || input.equals(r.input)));
            default -> false;
        };
    }

    int destination(String id) {
        return destination(id,null,null);
    }

    int destination(String id,String input,String option) {
        if(fuels.containsKey(id)) return 0;
        boolean primary=accepts(1,id,input,option), secondary=accepts(2,id,input,option);
        return primary==secondary ? -1 : primary ? 1 : 2;
    }
}
