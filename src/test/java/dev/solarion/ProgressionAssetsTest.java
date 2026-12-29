package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/** Pure resource, UV, aura-atlas, icon-diversity, animation-helper, and localization checks. */
public class ProgressionAssetsTest {
    private static JsonObject readJson(String path) throws IOException {
        try (var in = ProgressionAssetsTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing JSON: " + path, in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage readPng(String path) throws IOException {
        try (var in = ProgressionAssetsTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing PNG: " + path, in);
            var img = ImageIO.read(in);
            assertNotNull("Unreadable PNG: " + path, img);
            return img;
        }
    }

    @Test
    public void evolutionPartsGeoAndTexturesValid() throws IOException {
        var geo = readJson("/assets/solarion/models/entity/evolution_parts.geo.json");
        int tw = geo.getAsJsonArray("texture_size").get(0).getAsInt();
        int th = geo.getAsJsonArray("texture_size").get(1).getAsInt();
        assertEquals(256, tw);
        assertEquals(256, th);

        var groups = new HashMap<String, JsonObject>();
        for (var el : geo.getAsJsonArray("groups")) {
            var g = el.getAsJsonObject();
            groups.put(g.get("name").getAsString(), g);
        }

        Map<String, String> expectedAttach = Map.ofEntries(
                Map.entry("NATURE", "body"),
                Map.entry("NATURE_FEET", "feet"),
                Map.entry("NATURE_EXTRA", "body"),
                Map.entry("NATURE_FEET_EXTRA", "feet"),
                Map.entry("SPACE", "body"),
                Map.entry("SPACE_RIFTS", "body"),
                Map.entry("SPACE_EXTRA", "body"),
                Map.entry("ORDER", "head"),
                Map.entry("ORDER_FEATHERS", "body"),
                Map.entry("ORDER_EXTRA", "head"),
                Map.entry("ORDER_FEATHERS_EXTRA", "body"),
                Map.entry("CHAOS", "trail"),
                Map.entry("CHAOS_ORNAMENTS", "trail"),
                Map.entry("CHAOS_EXTRA", "trail")
        );
        Set<String> validZones = Set.of("head", "body", "feet", "trail");

        for (var entry : expectedAttach.entrySet()) {
            String name = entry.getKey();
            assertTrue("Missing group " + name, groups.containsKey(name));
            var g = groups.get(name);
            String attach = g.get("attach").getAsString();
            assertTrue("Invalid attach zone for " + name + ": " + attach, validZones.contains(attach));
            assertEquals("Unexpected attach zone for " + name, entry.getValue(), attach);
            assertTrue(name + " expected at least 3 boxes", g.getAsJsonArray("boxes").size() >= 3);
            for (var bEl : g.getAsJsonArray("boxes")) {
                var uv = bEl.getAsJsonObject().getAsJsonArray("uv");
                int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
                assertTrue(name + " UV out of bounds", u >= 0 && u < tw && v >= 0 && v < th);
            }
        }

        var tex = readPng("/assets/solarion/textures/entity/evolution_parts.png");
        var glow = readPng("/assets/solarion/textures/entity/evolution_parts_glow.png");
        assertEquals(256, tex.getWidth());
        assertEquals(256, tex.getHeight());
        assertEquals(256, glow.getWidth());
        assertEquals(256, glow.getHeight());
        assertTrue("evolution_parts.png has no opaque pixels", countOpaque(tex) > 200);
        assertTrue("evolution_parts_glow.png has no glowing pixels", countOpaque(glow) > 20);
        assertTrue("glow should be selective (much fewer opaque pixels than base)",
                countOpaque(glow) < countOpaque(tex) / 2);
    }

    @Test
    public void evolutionAuraAtlasHasFourAffinitiesByFourSprites() throws IOException {
        var aura = readPng("/assets/solarion/textures/entity/evolution_aura.png");
        var auraGlow = readPng("/assets/solarion/textures/entity/evolution_aura_glow.png");
        assertEquals(64, aura.getWidth());
        assertEquals(64, aura.getHeight());
        assertEquals(64, auraGlow.getWidth());
        assertEquals(64, auraGlow.getHeight());

        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                int opaque = countOpaqueRegion(aura, col * 16, row * 16, 16, 16);
                assertTrue("Aura sprite empty at row=" + row + " col=" + col, opaque >= 10);
            }
            int glowCount = countOpaqueRegion(auraGlow, 0, row * 16, 64, 16);
            assertTrue("Aura glow row " + row + " should have pinpoint accents", glowCount >= 2 && glowCount <= 30);
        }
    }

    @Test
    public void evolutionClientVisualHelpersStayBounded() {
        assertEquals(0f, EvolutionClient.stackBoost(0), 1e-6f);
        assertEquals(0f, EvolutionClient.stackBoost(1), 1e-6f);
        assertTrue(EvolutionClient.stackBoost(2) > 0f);
        assertEquals(0.14f, EvolutionClient.stackBoost(20), 1e-6f);

        for (int t = 0; t < 120; t++) {
            float p = EvolutionClient.orderPulse(t);
            assertTrue("orderPulse out of [0,1]: " + p, p >= 0f && p <= 1f);
        }
        assertEquals(EvolutionClient.orderPulse(0f), EvolutionClient.orderPulse(40f), 1e-4f);

        var samples = new HashSet<Integer>();
        for (int t = 0; t < 120; t++) {
            float f = EvolutionClient.chaosFlicker(t, 3);
            assertTrue("chaosFlicker out of [0.18,1]: " + f, f >= 0.18f && f <= 1.0f);
            samples.add(Math.round(f * 20f));
        }
        assertTrue("chaosFlicker should vary across time", samples.size() >= 5);

        float[] clamped = EvolutionClient.clampTrailDelta(5.0, -3.0, 5.0);
        assertTrue(Math.hypot(clamped[0], clamped[2]) <= 0.851);
        assertEquals(-0.75f, clamped[1], 1e-5f);
    }

    @Test
    public void renewalAndAllBossRevivalIconsAreRichAndUnique() throws IOException {
        var ids = new ArrayList<String>();
        ids.add("renewal_dew");
        try (var in = ProgressionAssetsTest.class.getResourceAsStream("/solarion-revival.json")) {
            assertNotNull("Missing /solarion-revival.json", in);
            JsonArray arr = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
            for (var el : arr) {
                ids.add(el.getAsJsonObject().get("item").getAsString());
            }
        }
        assertEquals("Expected renewal_dew + 9 boss revival items", 10, ids.size());

        var seenPixels = new HashSet<Integer>();
        var ja = readJson("/assets/solarion/lang/ja_jp.json");
        var en = readJson("/assets/solarion/lang/en_us.json");

        for (String id : ids) {
            assertNotNull("Missing item model: " + id,
                    ProgressionAssetsTest.class.getResourceAsStream("/assets/solarion/models/item/" + id + ".json"));
            var im = readPng("/assets/solarion/textures/item/" + id + ".png");
            assertEquals(id + " width", 32, im.getWidth());
            assertEquals(id + " height", 32, im.getHeight());

            var colors = new HashSet<Integer>();
            int[] pixels = im.getRGB(0, 0, 32, 32, null, 0, 32);
            for (int argb : pixels) {
                if (((argb >>> 24) & 0xFF) > 180) colors.add(argb & 0xFFFFFF);
            }
            assertTrue(id + " expected >= 15 distinct opaque colors, got " + colors.size(), colors.size() >= 15);
            assertTrue(id + " appears duplicated with another icon", seenPixels.add(Arrays.hashCode(pixels)));

            assertTrue("ja_jp missing item.solarion." + id, ja.has("item.solarion." + id));
            assertTrue("ja_jp missing tooltip.solarion." + id, ja.has("tooltip.solarion." + id));
            assertTrue("en_us missing item.solarion." + id, en.has("item.solarion." + id));
            assertTrue("en_us missing tooltip.solarion." + id, en.has("tooltip.solarion." + id));
        }

        for (String aff : List.of("nature", "space", "order", "chaos")) {
            assertTrue("ja_jp missing evolution.solarion." + aff, ja.has("evolution.solarion." + aff));
            assertTrue("en_us missing evolution.solarion." + aff, en.has("evolution.solarion." + aff));
        }
    }

    private static int countOpaque(BufferedImage img) {
        return countOpaqueRegion(img, 0, 0, img.getWidth(), img.getHeight());
    }

    private static int countOpaqueRegion(BufferedImage img, int x0, int y0, int w, int h) {
        int n = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 40) n++;
            }
        }
        return n;
    }
}
