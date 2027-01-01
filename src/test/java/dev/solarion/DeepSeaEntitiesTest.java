package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class DeepSeaEntitiesTest {
    @Test public void rulesAndEncountersAreValid() throws IOException {
        var sq = DeepSeaMobRules.DATA.squid();
        var sh = DeepSeaMobRules.DATA.shark();
        var an = DeepSeaMobRules.DATA.angler();
        var jf = DeepSeaMobRules.DATA.jellyfish();
        var iso = DeepSeaMobRules.DATA.isopod();
        assertTrue(sq.hp() > 0 && sq.inkDamage() > 0 && sq.lashRadius() > 0 && sq.minWaterDepth() >= 2);
        assertTrue(sh.hp() > 0 && sh.biteDamage() > 0 && sh.rushDamage() > 0 && sh.minWaterDepth() >= 2);
        assertTrue("Abyss Shark should be enlarged", sh.width() >= 1.9f && sh.height() >= 1.4f);
        assertTrue("Population config must remain intact", DeepSeaMobRules.DATA.population().limit() > 0);
        assertTrue(an.hp() > 0 && an.lureRange() > 0 && an.chompDamage() > 0 && an.minWaterDepth() >= 2);
        assertTrue(jf.hp() > 0 && jf.stingRadius() > 0 && jf.stingDamage() > 0 && jf.minWaterDepth() >= 2);
        assertTrue(iso.hp() > 0 && iso.armor() > 0 && iso.curlDamageScale() > 0 && iso.curlDamageScale() < 1.0);

        for (String id : List.of("deep_sea_squid", "deep_sea_shark", "deep_sea_angler", "deep_sea_jellyfish", "deep_sea_isopod")) {
            var enc = loadJson("/data/solarion/solarion_encounters/" + id + ".json");
            assertTrue(enc.get("level").getAsInt() > 0);
            assertTrue(enc.get("xp").getAsInt() > 0);
            assertEquals(4, enc.getAsJsonArray("factors").size());
        }
    }

    @Test public void geckoAssetsLangEggsAndCreativeTabAreComplete() throws IOException {
        var ja = loadJson("/assets/solarion/lang/ja_jp.json");
        var en = loadJson("/assets/solarion/lang/en_us.json");
        assertEquals("アビスシャーク", ja.get("entity.solarion.deep_sea_shark").getAsString());
        assertEquals("Abyss Shark", en.get("entity.solarion.deep_sea_shark").getAsString());

        Set<String> testing = new HashSet<>();
        for (var tab : CreativeCatalog.load()) {
            if ("testing".equals(tab.id())) testing.addAll(tab.items());
        }

        verifyGecko("deep_sea_squid",
                List.of("root", "body", "fin_left", "fin_right", "hunter_left", "hunter_right",
                        "tentacle_0", "tentacle_1", "tentacle_2", "tentacle_3",
                        "tentacle_4", "tentacle_5", "tentacle_6", "tentacle_7"),
                List.of("idle", "swim", "attack_ink", "attack_lash", "hurt", "death"),
                List.of("idle", "swim"));
        verifyGecko("deep_sea_shark",
                List.of("root", "body", "jaw", "dorsal_fin", "pectoral_left", "pectoral_right",
                        "pelvic_left", "pelvic_right", "tail_base", "tail_mid", "tail_fin"),
                List.of("idle", "swim", "attack_bite", "attack_rush", "hurt", "death"),
                List.of("idle", "swim"));
        verifyGecko("deep_sea_angler",
                List.of("root", "body", "jaw", "lure_stalk", "lure_bulb", "fin_left", "fin_right", "tail_base", "tail_fin"),
                List.of("idle", "swim", "attack_lure", "attack_chomp", "hurt", "death"),
                List.of("idle", "swim"));
        verifyGecko("deep_sea_jellyfish",
                List.of("root", "bell", "frill_0", "frill_3", "tentacle_0", "tentacle_7"),
                List.of("idle", "swim", "attack_sting", "hurt", "death"),
                List.of("idle", "swim"));
        verifyGecko("deep_sea_isopod",
                List.of("root", "seg_1", "seg_2", "seg_3", "head", "antenna_left", "antenna_right", "tail_plate", "leg_l0", "leg_r3"),
                List.of("idle", "walk", "attack_ram", "attack_curl", "hurt", "death"),
                List.of("idle", "walk"));

        for (String id : List.of("deep_sea_squid", "deep_sea_shark", "deep_sea_angler", "deep_sea_jellyfish", "deep_sea_isopod")) {
            assertNotNull(getClass().getResource("/assets/solarion/textures/entity/" + id + ".png"));
            assertNotNull(getClass().getResource("/assets/solarion/textures/entity/" + id + "_glow.png"));
            assertNotNull(getClass().getResource("/assets/solarion/models/item/" + id + "_spawn_egg.json"));
            assertTrue(ja.has("entity.solarion." + id));
            assertTrue(en.has("entity.solarion." + id));
            assertTrue(ja.has("item.solarion." + id + "_spawn_egg"));
            assertTrue(en.has("item.solarion." + id + "_spawn_egg"));
            assertTrue(testing.contains(id + "_spawn_egg"));
            assertNull("Must not duplicate tide_pearl drops in loot table for " + id,
                    getClass().getResource("/data/solarion/loot_tables/entities/" + id + ".json"));
        }

        // Retain the original pearl sources alongside the five city mobs.
        var uw = loadJson("/solarion-underwater.json");
        assertTrue(uw.getAsJsonArray("sources").toString().contains("minecraft:drowned"));
    }

    private void verifyGecko(String id, List<String> requiredBones, List<String> requiredClips, List<String> loops) throws IOException {
        var geo = loadJson("/assets/solarion/geo/" + id + ".geo.json");
        var bones = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        Set<String> names = new HashSet<>();
        for (var el : bones) names.add(el.getAsJsonObject().get("name").getAsString());
        for (String req : requiredBones) assertTrue(id + " missing bone " + req, names.contains(req));
        for (var el : bones) {
            var b = el.getAsJsonObject();
            if (b.has("parent")) assertTrue(names.contains(b.get("parent").getAsString()));
        }

        var anims = loadJson("/assets/solarion/animations/" + id + ".animation.json").getAsJsonObject("animations");
        for (String clipName : requiredClips) {
            var clip = anims.getAsJsonObject("animation." + id + "." + clipName);
            assertNotNull(id + " missing clip " + clipName, clip);
            assertTrue(clip.get("animation_length").getAsDouble() > 0);
            for (String bone : clip.getAsJsonObject("bones").keySet()) {
                assertTrue(id + "/" + clipName + "/" + bone, names.contains(bone));
            }
        }

        for (String loopName : loops) {
            var clip = anims.getAsJsonObject("animation." + id + "." + loopName);
            String endKey = formatKey(clip.get("animation_length").getAsDouble());
            var cBones = clip.getAsJsonObject("bones");
            for (String b : cBones.keySet()) {
                var chs = cBones.getAsJsonObject(b);
                for (String ch : chs.keySet()) {
                    var map = chs.getAsJsonObject(ch);
                    JsonArray a0 = map.getAsJsonArray("0.0");
                    JsonArray a1 = map.getAsJsonArray(endKey);
                    assertNotNull(a0);
                    assertNotNull(a1);
                    for (int i = 0; i < 3; i++) {
                        assertEquals(id + "/" + loopName + "/" + b + "/" + ch + "[" + i + "]",
                                a0.get(i).getAsDouble(), a1.get(i).getAsDouble(), 0.05);
                    }
                }
            }
        }
    }

    private static String formatKey(double t) {
        String s = String.format(java.util.Locale.ROOT, "%.2f", t).replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.contains(".") ? s : s + ".0";
    }

    private JsonObject loadJson(String path) throws IOException {
        try (var in = getClass().getResourceAsStream(path)) {
            assertNotNull("Missing JSON: " + path, in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
