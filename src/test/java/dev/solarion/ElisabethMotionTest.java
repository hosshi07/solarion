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

public class ElisabethMotionTest {
    private JsonObject asset(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/solarion/" + path)) {
            assertNotNull(path, stream);
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void clipsReferenceExistingBones() throws IOException {
        var bones = asset("geo/elisabeth.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var names = new HashSet<String>();
        for (var entry : bones) assertTrue(names.add(entry.getAsJsonObject().get("name").getAsString()));
        assertTrue(names.contains("head"));
        for (var entry : bones) {
            var parent = entry.getAsJsonObject().get("parent");
            if (parent != null) assertTrue(names.contains(parent.getAsString()));
        }
        var clips = asset("animations/elisabeth.animation.json").getAsJsonObject("animations");
        for (String name : List.of("idle", "walk", "hurt", "death", "attack_melee", "attack_cast", "attack_area")) {
            var clip = clips.getAsJsonObject("animation.elisabeth." + name);
            assertNotNull(name, clip);
            assertTrue(clip.get("animation_length").getAsDouble() > 0);
            var tracks = clip.getAsJsonObject("bones");
            assertFalse(tracks.keySet().isEmpty());
            for (String bone : tracks.keySet()) assertTrue(name + " / " + bone, names.contains(bone));
        }
    }

    @Test public void modelHeightAndArticulatedHierarchyMatchSpec() throws IOException {
        var bones = asset("geo/elisabeth.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        var names = new HashSet<String>();
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (var entry : bones) {
            var b = entry.getAsJsonObject();
            names.add(b.get("name").getAsString());
            if (!b.has("cubes")) continue;
            for (var cEl : b.getAsJsonArray("cubes")) {
                var c = cEl.getAsJsonObject();
                double oy = c.getAsJsonArray("origin").get(1).getAsDouble();
                double sy = c.getAsJsonArray("size").get(1).getAsDouble();
                minY = Math.min(minY, oy);
                maxY = Math.max(maxY, oy + sy);
            }
        }
        double scaledBlocks = (maxY - Math.max(0.0, minY)) * 0.98 / 16.0;
        assertTrue("Expected ~2.7 block tall Elisabeth, got " + scaledBlocks,
                scaledBlocks >= 2.65 && scaledBlocks <= 2.76);

        for (String required : List.of(
                "ribbon_right", "ribbon_right_tip", "ribbon_left", "ribbon_left_tip",
                "hair_back_center", "hair_back_center_mid", "hair_back_center_tip",
                "hair_back_inner_r", "hair_back_inner_r_mid", "hair_back_inner_r_tip",
                "hair_back_inner_l", "hair_back_inner_l_mid", "hair_back_inner_l_tip",
                "hair_back_outer_r", "hair_back_outer_r_tip", "hair_back_outer_l", "hair_back_outer_l_tip",
                "side_hair_right", "side_hair_right_tip", "side_hair_left", "side_hair_left_tip",
                "ornament_chain", "ornament_chain_drop",
                "skirt_front_right", "skirt_front_left", "skirt_side_right", "skirt_side_left",
                "skirt_back_upper", "skirt_train",
                "wing_upper_right", "wing_forearm_right", "wing_finger_out_right", "wing_finger_mid_right", "wing_finger_in_right",
                "wing_upper_left", "wing_forearm_left", "wing_finger_out_left", "wing_finger_mid_left", "wing_finger_in_left")) {
            assertTrue("Missing articulated bone: " + required, names.contains(required));
        }
    }

    @Test public void clipsAnimateFullHierarchyWithDesyncAndSeamlessLoops() throws IOException {
        var clips = asset("animations/elisabeth.animation.json").getAsJsonObject("animations");
        List<String> mustAnimate = List.of(
                "body", "head", "right_arm", "left_arm", "right_leg", "left_leg",
                "wing_upper_right", "wing_forearm_right", "wing_upper_left", "wing_forearm_left",
                "hair_back_center", "hair_back_center_tip", "hair_back_inner_r_mid", "hair_back_inner_l_mid",
                "side_hair_right", "side_hair_left", "ornament_chain_drop",
                "ribbon_right_tip", "ribbon_left_tip", "skirt_back_upper", "skirt_train");

        for (String name : List.of("idle", "walk", "hurt", "death", "attack_melee", "attack_cast", "attack_area")) {
            var tracks = clips.getAsJsonObject("animation.elisabeth." + name).getAsJsonObject("bones");
            for (String b : mustAnimate) {
                assertTrue(name + " missing track for " + b, tracks.has(b));
            }
        }

        // Verify desynchronized phases / waveforms in idle
        var idleBones = clips.getAsJsonObject("animation.elisabeth.idle").getAsJsonObject("bones");
        assertTrajectoriesDiffer(idleBones, "hair_back_center", "hair_back_center_tip");
        assertTrajectoriesDiffer(idleBones, "hair_back_inner_r", "hair_back_inner_l");
        assertTrajectoriesDiffer(idleBones, "side_hair_right", "side_hair_left");
        assertTrajectoriesDiffer(idleBones, "wing_upper_right", "wing_forearm_right");
        assertTrajectoriesDiffer(idleBones, "skirt_back_upper", "skirt_train");

        // Verify seamless loop endpoints for idle and walk
        for (String name : List.of("idle", "walk")) {
            var clip = clips.getAsJsonObject("animation.elisabeth." + name);
            double len = clip.get("animation_length").getAsDouble();
            String endKey = formatKey(len);
            var bones = clip.getAsJsonObject("bones");
            for (String b : bones.keySet()) {
                var channels = bones.getAsJsonObject(b);
                for (String ch : channels.keySet()) {
                    var map = channels.getAsJsonObject(ch);
                    assertTrue(name + "/" + b + "/" + ch + " missing 0.0", map.has("0.0"));
                    assertTrue(name + "/" + b + "/" + ch + " missing " + endKey, map.has(endKey));
                    JsonArray a0 = map.getAsJsonArray("0.0");
                    JsonArray a1 = map.getAsJsonArray(endKey);
                    for (int i = 0; i < 3; i++) {
                        assertEquals(name + "/" + b + "/" + ch + "[" + i + "]",
                                a0.get(i).getAsDouble(), a1.get(i).getAsDouble(), 0.02);
                    }
                }
            }
        }
    }

    @Test public void attackClipsHaveDistinctPhasesDesyncAndActionMappings() throws IOException {
        var clips = asset("animations/elisabeth.animation.json").getAsJsonObject("animations");

        // Exact durations synced to CastleStage3 server action ticks
        assertEquals(0.70, clips.getAsJsonObject("animation.elisabeth.attack_melee").get("animation_length").getAsDouble(), 0.001);
        assertEquals(3.15, clips.getAsJsonObject("animation.elisabeth.attack_cast").get("animation_length").getAsDouble(), 0.001);
        assertEquals(1.80, clips.getAsJsonObject("animation.elisabeth.attack_area").get("animation_length").getAsDouble(), 0.001);

        // Distinct motion contrast between windup, release, and recovery + desynchronized secondary chains
        Object[][] phaseSamples = {
                {"attack_melee", "0.2", "0.3", "0.55"},
                {"attack_cast",  "0.63", "1.26", "2.8"},
                {"attack_area",  "0.75", "0.95", "1.25"},
        };
        for (Object[] ps : phaseSamples) {
            String cname = (String) ps[0];
            var bones = clips.getAsJsonObject("animation.elisabeth." + cname).getAsJsonObject("bones");
            assertPhaseContrast(bones, cname, (String) ps[1], (String) ps[2], (String) ps[3]);
            assertTrajectoriesDiffer(bones, "hair_back_center", "hair_back_center_tip");
            assertTrajectoriesDiffer(bones, "hair_back_inner_r", "hair_back_inner_l");
            assertTrajectoriesDiffer(bones, "wing_upper_right", "wing_forearm_right");
            assertTrajectoriesDiffer(bones, "skirt_back_upper", "skirt_train");
        }

        // Action mapping verification (preserving mist, Red Devil spear prop, and continuous Apocalypse Rain)
        assertNotNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_BLOOD_ORB));
        assertNotNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_VAMPIRE_SWORD));
        assertNotNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_BLOOD_SEA));
        assertNotNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY));
        assertNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_IDLE));
        assertNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_MIST_TRAVEL));
        assertNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE));
        assertNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_RED_DEVIL_THROW));
        assertNull(ElisabethMotion.attack(CastleStage3.Elisabeth.ACTION_APOCALYPSE_RAIN));
    }

    @Test public void attackClockSeeksDirectlyToExistingReleaseEvents() {
        var cfg = CastleMobsRules.DATA.elisabeth();
        int sea = cfg.bloodSeaWindupTicks();
        int gate = cfg.vampireSwordWindupTicks();
        int first = gate + cfg.vampireSwordDeployDelayTicks();
        int last = first + (cfg.vampireSwordCount() - 1) * cfg.vampireSwordCircleIntervalTicks();
        int end = last + cfg.vampireSwordCircleIntervalTicks() + 10;
        int sword = CastleStage3.Elisabeth.ACTION_VAMPIRE_SWORD;
        assertEquals(6, ElisabethMotion.clipTick(CastleStage3.Elisabeth.ACTION_BLOOD_ORB, 6, 14, cfg), 0);
        assertEquals(19, ElisabethMotion.clipTick(CastleStage3.Elisabeth.ACTION_BLOOD_SEA, sea, sea+18, cfg), 0);
        assertEquals(16, ElisabethMotion.clipTick(sword, gate, end, cfg), 0);
        assertEquals(20, ElisabethMotion.clipTick(sword, first, end, cfg), 0);
        assertEquals(first == last ? 20 : 48, ElisabethMotion.clipTick(sword, last, end, cfg), 0);
        assertEquals(63, ElisabethMotion.clipTick(sword, end, end, cfg), 0);
        int deploy = cfg.apocalypseDeployTicks();
        assertEquals(19, ElisabethMotion.clipTick(CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY, deploy, deploy, cfg), 0);
        double previous = -1;
        for (double t = 0; t <= end; t += 0.25) {
            double position = ElisabethMotion.clipTick(sword, t, end, cfg);
            assertTrue(position >= previous && position <= 63);
            previous = position;
        }
    }

    private static void assertPhaseContrast(JsonObject bones, String clip, String tWind, String tRel, String tRec) {
        for (String b : List.of("body", "right_arm", "wing_upper_right", "hair_back_center", "skirt_train")) {
            var rot = bones.getAsJsonObject(b).getAsJsonObject("rotation");
            double dWR = maxVecDiff(rot.getAsJsonArray(tWind), rot.getAsJsonArray(tRel));
            double dRR = maxVecDiff(rot.getAsJsonArray(tRel), rot.getAsJsonArray(tRec));
            assertTrue(clip + "/" + b + " windup->release too static (" + tWind + "->" + tRel + "): " + dWR, dWR > 2.0);
            assertTrue(clip + "/" + b + " release->recovery too static (" + tRel + "->" + tRec + "): " + dRR, dRR > 1.5);
        }
    }

    private static double maxVecDiff(JsonArray a, JsonArray b) {
        double m = 0.0;
        for (int i = 0; i < 3; i++) m = Math.max(m, Math.abs(a.get(i).getAsDouble() - b.get(i).getAsDouble()));
        return m;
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
        assertTrue("Expected desynchronized trajectories between " + a + " and " + b, maxDiff > 0.5);
    }
}
