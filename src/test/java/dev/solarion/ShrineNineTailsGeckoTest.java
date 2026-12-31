package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ShrineNineTailsGeckoTest {
    private JsonObject asset(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/solarion/" + path)) {
            assertNotNull(path, stream);
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void geoPreservesAll99CubesAndOriginalAssetsRemainIntact() throws IOException {
        var srcParts = asset("models/entity/shrine_nine_tails.geo.json").getAsJsonArray("parts");
        int srcCubes = 0;
        for (var p : srcParts) srcCubes += p.getAsJsonObject().getAsJsonArray("boxes").size();
        assertEquals("Original Nine-Tailed Fox cube count", 99, srcCubes);

        var bones = asset("geo/shrine_nine_tails.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var names = new HashSet<String>();
        int outCubes = 0;
        for (var el : bones) {
            var b = el.getAsJsonObject();
            assertTrue(names.add(b.get("name").getAsString()));
            if (b.has("cubes")) outCubes += b.getAsJsonArray("cubes").size();
        }
        assertEquals("Converted GeckoLib geo must preserve exact cube count", srcCubes, outCubes);

        for (String req : List.of(
                "root", "body", "head", "ear_left", "ear_right", "head_halo",
                "shide_left", "shide_right", "orb_left", "orb_right",
                "front_left_leg", "front_right_leg", "back_left_leg", "back_right_leg")) {
            assertTrue("Missing bone: " + req, names.contains(req));
        }
        for (int i = 0; i < 9; i++) {
            assertTrue("tail_" + i, names.contains("tail_" + i));
            assertTrue("tail_" + i + "_mid", names.contains("tail_" + i + "_mid"));
            assertTrue("tail_" + i + "_tip", names.contains("tail_" + i + "_tip"));
        }
        for (var el : bones) {
            var b = el.getAsJsonObject();
            if (b.has("parent")) assertTrue(names.contains(b.get("parent").getAsString()));
        }

        // Untouched source textures must exist
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/entity/shrine_nine_tails.png"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/entity/shrine_nine_tails_glow.png"));
    }

    @Test public void clipsAreCompleteSeamlessAndPhaseStaggeredAcrossTails() throws IOException {
        var bones = asset("geo/shrine_nine_tails.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var validBones = new HashSet<String>();
        for (var el : bones) validBones.add(el.getAsJsonObject().get("name").getAsString());

        var clips = asset("animations/shrine_nine_tails.animation.json").getAsJsonObject("animations");
        for (String name : List.of(
                "idle", "walk", "hurt", "death",
                "attack_foxfire", "attack_clones", "attack_illusion", "attack_tail_sweep")) {
            var clip = clips.getAsJsonObject("animation.shrine_nine_tails." + name);
            assertNotNull("Missing clip " + name, clip);
            assertTrue(clip.get("animation_length").getAsDouble() > 0);
            var tracks = clip.getAsJsonObject("bones");
            assertFalse(tracks.keySet().isEmpty());
            for (String bone : tracks.keySet()) assertTrue(name + "/" + bone, validBones.contains(bone));
        }

        // Seamless loop checks for idle and walk
        for (String name : List.of("idle", "walk")) {
            var clip = clips.getAsJsonObject("animation.shrine_nine_tails." + name);
            String endKey = formatKey(clip.get("animation_length").getAsDouble());
            var cBones = clip.getAsJsonObject("bones");
            for (String b : cBones.keySet()) {
                var chs = cBones.getAsJsonObject(b);
                for (String ch : chs.keySet()) {
                    var map = chs.getAsJsonObject(ch);
                    JsonArray a0 = map.getAsJsonArray("0.0");
                    JsonArray a1 = map.getAsJsonArray(endKey);
                    assertNotNull(name + "/" + b + "/" + ch + " missing 0.0", a0);
                    assertNotNull(name + "/" + b + "/" + ch + " missing " + endKey, a1);
                    for (int i = 0; i < 3; i++) {
                        // Allow full 360-degree spin wrap on halo and orbs
                        double v0 = a0.get(i).getAsDouble();
                        double v1 = a1.get(i).getAsDouble();
                        double diff = Math.abs(v1 - v0) % 360.0;
                        diff = Math.min(diff, 360.0 - diff);
                        assertEquals(name + "/" + b + "/" + ch + "[" + i + "]", 0.0, diff, 0.05);
                    }
                }
            }
        }

        // Phase desync across tail segments and across different tails
        var idleBones = clips.getAsJsonObject("animation.shrine_nine_tails.idle").getAsJsonObject("bones");
        assertTrajectoriesDiffer(idleBones, "tail_0", "tail_0_mid");
        assertTrajectoriesDiffer(idleBones, "tail_0_mid", "tail_0_tip");
        assertTrajectoriesDiffer(idleBones, "tail_0", "tail_4");
    }

    @Test public void clipTickMapsAllFourBossActionsMonotonically() {
        assertNull(ShrineNineTailsMotion.attackClip(0));
        for (int action = 1; action <= 4; action++) {
            assertNotNull(ShrineNineTailsMotion.attackClip(action));
            double len = ShrineNineTailsMotion.clipLengthTicks(action);
            assertTrue(len > 0);
            assertEquals(0.0, ShrineNineTailsMotion.clipTick(action, 0.0, 24), 1e-6);
            assertEquals(len, ShrineNineTailsMotion.clipTick(action, 24.0, 24), 1e-6);
            assertEquals(len, ShrineNineTailsMotion.clipTick(action, 40.0, 24), 1e-6);
            double prev = -1.0;
            for (double t = 0; t <= 24; t += 0.5) {
                double cur = ShrineNineTailsMotion.clipTick(action, t, 24);
                assertTrue(cur >= prev && cur <= len);
                prev = cur;
            }
        }
    }

    private static String formatKey(double t) {
        String s = String.format(java.util.Locale.ROOT, "%.2f", t).replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.contains(".") ? s : s + ".0";
    }

    private static void assertTrajectoriesDiffer(JsonObject bones, String a, String b) {
        var ra = bones.getAsJsonObject(a).getAsJsonObject("rotation");
        var rb = bones.getAsJsonObject(b).getAsJsonObject("rotation");
        double maxDiff = 0.0;
        for (String k : ra.keySet()) {
            if (!rb.has(k)) continue;
            var va = ra.getAsJsonArray(k);
            var vb = rb.getAsJsonArray(k);
            for (int i = 0; i < 3; i++) {
                maxDiff = Math.max(maxDiff, Math.abs(va.get(i).getAsDouble() - vb.get(i).getAsDouble()));
            }
        }
        assertTrue("Expected phase stagger between " + a + " and " + b, maxDiff > 1.0);
    }
}
