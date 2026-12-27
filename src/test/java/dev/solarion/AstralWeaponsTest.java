package dev.solarion;

import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.Assert.*;

/** Pure headless tests for Star-Named Astral terrain-destruction weapons, geometry, animated 2D art & recipes. */
public class AstralWeaponsTest {
    private static String readText(String path) throws IOException {
        try (var stream = AstralWeaponsTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing resource: " + path, stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void configAndTerrainShapesAreValid() {
        var cfg = AstralWeaponsRules.DATA;
        assertTrue(cfg.siriusLance().maxLength() >= cfg.siriusLance().baseLength());
        assertTrue(cfg.vegaBreaker().maxRadius() >= cfg.vegaBreaker().baseRadius());
        assertTrue(cfg.altairCleaver().maxLength() >= cfg.altairCleaver().baseLength());
        assertEquals(34.0, cfg.antaresCore().barrierHp(), 0.01);
        assertEquals(800, cfg.antaresCore().durationTicks());
        assertEquals(40, cfg.antaresCore().weaknessTicks());
        assertTrue(cfg.antaresCore().orbitDamage() > 0);

        var tunnel = AstralWeaponsRules.collectTunnel(new Vec3(0.5, 64.5, 0.5), new Vec3(0, 0, 1), 10, 1.35);
        assertTrue("Tunnel must carve straight forward blocks", tunnel.size() >= 30);
        assertTrue(tunnel.contains(new BlockPos(0, 64, 5)));
        assertTrue(tunnel.contains(new BlockPos(1, 64, 5)));
        assertFalse(tunnel.contains(new BlockPos(0, 64, 15)));

        var crater = AstralWeaponsRules.collectCrater(new BlockPos(0, 64, 0), 4.0);
        assertTrue("Crater must include center and surface radius", crater.contains(new BlockPos(0, 64, 0)));
        assertTrue(crater.contains(new BlockPos(4, 64, 0)));
        assertFalse(crater.contains(new BlockPos(5, 64, 0)));

        var slice = AstralWeaponsRules.collectFlatSlice(new BlockPos(0, 64, 0), new Vec3(0, 0, 1), 10, 4, 3);
        assertTrue(slice.contains(new BlockPos(0, 64, 5)));
        assertTrue(slice.contains(new BlockPos(0, 66, 5)));
        assertFalse("Flat slice must never cut below foot Y", slice.contains(new BlockPos(0, 63, 5)));
    }

    @Test
    public void animated2DModelsRecipesGuideCreativeAndLangComplete() throws IOException {
        var guide = readText("/solarion-guide.json");
        var creative = readText("/solarion-creative.json");
        for (String id : List.of("sirius_lance", "vega_breaker", "altair_cleaver", "antares_core")) {
            try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/" + id + ".png")) {
                assertNotNull("Missing texture: " + id, in);
                var img = ImageIO.read(in);
                assertEquals(32, img.getWidth());
                assertEquals(384, img.getHeight());
            }
            var meta = JsonParser.parseString(readText("/assets/solarion/textures/item/" + id + ".png.mcmeta"))
                    .getAsJsonObject().getAsJsonObject("animation");
            assertTrue(id + " must interpolate", meta.get("interpolate").getAsBoolean());

            var model = JsonParser.parseString(readText("/assets/solarion/models/item/" + id + ".json")).getAsJsonObject();
            String parent = model.get("parent").getAsString();
            assertTrue(id + " must be 2D model",
                    "minecraft:item/handheld".equals(parent) || "minecraft:item/generated".equals(parent));

            assertNotNull("Missing recipe: " + id, getClass().getResourceAsStream("/data/solarion/recipes/" + id + ".json"));
            assertTrue("guide missing " + id, guide.contains("\"solarion:" + id + "\""));
            assertTrue("creative missing " + id, creative.contains("\"" + id + "\""));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
                assertTrue(locale + " name " + id, lang.has("item.solarion." + id));
                assertTrue(locale + " tooltip " + id, lang.has("tooltip.solarion." + id));
                assertTrue(locale + " about " + id, lang.has("guide.solarion.about." + id));
            }
        }

        // Ensure mana shortage uses the defined message.solarion.mana key
        var weaponsSrc = java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/java/dev/solarion/AstralWeapons.java"), StandardCharsets.UTF_8);
        assertFalse("Must not use undefined message.solarion.no_mana key",
                weaponsSrc.contains("message.solarion.no_mana"));
        assertFalse("Must not emit protected-terrain chat notice",
                weaponsSrc.contains("notifyProtectedTerrainIfNeeded"));
        assertTrue("Must intercept PocketSpace.KEY for star items",
                weaponsSrc.contains("spawnPocketStar("));
        assertTrue("Must use defined message.solarion.mana key",
                weaponsSrc.contains("message.solarion.mana"));
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
            assertTrue(locale + " missing message.solarion.mana", lang.has("message.solarion.mana"));
            assertTrue(locale + " missing entity.solarion.antares_ward", lang.has("entity.solarion.antares_ward"));
            assertTrue(locale + " missing entity.solarion.pocket_star", lang.has("entity.solarion.pocket_star"));
        }

        // Vega recipe uses hymetius instead of nebula_pearl
        var vegaRecipe = readText("/data/solarion/recipes/vega_breaker.json");
        assertTrue("vega_breaker recipe must use hymetius", vegaRecipe.contains("solarion:hymetius"));
        assertFalse("vega_breaker recipe must not use nebula_pearl", vegaRecipe.contains("solarion:nebula_pearl"));
    }

    @Test
    public void vegaGrandRitualAndSigilAreValid() throws IOException {
        var vega = AstralWeaponsRules.DATA.vegaBreaker();
        assertEquals(200, vega.chargeTicks());
        assertTrue(vega.descentTicks() >= 30);
        assertTrue(vega.starMaxRadius() >= 2.5);
        assertTrue(vega.skyHeight() >= 15.0);

        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            var pattern = art.compile("vega_grand_sigil");
            assertEquals(200.0, pattern.style().assemble(), 0.01);
            assertTrue("Sigil outer radius must exceed Vega sphere diameter",
                    pattern.style().scale() > vega.starMaxRadius() * 2.0);
            boolean hasPos = false, hasNeg = false;
            for (var piece : pattern.near()) {
                double sp = piece.part().idleSpin();
                if (sp > 0) hasPos = true;
                if (sp < 0) hasNeg = true;
            }
            assertTrue("vega_grand_sigil must have counter-rotating layers", hasPos && hasNeg);
        }
    }
}
