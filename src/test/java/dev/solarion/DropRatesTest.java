package dev.solarion;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class DropRatesTest {
    @Test public void meadowBaseRates() throws Exception {
        try (var stream=getClass().getResourceAsStream("/data/solarion/loot_tables/entities/briar.json");
             var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)) {
            var rates=DropRates.parse(JsonParser.parseReader(reader).getAsJsonObject());
            assertEquals(1,rates.getDouble("minecraft:vine"),0);
            assertEquals(.25,rates.getDouble("minecraft:iron_ingot"),0);
        }
    }

    @Test public void uniformCountsAndUnresolvedConditions() {
        var rates=DropRates.parse(JsonParser.parseString("""
            {"pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:bone",
              "functions":[{"function":"minecraft:set_count","count":{"type":"minecraft:uniform","min":0,"max":2}}]}]},
              {"rolls":1,"conditions":[{"condition":"minecraft:entity_properties"}],
               "entries":[{"type":"minecraft:item","name":"minecraft:stick"}]}]}
            """).getAsJsonObject());
        assertEquals(2d/3,rates.getDouble("minecraft:bone"),1e-8);
        assertFalse(rates.contains("minecraft:stick"));
    }
}
