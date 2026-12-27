package dev.solarion;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.*;

public class LawTempleContentTest {
    private static JsonObject readJson(String path) throws IOException {
        try (var stream = LawTempleContentTest.class.getResourceAsStream(path)) {
            assertNotNull(path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void layoutPreservesAllAnchorsBoundsAndExportsPreview() throws IOException {
        var c = new BlockPos(0, 0, 0);
        var plan = TempleLayout.buildPlan(c);
        var mats = plan.materials();
        int ext = TempleRules.DATA.extent();

        assertEquals(c.south(TempleRules.DATA.spacing()), plan.entry());
        assertEquals(plan.entry().east(3).above(), plan.crystal());
        assertEquals("warp_crystal", mats.get(plan.crystal()));
        assertFalse(mats.containsKey(plan.crystal().above()));

        // Entry landing pad must be clear 3x3 walkable floor
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                var pad = plan.entry().offset(dx, 0, dz);
                String floor = mats.get(pad);
                assertTrue("Invalid entry pad at " + pad + ": " + floor,
                        "temple_floor".equals(floor) || "gold_trim".equals(floor));
                for (int y = 1; y <= 4; y++) assertFalse("Occluded entry air at " + pad.above(y), mats.containsKey(pad.above(y)));
            }
        }

        // All 3 seals must be tablet over carved_relief with open air above
        assertEquals(3, plan.seals().size());
        for (var seal : plan.seals()) {
            assertEquals("tablet", mats.get(seal));
            assertEquals("carved_relief", mats.get(seal.below()));
            assertFalse(mats.containsKey(seal.above()));
        }

        // Every gate block must match plan.gate()
        assertFalse(plan.gate().isEmpty());
        for (var g : plan.gate()) assertEquals("gate", mats.get(g));
        long gateCount = mats.values().stream().filter("gate"::equals).count();
        assertEquals(plan.gate().size(), gateCount);

        // Every placed block must stay strictly within chunk-ticket extent and safe height
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        var arr = new JsonArray();
        for (var e : mats.entrySet()) {
            var p = e.getKey();
            assertTrue("X out of bounds: " + p, Math.abs(p.getX() - c.getX()) <= ext);
            assertTrue("Z out of bounds: " + p, Math.abs(p.getZ() - c.getZ()) <= ext);
            minY = Math.min(minY, p.getY());
            maxY = Math.max(maxY, p.getY());
            var row = new JsonArray();
            row.add(p.getX());
            row.add(p.getY());
            row.add(p.getZ());
            row.add(e.getValue());
            arr.add(row);
        }
        assertTrue("Too deep: " + minY, minY >= -TempleRules.DATA.depth());
        assertTrue("Too tall for Y216 spawn: " + maxY, 216 + maxY < 320);

        // Export exact TempleLayout geometry for structure preview rendering
        var out = new JsonObject();
        out.addProperty("spacing", TempleRules.DATA.spacing());
        out.addProperty("extent", ext);
        out.addProperty("blockCount", mats.size());
        out.add("blocks", arr);
        Path target = Path.of("build", "law_temple_structure.json");
        Files.createDirectories(target.getParent());
        Files.writeString(target, new Gson().toJson(out), StandardCharsets.UTF_8);
    }

    @Test public void contentConfigEncountersLootRecipesAndAssetsAreComplete() throws IOException {
        var cfg = readJson("/solarion-law-temple-content.json");
        assertTrue(cfg.getAsJsonObject("spawner").get("intervalTicks").getAsInt() > 0);
        assertTrue(cfg.getAsJsonObject("archangel").get("hp").getAsDouble()
                > cfg.getAsJsonObject("guardian").get("hp").getAsDouble() * 3.0);
        assertTrue(cfg.getAsJsonObject("swordOfLight").get("meleeDamage").getAsDouble() > 0);
        assertEquals(4, cfg.getAsJsonObject("chalkArmor").getAsJsonArray("defense").size());

        var mobs = List.of("angel_judgment", "angel_prayer", "angel_support", "angel_guardian", "archangel");
        for (String id : mobs) {
            var enc = readJson("/data/solarion/solarion_encounters/" + id + ".json");
            assertTrue(id, enc.get("level").getAsInt() >= 40);
            assertEquals(4, enc.getAsJsonArray("factors").size());

            var loot = readJson("/data/solarion/loot_tables/entities/" + id + ".json");
            assertTrue(id, loot.getAsJsonArray("pools").size() >= 3);

            assertNotNull(id + " geo", LawTempleContentTest.class.getResourceAsStream("/assets/solarion/models/entity/" + id + ".geo.json"));
            assertNotNull(id + " tex", LawTempleContentTest.class.getResourceAsStream("/assets/solarion/textures/entity/" + id + ".png"));
            assertNotNull(id + " glow", LawTempleContentTest.class.getResourceAsStream("/assets/solarion/textures/entity/" + id + "_glow.png"));
            assertNotNull(id + " egg", LawTempleContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + id + "_spawn_egg.json"));
        }

        // Sigils, pixel VFX, Archangel boss bar theme & textures
        var sigils = readJson("/assets/solarion/vfx/sigils.json").getAsJsonObject("styles");
        for (String key : List.of("law_halo_ambient", "law_prayer_sigil", "law_judgment_pillar")) {
            assertTrue(key, sigils.has(key));
        }
        var pixel = readJson("/assets/solarion/vfx/pixel.json").getAsJsonObject("effects");
        for (String key : List.of("law_sword_slash", "law_heal_pulse", "law_judgment_strike")) {
            assertTrue(key, pixel.has(key));
        }
        var barTheme = BossBars.DATA.themes().get(net.minecraft.resources.ResourceLocation.tryParse("solarion:archangel"));
        assertNotNull("archangel boss bar theme", barTheme);
        for (var spec : List.of(new Object[]{barTheme.ends(), 80, 40}, new Object[]{barTheme.center(), 28, 13}, new Object[]{barTheme.fill(), 192, 10})) {
            var rl = (net.minecraft.resources.ResourceLocation) spec[0];
            try (var in = LawTempleContentTest.class.getResourceAsStream("/assets/" + rl.getNamespace() + "/" + rl.getPath())) {
                assertNotNull(rl.toString(), in);
                var img = ImageIO.read(in);
                assertEquals(spec[1], img.getWidth());
                assertEquals(spec[2], img.getHeight());
            }
        }
    }
}
