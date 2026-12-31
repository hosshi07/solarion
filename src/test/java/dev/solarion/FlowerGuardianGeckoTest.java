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

public class FlowerGuardianGeckoTest {
    private JsonObject asset(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/solarion/" + path)) {
            assertNotNull(path, stream);
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void geoHasRequiredBonesAndLegacyFallbackAssetsExist() throws IOException {
        var bones = asset("geo/flower_guardian.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var names = new HashSet<String>();
        for (var el : bones) {
            var b = el.getAsJsonObject();
            assertTrue(names.add(b.get("name").getAsString()));
        }
        assertTrue(names.contains("root"));
        assertTrue(names.contains("stem"));
        assertTrue(names.contains("crown"));
        for (int i = 0; i < 8; i++) assertTrue("leaf_" + i, names.contains("leaf_" + i));
        for (int i = 0; i < 12; i++) assertTrue("petal_" + i, names.contains("petal_" + i));

        for (var el : bones) {
            var b = el.getAsJsonObject();
            if (b.has("parent")) assertTrue(names.contains(b.get("parent").getAsString()));
            if (!b.get("name").getAsString().equals("root")) {
                assertTrue(b.get("name").getAsString() + " missing cubes",
                        b.has("cubes") && !b.getAsJsonArray("cubes").isEmpty());
            }
        }

        // Verify GeckoLib textures AND untouched legacy texture exist
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/entity/flower_guardian_gecko.png"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/entity/flower_guardian_gecko_glow.png"));
        assertNotNull(getClass().getResourceAsStream("/assets/solarion/textures/entity/flower_guardian.png"));
    }

    @Test public void clipsAreCompleteSeamlessAndPhaseStaggered() throws IOException {
        var bones = asset("geo/flower_guardian.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var validBones = new HashSet<String>();
        for (var el : bones) validBones.add(el.getAsJsonObject().get("name").getAsString());

        var clips = asset("animations/flower_guardian.animation.json").getAsJsonObject("animations");
        for (String name : List.of("idle", "attack_roots", "attack_vines", "attack_pollen", "hurt", "death")) {
            var clip = clips.getAsJsonObject("animation.flower_guardian." + name);
            assertNotNull("Missing clip " + name, clip);
            assertTrue(clip.get("animation_length").getAsDouble() > 0);
            var tracks = clip.getAsJsonObject("bones");
            assertFalse(tracks.keySet().isEmpty());
            for (String bone : tracks.keySet()) assertTrue(name + "/" + bone, validBones.contains(bone));
        }

        // Idle loop seam check
        var idle = clips.getAsJsonObject("animation.flower_guardian.idle");
        double len = idle.get("animation_length").getAsDouble();
        String endKey = formatKey(len);
        var idleBones = idle.getAsJsonObject("bones");
        for (String b : idleBones.keySet()) {
            var chs = idleBones.getAsJsonObject(b);
            for (String ch : chs.keySet()) {
                var map = chs.getAsJsonObject(ch);
                JsonArray a0 = map.getAsJsonArray("0.0");
                JsonArray a1 = map.getAsJsonArray(endKey);
                assertNotNull(b + "/" + ch + " missing 0.0", a0);
                assertNotNull(b + "/" + ch + " missing " + endKey, a1);
                for (int i = 0; i < 3; i++) {
                    assertEquals(b + "/" + ch + "[" + i + "]", a0.get(i).getAsDouble(), a1.get(i).getAsDouble(), 0.02);
                }
            }
        }

        // Phase desync across leaves & petals in idle
        assertTrajectoriesDiffer(idleBones, "leaf_0", "leaf_1");
        assertTrajectoriesDiffer(idleBones, "leaf_0", "leaf_4");
        assertTrajectoriesDiffer(idleBones, "petal_0", "petal_3");
        assertTrajectoriesDiffer(idleBones, "petal_0", "petal_6");

        // All 3 attack clips must have distinct motion signatures at strike landmark (t=1.6)
        var roots = clips.getAsJsonObject("animation.flower_guardian.attack_roots").getAsJsonObject("bones");
        var vines = clips.getAsJsonObject("animation.flower_guardian.attack_vines").getAsJsonObject("bones");
        var pollen = clips.getAsJsonObject("animation.flower_guardian.attack_pollen").getAsJsonObject("bones");
        assertNotEquals(
                roots.getAsJsonObject("crown").getAsJsonObject("rotation").getAsJsonArray("1.6"),
                vines.getAsJsonObject("crown").getAsJsonObject("rotation").getAsJsonArray("1.6"));
        // Pollen bursts petals dramatically open relative to windup (t=1.4 -> t=1.7)
        double pWind = pollen.getAsJsonObject("petal_0").getAsJsonObject("rotation").getAsJsonArray("1.4").get(0).getAsDouble();
        double pOpen = pollen.getAsJsonObject("petal_0").getAsJsonObject("rotation").getAsJsonArray("1.7").get(0).getAsDouble();
        assertTrue("Pollen petals should open wide: " + pWind + " -> " + pOpen, pOpen - pWind > 40.0);
    }

    @Test public void clipTickScalesDynamicallyToWarningAndRecoveryTimings() {
        assertNotNull(FlowerGuardianMotion.attackClip(1));
        assertNotNull(FlowerGuardianMotion.attackClip(2));
        assertNotNull(FlowerGuardianMotion.attackClip(3));
        assertNull(FlowerGuardianMotion.attackClip(0));

        int[][] configs = {{32, 50}, {16, 30}, {48, 70}};
        for (int[] cfg : configs) {
            int windup = cfg[0], total = cfg[1];
            assertEquals(0.0, FlowerGuardianMotion.clipTick(0.0, windup, total), 1e-6);
            assertEquals(FlowerGuardianMotion.STRIKE_TICK, FlowerGuardianMotion.clipTick(windup, windup, total), 1e-6);
            assertEquals(FlowerGuardianMotion.CLIP_TICKS, FlowerGuardianMotion.clipTick(total, windup, total), 1e-6);
            assertEquals(FlowerGuardianMotion.CLIP_TICKS, FlowerGuardianMotion.clipTick(total + 15, windup, total), 1e-6);

            // Monotonic progression for mid-join seeking
            double prev = -1.0;
            for (double t = 0; t <= total; t += 0.5) {
                double cur = FlowerGuardianMotion.clipTick(t, windup, total);
                assertTrue(cur >= prev && cur <= FlowerGuardianMotion.CLIP_TICKS);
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
