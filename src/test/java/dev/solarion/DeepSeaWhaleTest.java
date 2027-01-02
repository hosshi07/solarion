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
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.Test;
import static org.junit.Assert.*;

public class DeepSeaWhaleTest {
    @Test public void abyssRaisesPersonalCapToSeventy() throws IOException {
        var json=loadJson("/data/solarion/solarion_encounters/progression.json");
        var rules=new com.google.gson.Gson().fromJson(json, Encounters.Progression.class);
        var wins=new net.minecraft.nbt.CompoundTag();
        wins.putBoolean("solarion:archangel",true);
        var other=wins.copy();
        assertEquals(60,rules.cap(wins));
        wins.putBoolean(Encounters.ABYSS,true);
        assertEquals(70,rules.cap(wins));
        assertEquals(60,rules.cap(other));
        assertFalse(rules.bosses().get(Encounters.ABYSS).drops(0));
    }

    @Test public void rulesAndArenaClearanceAreSafe() throws IOException {
        var cfg = DeepSeaWhaleRules.DATA;
        assertTrue(cfg.hp() > 0 && cfg.renderScale() > 0);
        assertTrue(cfg.safeCenterRadius(DeepSeaRules.DATA.bossRadius()) > 20.0);
        assertTrue(cfg.rush().damage() > 0 && cfg.rush().totalTicks() == 64);
        assertTrue(cfg.tailSweep().damage() > 0 && cfg.tailSweep().totalTicks() == 52);
        assertTrue(cfg.roar().damage() > 0 && cfg.roar().totalTicks() == 56);
        assertTrue(cfg.roar().ringVerticalHalfBand() > 0 && cfg.roar().ringVerticalHalfBand() < 6.0);
        assertTrue(cfg.pillars().damage() > 0 && cfg.pillars().count() >= 3 && cfg.pillars().totalTicks() == 60);
        assertTrue(cfg.barrage().damage() > 0 && cfg.barrage().orbCount() >= 4 && cfg.barrage().totalTicks() == 56);
        assertTrue(cfg.maelstrom().damage() > 0 && cfg.maelstrom().pullRadius() > cfg.maelstrom().burstRadius() && cfg.maelstrom().totalTicks() == 72);

        var enc = loadJson("/data/solarion/solarion_encounters/deep_sea_whale.json");
        assertTrue(enc.get("level").getAsInt() > 0);
        assertTrue(enc.get("xp").getAsInt() > 0);
        assertEquals(4, enc.getAsJsonArray("factors").size());

        // Registered in BossBars HUD framework with exact layer dimensions, while keeping
        // the victory gate in progression rather than duplicating it in GuideData.bosses.
        var theme = BossBars.DATA.themes().get(ResourceLocation.tryParse("solarion:deep_sea_whale"));
        assertNotNull("Whale boss bar theme must be registered in solarion-boss-bars.json", theme);
        assertTrue(theme.waveTicks() > 0 && theme.waves() > 0);
        assertBossBarImage(theme.ends(), 80, 40);
        assertBossBarImage(theme.center(), 28, 13);
        assertBossBarImage(theme.fill(), 192, 10);
        var guide = loadJson("/solarion-guide.json");
        assertFalse("Guide bosses should stay unregistered for Codex handoff",
                guide.getAsJsonArray("bosses").toString().contains("solarion:deep_sea_whale"));
        assertTrue(guide.getAsJsonObject("tactics").has("solarion:deep_sea_whale"));
        assertNull("Must not duplicate tide_pearl drops",
                getClass().getResource("/data/solarion/loot_tables/entities/deep_sea_whale.json"));
    }

    @Test public void normalize3x3StripsScaleWhilePreservingCameraRotationAndTranslation() {
        for (float scale : new float[]{1.35f, 2.0f}) {
            var camRot = new Quaternionf().rotateYXZ(0.8f, -0.45f, 0.12f);
            var invCam = new Quaternionf(camRot).invert();
            var expected = new Matrix4f().rotate(invCam).setTranslation(12.5f, -3.25f, -18.75f);
            var scaled = new Matrix4f(expected).scale(scale, scale, scale);
            var normalized = new Matrix4f(scaled).normalize3x3();
            assertEquals(expected.m30(), normalized.m30(), 1e-4f);
            assertEquals(expected.m31(), normalized.m31(), 1e-4f);
            assertEquals(expected.m32(), normalized.m32(), 1e-4f);
            // Multiplying back by cameraOrientation yields an identity billboard basis regardless of scale!
            var billboard = new Matrix4f(normalized).rotate(camRot);
            var right = billboard.transformDirection(new Vector3f(1, 0, 0));
            var up = billboard.transformDirection(new Vector3f(0, 1, 0));
            assertEquals(1f, right.x, 1e-4f);
            assertEquals(0f, right.y, 1e-4f);
            assertEquals(0f, right.z, 1e-4f);
            assertEquals(0f, up.x, 1e-4f);
            assertEquals(1f, up.y, 1e-4f);
            assertEquals(0f, up.z, 1e-4f);
        }
    }

