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

    @Test public void cavernVisualOverhaulAndRenamesAreValid() throws IOException {
        for (String name : List.of("nature_elemental", "space_elemental", "order_elemental", "chaos_elemental")) {
            for (String suffix : List.of("", "_glow")) {
                try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/entity/" + name + suffix + ".png")) {
                    assertNotNull("Missing elemental texture: " + name + suffix, in);
                    var img = javax.imageio.ImageIO.read(in);
                    assertEquals(256, img.getWidth());
                    assertEquals(256, img.getHeight());
                }
            }
        }
        for (String fluid : List.of("aether_still", "aether_flow")) {
            try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/block/" + fluid + ".png")) {
                assertNotNull("Missing fluid texture: " + fluid, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(32, img.getWidth());
                assertEquals(512, img.getHeight());
            }
            assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/textures/block/" + fluid + ".png.mcmeta"));
        }
        for (String item : List.of(
                "crystal_shell", "luminous_matrix", "aether_bottle", "aether_bucket",
                "mana_core", "pure_crystal", "mana_concentrate",
                "nature_essence", "space_essence", "order_essence", "chaos_essence",
                "nature_prism", "space_prism", "order_prism", "chaos_prism")) {
            try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/" + item + ".png")) {
                assertNotNull("Missing item icon: " + item, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(32, img.getWidth());
                assertTrue(img.getHeight() >= 32);
            }
        }
        var jp = resource("assets/solarion/lang/ja_jp");
        assertEquals("高濃度ガラス", jp.get("item.solarion.luminous_matrix").getAsString());
        assertEquals("エーテル", jp.get("fluid_type.solarion.aether").getAsString());
        assertEquals("エーテル", jp.get("block.solarion.aether").getAsString());
        assertEquals("エーテルの瓶", jp.get("item.solarion.aether_bottle").getAsString());
        assertEquals("エーテル入りバケツ", jp.get("item.solarion.aether_bucket").getAsString());
        assertTrue(CastleStage3.isElisabethBossBarVisible(null));
    }
}
