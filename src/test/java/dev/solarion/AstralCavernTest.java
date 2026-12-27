package dev.solarion;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public class AstralCavernTest {
    @Test
    public void corridorSharesBothFloorsAndProvidesHeadroom() {
        var layout = AstralCavernRules.DATA.layout();
        var a = new AstralCavernRules.ChamberNode(-24, -16, 0, 15, 10, 14);
        var b = new AstralCavernRules.ChamberNode(24, 0, 0, 14, 8, 16);
        long straight = Long.MIN_VALUE; // unitHash = 0.5
        for (int x = -24; x <= 24; x++) {
            int y = (int)Math.round(-16 + (x+24)/3.0) - 2;
            assertFalse(AstralCavernRules.insideCorridor(x, y-1, 0, a, b, straight, layout));
            for (int i = 0; i < 3; i++)
                assertTrue(AstralCavernRules.insideCorridor(x, y+i, 0, a, b, straight, layout));
        }
        for (var n : List.of(a,b)) {
            assertTrue(AstralCavernRules.insideChamber(n.cx(),n.cy()-2,0,n));
            assertFalse(AstralCavernRules.insideChamber(n.cx(),n.cy()-3,0,n));
        }
    }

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
                new AstralCavernRules.Portal(0, .5, 100, 3, 12, 2, 8, 24, 5, 4));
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

    @Test
    public void layoutCarvingHymetiusAndThreeEntitiesValid() throws IOException {
        var cfg = AstralCavernRules.load();
        var layout = cfg.layout();
        assertTrue(layout.cellSize() >= 24);
        assertTrue(layout.chamberMaxRadius() >= layout.chamberMinRadius());
        assertNotNull(cfg.mobs().starman());
        assertNotNull(cfg.mobs().outerFish());
        assertNotNull(cfg.mobs().gitogremitok());

        long seed = 424242L;
        var a = AstralCavernRules.chamberAt(seed, 0, 0, cfg.scenery().minY(), cfg.scenery().maxY(), layout);
        var b = AstralCavernRules.chamberAt(seed, 1, 0, cfg.scenery().minY(), cfg.scenery().maxY(), layout);
        assertTrue("Chamber center must be open", AstralCavernRules.insideChamber(a.cx(), a.cy(), a.cz(), a));
        assertTrue("Cardinal chambers must always connect", AstralCavernRules.hasCorridor(seed, 0, 0, 1, 0, layout));
        long eSeed = AstralCavernRules.edgeSeed(seed, 0, 0, 1, 0);
        // Sample along the connecting segment with bend offset at t=0.5
        double vx = b.cx() - a.cx(), vz = b.cz() - a.cz();
        double hLen = Math.hypot(vx, vz);
        double bend = ((((eSeed >>> 11) & ((1L << 53) - 1)) * 0x1.0p-53) * 2.0 - 1.0) * 6.5;
        double mx = (a.cx() + b.cx()) * 0.5 + (-vz / hLen) * bend;
        double my = (a.cy() + b.cy()) * 0.5;
        double mz = (a.cz() + b.cz()) * 0.5 + (vx / hLen) * bend;
        assertTrue("Midpoint of curved corridor must be open",
                AstralCavernRules.insideCorridor(mx, my, mz, a, b, eSeed, layout));

        // Hymetius in Wandering Portal
        var portalLoot = readText("/data/solarion/loot_tables/chests/wandering_portal.json");
        assertTrue("wandering_portal loot must include hymetius", portalLoot.contains("solarion:hymetius"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/models/item/hymetius.json"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/item/hymetius.png"));
        var hMeta = JsonParser.parseString(readText("/assets/solarion/textures/item/hymetius.png.mcmeta")).getAsJsonObject();
        assertTrue(hMeta.getAsJsonObject("animation").get("interpolate").getAsBoolean());

        // Three new entities: spawners, encounters, loot, eggs, textures, creative & lang
        var biome = readText("/data/solarion/worldgen/biome/astral_cavern.json");
        var creative = readText("/solarion-creative.json");
        var ja = JsonParser.parseString(readText("/assets/solarion/lang/ja_jp.json")).getAsJsonObject();
        var en = JsonParser.parseString(readText("/assets/solarion/lang/en_us.json")).getAsJsonObject();
        assertTrue(ja.has("item.solarion.hymetius") && en.has("item.solarion.hymetius"));
        assertTrue(creative.contains("\"hymetius\""));

        for (String id : List.of("starman", "outer_fish", "gitogremitok")) {
            assertTrue("biome spawner " + id, biome.contains("solarion:" + id));
            assertNotNull("encounter " + id, getClass().getResourceAsStream("/data/solarion/solarion_encounters/" + id + ".json"));
            assertNotNull("loot " + id, getClass().getResourceAsStream("/data/solarion/loot_tables/entities/" + id + ".json"));
            assertNotNull("egg model " + id, getClass().getResourceAsStream("/assets/solarion/models/item/" + id + "_spawn_egg.json"));
            assertNotNull("texture " + id, getClass().getResourceAsStream("/assets/solarion/textures/entity/" + id + ".png"));
            assertTrue("creative egg " + id, creative.contains("\"" + id + "_spawn_egg\""));
            assertTrue("ja entity " + id, ja.has("entity.solarion." + id));
            assertTrue("en entity " + id, en.has("entity.solarion." + id));
            assertTrue("ja egg " + id, ja.has("item.solarion." + id + "_spawn_egg"));
            assertTrue("en egg " + id, en.has("item.solarion." + id + "_spawn_egg"));
        }
        for (int i = 0; i < 4; i++) {
            assertNotNull("starman glow " + i, getClass().getResourceAsStream("/assets/solarion/textures/entity/starman_glow_" + i + ".png"));
        }
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/entity/outer_fish_glow.png"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/entity/gitogremitok_glow.png"));

        // Overhauled Gitogremitok: ~4 blocks tall, vertical colossal greatsword, 12-frame blade starlight
        assertTrue("Gitogremitok should be ~4 blocks tall", cfg.mobs().gitogremitok().height() >= 3.9f);
        var gGeo = JsonParser.parseString(readText("/assets/solarion/models/entity/gitogremitok.geo.json")).getAsJsonObject();
        boolean hasHilt = false, hasBlade = false;
        for (var el : gGeo.getAsJsonArray("parts")) {
            var p = el.getAsJsonObject();
            String pname = p.get("name").getAsString();
            if ("sword_hilt".equals(pname)) hasHilt = true;
            if ("sword_blade".equals(pname)) {
                hasBlade = true;
                var mainBox = p.getAsJsonArray("boxes").get(0).getAsJsonObject().getAsJsonArray("size");
                assertTrue("Greatsword blade must be vertical (height > thickness)",
                        mainBox.get(1).getAsFloat() > mainBox.get(0).getAsFloat());
            }
        }
        assertTrue("Missing sword_hilt bone", hasHilt);
        assertTrue("Missing sword_blade bone", hasBlade);

        byte[] frame0 = null, frame6 = null;
        for (int i = 0; i < 12; i++) {
            String fp = "/assets/solarion/textures/entity/gitogremitok_blade_stars_" + i + ".png";
            try (var in = getClass().getResourceAsStream(fp)) {
                assertNotNull("Missing blade starlight frame: " + fp, in);
                byte[] bytes = in.readAllBytes();
                var img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
                assertEquals(256, img.getWidth());
                assertEquals(256, img.getHeight());
                if (i == 0) frame0 = bytes;
                if (i == 6) frame6 = bytes;
            }
        }
        assertFalse("Blade starlight frames must animate across time", java.util.Arrays.equals(frame0, frame6));
    }

    @Test
    public void tzitzimitlAssetsBossBarSigilAndOrbTriggerAreComplete() throws IOException {
        var spec = AstralCavernRules.DATA.mobs().tzitzimitl();
        assertTrue(spec.hp() >= 300.0);
        assertTrue(spec.summonTicks() >= 20);
        assertTrue(spec.height() > 3.0f);

        // Floating Star Core must be pickaxe-mineable (and bare-hand breakable without requiresCorrectToolForDrops)
        var pickaxe = readText("/data/minecraft/tags/blocks/mineable/pickaxe.json");
        assertTrue("celestial_orb_block must be in pickaxe tag", pickaxe.contains("solarion:celestial_orb_block"));

        // 3D model + 256x256 base & glow textures
        var geo = JsonParser.parseString(readText("/assets/solarion/models/entity/tzitzimitl.geo.json")).getAsJsonObject();
        assertEquals(256, geo.getAsJsonArray("texture_size").get(0).getAsInt());
        assertTrue(geo.getAsJsonArray("parts").size() >= 6);
        for (String fp : List.of("/assets/solarion/textures/entity/tzitzimitl.png",
                "/assets/solarion/textures/entity/tzitzimitl_glow.png")) {
            try (var in = getClass().getResourceAsStream(fp)) {
                assertNotNull("Missing texture: " + fp, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(256, img.getWidth());
                assertEquals(256, img.getHeight());
            }
        }

        // Custom boss health bar theme & textures
        var theme = BossBars.DATA.themes().get(net.minecraft.resources.ResourceLocation.tryParse("solarion:tzitzimitl"));
        assertNotNull("Missing boss bar theme for tzitzimitl", theme);
        for (var pair : List.of(
                new Object[]{theme.ends(), 80, 40},
                new Object[]{theme.center(), 28, 13},
                new Object[]{theme.fill(), 192, 10})) {
            var rl = (net.minecraft.resources.ResourceLocation) pair[0];
            try (var in = getClass().getResourceAsStream("/assets/" + rl.getNamespace() + "/" + rl.getPath())) {
                assertNotNull("Missing boss bar image: " + rl, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(pair[1], img.getWidth());
                assertEquals(pair[2], img.getHeight());
            }
        }

        // Counter-rotating summon magic circle
        try (var reader = new InputStreamReader(
                java.util.Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var pattern = SigilArt.read(reader).compile("tzitzimitl_summon_sigil");
            assertEquals((double) spec.summonTicks(), pattern.style().assemble(), 0.01);
            boolean pos = false, neg = false;
            for (var piece : pattern.near()) {
                if (piece.part().idleSpin() > 0) pos = true;
                if (piece.part().idleSpin() < 0) neg = true;
            }
            assertTrue("tzitzimitl_summon_sigil must counter-rotate", pos && neg);
            assertTrue("tzitzimitl_summon_sigil scale should be compact", pattern.style().scale() <= 5.0);
        }

        // Cosmic Stable Audio SFX files & sounds.json entries
        var soundsJson = JsonParser.parseString(readText("/assets/solarion/sounds.json")).getAsJsonObject();
        for (String s : List.of("tzitzimitl_summon", "tzitzimitl_manifest", "tzitzimitl_planet_flare",
                "tzitzimitl_planet_aoe", "tzitzimitl_planet_barrier", "tzitzimitl_supernova")) {
            assertTrue("Missing sounds.json entry: " + s, soundsJson.has(s));
            assertNotNull("Missing OGG file: " + s, getClass().getResourceAsStream("/assets/solarion/sounds/" + s + ".ogg"));
        }

        // Animated drop items (32x384, 12 frames) & loot table (100% / 15% / 10%)
        var creative = readText("/solarion-creative.json");
        for (String mat : List.of("pseudo_neutron_star", "pseudo_black_hole")) {
            try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/" + mat + ".png")) {
                assertNotNull("Missing item texture: " + mat, in);
                var img = javax.imageio.ImageIO.read(in);
                assertEquals(32, img.getWidth());
                assertEquals(384, img.getHeight());
            }
            assertNotNull("Missing mcmeta: " + mat, getClass().getResourceAsStream("/assets/solarion/textures/item/" + mat + ".png.mcmeta"));
            assertNotNull("Missing item model: " + mat, getClass().getResourceAsStream("/assets/solarion/models/item/" + mat + ".json"));
            assertTrue("creative missing " + mat, creative.contains("\"" + mat + "\""));
        }
        var loot = readText("/data/solarion/loot_tables/entities/tzitzimitl.json");
        assertTrue(loot.contains("solarion:pseudo_neutron_star"));
        assertTrue(loot.contains("solarion:pseudo_black_hole"));
        assertTrue(loot.contains("0.15"));
        assertTrue(loot.contains("solarion:large_skill_crystal"));
        assertTrue(loot.contains("0.10"));
        assertTrue(spec.barrierHp() > 0 && spec.aoeRadius() > 2.0 && spec.supernovaTicks() >= 20);

        assertTrue(creative.contains("\"tzitzimitl_spawn_egg\""));
        assertTrue(readText("/solarion-guide.json").contains("\"solarion:tzitzimitl\""));
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
            assertTrue(locale + " entity.solarion.tzitzimitl", lang.has("entity.solarion.tzitzimitl"));
            assertTrue(locale + " entity.solarion.tzitzimitl_supernova", lang.has("entity.solarion.tzitzimitl_supernova"));
            assertTrue(locale + " message.solarion.tzitzimitl_awaken", lang.has("message.solarion.tzitzimitl_awaken"));
            assertTrue(locale + " item.solarion.tzitzimitl_spawn_egg", lang.has("item.solarion.tzitzimitl_spawn_egg"));
            assertTrue(locale + " item.solarion.pseudo_neutron_star", lang.has("item.solarion.pseudo_neutron_star"));
            assertTrue(locale + " item.solarion.pseudo_black_hole", lang.has("item.solarion.pseudo_black_hole"));
        }
    }
}