    private void assertBossBarImage(ResourceLocation key, int w, int h) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/" + key.getNamespace() + "/" + key.getPath())) {
            assertNotNull("Missing boss bar texture: " + key, stream);
            var img = ImageIO.read(stream);
            assertEquals(key + " width", w, img.getWidth());
            assertEquals(key + " height", h, img.getHeight());
        }
    }

    @Test public void geckoAssetsLangEggAndBestiaryHelpersAreComplete() throws IOException {
        var ja = loadJson("/assets/solarion/lang/ja_jp.json");
        var en = loadJson("/assets/solarion/lang/en_us.json");
        assertEquals("ザ・アビス", ja.get("entity.solarion.deep_sea_whale").getAsString());
        assertEquals("The Abyss", en.get("entity.solarion.deep_sea_whale").getAsString());
        assertTrue(ja.has("item.solarion.deep_sea_whale_spawn_egg"));
        assertTrue(en.has("item.solarion.deep_sea_whale_spawn_egg"));
        assertTrue(ja.has("guide.solarion.tip.deep_sea_whale"));
        assertTrue(en.has("guide.solarion.tip.deep_sea_whale"));
        assertTrue(ja.has("guide.solarion.area_deep_sea"));
        assertTrue(en.has("guide.solarion.area_deep_sea"));

        Set<String> testing = new HashSet<>();
        for (var tab : CreativeCatalog.load()) {
            if ("testing".equals(tab.id())) testing.addAll(tab.items());
        }
        assertTrue(testing.contains("deep_sea_whale_spawn_egg"));
        assertNotNull(getClass().getResource("/assets/solarion/models/item/deep_sea_whale_spawn_egg.json"));
        assertNotNull(getClass().getResource("/assets/solarion/textures/entity/deep_sea_whale.png"));
        assertNotNull(getClass().getResource("/assets/solarion/textures/entity/deep_sea_whale_glow.png"));

        var geo = loadJson("/assets/solarion/geo/deep_sea_whale.geo.json");
        var bones = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        Set<String> names = new HashSet<>();
        for (var el : bones) names.add(el.getAsJsonObject().get("name").getAsString());
        for (String req : List.of("root", "body_front", "jaw", "throat", "pectoral_left", "pectoral_right",
                "body_mid", "body_rear", "tail_1", "tail_2", "tail_fluke")) {
            assertTrue("Missing bone " + req, names.contains(req));
        }
        for (var el : bones) {
            var b = el.getAsJsonObject();
            if (b.has("parent")) assertTrue(names.contains(b.get("parent").getAsString()));
        }

        var anims = loadJson("/assets/solarion/animations/deep_sea_whale.animation.json").getAsJsonObject("animations");
        List<String> clips = List.of("idle", "swim", "turn_left", "turn_right", "attack_rush",
                "attack_tail_sweep", "attack_roar", "attack_pillars", "attack_barrage",
                "attack_maelstrom", "returning", "hurt", "death");
        for (String c : clips) {
            var clip = anims.getAsJsonObject("animation.deep_sea_whale." + c);
            assertNotNull("Missing clip " + c, clip);
            assertTrue(clip.get("animation_length").getAsDouble() > 0);
            for (String bone : clip.getAsJsonObject("bones").keySet()) {
                assertTrue(c + "/" + bone, names.contains(bone));
            }
        }
        for (String loopName : List.of("idle", "swim", "turn_left", "turn_right", "returning")) {
            var clip = anims.getAsJsonObject("animation.deep_sea_whale." + loopName);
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
                        assertEquals(loopName + "/" + b + "/" + ch + "[" + i + "]",
                                a0.get(i).getAsDouble(), a1.get(i).getAsDouble(), 0.05);
                    }
                }
            }
        }

        assertEquals("deep_sea", JournalArea.of("solarion:deep_sea_whale"));
        assertEquals("deep_sea", JournalArea.of("solarion:deep_sea_shark"));
        assertTrue(BestiaryFace.overheadHeight("solarion:deep_sea_whale", 6.5f) >= 9.0f);
        assertTrue(BestiaryFace.overheadHeight("solarion:deep_sea_shark", 1.42f) >= 2.1f);
        assertTrue(BestiaryFace.portraitFit("solarion:deep_sea_squid", 1.15f, 1.35f)[1] >= 3.0f);
        assertTrue(BestiaryFace.portraitFit("solarion:deep_sea_whale", 7.5f, 6.5f)[0] >= 25.0f);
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
