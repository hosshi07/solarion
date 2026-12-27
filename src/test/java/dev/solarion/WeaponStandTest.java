package dev.solarion;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class WeaponStandTest {
    @Test public void recipeAndDiscoveryAgree() throws IOException {
        try(var in=getClass().getResourceAsStream("/data/solarion/recipes/weapon_stand.json")){
            var recipe=JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();
            var id=recipe.getAsJsonObject("result").get("item").getAsString();
            var counts=new java.util.HashMap<String,Integer>();
            for(var row:recipe.getAsJsonArray("pattern"))
                for(char c:row.getAsString().toCharArray())
                    counts.merge(recipe.getAsJsonObject("key").getAsJsonObject(""+c).get("item").getAsString(),1,Integer::sum);
            assertEquals(Map.of("solarion:space_essence",1,"minecraft:cobblestone",5),counts);
            var entry=GuideData.DATA.recipes().stream().filter(r->r.item().equals(id)).findFirst().orElseThrow();
            assertEquals(counts,entry.materials());
        }
    }
}
