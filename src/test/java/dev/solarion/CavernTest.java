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

    @Test public void cavernRecipesAndConsumablesAreValid() throws IOException {
        var cfg = FormDefinitions.read("/solarion-cavern-consumables.json", StoneCave.ConsumableRules.class);
        assertEquals(0.10, cfg.manaPotionPercent(), 1e-6);
        assertEquals(10.0, cfg.blessingHeal(), 1e-6);
        assertEquals(20, cfg.blessingHunger());
        assertEquals(20.0, cfg.blessingSaturation(), 1e-6);

        var travel = resource("data/solarion/recipes/travel_crystal");
        assertEquals("solarion:travel_crystal", travel.getAsJsonObject("result").get("item").getAsString());
        assertEquals(" G ", travel.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("GPG", travel.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("III", travel.getAsJsonArray("pattern").get(2).getAsString());

        var potion = resource("data/solarion/recipes/mana_potion");
        assertEquals("solarion:mana_potion", potion.getAsJsonObject("result").get("item").getAsString());
        assertEquals("GMG", potion.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals(" G ", potion.getAsJsonArray("pattern").get(2).getAsString());

        var blessing = resource("data/solarion/recipes/abundant_blessing");
        assertEquals("solarion:abundant_blessing", blessing.getAsJsonObject("result").get("item").getAsString());
        assertEquals(" M ", blessing.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals(" N ", blessing.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals(" G ", blessing.getAsJsonArray("pattern").get(2).getAsString());

        for (String name : List.of("mana_potion", "abundant_blessing")) {
            try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/" + name + ".png")) {
                assertNotNull("Missing consumable texture: " + name, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(32, img.getWidth());
                assertEquals(256, img.getHeight());
            }
            assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/" + name + ".png.mcmeta"));
            assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/models/item/" + name + ".json"));
        }
    }

    @Test public void magicSwordAssetsAndConfigAreValid() throws IOException {
        var cfg = FormDefinitions.read("/solarion-magic-swords.json", StoneCave.MagicSwordRules.class);
        assertTrue(cfg.attackDamage() > 6.0);
        assertTrue(cfg.durability() > 250);
        for (String el : List.of("nature", "space", "order", "chaos")) {
            String name = el + "_magic_sword";
            try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/" + name + ".png")) {
                assertNotNull("Missing sword texture: " + name, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(32, img.getWidth());
                assertEquals(256, img.getHeight());
            }
            assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/" + name + ".png.mcmeta"));
            var model = resource("assets/solarion/models/item/" + name);
            assertEquals("minecraft:item/handheld", model.get("parent").getAsString());
        }
    }

    @Test public void whiteBoxConfigRecipeAndAssetsAreValid() throws IOException {
        var cfg = FormDefinitions.read("/solarion-white-box.json", WhiteBox.Rules.class);
        assertTrue(cfg.durationTicks() >= 20);
        assertTrue(cfg.openRange() >= 2.0);
        assertEquals(18, WhiteBoxMenu.SIZE);

        var recipe = resource("data/solarion/recipes/white_box");
        assertEquals("solarion:white_box", recipe.getAsJsonObject("result").get("item").getAsString());
        assertEquals("GOG", recipe.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("G G", recipe.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("GSG", recipe.getAsJsonArray("pattern").get(2).getAsString());

        try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/white_box.png")) {
            assertNotNull(in);
            var img = javax.imageio.ImageIO.read(in);
            assertEquals(32, img.getWidth());
            assertEquals(256, img.getHeight());
        }
        assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/white_box.png.mcmeta"));
        assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/models/item/white_box.json"));
        for (String ent : List.of("white_box", "white_box_glow")) {
            try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/entity/" + ent + ".png")) {
                assertNotNull(in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(128, img.getWidth());
                assertEquals(128, img.getHeight());
            }
        }
        try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/gui/white_box.png")) {
            assertNotNull(in);
            var img = javax.imageio.ImageIO.read(in);
            assertEquals(176, img.getWidth());
            assertEquals(164, img.getHeight());
        }
    }

    @Test public void purpleBoxCapacityAndAssetsAreValid() throws IOException {
        assertEquals(36, PurpleBoxMenu.SIZE);
        assertEquals(WhiteBoxMenu.SIZE * 2, PurpleBoxMenu.SIZE);
        try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/purple_box.png")) {
            assertNotNull(in);
            var img = javax.imageio.ImageIO.read(in);
            assertEquals(32, img.getWidth());
            assertEquals(256, img.getHeight());
        }
        assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/textures/item/purple_box.png.mcmeta"));
        assertNotNull(CavernTest.class.getResourceAsStream("/assets/solarion/models/item/purple_box.json"));
        try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/entity/purple_box.png")) {
            assertNotNull(in);
            var img = javax.imageio.ImageIO.read(in);
            assertEquals(128, img.getWidth());
            assertEquals(128, img.getHeight());
        }
        for (int i = 0; i < 8; i++) {
            try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/entity/purple_box_glow_" + i + ".png")) {
                assertNotNull("Missing glow frame " + i, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(128, img.getWidth());
                assertEquals(128, img.getHeight());
            }
        }
        try (var in = CavernTest.class.getResourceAsStream("/assets/solarion/textures/gui/purple_box.png")) {
            assertNotNull(in);
            var img = javax.imageio.ImageIO.read(in);
            assertEquals(176, img.getWidth());
            assertEquals(200, img.getHeight());
        }
    }
}
