package dev.solarion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.Assert.*;

/** Pure resource & schema checks for Volcano Forge visual content assets. */
public class VolcanoContentTest {
    private static JsonObject readJson(String path) throws IOException {
        try (var stream = VolcanoContentTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing JSON: " + path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertImage(String path, int expectedW, int expectedH) throws IOException {
        try (var stream = VolcanoContentTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing image: " + path, stream);
            var img = ImageIO.read(stream);
            assertNotNull("Unreadable image: " + path, img);
            assertEquals("Width mismatch: " + path, expectedW, img.getWidth());
            assertEquals("Height mismatch: " + path, expectedH, img.getHeight());
        }
    }

    @Test
    public void entityGeoModelsAndTexturesAreValid() throws IOException {
        for (String id : List.of(
                "forge_upper", "forge_middle", "forge_deep",
                "forge_guardian_one", "forge_guardian_two", "furnace_heart")) {
            var geo = readJson("/assets/solarion/models/entity/" + id + ".geo.json");
            int tw = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int th = geo.getAsJsonArray("texture_size").get(1).getAsInt();
            assertEquals(512, tw);
            assertEquals(512, th);
            var parts = geo.getAsJsonArray("parts");
            assertTrue(id + " must have multiple articulated parts", parts.size() >= 6);
            int totalBoxes = 0;
            for (var el : parts) {
                var boxes = el.getAsJsonObject().getAsJsonArray("boxes");
                totalBoxes += boxes.size();
                for (var bEl : boxes) {
                    var uv = bEl.getAsJsonObject().getAsJsonArray("uv");
                    int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
                    assertTrue(id + " UV out of bounds", u >= 0 && u < tw && v >= 0 && v < th);
                }
            }
            int minBoxes = id.startsWith("forge_guardian") || "furnace_heart".equals(id) ? 50 : 30;
            assertTrue(id + " expected >= " + minBoxes + " sculpted boxes, got " + totalBoxes, totalBoxes >= minBoxes);
            assertImage("/assets/solarion/textures/entity/" + id + ".png", 512, 512);
            assertImage("/assets/solarion/textures/entity/" + id + "_glow.png", 512, 512);
        }
    }

    @Test
    public void blockFluidAndMaterialAssetsExist() throws IOException {
        for (String blk : List.of(
                "volcano_basalt", "volcano_scoria", "volcano_spiral_brick",
                "volcano_spiral_curb", "volcano_anchor_pedestal", "furnace_casing",
                "furnace_grate", "furnace_core_block", "volcano_glass", "volcano_lava_still")) {
            assertNotNull("blockstate " + blk, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/blockstates/" + blk + ".json"));
            assertNotNull("block model " + blk, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/block/" + blk + ".json"));
            assertNotNull("item model " + blk, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + blk + ".json"));
        }
        assertImage("/assets/solarion/textures/block/volcano_lava_still.png", 16, 256);
        assertImage("/assets/solarion/textures/block/volcano_lava_flow.png", 32, 512);
        assertNotNull("lava still mcmeta", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/block/volcano_lava_still.png.mcmeta"));
        assertNotNull("lava flow mcmeta", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/block/volcano_lava_flow.png.mcmeta"));

        for (String mat : List.of("volcano_slag_shard", "forged_ember_ingot", "magma_beast_fang")) {
            assertImage("/assets/solarion/textures/item/" + mat + ".png", 32, 32);
            assertNotNull("item model " + mat, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + mat + ".json"));
        }
        for (String amat : List.of("smith_spirit_ember", "furnace_heart_core", "tempering_catalyst")) {
            assertImage("/assets/solarion/textures/item/" + amat + ".png", 32, 256);
            assertNotNull("mcmeta " + amat, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/item/" + amat + ".png.mcmeta"));
            assertNotNull("item model " + amat, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + amat + ".json"));
        }
    }

    @Test
    public void weaponsArmorAndUpgradeBenchAssetsAreComplete() throws IOException {
        for (String w : List.of("volcano_greathammer", "volcano_magma_blade")) {
            var m = readJson("/assets/solarion/models/item/" + w + ".json");
            var display = m.getAsJsonObject("display");
            for (String view : List.of("gui", "ground", "fixed", "firstperson_righthand", "thirdperson_righthand")) {
                assertTrue(w + " missing display." + view, display.has(view));
            }
            assertTrue(w + " must be multi-element 3D", m.getAsJsonArray("elements").size() >= 12);
            assertImage("/assets/solarion/textures/item/" + w + ".png", 64, 64);
            assertImage("/assets/solarion/textures/item/" + w + "_anim.png", 32, 256);
        }

        var armorGeo = readJson("/assets/solarion/models/armor/volcano_armor_3d.geo.json");
        assertTrue(armorGeo.getAsJsonArray("parts").size() >= 6);
        assertImage("/assets/solarion/textures/models/armor/volcano_armor_3d.png", 256, 256);
        assertImage("/assets/solarion/textures/models/armor/volcano_armor_3d_glow.png", 256, 256);
        for (String piece : List.of("volcano_helmet", "volcano_chestplate", "volcano_leggings", "volcano_boots")) {
            assertImage("/assets/solarion/textures/item/" + piece + ".png", 32, 32);
            assertNotNull("armor icon model " + piece, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + piece + ".json"));
        }

        assertNotNull("bench blockstate", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/blockstates/forge_upgrade_bench.json"));
        assertNotNull("bench model", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/block/forge_upgrade_bench.json"));
        assertNotNull("bench item", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/forge_upgrade_bench.json"));
        assertImage("/assets/solarion/textures/gui/forge_upgrade/panel.png", 388, 380);
        assertImage("/assets/solarion/textures/gui/forge_upgrade/light.png", 388, 380);
        assertImage("/assets/solarion/textures/gui/forge_upgrade/icons.png", 388, 380);
        assertImage("/assets/solarion/textures/gui/forge_upgrade/traits.png", 120, 24);
        var theme = readJson("/assets/solarion/volcano_upgrade_theme.json");
        assertEquals(5, theme.getAsJsonObject("traitIcons").size());
    }

    @Test
    public void bossBarsSigilsAndPixelVfxCompile() throws IOException {
        for (String id : List.of("solarion:forge_guardian_one", "solarion:forge_guardian_two", "solarion:furnace_heart")) {
            var theme = BossBars.DATA.themes().get(ResourceLocation.tryParse(id));
            assertNotNull("Missing boss bar theme: " + id, theme);
            assertImage("/assets/" + theme.ends().getNamespace() + "/" + theme.ends().getPath(), 80, 40);
            assertImage("/assets/" + theme.center().getNamespace() + "/" + theme.center().getPath(), 28, 13);
            assertImage("/assets/" + theme.fill().getNamespace() + "/" + theme.fill().getPath(), 192, 10);
        }

        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            for (String s : List.of(
                    "forge_upper_sigil", "forge_middle_sigil", "forge_deep_sigil",
                    "forge_guardian_beast", "forge_guardian_smith", "furnace_heart_core")) {
                assertNotNull("Missing sigil: " + s, art.compile(s));
            }
        }

        var pixel = readJson("/assets/solarion/vfx/pixel.json").getAsJsonObject("effects");
        for (String e : List.of(
                "forge_upper_ember", "forge_middle_burst", "forge_deep_eruption",
                "forge_guardian_beast_slam", "forge_guardian_smith_strike", "furnace_heart_eruption")) {
            assertTrue("Missing pixel VFX: " + e, pixel.has(e));
        }
    }

    @Test
    public void volcanoAttackRulesAudioAndFloatingWeaponWiringValid() throws IOException {
        var atk = VolcanoAttackRules.DATA;
        assertTrue(atk.upper().tossCooldown() > atk.upper().tossWindup());
        assertTrue(atk.middle().fanCount() >= 3);
        assertTrue(atk.deep().waveRange() >= 8.0);
        assertTrue(atk.guardianOne().chargeDashTicks() >= 4);
        assertTrue(atk.guardianTwo().waveCount() >= 3);
        assertTrue(atk.furnaceHeart().tempestMaxRadius() >= 8.0);

        var sounds = readJson("/assets/solarion/sounds.json");
        for (String key : List.of(
                "volcano_weapon_launch", "volcano_hammer_smash",
                "volcano_beast_roar", "volcano_arsenal_unleash")) {
            assertTrue("Missing sounds.json entry: " + key, sounds.has(key));
            assertNotNull("Missing audio file: " + key,
                    VolcanoContentTest.class.getResourceAsStream("/assets/solarion/sounds/" + key + ".ogg"));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = readJson("/assets/solarion/lang/" + locale + ".json");
                assertTrue(locale + " missing subtitle.solarion." + key, lang.has("subtitle.solarion." + key));
            }
        }
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = readJson("/assets/solarion/lang/" + locale + ".json");
            assertTrue(locale + " missing entity.solarion.volcano_weapon", lang.has("entity.solarion.volcano_weapon"));
            assertTrue(locale + " missing entity.solarion.volcano_hazard", lang.has("entity.solarion.volcano_hazard"));
        }

        // Verify furnace_heart.geo.json exposes all 4 floating weapons for VolcanoWeaponRenderer
        var fh = readJson("/assets/solarion/models/entity/furnace_heart.geo.json");
        var names = new java.util.HashSet<String>();
        for (var pEl : fh.getAsJsonArray("parts")) names.add(pEl.getAsJsonObject().get("name").getAsString());
        for (String w : List.of("weapon_1", "weapon_2", "weapon_3", "weapon_4")) {
            assertTrue("Missing floating weapon bone: " + w, names.contains(w));
        }
    }

    @Test
    public void forgeDeepSwordIsVerticalAndAllTiersRotateMovesAtFullHp() throws IOException {
        var deepGeo = readJson("/assets/solarion/models/entity/forge_deep.geo.json");
        boolean foundBlade = false, foundGuard = false;
        for (var pEl : deepGeo.getAsJsonArray("parts")) {
            var part = pEl.getAsJsonObject();
            if (!"right_arm".equals(part.get("name").getAsString())) continue;
            for (var bEl : part.getAsJsonArray("boxes")) {
                var sz = bEl.getAsJsonObject().getAsJsonArray("size");
                float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
                if (szD >= 26.0f && szD <= 28.0f) {
                    assertTrue("forge_deep sword blade must be vertical (sizeY > sizeX): " + sx + "x" + sy, sy > sx);
                    foundBlade = true;
                }
                if (sy >= 10.0f && szD <= 4.0f) {
                    assertTrue("forge_deep sword crossguard must be vertical (sizeY > sizeX): " + sx + "x" + sy, sy > sx);
                    foundGuard = true;
                }
            }
        }
        assertTrue("forge_deep blade box not found", foundBlade);
        assertTrue("forge_deep crossguard box not found", foundGuard);

        int[] expectedDistinct = {2, 2, 3, 3, 3, 4};
        for (int tier = 0; tier < expectedDistinct.length; tier++) {
            var seen = new java.util.HashSet<Integer>();
            for (int cycle = 0; cycle < expectedDistinct[tier] * 2; cycle++) {
                int act = VolcanoAttackRules.selectAction(tier, cycle, false);
                assertTrue("tier " + tier + " returned ACT_NONE", act > VolcanoAttackRules.ACT_NONE);
                seen.add(act);
            }
            assertEquals("tier " + tier + " must rotate all moves even at 100% HP", expectedDistinct[tier], seen.size());
        }
    }
}
