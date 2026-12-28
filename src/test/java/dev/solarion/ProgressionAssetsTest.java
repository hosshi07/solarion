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
import java.util.Objects;

import static org.junit.Assert.*;

/** Pure resource, UV, icon-diversity, and localization checks for Player Progression assets. */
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
        for (String base : List.of("NATURE", "SPACE", "ORDER", "CHAOS")) {
            assertTrue("Missing base group " + base, groups.containsKey(base));
            assertTrue("Missing extra group " + base + "_EXTRA", groups.containsKey(base + "_EXTRA"));
            assertTrue(base + " expected >= 8 sculpted boxes", groups.get(base).getAsJsonArray("boxes").size() >= 8);
            assertTrue(base + "_EXTRA expected >= 4 sculpted boxes", groups.get(base + "_EXTRA").getAsJsonArray("boxes").size() >= 4);
            String attach = groups.get(base).get("attach").getAsString();
            assertTrue("Invalid attach zone: " + attach, "head".equals(attach) || "body".equals(attach));
            for (var bEl : groups.get(base).getAsJsonArray("boxes")) {
                var uv = bEl.getAsJsonObject().getAsJsonArray("uv");
                int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
                assertTrue(base + " UV out of bounds", u >= 0 && u < tw && v >= 0 && v < th);
            }
        }
        assertEquals("SPACE", "body", groups.get("SPACE").get("attach").getAsString());

        var tex = readPng("/assets/solarion/textures/entity/evolution_parts.png");
        var glow = readPng("/assets/solarion/textures/entity/evolution_parts_glow.png");
        assertEquals(256, tex.getWidth());
        assertEquals(256, tex.getHeight());
        assertEquals(256, glow.getWidth());
        assertEquals(256, glow.getHeight());
        assertTrue("evolution_parts.png has no opaque pixels", countOpaque(tex) > 100);
        assertTrue("evolution_parts_glow.png has no glowing pixels", countOpaque(glow) > 50);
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
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 40) n++;
            }
        }
        return n;
    }
}
