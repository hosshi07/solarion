package dev.solarion;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

/** Headless verification for Light Meadow plants, harvest rules, models, worldgen clusters & recipes. */
public class LightMeadowPlantsTest {
    private static String readText(String path) throws IOException {
        try (var stream = LightMeadowPlantsTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing resource: " + path, stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void configAndHarvestRulesAreValid() {
        var cfg = MeadowPlantsRules.DATA;
        assertEquals(4, cfg.plants().size());
        assertTrue(MeadowPlantsRules.canHarvest(true));
        assertFalse(MeadowPlantsRules.canHarvest(false));
        for (var e : cfg.plants().entrySet()) {
            var spec = e.getValue();
            assertTrue(e.getKey() + " regrow", spec.regrowTicks() >= 200);
            for (int r = 0; r < 10; r++) {
                int y = MeadowPlantsRules.harvestYield(spec, r);
                assertTrue(e.getKey() + " yield in bounds", y >= spec.minYield() && y <= spec.maxYield());
            }
        }
        assertTrue("Butterfly grass should attract butterflies strongest",
                MeadowPlantsRules.plant("butterfly_grass").butterflyChance()
                        > MeadowPlantsRules.plant("light_bloom").butterflyChance() * 2.0);
        assertTrue(cfg.nectarVial().healAmount() > 0.0);
        assertTrue(cfg.rainbowBerryJam().nutrition() > cfg.rainbowBerry().nutrition());
        assertTrue(cfg.starlightLantern().lightLevel() >= 12);
    }

    @Test
    public void plantBlockstatesModelsAndLanternExist() throws IOException {
        for (String id : List.of("light_bloom", "healing_bellflower", "rainbow_berry_bush", "butterfly_grass")) {
            var bs = JsonParser.parseString(readText("/assets/solarion/blockstates/" + id + ".json"))
                    .getAsJsonObject().getAsJsonObject("variants");
            assertTrue(id + " mature=true", bs.has("mature=true"));
            assertTrue(id + " mature=false", bs.has("mature=false"));
            for (String state : List.of("mature", "immature")) {
                var model = JsonParser.parseString(readText("/assets/solarion/models/block/" + id + "_" + state + ".json"))
                        .getAsJsonObject();
                assertTrue(id + "_" + state + " must be 3D multi-element", model.getAsJsonArray("elements").size() >= 6);
            }
            assertNotNull("item model " + id, getClass().getResourceAsStream("/assets/solarion/models/item/" + id + ".json"));
            assertNotNull("loot table " + id, getClass().getResourceAsStream("/data/solarion/loot_tables/blocks/" + id + ".json"));
        }

        var lbs = JsonParser.parseString(readText("/assets/solarion/blockstates/starlight_lantern.json"))
                .getAsJsonObject().getAsJsonObject("variants");
        assertTrue(lbs.has("hanging=false"));
        assertTrue(lbs.has("hanging=true"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/models/block/starlight_lantern.json"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/models/block/starlight_lantern_hanging.json"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/models/item/starlight_lantern.json"));
        assertNotNull(getClass().getResourceAsStream("/data/solarion/loot_tables/blocks/starlight_lantern.json"));
    }

    @Test
    public void worldgenClustersPreserveExistingFeaturesAndItemsComplete() throws IOException {
        var biome = readText("/data/solarion/worldgen/biome/light_meadow.json");
        assertTrue("Preserve light_blooms", biome.contains("solarion:light_blooms"));
        for (String feat : List.of("healing_bellflower_clusters", "rainbow_berry_bush_clusters", "butterfly_grass_clusters")) {
            assertTrue("biome feature " + feat, biome.contains("solarion:" + feat));
            assertNotNull("configured " + feat, getClass().getResourceAsStream("/data/solarion/worldgen/configured_feature/" + feat + ".json"));
            assertNotNull("placed " + feat, getClass().getResourceAsStream("/data/solarion/worldgen/placed_feature/" + feat + ".json"));
        }
        assertNotNull("petal_vault untouched", getClass().getResourceAsStream("/data/solarion/worldgen/structure/petal_vault.json"));

        var creative = readText("/solarion-creative.json");
        var guide = readText("/solarion-guide.json");
        for (String item : List.of("flower_nectar", "nectar_vial", "starlight_pollen", "rainbow_berry", "rainbow_berry_jam")) {
            assertNotNull("icon " + item, getClass().getResourceAsStream("/assets/solarion/textures/item/" + item + ".png"));
            assertNotNull("item model " + item, getClass().getResourceAsStream("/assets/solarion/models/item/" + item + ".json"));
            assertTrue("creative " + item, creative.contains("\"" + item + "\""));
        }
        for (String rec : List.of("nectar_vial", "starlight_lantern", "rainbow_berry_jam")) {
            assertNotNull("recipe " + rec, getClass().getResourceAsStream("/data/solarion/recipes/" + rec + ".json"));
            assertTrue("guide " + rec, guide.contains("\"solarion:" + rec + "\""));
        }
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
            for (String k : List.of(
                    "block.solarion.healing_bellflower", "block.solarion.rainbow_berry_bush",
                    "block.solarion.butterfly_grass", "block.solarion.starlight_lantern",
                    "item.solarion.flower_nectar", "item.solarion.nectar_vial",
                    "item.solarion.starlight_pollen", "item.solarion.rainbow_berry",
                    "item.solarion.rainbow_berry_jam")) {
                assertTrue(locale + " missing " + k, lang.has(k));
            }
        }
    }
}
