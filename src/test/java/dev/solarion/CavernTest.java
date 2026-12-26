package dev.solarion;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class CavernTest {
    private static JsonObject resource(String name) throws IOException {
        try(var reader=new InputStreamReader(CavernTest.class.getResourceAsStream("/"+name+".json"), StandardCharsets.UTF_8)){
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test public void progressionReachesAllFourPrisms(){
        var rules=BenchRules.load();
        assertTrue(rules.fuels().containsKey("solarion:mana_core"));
        var azure=rules.match("solarion:pale_crystal",null);
        var violet=rules.match(azure.output(),"solarion:aether_bottle");
        var matrix=rules.match("solarion:crystal_shell",null);
        var pure=rules.match(violet.output(),matrix.output());
        assertEquals("solarion:pure_crystal",pure.output());
        assertNull(rules.match(violet.output(),null));
        for(var element:List.of("nature","space","order","chaos")){
            var recipe=rules.match(pure.output(),"solarion:"+element+"_essence");
            assertEquals("infuse",recipe.type());
            assertEquals("solarion:"+element+"_prism",recipe.output());
        }
    }

    @Test public void everyResidentHasCoreAndDistinctMaterial() throws IOException {
        var spawns=resource("data/solarion/worldgen/biome/magic_stone_cave").getAsJsonObject("spawners").getAsJsonArray("monster");
        assertEquals(5,spawns.size());
        for(var entry:spawns){
            String name=entry.getAsJsonObject().get("type").getAsString().split(":")[1];
            String table=resource("data/solarion/loot_tables/entities/"+name).toString();
            assertTrue(table.contains("solarion:mana_core"));
            assertTrue(table.contains(name.equals("shard_beetle")?"crystal_shell":name.replace("_elemental","_essence")));
            assertFalse(table.contains("pure_crystal"));
        }
    }

    @Test public void castleSealChance() throws IOException {
        assertEquals(.02,resource("solarion-castle").get("returnChance").getAsDouble(),0);
    }
}
