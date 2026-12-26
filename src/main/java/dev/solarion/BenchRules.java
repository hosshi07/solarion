package dev.solarion;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

record BenchRules(int capacity,Map<String,Integer> fuels,List<Recipe> recipes) {
    static final BenchRules DATA=load();

    record Recipe(String type,String input,String option,String output,int energy,int ticks) {
        String key() { return input+"|"+option+"|"+output+"|"+energy+"|"+ticks+"|"+type; }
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
    int destination(String id) {
        if(fuels.containsKey(id)) return 0;
        boolean input=false,option=false;
        for(var r:recipes) {
            input|=r.input.equals(id);
            option|=id.equals(r.option);
        }
        return input==option ? -1 : input ? 1 : 2;
    }
}
