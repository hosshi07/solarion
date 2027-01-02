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
    @Test public void sanctuaryHasUnbrokenCombatFloorAndClearProcessionalWay(){
        var c=new BlockPos(-8,216,41);
        var plan=TempleLayout.buildPlan(c);
        var blocks=plan.materials();
        int r=TempleRules.DATA.hallRadius();
        assertTrue(r>=18);
        for(int x=3-r;x<=r-3;x++)for(int z=3-r;z<=r-3;z++){
            assertNotNull(blocks.get(c.offset(x,0,z)));
            for(int y=1;y<=8;y++)assertFalse(blocks.containsKey(c.offset(x,y,z)));
        }
        for(int x=-2;x<=2;x++)for(int z=0;z<=TempleRules.DATA.spacing();z++){
            assertTrue(blocks.containsKey(c.offset(x,0,z)));
            for(int y=1;y<=5;y++){
                var pos=c.offset(x,y,z);
                if(z==r)assertTrue(plan.gate().contains(pos));
                else assertFalse("Obstruction at "+pos,blocks.containsKey(pos));
            }
        }
        assertTrue(blocks.keySet().stream().allMatch(p->p.getY()-c.getY()<=GreatSanctum.maxHeight()));
    }

    private static JsonObject readJson(String path) throws IOException {
        try (var stream = LawTempleContentTest.class.getResourceAsStream(path)) {
            assertNotNull(path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void perimeterWalkReachesEveryTrialWithClosedGate(){
        var plan=TempleLayout.buildPlan(BlockPos.ZERO);
        var blocks=plan.materials();
        var seen=new java.util.HashSet<BlockPos>();
        var queue=new java.util.ArrayDeque<BlockPos>();
        queue.add(plan.entry());
        while(!queue.isEmpty()){
            var floor=queue.remove();
            if(!blocks.containsKey(floor) || blocks.containsKey(floor.above())
                    || blocks.containsKey(floor.above(2)) || !seen.add(floor))continue;
            queue.add(floor.north());
            queue.add(floor.south());
            queue.add(floor.east());
            queue.add(floor.west());
        }
        assertFalse(seen.contains(plan.center()));
        for(var tablet:plan.seals())
            assertTrue("Unreachable trial "+tablet,seen.stream().anyMatch(p->p.distManhattan(tablet.below(2))==1));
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

        // Overhauled Archangel boss: 512x512 atlas, hierarchical bones, sculpted feathered wings, clear hands & dual halos
        var archGeo = readJson("/assets/solarion/models/entity/archangel.geo.json");
        assertEquals(512, archGeo.getAsJsonArray("texture_size").get(0).getAsInt());
        assertEquals(512, archGeo.getAsJsonArray("texture_size").get(1).getAsInt());
        var archParts = new java.util.HashSet<String>();
        int archBoxes = 0;
        for (var pEl : archGeo.getAsJsonArray("parts")) {
            var pObj = pEl.getAsJsonObject();
            archParts.add(pObj.get("name").getAsString());
            archBoxes += pObj.getAsJsonArray("boxes").size();
        }
        assertTrue("Archangel must have >= 90 sculpted boxes, got " + archBoxes, archBoxes >= 90);
        for (String reqBone : List.of(
                "halo_vertical", "halo_crown", "right_hand", "left_hand",
                "wing_upper_l", "wing_upper_r", "wing_mid_l", "wing_mid_r",
                "wing_lower_l", "wing_lower_r", "tablets")) {
            assertTrue("Missing archangel bone: " + reqBone, archParts.contains(reqBone));
        }
        for (String suffix : List.of("", "_glow")) {
            try (var in = LawTempleContentTest.class.getResourceAsStream("/assets/solarion/textures/entity/archangel" + suffix + ".png")) {
                assertNotNull("archangel" + suffix + ".png", in);
                var img = ImageIO.read(in);
                assertEquals(512, img.getWidth());
                assertEquals(512, img.getHeight());
            }
        }

        // Sigils, pixel VFX, Archangel boss bar theme & textures
        var sigils = readJson("/assets/solarion/vfx/sigils.json").getAsJsonObject("styles");
        for (String key : List.of("law_halo_ambient", "law_prayer_sigil", "law_judgment_pillar", "law_judgment_pillar_base")) {
            assertTrue(key, sigils.has(key));
        }
        // Sacred Judgment Pillar origin & base sigils: strictly 2-3 planes of circles (ring) & triangles (polygon count=3)
        for (String sigilKey : List.of("law_judgment_pillar", "law_judgment_pillar_base")) {
            var pillarPlanes = sigils.getAsJsonObject(sigilKey).getAsJsonArray("planes");
            assertTrue(sigilKey + " planes 2..3", pillarPlanes.size() >= 2 && pillarPlanes.size() <= 3);
            for (var pEl : pillarPlanes) {
                for (var partEl : pEl.getAsJsonObject().getAsJsonArray("parts")) {
                    var part = partEl.getAsJsonObject();
                    String t = part.get("type").getAsString();
                    assertTrue(sigilKey + " only ring or triangle allowed, got " + t,
                            "ring".equals(t) || ("polygon".equals(t) && part.get("count").getAsInt() == 3));
                }
            }
        }
        assertNotEquals(sigils.getAsJsonObject("law_judgment_pillar").toString(),
                sigils.getAsJsonObject("law_judgment_pillar_base").toString());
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

    @Test public void angelGearConfigRecipesAndAssetsValid() throws IOException {
        var cfg = readJson("/solarion-angel-gear.json");
        assertTrue(cfg.getAsJsonObject("lance").get("dashDamage").getAsDouble() > 0);
        assertTrue(cfg.getAsJsonObject("aegis").get("counterDamage").getAsDouble() > 0);
        assertTrue(cfg.getAsJsonObject("staff").get("healAmount").getAsDouble() > 0);
        assertTrue(cfg.getAsJsonObject("elixir").get("healAmount").getAsDouble() > 0);
        assertTrue(cfg.getAsJsonObject("charm").get("angelDamageReduction").getAsDouble() > 0);

        // Verify user-specified recipe ingredients
        var lanceRec = readJson("/data/solarion/recipes/angelic_lance.json").toString();
        assertTrue("angelic_lance must use gold_ingot", lanceRec.contains("minecraft:gold_ingot"));
        var aegisRec = readJson("/data/solarion/recipes/chalk_aegis.json").toString();
        assertTrue("chalk_aegis must use shield", aegisRec.contains("minecraft:shield"));
        var elixirRec = readJson("/data/solarion/recipes/sanctuary_elixir.json").toString();
        assertTrue("sanctuary_elixir must use mana_concentrate", elixirRec.contains("solarion:mana_concentrate"));
        assertFalse("sanctuary_elixir must not use glass_bottle", elixirRec.contains("minecraft:glass_bottle"));

        for (String id : List.of("angelic_lance", "chalk_aegis", "angelic_staff", "sanctuary_elixir", "angel_feather_charm")) {
            assertNotNull("model " + id, LawTempleContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + id + ".json"));
            assertNotNull("tex " + id, LawTempleContentTest.class.getResourceAsStream("/assets/solarion/textures/item/" + id + ".png"));
            assertNotNull("recipe " + id, LawTempleContentTest.class.getResourceAsStream("/data/solarion/recipes/" + id + ".json"));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = readJson("/assets/solarion/lang/" + locale + ".json");
                assertTrue(locale + " item." + id, lang.has("item.solarion." + id));
                assertTrue(locale + " tooltip." + id, lang.has("tooltip.solarion." + id));
                assertTrue(locale + " about." + id, lang.has("guide.solarion.about." + id));
            }
        }
        assertNotNull("blocking shield model",
                LawTempleContentTest.class.getResourceAsStream("/assets/solarion/models/item/chalk_aegis_blocking.json"));
    }

    @Test public void archangelXpAndJudgmentBellAssetsValid() throws IOException {
        var enc = readJson("/data/solarion/solarion_encounters/archangel.json");
        assertEquals(1000, enc.get("xp").getAsInt());

        var spells = readJson("/solarion-spells.json");
        var bell = spells.getAsJsonObject("judgment_bell");
        assertNotNull("missing judgment_bell spell profile", bell);
        assertEquals("bell_chime", bell.getAsJsonObject("normal").get("id").getAsString());
        assertEquals(2, bell.getAsJsonArray("skills").size());

        var ui = AbilityUi.read(new InputStreamReader(
                LawTempleContentTest.class.getResourceAsStream("/assets/solarion/ability_ui.json"), StandardCharsets.UTF_8));
        var theme = ui.items().get(net.minecraft.resources.ResourceLocation.tryParse("solarion:judgment_bell"));
        assertNotNull("missing judgment_bell ability_ui theme", theme);
        for (String skill : List.of("seraph_orbs", "sacred_pillars")) {
            var rl = theme.icons().get(skill);
            assertNotNull(skill, rl);
            try (var in = LawTempleContentTest.class.getResourceAsStream("/assets/" + rl.getNamespace() + "/" + rl.getPath())) {
                assertNotNull(rl.toString(), in);
                var img = ImageIO.read(in);
                assertEquals(24, img.getWidth());
                assertEquals(24, img.getHeight());
            }
        }
        for (var frame : List.of(theme.motif(), theme.selected())) {
            try (var in = LawTempleContentTest.class.getResourceAsStream("/assets/" + frame.getNamespace() + "/" + frame.getPath())) {
                assertNotNull(frame.toString(), in);
                var img = ImageIO.read(in);
                assertEquals(40, img.getWidth());
                assertEquals(40, img.getHeight());
            }
        }
        for (String res : List.of(
                "/assets/solarion/models/item/judgment_bell.json",
                "/assets/solarion/textures/item/judgment_bell.png",
                "/assets/solarion/textures/item/judgment_bell_anim.png",
                "/assets/solarion/textures/item/judgment_bell_anim.png.mcmeta",
                "/data/solarion/recipes/judgment_bell.json")) {
            assertNotNull("missing " + res, LawTempleContentTest.class.getResourceAsStream(res));
        }
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = readJson("/assets/solarion/lang/" + locale + ".json");
            for (String key : List.of("item.solarion.judgment_bell", "tooltip.solarion.judgment_bell",
                    "ability.solarion.bell_chime", "ability.solarion.seraph_orbs", "ability.solarion.sacred_pillars",
                    "guide.solarion.about.judgment_bell", "guide.solarion.source.bell")) {
                assertTrue(locale + " missing " + key, lang.has(key));
            }
        }
    }

    @Test public void archangelUnlocksCap60AndQueensRoseUpdatesValid() throws IOException {
        var prog = readJson("/data/solarion/solarion_encounters/progression.json");
        var boss = prog.getAsJsonObject("bosses").getAsJsonObject("solarion:archangel");
        assertNotNull("progression missing solarion:archangel", boss);
        assertEquals(60, boss.get("cap").getAsInt());

        var form = readJson("/solarion-queens-rose-form.json");
        boolean foundRegen = false;
        for (var el : form.getAsJsonArray("parts")) {
            var part = el.getAsJsonObject();
            if ("solarion:queen_hidden_regen".equals(part.get("id").getAsString())) {
                foundRegen = true;
                assertEquals(50.0, part.get("value").getAsDouble(), 1e-6);
                assertEquals(25.0, part.get("secondary").getAsDouble(), 1e-6);
                assertEquals(1.0, part.get("tertiary").getAsDouble(), 1e-6);
            }
        }
        assertTrue("missing solarion:queen_hidden_regen part", foundRegen);
        assertEquals(50, QueensRoseForm.regenIntervalTicks(false, 50, 25));
        assertEquals(25, QueensRoseForm.regenIntervalTicks(true, 50, 25));

        var sounds = readJson("/assets/solarion/sounds.json");
        for (String key : List.of("queens_rose_transform", "queens_rose_detransform")) {
            assertTrue("sounds.json missing " + key, sounds.has(key));
            assertNotNull("missing ogg for " + key,
                    LawTempleContentTest.class.getResourceAsStream("/assets/solarion/sounds/" + key + ".ogg"));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = readJson("/assets/solarion/lang/" + locale + ".json");
                assertTrue(locale + " missing subtitle.solarion." + key, lang.has("subtitle.solarion." + key));
            }
        }
    }
}
