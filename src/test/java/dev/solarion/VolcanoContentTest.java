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
            assertEquals(256, tw);
            assertEquals(256, th);
            var parts = geo.getAsJsonArray("parts");
            assertTrue(id + " must have multiple articulated parts", parts.size() >= 6);
            for (var el : parts) {
                for (var bEl : el.getAsJsonObject().getAsJsonArray("boxes")) {
                    var uv = bEl.getAsJsonObject().getAsJsonArray("uv");
                    int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
                    assertTrue(id + " UV out of bounds", u >= 0 && u < tw && v >= 0 && v < th);
                }
            }
            assertImage("/assets/solarion/textures/entity/" + id + ".png", 256, 256);
            assertImage("/assets/solarion/textures/entity/" + id + "_glow.png", 256, 256);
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
}
