package dev.solarion;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public class AstralCavernTest {
    private static final List<String> BLOCKS = List.of(
            "astral_voidstone", "starflow_stone", "nebula_crystal_block", "stardust_moss",
            "star_rift_block", "starlight_cluster", "celestial_orb_block", "stardust_vine"
    );

    private static final List<String> ANIMATED_TEXTURES = List.of(
            "astral_voidstone", "starflow_stone", "nebula_crystal_block",
            "stardust_moss_top", "stardust_moss_side",
            "star_rift_frame", "star_rift_item",
            "starlight_cluster", "celestial_orb_core", "celestial_orb_ring",
            "stardust_vine", "stardust_vine_tip"
    );

    private static String readText(String path) throws IOException {
        try (var stream = AstralCavernTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing resource: " + path, stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void portalRulesAndRewardsAreAvailable() throws IOException {
        var cfg = AstralCavernRules.load();
        assertTrue(cfg.gravityFactor() > 0 && cfg.gravityFactor() < 1);
        assertTrue(cfg.portal().separation() >= cfg.portal().maxRange()*2);
        assertThrows(IllegalArgumentException.class, () ->
                new AstralCavernRules.Portal(0, .5, 100, 3, 12, 2, 8, 24, 4));
        var pools = JsonParser.parseString(readText("/data/solarion/loot_tables/chests/wandering_portal.json"))
                .getAsJsonObject().getAsJsonArray("pools");
        assertTrue(pools.toString().contains("minecraft:amethyst_shard"));
        for (String item : List.of("stardust", "comet_shard", "nebula_pearl")) {
            assertTrue(pools.toString().contains("solarion:"+item));
            assertTrue(readText("/assets/solarion/models/item/"+item+".json").contains("solarion:item/"+item));
            assertNotNull(getClass().getResource("/assets/solarion/textures/item/"+item+".png"));
            for (String locale : List.of("ja_jp","en_us"))
                assertTrue(readText("/assets/solarion/lang/"+locale+".json").contains("item.solarion."+item));
        }
    }

    @Test
    public void configLoadsAndStaysUnderground() {
        var cfg = AstralCavernRules.load();
        assertTrue("Astral cavern must be underground-only (depthMin >= 0.25)", cfg.climate().depthMin() >= 0.25f);
        assertTrue(cfg.climate().depthMax() > cfg.climate().depthMin());
        assertTrue(cfg.scenery().maxY() > cfg.scenery().minY());
        assertTrue(cfg.fog().farDistance() > cfg.fog().nearDistance());
        assertTrue(cfg.lights().celestialOrb() == 15);
    }

    @Test
    public void worldgenJsonReferencesFeatureAndParticle() throws IOException {
        var biome = JsonParser.parseString(readText("/data/solarion/worldgen/biome/astral_cavern.json")).getAsJsonObject();
        var effects = biome.getAsJsonObject("effects");
        assertEquals("solarion:astral_star",
                effects.getAsJsonObject("particle").getAsJsonObject("options").get("type").getAsString());
        assertTrue(biome.getAsJsonArray("features").toString().contains("solarion:astral_cavern_scenery"));

        var configured = JsonParser.parseString(readText("/data/solarion/worldgen/configured_feature/astral_cavern_scenery.json")).getAsJsonObject();
        assertEquals("solarion:astral_cavern_scenery", configured.get("type").getAsString());

        var placed = JsonParser.parseString(readText("/data/solarion/worldgen/placed_feature/astral_cavern_scenery.json")).getAsJsonObject();
        assertEquals("solarion:astral_cavern_scenery", placed.get("feature").getAsString());
        assertFalse("Placed feature must not gate underground biome at Y=0",
                placed.getAsJsonArray("placement").toString().contains("minecraft:biome"));
    }

    @Test
    public void locateHelpersSeparateMagicStoneCaveAndAstralCavern() throws IOException {
        var cavernCfg = JsonParser.parseString(readText("/solarion-cavern.json")).getAsJsonObject();
        int spacing = cavernCfg.get("spacing").getAsInt();
        int radius = cavernCfg.get("radius").getAsInt();
        int landing = cavernCfg.get("landing").getAsInt();
        java.util.function.BiFunction<Integer, Integer, net.minecraft.core.BlockPos> mockGrid =
                (gx, gz) -> new net.minecraft.core.BlockPos(gx * spacing + spacing / 2, 0, gz * spacing + spacing / 2);

        var origin = new net.minecraft.core.BlockPos(spacing + spacing / 2 + 40, 64, spacing / 2 - 30);
        var nearest = AstralCavernRules.nearestCave(spacing, landing, origin, mockGrid);
        assertEquals("magic_stone_cave X", spacing + spacing / 2, nearest.getX());
        assertEquals("magic_stone_cave Z", spacing / 2, nearest.getZ());
        assertEquals("magic_stone_cave Y should match landing height", landing, nearest.getY());
        assertTrue("Cavern center must be inside exclusion footprint",
                AstralCavernRules.insideCave(spacing, radius, nearest.getX(), nearest.getZ(), mockGrid));
        assertTrue("Point within cavern radius + margin must be excluded",
                AstralCavernRules.insideCave(spacing, radius, nearest.getX() + radius, nearest.getZ(), mockGrid));
        assertTrue("Point within exclusion margin must be excluded",
                AstralCavernRules.insideCave(spacing, radius,
                        nearest.getX() + radius + AstralCavernRules.CAVERN_EXCLUSION_MARGIN - 1, nearest.getZ(), mockGrid));
        assertFalse("Midpoint between grid cells must be outside exclusion footprint",
                AstralCavernRules.insideCave(spacing, radius,
                        nearest.getX() + spacing / 2, nearest.getZ() + spacing / 2, mockGrid));
    }

    @Test
    public void allBlocksHaveModelsAnimatedTexturesCreativeTabAndLang() throws IOException {
        var creative = readText("/solarion-creative.json");
        var ja = JsonParser.parseString(readText("/assets/solarion/lang/ja_jp.json")).getAsJsonObject();
        var en = JsonParser.parseString(readText("/assets/solarion/lang/en_us.json")).getAsJsonObject();

        assertTrue("ja biome name", ja.has("biome.solarion.astral_cavern"));
        assertTrue("en biome name", en.has("biome.solarion.astral_cavern"));

        for (String id : BLOCKS) {
            assertNotNull("blockstate " + id, AstralCavernTest.class.getResourceAsStream("/assets/solarion/blockstates/" + id + ".json"));
            assertNotNull("block model " + id, AstralCavernTest.class.getResourceAsStream("/assets/solarion/models/block/" + id + ".json"));
            assertNotNull("item model " + id, AstralCavernTest.class.getResourceAsStream("/assets/solarion/models/item/" + id + ".json"));
            assertTrue("creative tab " + id, creative.contains("\"" + id + "\""));
            assertTrue("ja block " + id, ja.has("block.solarion." + id));
            assertTrue("en block " + id, en.has("block.solarion." + id));
        }

        for (String tex : ANIMATED_TEXTURES) {
            assertNotNull("texture " + tex, AstralCavernTest.class.getResourceAsStream("/assets/solarion/textures/block/" + tex + ".png"));
            var meta = JsonParser.parseString(readText("/assets/solarion/textures/block/" + tex + ".png.mcmeta")).getAsJsonObject();
            assertTrue("interpolate " + tex, meta.getAsJsonObject("animation").get("interpolate").getAsBoolean());
        }

        var particle = JsonParser.parseString(readText("/assets/solarion/particles/astral_star.json")).getAsJsonObject();
        assertEquals(4, particle.getAsJsonArray("textures").size());
        for (int i = 0; i < 4; i++) {
            assertNotNull("particle frame " + i, AstralCavernTest.class.getResourceAsStream("/assets/solarion/textures/particle/astral_star_" + i + ".png"));
        }
    }
}
