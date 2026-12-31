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

    @Test
    public void nebulaSwordDropModelAndLangComplete() throws IOException {
        var spec = AstralWeaponsRules.DATA.nebulaSword();
        assertEquals(11.0, spec.meleeDamage(), 0.001);
        assertEquals(0, spec.durability());

        var loot = JsonParser.parseString(readText("/data/solarion/loot_tables/entities/gitogremitok.json"))
                .getAsJsonObject();
        boolean found5Percent = false;
        for (var el : loot.getAsJsonArray("pools")) {
            var pool = el.getAsJsonObject();
            boolean hasItem = false;
            for (var e : pool.getAsJsonArray("entries")) {
                if ("solarion:nebula_sword".equals(e.getAsJsonObject().get("name").getAsString())) {
                    hasItem = true;
                }
            }
            if (hasItem && pool.has("conditions")) {
                for (var c : pool.getAsJsonArray("conditions")) {
                    var co = c.getAsJsonObject();
                    if ("minecraft:random_chance".equals(co.get("condition").getAsString())
                            && Math.abs(co.get("chance").getAsDouble() - 0.05) < 1e-6) {
                        found5Percent = true;
                    }
                }
            }
        }
        assertTrue("Gitogremitok loot table must drop nebula_sword at 5%", found5Percent);

        assertNotNull(getClass().getResource("/assets/solarion/models/item/nebula_sword.json"));
        assertNotNull(getClass().getResource("/assets/solarion/textures/item/nebula_sword.png"));
        assertNotNull(getClass().getResource("/assets/solarion/textures/item/nebula_sword_stars.png"));
        assertNotNull(getClass().getResource("/assets/solarion/textures/item/nebula_sword_stars.png.mcmeta"));
        assertTrue(readText("/solarion-creative.json").contains("\"nebula_sword\""));
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
            assertTrue(locale + " missing item.solarion.nebula_sword", lang.has("item.solarion.nebula_sword"));
            assertTrue(locale + " missing tooltip.solarion.nebula_sword", lang.has("tooltip.solarion.nebula_sword"));
        }
    }

    @Test
    public void thinnedLargeSigilsAndNovaWeaponsComplete() throws IOException {
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            for (String key : List.of("apocalypse_sky_sigil", "vega_grand_sigil", "red_crystal_domain")) {
                var pat = art.compile(key);
                assertTrue(key + " outline should be refined", pat.style().outline() <= 2.0);
                for (var piece : pat.near()) {
                    double worldW = pat.style().scale() * piece.part().width();
                    assertTrue(key + " line too thick: " + worldW, worldW <= 0.056);
                }
            }
            assertEquals(15.5, art.compile("apocalypse_sky_sigil").style().scale(), 0.01);
            assertEquals(15.5, art.compile("vega_grand_sigil").style().scale(), 0.01);
            assertEquals(4, art.compile("vega_grand_sigil").style().planes().size());
            assertEquals(4, art.compile("apocalypse_sky_sigil").style().planes().size());

            var novaSig = art.compile("nova_sirius_sigil");
            assertEquals(40.0, novaSig.style().assemble(), 0.01);
            boolean hasX = novaSig.near().stream().anyMatch(p ->
                    "rays".equals(p.part().type()) && p.part().count() == 4 && Math.abs(p.part().phase() - 45.0) < 0.01);
            assertTrue("nova_sirius_sigil must include a 45-deg X-mark ray part", hasX);
        }

        var sirius = AstralWeaponsRules.DATA.novaSiriusLance();
        assertEquals(40, sirius.chargeTicks());
        assertEquals(0.5, sirius.starRadius(), 0.001);
        assertTrue("Carve radius must exceed star radius", sirius.carveRadius() > sirius.starRadius());
        var altair = AstralWeaponsRules.DATA.novaAltairCleaver();
        assertEquals(40, altair.durationTicks());
        assertTrue(altair.explosionRadius() <= 2.5);

        var creative = readText("/solarion-creative.json");
        for (String[] pair : new String[][]{
                {"nova_sirius_lance", "sirius_lance"},
                {"nova_altair_cleaver", "altair_cleaver"}}) {
            String id = pair[0], base = pair[1];
            try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/" + id + ".png")) {
                assertNotNull("Missing texture: " + id, in);
                var img = ImageIO.read(in);
                assertEquals(32, img.getWidth());
                assertEquals(384, img.getHeight());
            }
            assertNotNull(getClass().getResource("/assets/solarion/textures/item/" + id + ".png.mcmeta"));
            var model = JsonParser.parseString(readText("/assets/solarion/models/item/" + id + ".json")).getAsJsonObject();
            assertEquals("minecraft:item/handheld", model.get("parent").getAsString());

            assertNovaProcessing(base, "pseudo_neutron_star");
            assertTrue(creative.contains("\"" + id + "\""));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
                assertTrue(lang.has("item.solarion." + id));
                assertTrue(lang.has("tooltip.solarion." + id));
                assertTrue(lang.has("guide.solarion.about." + id));
                assertTrue(lang.has("guide.solarion.source." + base));
            }
        }
    }

    @Test
    public void novaAltairSfxAndNovaVegaBreakerComplete() throws IOException {
        var sounds = JsonParser.parseString(readText("/assets/solarion/sounds.json")).getAsJsonObject();
        for (String key : List.of(
                "nova_altair_orbit", "nova_altair_burst",
                "nova_vega_sigil", "nova_vega_charge", "nova_vega_descent", "nova_vega_impact")) {
            assertTrue("Missing sounds.json entry: " + key, sounds.has(key));
            assertNotNull("Missing audio file: " + key, getClass().getResource("/assets/solarion/sounds/" + key + ".ogg"));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
                assertTrue(locale + " missing subtitle.solarion." + key, lang.has("subtitle.solarion." + key));
            }
        }

        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            var sig = art.compile("nova_vega_grand_sigil");
            assertEquals(7, sig.style().planes().size());
            assertTrue(sig.style().scale() >= 40.0);
            assertTrue(sig.style().outline() <= 2.0);
            for (var piece : sig.near()) {
                assertTrue("Expected slow rotation on nova_vega_grand_sigil: " + piece.part().idleSpin(),
                        Math.abs(piece.part().idleSpin()) <= 0.20);
            }
        }

        var nv = AstralWeaponsRules.DATA.novaVegaBreaker();
        assertTrue(nv.starMaxRadius() >= 10.0);
        assertTrue(nv.baseRadius() >= 20.0);
        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/nova_vega_breaker.png")) {
            assertNotNull(in);
            var img = ImageIO.read(in);
            assertEquals(32, img.getWidth());
            assertEquals(384, img.getHeight());
        }
        assertNotNull(getClass().getResource("/assets/solarion/textures/item/nova_vega_breaker.png.mcmeta"));
        assertNotNull(getClass().getResource("/assets/solarion/models/item/nova_vega_breaker.json"));
        assertNovaProcessing("vega_breaker", "pseudo_black_hole");
        assertTrue(readText("/solarion-creative.json").contains("\"nova_vega_breaker\""));
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
            assertTrue(lang.has("item.solarion.nova_vega_breaker"));
            assertTrue(lang.has("tooltip.solarion.nova_vega_breaker"));
            assertTrue(lang.has("guide.solarion.about.nova_vega_breaker"));
            assertTrue(lang.has("guide.solarion.source.vega_breaker"));
        }
    }

    @Test
    public void novaAntaresCoreConfigArtRecipeAndLangComplete() throws IOException {
        var na = AstralWeaponsRules.DATA.novaAntaresCore();
        assertEquals(86.0, na.barrierHp(), 0.001); // 43 hearts
        assertEquals(800, na.durationTicks());    // 40 seconds
        assertTrue(na.barrierHealAmount() > 0);
        assertTrue(na.planetScanRange() >= 12.0);
        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/nova_antares_core.png")) {
            assertNotNull(in);
            var img = ImageIO.read(in);
            assertEquals(32, img.getWidth());
            assertEquals(384, img.getHeight());
        }
        assertNotNull(getClass().getResource("/assets/solarion/textures/item/nova_antares_core.png.mcmeta"));
        assertNotNull(getClass().getResource("/assets/solarion/models/item/nova_antares_core.json"));
        assertNovaProcessing("antares_core", "pseudo_black_hole");
        assertTrue(readText("/solarion-creative.json").contains("\"nova_antares_core\""));
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
            assertTrue(lang.has("item.solarion.nova_antares_core"));
            assertTrue(lang.has("tooltip.solarion.nova_antares_core"));
            assertTrue(lang.has("guide.solarion.about.nova_antares_core"));
            assertTrue(lang.has("guide.solarion.source.antares_core"));
        }
    }

    @Test
    public void galaxiaCyclesThreeIndependentSkillsAndKeepsMelee() {
        var book = SpellBook.BOOKS.get("galaxia");
        var cfg = AstralWeaponsRules.DATA.galaxia();
        assertNull(book.normal());
        assertEquals(List.of("dark_nebula", "wave_star", "cosmic_rupture"),
                book.skills().stream().map(SpellBook.Spell::id).toList());
        assertSame(book.slot(0), book.slot(3));
        assertSame(book.slot(2), book.slot(-1));
        for(var s:book.skills()) assertEquals(PlayerData.Affinity.SPACE, s.affinity());
        var nova = book.slot(0);
        assertEquals(cfg.skillDamage(), nova.damage(), 0.001);
        assertEquals(cfg.baseHypernovaRadius(), nova.radius(), 0.001);
        assertEquals(cfg.cooldownTicks(), nova.cooldown());
        assertEquals(cfg.mana(), nova.mana());
        assertEquals(cfg.absorbTicks(), nova.duration());
        var wave = book.slot(1);
        assertEquals(1, wave.circles());
        assertEquals(0, wave.orbit(), 0.001);
        assertEquals("wave_star_sigil", wave.circle());
        assertTrue("Wave Star must wait for sigil construction before firing", wave.windup() >= 12);
        assertTrue(wave.repeat());
        assertTrue(wave.colors().size()>1);
        assertEquals(6, java.util.stream.IntStream.range(0,100).filter(wave::firing).count());
        try (var reader = new java.io.InputStreamReader(
                java.util.Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            var pat = art.compile("wave_star_sigil");
            assertTrue("wave_star_sigil should have >= 3 planes", pat.style().planes().size() >= 3);
            assertTrue("wave_star_sigil should have >= 6 prismatic palette colors", pat.style().palette().size() >= 6);
            assertTrue("wave_star_sigil assemble must be slow enough to watch (>=14)", pat.style().assemble() >= 14.0);
            assertEquals("wave_star_sigil must not pulse/recoil", 0.0, pat.style().recoil(), 0.0001);
            double minAt = 1.0, maxAt = 0.0;
            for (var plane : pat.style().planes()) for (var part : plane.parts()) {
                minAt = Math.min(minAt, part.at());
                maxAt = Math.max(maxAt, part.at());
            }
            assertEquals("First stage must start at 0.0", 0.0, minAt, 0.0001);
            assertTrue("Final construction stage must start at >= 0.70, got " + maxAt, maxAt >= 0.70);
            assertFalse(pat.near().isEmpty());
            assertFalse(pat.far().isEmpty());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        var cut = book.slot(2);
        assertEquals(SpellBook.Kind.RIFT, cut.kind());
        assertTrue(cut.damage()>nova.damage());
        assertEquals(18, cut.range(), 0.001);
        assertEquals(14, cut.duration());
        try {
            String visualsSrc = java.nio.file.Files.readString(
                    java.nio.file.Path.of("src/main/java/dev/solarion/SpellVisuals.java"), StandardCharsets.UTF_8);
            assertTrue("Cosmic Rupture must use Galaxia animated nebula texture",
                    visualsSrc.contains("textures/item/galaxia_nebula.png"));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void galaxiaSpec3DModelAudioRecipeAndLangComplete() throws IOException {
        var g = AstralWeaponsRules.DATA.galaxia();
        assertEquals(12.0, g.meleeDamage(), 0.001);
        assertEquals(0, g.durability());
        assertEquals(34.0, g.skillDamage(), 0.001);
        assertEquals(110, g.mana());
        assertEquals(160, g.cooldownTicks());
        assertTrue(g.critSplashRadius() > g.hitSplashRadius());

        // 3D model uses crystal + animated 16-frame nebula textures and valid MC rotations
        var model = JsonParser.parseString(readText("/assets/solarion/models/item/galaxia.json")).getAsJsonObject();
        var textures = model.getAsJsonObject("textures");
        assertEquals("solarion:item/galaxia_crystal", textures.get("crystal").getAsString());
        assertEquals("solarion:item/galaxia_nebula", textures.get("nebula").getAsString());
        var validAngles = java.util.Set.of(-45.0, -22.5, 0.0, 22.5, 45.0);
        for (var el : model.getAsJsonArray("elements")) {
            var obj = el.getAsJsonObject();
            if (obj.has("rotation")) {
                double ang = obj.getAsJsonObject("rotation").get("angle").getAsDouble();
                assertTrue("Invalid MC rotation angle in galaxia.json: " + ang, validAngles.contains(ang));
            }
        }
        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/galaxia_crystal.png")) {
            assertNotNull(in);
            var img = ImageIO.read(in);
            assertEquals(64, img.getWidth());
            assertEquals(64, img.getHeight());
        }
        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/galaxia_nebula.png")) {
            assertNotNull(in);
            var img = ImageIO.read(in);
            assertEquals(32, img.getWidth());
            assertEquals(512, img.getHeight());
        }
        var meta = JsonParser.parseString(readText("/assets/solarion/textures/item/galaxia_nebula.png.mcmeta"))
                .getAsJsonObject().getAsJsonObject("animation");
        assertTrue(meta.get("interpolate").getAsBoolean());

        // Shaped BSB recipe
        var recipe = JsonParser.parseString(readText("/data/solarion/recipes/galaxia.json")).getAsJsonObject();
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        assertEquals("BSB", recipe.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("solarion:pseudo_black_hole",
                recipe.getAsJsonObject("key").getAsJsonObject("B").get("item").getAsString());
        assertEquals("solarion:nebula_sword",
                recipe.getAsJsonObject("key").getAsJsonObject("S").get("item").getAsString());

        // Audio files + sounds.json + subtitles
        var sounds = JsonParser.parseString(readText("/assets/solarion/sounds.json")).getAsJsonObject();
        for (String key : List.of("galaxia_nebula_charge", "galaxia_hypernova")) {
            assertTrue("Missing sounds.json entry: " + key, sounds.has(key));
            assertNotNull("Missing audio file: " + key, getClass().getResource("/assets/solarion/sounds/" + key + ".ogg"));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
                assertTrue(locale + " missing subtitle.solarion." + key, lang.has("subtitle.solarion." + key));
            }
        }

        // Guide, creative tab & lang
        assertTrue(readText("/solarion-guide.json").contains("\"solarion:galaxia\""));
        assertTrue(readText("/solarion-creative.json").contains("\"galaxia\""));
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = JsonParser.parseString(readText("/assets/solarion/lang/" + locale + ".json")).getAsJsonObject();
            assertTrue(lang.has("item.solarion.galaxia"));
            assertTrue(lang.has("tooltip.solarion.galaxia"));
            assertTrue(lang.has("entity.solarion.dark_nebula"));
            assertTrue(lang.has("guide.solarion.about.galaxia"));
            assertTrue(lang.has("guide.solarion.source.nebula_sword"));
        }

        // Verify crystal hilt/guard stays compact while nebula blade spans full dynamic length
        double crystalMaxY = Double.NEGATIVE_INFINITY;
        double nebulaMinY = Double.POSITIVE_INFINITY;
        double nebulaMaxY = Double.NEGATIVE_INFINITY;
        int rotatedNebula = 0;
        for (var el : model.getAsJsonArray("elements")) {
            var obj = el.getAsJsonObject();
            String tex = obj.getAsJsonObject("faces").getAsJsonObject("north").get("texture").getAsString();
            double y0 = obj.getAsJsonArray("from").get(1).getAsDouble();
            double y1 = obj.getAsJsonArray("to").get(1).getAsDouble();
            if ("#crystal".equals(tex)) crystalMaxY = Math.max(crystalMaxY, Math.max(y0, y1));
            if ("#nebula".equals(tex)) {
                nebulaMinY = Math.min(nebulaMinY, Math.min(y0, y1));
                nebulaMaxY = Math.max(nebulaMaxY, Math.max(y0, y1));
                if (obj.has("rotation")) rotatedNebula++;
            }
        }
        assertTrue("Galaxia crystal hilt/guard must stay compact (<= 6.5), got " + crystalMaxY, crystalMaxY <= 6.5);
        assertTrue("Galaxia nebula blade must extend down near hilt (<= 2.5), got " + nebulaMinY, nebulaMinY <= 2.5);
        assertTrue("Galaxia nebula blade must reach apex (>= 31.0), got " + nebulaMaxY, nebulaMaxY >= 31.0);
        assertTrue("Galaxia nebula blade span must be >= 28.0, got " + (nebulaMaxY - nebulaMinY),
                (nebulaMaxY - nebulaMinY) >= 28.0);
        assertTrue("Galaxia nebula blade must have multiple rotated flowing segments, got " + rotatedNebula,
                rotatedNebula >= 6);

        // Verify Nova Antares skips the tilted blue Hymetius ring in both entity & renderer
        // and DarkNebulaRenderer uses the animated Galaxia nebula texture for Hypernova
        var weaponsSrc = java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/java/dev/solarion/AstralWeapons.java"), StandardCharsets.UTF_8);
        var clientSrc = java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/java/dev/solarion/AstralEntitiesClient.java"), StandardCharsets.UTF_8);
        assertTrue(weaponsSrc.contains("if (!isNovaMode())"));
        assertTrue(clientSrc.contains("if (!e.isNovaMode())"));
        assertTrue(clientSrc.contains("GALAXIA_NEBULA_TEX"));
        assertTrue(clientSrc.contains("textures/item/galaxia_nebula.png"));
    }

    private void assertNovaProcessing(String base, String material) throws IOException {
        var rules = BenchRules.DATA;
        String input = "solarion:" + base, option = "solarion:" + material;
        String output = "solarion:nova_" + base;
        var recipe = rules.match(input, option);
        assertNotNull(base, recipe);
        assertEquals("nova", recipe.type());
        assertEquals(output, recipe.output());
        assertEquals(120, recipe.energy());
        assertEquals(1, recipe.outputCount());
        assertEquals(1, rules.destination(input, null, option));
        assertEquals(2, rules.destination(option, input, null));
        assertNull(rules.match(option, input));
        assertNull(rules.match(input, null));
        assertNull(rules.match(input, option.endsWith("black_hole")
                ? "solarion:pseudo_neutron_star" : "solarion:pseudo_black_hole"));
        assertNull(getClass().getResource("/data/solarion/recipes/nova_" + base + ".json"));
        assertFalse(readText("/solarion-guide.json").contains("\"" + output + "\""));
        assertEquals(output, GuideData.Recipe.processing(recipe).item());
    }
}
