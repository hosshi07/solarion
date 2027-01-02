package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.Assert.*;

public final class WorldLibraryTest {
    private static final List<String> ALL_BLOCKS = List.of(
            "library_ivory_stone", "library_ivory_brick", "library_ivory_stairs", "library_ivory_slab",
            "library_slate_tile", "library_gilded_pillar", "library_carved_cornice", "library_carpet_indigo",
            "library_stained_glass", "library_dome_glass", "library_brass_railing", "library_walnut_planks",
            "library_bookshelf", "library_arcane_bookshelf", "library_star_lantern", "library_candelabra",
            "library_rune_floor_lamp", "library_sigil_floor", "library_grimoire_lectern", "library_book_stack",
            "library_celestial_orrery"
    );

    @Test
    public void configBoundsAndNoOverlapWithExistingOverworldDungeons() {
        var cfg = WorldLibraryRules.DATA;
        assertTrue("Must be massive dungeon scale", cfg.halfExtent() >= 40);
        assertTrue("Must have soaring dome height", cfg.domeApex() >= 50);

        BlockPos lib = cfg.center(cfg.originX(), cfg.originZ());
        assertEquals(cfg.originX(), lib.getX());
        assertEquals(cfg.originZ(), lib.getZ());
        assertEquals(cfg.baseY(), lib.getY());

        double distSpawn = Math.hypot(lib.getX(), lib.getZ());
        double distTemple = Math.hypot(lib.getX() - 768, lib.getZ() + 512);
        double distVolcano = Math.hypot(lib.getX() - 1536, lib.getZ() - 1024);
        assertTrue("Too close to world spawn/town quarter: " + distSpawn, distSpawn > 500);
        assertTrue("Too close to Law Temple: " + distTemple, distTemple > 500);
        assertTrue("Too close to Volcano Forge: " + distVolcano, distVolcano > 500);

        BlockPos shifted = cfg.center(cfg.originX() + cfg.spacing(), cfg.originZ());
        assertEquals(cfg.originX() + cfg.spacing(), shifted.getX());
    }

    @Test
    public void layoutUsesAllOriginalBlocksAndConnectsAllFloors() throws IOException {
        Set<WorldLibraryLayout.Kind> used = EnumSet.noneOf(WorldLibraryLayout.Kind.class);
        for (int dx = -WorldLibraryLayout.HALF; dx <= WorldLibraryLayout.HALF; dx++) {
            for (int dz = -WorldLibraryLayout.HALF; dz <= WorldLibraryLayout.HALF; dz++) {
                for (int dy = WorldLibraryLayout.MIN_Y - 1; dy <= WorldLibraryLayout.MAX_Y; dy++) {
                    used.add(WorldLibraryLayout.sample(dx, dy, dz).kind());
                }
            }
        }
        for (WorldLibraryLayout.Kind k : WorldLibraryLayout.Kind.values()) {
            assertTrue("Unused WorldLibraryLayout.Kind: " + k, used.contains(k));
        }

        // 1. South Grand Entrance portal (dx=0, dz=35..44) must be open with >= 4 headroom
        for (int dz = 35; dz <= 44; dz++) {
            assertNotEquals("Missing floor at south entrance dz=" + dz,
                    WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(0, 0, dz).kind());
            for (int dy = 2; dy <= 5; dy++) {
                assertEquals("Blocked south entrance at dy=" + dy + " dz=" + dz,
                        WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(0, dy, dz).kind());
            }
        }

        // 2. Central 1F Rotunda sightline is open right up to 2F suspended dais underside
        for (int dy = 1; dy <= 11; dy++) {
            assertEquals("Rotunda shaft blocked at dy=" + dy,
                    WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(0, dy, 0).kind());
        }

        // 3. Verify 1F -> 2F North Imperial Staircase continuous lower + upper flights
        for (int dz = -18; dz >= -23; dz--) {
            int expectedY = -17 - dz;
            assertEquals("Missing 1F->2F lower stair at dz=" + dz + " dy=" + expectedY,
                    WorldLibraryLayout.Kind.IVORY_STAIRS, WorldLibraryLayout.sample(0, expectedY, dz).kind());
            for (int h = 1; h <= 3; h++) {
                assertEquals("No headroom on 1F->2F lower stair at dz=" + dz + " dy=" + (expectedY + h),
                        WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(0, expectedY + h, dz).kind());
            }
        }
        for (int dz = -23; dz <= -18; dz++) {
            int expectedY = 7 + (dz + 23);
            assertEquals("Missing 1F->2F upper stair at dz=" + dz + " dy=" + expectedY,
                    WorldLibraryLayout.Kind.IVORY_STAIRS, WorldLibraryLayout.sample(6, expectedY, dz).kind());
            for (int h = 1; h <= 3; h++) {
                assertEquals("No headroom on 1F->2F upper stair at dz=" + dz + " dy=" + (expectedY + h),
                        WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(6, expectedY + h, dz).kind());
            }
        }

        // 4. Verify 1F -> B1 North Flank descending stairs
        for (int dz = -18; dz >= -29; dz--) {
            int expectedY = -1 - (-18 - dz);
            assertEquals("Missing 1F->B1 stair at dz=" + dz + " dy=" + expectedY,
                    WorldLibraryLayout.Kind.IVORY_STAIRS, WorldLibraryLayout.sample(13, expectedY, dz).kind());
            for (int h = 1; h <= 3; h++) {
                assertEquals("No headroom on 1F->B1 stair at dz=" + dz + " dy=" + (expectedY + h),
                        WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(13, expectedY + h, dz).kind());
            }
        }

        // 5. Verify 2F -> 3F East/West grand stairs
        for (int dz = 12; dz >= 1; dz--) {
            int expectedY = 13 + (12 - dz);
            assertEquals("Missing 2F->3F stair at dz=" + dz + " dy=" + expectedY,
                    WorldLibraryLayout.Kind.IVORY_STAIRS, WorldLibraryLayout.sample(21, expectedY, dz).kind());
            for (int h = 1; h <= 3; h++) {
                assertEquals("No headroom on 2F->3F stair at dz=" + dz + " dy=" + (expectedY + h),
                        WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(21, expectedY + h, dz).kind());
            }
        }

        // 6. Verify 3F -> 4F East/West dome ascent stairs
        for (int ax = 24; ax >= 13; ax--) {
            int expectedY = 25 + (24 - ax);
            assertEquals("Missing 3F->4F stair at dx=" + ax + " dy=" + expectedY,
                    WorldLibraryLayout.Kind.IVORY_STAIRS, WorldLibraryLayout.sample(ax, expectedY, -12).kind());
            for (int h = 1; h <= 3; h++) {
                assertEquals("No headroom on 3F->4F stair at dx=" + ax + " dy=" + (expectedY + h),
                        WorldLibraryLayout.Kind.AIR, WorldLibraryLayout.sample(ax, expectedY + h, -12).kind());
            }
        }

        renderArchitecturePreview();
    }

    private static Color colorFor(WorldLibraryLayout.Kind k) {
        return switch (k) {
            case AIR -> new Color(18, 22, 36);
            case IVORY_STONE -> new Color(220, 211, 192);
            case IVORY_BRICK -> new Color(190, 180, 160);
            case IVORY_STAIRS -> new Color(238, 222, 178);
            case IVORY_SLAB -> new Color(205, 196, 174);
            case SLATE_TILE -> new Color(46, 58, 92);
            case GILDED_PILLAR -> new Color(226, 190, 98);
            case CARVED_CORNICE -> new Color(205, 164, 72);
            case CARPET_INDIGO -> new Color(36, 48, 108);
            case STAINED_GLASS -> new Color(86, 148, 240);
            case DOME_GLASS -> new Color(66, 98, 210);
            case BRASS_RAILING -> new Color(196, 154, 62);
            case WALNUT_PLANKS -> new Color(96, 62, 42);
            case BOOKSHELF -> new Color(138, 86, 52);
            case ARCANE_BOOKSHELF -> new Color(142, 92, 218);
            case STAR_LANTERN -> new Color(130, 242, 255);
            case CANDELABRA -> new Color(255, 228, 128);
            case RUNE_FLOOR_LAMP -> new Color(84, 214, 255);
            case SIGIL_FLOOR -> new Color(245, 208, 102);
            case GRIMOIRE_LECTERN -> new Color(166, 222, 255);
            case BOOK_STACK -> new Color(168, 78, 98);
            case CELESTIAL_ORRERY -> new Color(255, 232, 118);
        };
    }

    @Test public void placeNameCoversTheGateVaultTowersAndDome(){
        var rules=WorldLibraryRules.DATA;
        var center=rules.center(0,0);
        assertTrue(rules.inside(center,rules.entrancePos(center)));
        assertTrue(rules.inside(center,center.offset(0,-11,-31)));
        assertTrue(rules.inside(center,center.offset(26,25,-26)));
        assertTrue(rules.inside(center,center.above(37)));
        assertFalse(rules.inside(center,center.below(13)));
        assertFalse(rules.inside(center,center.east(rules.clearRadius()+1)));
    }

    @Test public void mountainCutAndProjectingWings(){
        var rules=WorldLibraryRules.DATA;
        for(int x=-rules.clearRadius();x<=rules.clearRadius();x++)
            for(int z=-rules.clearRadius();z<=rules.clearRadius();z++)
                if(Math.hypot(x,z)<=rules.clearRadius())assertEquals(rules.baseY()-3,rules.terrainCeiling(x,z));
        for(int n=1;n<=rules.terrainRadius();n++){
            assertTrue(rules.terrainCeiling(n,0)>=rules.terrainCeiling(n-1,0));
            assertEquals(rules.terrainCeiling(n,0),rules.terrainCeiling(-n,0));
            assertTrue(rules.terrainCeiling(0,n)<=rules.terrainCeiling(0,n-1)+1);
        }
        for(int sign:new int[]{-1,1}){
            assertEquals(WorldLibraryLayout.Kind.GILDED_PILLAR,WorldLibraryLayout.sample(42*sign,18,12).kind());
            assertEquals(WorldLibraryLayout.Kind.AIR,WorldLibraryLayout.sample(42*sign,18,9).kind());
            assertEquals(WorldLibraryLayout.Kind.STAINED_GLASS,WorldLibraryLayout.sample(2,42,40*sign).kind());
            assertEquals(WorldLibraryLayout.Kind.CARVED_CORNICE,WorldLibraryLayout.sample(0,49,37*sign).kind());
        }
    }

    @Test public void entranceApproachConnectsHillsAndLowGroundWithoutCliffs() {
        int start=WorldLibraryRules.DATA.baseY()-3;
        for(int target:new int[]{start-5,start,start+22,start+44}){
            int last=start;
            for(int z=48;z<=WorldLibraryLayout.APPROACH_END;z++){
                int h=WorldLibraryLayout.approachY(z,start,target);
                assertTrue(Math.abs(h-last)<=1);
                if(z<=50)assertEquals(start,h);
                last=h;
            }
            assertEquals(target,last);
        }
    }

    @Test public void southGateAndVaultRoutesAreWalkable() {
        var rules=WorldLibraryRules.DATA;
        var center=rules.center(0,0);
        var gate=rules.entrancePos(center).subtract(center);
        assertEquals(WorldLibraryLayout.Kind.SLATE_TILE,WorldLibraryLayout.sample(gate.getX(),gate.getY()-1,gate.getZ()).kind());
        for(int y=1;y<=2;y++)assertEquals(WorldLibraryLayout.Kind.AIR,
                WorldLibraryLayout.sample(gate.getX(),y,gate.getZ()).kind());
        for(int side:new int[]{-1,1})for(int lane=12;lane<=14;lane++){
            int x=lane*side;
            for(int z=-16;z>=-31;z--){
                int floor=Math.max(-12,Math.min(0,z+17));
                var tile=WorldLibraryLayout.sample(x,floor,z);
                if(z<=-17 && z>=-29){
                    assertEquals(WorldLibraryLayout.Kind.IVORY_STAIRS,tile.kind());
                    assertEquals(net.minecraft.core.Direction.SOUTH,tile.facing());
                }else assertTrue(tile.kind()==WorldLibraryLayout.Kind.SLATE_TILE || tile.kind()==WorldLibraryLayout.Kind.RUNE_FLOOR_LAMP);
                for(int h=1;h<=3;h++)
                    assertEquals("Stair clearance "+x+","+z,WorldLibraryLayout.Kind.AIR,
                            WorldLibraryLayout.sample(x,floor+h,z).kind());
            }
        }
    }

    @Test public void wallsAndFurnishingsHaveStructuralSupport() {
        var air=WorldLibraryLayout.Kind.AIR;
        for(int x=-47;x<=47;x++) for(int z=-47;z<=47;z++) {
            if(!WorldLibraryLayout.inBuildingFootprint(x,z))continue;
            boolean outer=WorldLibraryLayout.inMainHall(x,z) || WorldLibraryLayout.inTower(x,z);
            boolean exposed=false;
            for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                int a=x+d.getStepX(),b=z+d.getStepZ();
                if(!WorldLibraryLayout.inMainHall(a,b) && !WorldLibraryLayout.inTower(a,b))exposed=true;
            }
            for(int y=-13;y<=60;y++) {
                var block=WorldLibraryLayout.sample(x,y,z);
                if(outer && exposed && y>=0 && y<=36 && !(z==40 && Math.abs(x)<=3 && y>0 && y<=9))
                    assertNotEquals("Exterior gap at "+x+","+y+","+z,air,block.kind());
                switch(block.kind()){
                    case GRIMOIRE_LECTERN,BOOK_STACK,CANDELABRA,CELESTIAL_ORRERY,CARPET_INDIGO,
                         WALNUT_PLANKS,BOOKSHELF,ARCANE_BOOKSHELF,BRASS_RAILING,STAR_LANTERN -> {
                        int support=block.kind()==WorldLibraryLayout.Kind.STAR_LANTERN && block.flag()?y+1:y-1;
                        assertNotEquals(block.kind()+" unsupported at "+x+","+y+","+z,air,
                                WorldLibraryLayout.sample(x,support,z).kind());
                    }
                    default -> {}
                }
            }
        }
    }

    private static void renderArchitecturePreview() throws IOException {
        Path outDir = Path.of("build", "reports", "world-library");
        Files.createDirectories(outDir);
        int cell = 3;
        int span = WorldLibraryLayout.HALF * 2 + 1; // 95
        int panelW = span * cell;
        int panelH = span * cell;
        int pad = 16;
        int W = panelW * 4 + pad * 5;
        int H = 64 + panelH + 26 + 240 + pad * 2;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(14, 17, 28));
        g.fillRect(0, 0, W, H);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.setColor(new Color(245, 214, 123));
        g.drawString("WORLD LIBRARY (95x95x73) — Exact Java Layout Floorplans, Cross-Section & South Facade", pad, 28);

        int[] floors = {WorldLibraryLayout.Y_B1, WorldLibraryLayout.Y_1F, WorldLibraryLayout.Y_2F, WorldLibraryLayout.Y_3F};
        String[] labels = {"B1 Vault (dy=-12)", "1F Grand Atrium (dy=0)", "2F Mezzanine & Bridges (dy=+12)", "3F Restricted Archive (dy=+24)"};
        for (int i = 0; i < 4; i++) {
            int ox = pad + i * (panelW + pad);
            int oy = 48;
            g.setColor(new Color(220, 224, 240));
            g.drawString(labels[i], ox, oy - 6);
            int fy = floors[i];
            for (int dz = -WorldLibraryLayout.HALF; dz <= WorldLibraryLayout.HALF; dz++) {
                for (int dx = -WorldLibraryLayout.HALF; dx <= WorldLibraryLayout.HALF; dx++) {
                    var obj = WorldLibraryLayout.sample(dx, fy + 1, dz).kind();
                    var flr = WorldLibraryLayout.sample(dx, fy, dz).kind();
                    var k = obj != WorldLibraryLayout.Kind.AIR ? obj : flr;
                    g.setColor(colorFor(k));
                    g.fillRect(ox + (dx + WorldLibraryLayout.HALF) * cell, oy + (dz + WorldLibraryLayout.HALF) * cell, cell, cell);
                }
            }
            g.setColor(new Color(74, 84, 122));
            g.drawRect(ox, oy, panelW, panelH);
        }

        int by = 48 + panelH + pad + 18;
        g.setColor(new Color(220, 224, 240));
        g.drawString("4F Star Dome Arena (dy=+36)", pad, by - 6);
        int s4 = 2;
        for (int dz = -WorldLibraryLayout.HALF; dz <= WorldLibraryLayout.HALF; dz++) {
            for (int dx = -WorldLibraryLayout.HALF; dx <= WorldLibraryLayout.HALF; dx++) {
                var obj = WorldLibraryLayout.sample(dx, 37, dz).kind();
                var flr = WorldLibraryLayout.sample(dx, 36, dz).kind();
                var k = obj != WorldLibraryLayout.Kind.AIR ? obj : flr;
                g.setColor(colorFor(k));
                g.fillRect(pad + (dx + WorldLibraryLayout.HALF) * s4, by + (dz + WorldLibraryLayout.HALF) * s4, s4, s4);
            }
        }
        g.setColor(new Color(74, 84, 122));
        g.drawRect(pad, by, span * s4, span * s4);

        int csX = pad * 2 + span * s4;
        g.setColor(new Color(220, 224, 240));
        g.drawString("Cross-Section Slice (dx=0, Z vs Y)", csX, by - 6);
        int ys = 3;
        int csH = (WorldLibraryLayout.MAX_Y - WorldLibraryLayout.MIN_Y + 2) * ys;
        for (int dy = WorldLibraryLayout.MIN_Y - 1; dy <= WorldLibraryLayout.MAX_Y; dy++) {
            for (int dz = -WorldLibraryLayout.HALF; dz <= WorldLibraryLayout.HALF; dz++) {
                var k = WorldLibraryLayout.sample(0, dy, dz).kind();
                g.setColor(colorFor(k));
                g.fillRect(csX + (dz + WorldLibraryLayout.HALF) * cell, by + (WorldLibraryLayout.MAX_Y - dy) * ys, cell, ys);
            }
        }
        g.setColor(new Color(74, 84, 122));
        g.drawRect(csX, by, span * cell, csH);

        int exX = csX + span * cell + pad;
        g.setColor(new Color(220, 224, 240));
        g.drawString("South Exterior Elevation (Front Silhouette)", exX, by - 6);
        for (int dy = WorldLibraryLayout.MIN_Y; dy <= WorldLibraryLayout.MAX_Y; dy++) {
            for (int dx = -WorldLibraryLayout.HALF; dx <= WorldLibraryLayout.HALF; dx++) {
                WorldLibraryLayout.Kind hit = WorldLibraryLayout.Kind.AIR;
                int hitZ = -WorldLibraryLayout.HALF;
                for (int dz = WorldLibraryLayout.HALF; dz >= -WorldLibraryLayout.HALF; dz--) {
                    var k = WorldLibraryLayout.sample(dx, dy, dz).kind();
                    if (k != WorldLibraryLayout.Kind.AIR) {
                        hit = k;
                        hitZ = dz;
                        break;
                    }
                }
                Color c = colorFor(hit);
                if (hit != WorldLibraryLayout.Kind.AIR) {
                    float shade = 0.58f + 0.42f * ((hitZ + WorldLibraryLayout.HALF) / (float) (WorldLibraryLayout.HALF * 2));
                    c = new Color(
                            Math.min(255, (int) (c.getRed() * shade)),
                            Math.min(255, (int) (c.getGreen() * shade)),
                            Math.min(255, (int) (c.getBlue() * shade)));
                }
                g.setColor(c);
                g.fillRect(exX + (dx + WorldLibraryLayout.HALF) * cell, by + (WorldLibraryLayout.MAX_Y - dy) * ys, cell, ys);
            }
        }
        g.setColor(new Color(74, 84, 122));
        g.drawRect(exX, by, span * cell, csH);

        g.dispose();
        ImageIO.write(img, "png", outDir.resolve("world_library_architecture_preview.png").toFile());
    }

    @Test
    public void allAssetsWorldgenSigilsCreativeAndLangComplete() throws Exception {
        Path res = Path.of("src/main/resources");
        Path assets = res.resolve("assets/solarion");

        for (String id : ALL_BLOCKS) {
            Path bs = assets.resolve("blockstates/" + id + ".json");
            Path item = assets.resolve("models/item/" + id + ".json");
            assertTrue("Missing blockstate: " + id, Files.exists(bs));
            assertTrue("Missing item model: " + id, Files.exists(item));
        }

        assertTrue(Files.exists(assets.resolve("textures/entity/library_flying_grimoire.png")));
        assertTrue(Files.exists(assets.resolve("textures/entity/library_flying_grimoire_glow.png")));

        assertTrue(Files.exists(res.resolve("data/solarion/worldgen/configured_feature/world_library.json")));
        assertTrue(Files.exists(res.resolve("data/solarion/worldgen/placed_feature/world_library.json")));
        assertTrue(Files.exists(res.resolve("data/solarion/forge/biome_modifier/world_library.json")));

        JsonArray tabs = JsonParser.parseString(Files.readString(res.resolve("solarion-creative.json"), StandardCharsets.UTF_8)).getAsJsonArray();
        Set<String> building = new HashSet<>();
        for (JsonElement el : tabs) {
            JsonObject obj = el.getAsJsonObject();
            if ("building".equals(obj.get("id").getAsString())) {
                for (JsonElement item : obj.getAsJsonArray("items")) building.add(item.getAsString());
            }
        }
        for (String id : ALL_BLOCKS) assertTrue("Missing in building tab: " + id, building.contains(id));

        for (String lang : List.of("ja_jp.json", "en_us.json")) {
            String raw = Files.readString(assets.resolve("lang/" + lang), StandardCharsets.UTF_8)
                    .replaceAll(",\\s*}", "}");
            JsonObject map = JsonParser.parseString(raw).getAsJsonObject();
            for (String id : ALL_BLOCKS) {
                assertTrue("Missing lang key in " + lang + ": " + id, map.has("block.solarion." + id));
            }
        }

        try (var reader = new InputStreamReader(
                Objects.requireNonNull(WorldLibraryTest.class.getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            for (String sigil : List.of("library_atrium_sigil", "library_floating_sigil", "library_dome_astrolabe",
                    "library_silence_sigil", "library_weaver_sigil", "library_astrolabe_beam_sigil", "library_gravity_sigil",
                    "library_shackle_sigil", "library_tome_unseal_sigil", "library_page_press_sigil")) {
                var pat = art.compile(sigil);
                assertFalse("Empty sigil near parts: " + sigil, pat.near().isEmpty());
                assertFalse("Empty sigil far parts: " + sigil, pat.far().isEmpty());
            }
        }
    }

    @Test
    public void chainedTomeMidBossAssetsBossBarAndGuideComplete() throws Exception {
        var cfg = WorldLibraryRules.DATA.mobs().chainedTome();
        assertTrue(cfg.hp() > WorldLibraryRules.DATA.mobs().astrolabe().hp());
        assertTrue(cfg.respawnTicks() >= 100);

        Path res = Path.of("src/main/resources");
        Path assets = res.resolve("assets/solarion");
        String id = "library_chained_tome";

        // Geo model + 256x256 textures
        JsonObject geo = JsonParser.parseString(Files.readString(assets.resolve("models/entity/" + id + ".geo.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(256, geo.getAsJsonArray("texture_size").get(0).getAsInt());
        assertTrue(geo.getAsJsonArray("parts").size() >= 10);
        for (String suffix : List.of(".png", "_glow.png")) {
            BufferedImage img = ImageIO.read(assets.resolve("textures/entity/" + id + suffix).toFile());
            assertEquals(256, img.getWidth());
            assertEquals(256, img.getHeight());
        }

        // Boss bar registration & exact sprite sizes
        JsonObject bars = JsonParser.parseString(Files.readString(res.resolve("solarion-boss-bars.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(bars.getAsJsonObject("themes").has("solarion:" + id));
        var chainsImg = ImageIO.read(assets.resolve("textures/gui/boss/library/chains.png").toFile());
        assertEquals(80, chainsImg.getWidth());
        assertEquals(40, chainsImg.getHeight());
        var eyeImg = ImageIO.read(assets.resolve("textures/gui/boss/library/eye.png").toFile());
        assertEquals(28, eyeImg.getWidth());
        assertEquals(13, eyeImg.getHeight());
        var pagesImg = ImageIO.read(assets.resolve("textures/gui/boss/library/pages.png").toFile());
        assertEquals(192, pagesImg.getWidth());
        assertEquals(10, pagesImg.getHeight());

        // Encounter Lv.41, loot, guide boss/tactics/drops, spawn egg, lang
        JsonObject enc = JsonParser.parseString(Files.readString(res.resolve("data/solarion/solarion_encounters/" + id + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(41, enc.get("level").getAsInt());
        assertEquals(4, enc.getAsJsonArray("factors").size());
        assertTrue(Files.exists(res.resolve("data/solarion/loot_tables/entities/" + id + ".json")));
        assertTrue(Files.exists(assets.resolve("models/item/" + id + "_spawn_egg.json")));

        JsonObject guide = JsonParser.parseString(Files.readString(res.resolve("solarion-guide.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Set<String> bosses = new HashSet<>();
        for (JsonElement b : guide.getAsJsonArray("bosses")) bosses.add(b.getAsString());
        assertTrue(bosses.contains("solarion:" + id));
        assertTrue(guide.getAsJsonObject("tactics").has("solarion:" + id));
        assertTrue(guide.getAsJsonObject("additionalDrops").has("solarion:" + id));

        for (String lang : List.of("ja_jp.json", "en_us.json")) {
            String raw = Files.readString(assets.resolve("lang/" + lang), StandardCharsets.UTF_8).replaceAll(",\\s*}", "}");
            JsonObject map = JsonParser.parseString(raw).getAsJsonObject();
            assertTrue(map.has("entity.solarion." + id));
            assertTrue(map.has("item.solarion." + id + "_spawn_egg"));
            assertTrue(map.has("guide.solarion.tactic." + id));
        }
    }

    @Test
    public void libraryEntitiesAssetsEncountersLootGuideAndConfigComplete() throws Exception {
        var mobsCfg = WorldLibraryRules.DATA.mobs();
        assertNotNull(mobsCfg);
        assertTrue(mobsCfg.spawner().maxPerLibrary() >= 8);
        assertTrue(mobsCfg.astrolabe().hp() > mobsCfg.automaton().hp());
        assertTrue(mobsCfg.automaton().hp() > mobsCfg.weaver().hp());

        Path res = Path.of("src/main/resources");
        Path assets = res.resolve("assets/solarion");
        var guide = JsonParser.parseString(Files.readString(res.resolve("solarion-guide.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        var tactics = guide.getAsJsonObject("tactics");
        var extraDrops = guide.getAsJsonObject("additionalDrops");

        JsonArray tabs = JsonParser.parseString(Files.readString(res.resolve("solarion-creative.json"), StandardCharsets.UTF_8)).getAsJsonArray();
        Set<String> testingTab = new HashSet<>();
        for (JsonElement el : tabs) {
            JsonObject obj = el.getAsJsonObject();
            if ("testing".equals(obj.get("id").getAsString())) {
                for (JsonElement item : obj.getAsJsonArray("items")) testingTab.add(item.getAsString());
            }
        }

        List<String> mobs = List.of("library_automaton", "library_weaver", "library_astrolabe");
        int[] expectedLevels = {35, 36, 38};
        for (int i = 0; i < mobs.size(); i++) {
            String id = mobs.get(i);
            // Geo model validation
            Path geoPath = assets.resolve("models/entity/" + id + ".geo.json");
            assertTrue("Missing geo model: " + id, Files.exists(geoPath));
            JsonObject geo = JsonParser.parseString(Files.readString(geoPath, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(256, geo.getAsJsonArray("texture_size").get(0).getAsInt());
            assertTrue(geo.getAsJsonArray("parts").size() >= 6);

            // Base & glow 256x256 textures
            for (String suffix : List.of(".png", "_glow.png")) {
                Path tex = assets.resolve("textures/entity/" + id + suffix);
                assertTrue("Missing entity texture: " + tex, Files.exists(tex));
                BufferedImage img = ImageIO.read(tex.toFile());
                assertEquals(256, img.getWidth());
                assertEquals(256, img.getHeight());
            }

            // Spawn egg model + creative tab
            assertTrue("Missing spawn egg model: " + id, Files.exists(assets.resolve("models/item/" + id + "_spawn_egg.json")));
            assertTrue("Missing spawn egg in testing tab: " + id, testingTab.contains(id + "_spawn_egg"));

            // Encounter JSON (Lv.35/36/38)
            Path encPath = res.resolve("data/solarion/solarion_encounters/" + id + ".json");
            assertTrue("Missing encounter JSON: " + id, Files.exists(encPath));
            JsonObject enc = JsonParser.parseString(Files.readString(encPath, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(expectedLevels[i], enc.get("level").getAsInt());
            assertEquals(4, enc.getAsJsonArray("factors").size());

            // Loot table & guide
            assertTrue("Missing loot table: " + id, Files.exists(res.resolve("data/solarion/loot_tables/entities/" + id + ".json")));
            assertTrue("Missing guide tactics: " + id, tactics.has("solarion:" + id));
            assertTrue("Missing guide additionalDrops: " + id, extraDrops.has("solarion:" + id));

            // Localization
            for (String lang : List.of("ja_jp.json", "en_us.json")) {
                String raw = Files.readString(assets.resolve("lang/" + lang), StandardCharsets.UTF_8)
                        .replaceAll(",\\s*}", "}");
                JsonObject map = JsonParser.parseString(raw).getAsJsonObject();
                assertTrue("Missing entity name in " + lang + ": " + id, map.has("entity.solarion." + id));
                assertTrue("Missing egg name in " + lang + ": " + id, map.has("item.solarion." + id + "_spawn_egg"));
                assertTrue("Missing tactic in " + lang + ": " + id, map.has("guide.solarion.tactic." + id));
            }
        }
        assertTrue(Files.exists(Path.of("tools/world_library_mobs_audio.json")));
    }

    @Test
    public void deusExMachinaRooftopBossAssetsBossBarAndGuideComplete() throws Exception {
        var cfg = WorldLibraryRules.DATA.mobs().deusExMachina();
        assertTrue(cfg.hp() > WorldLibraryRules.DATA.mobs().chainedTome().hp());
        assertTrue(cfg.respawnTicks() >= 100);
        assertTrue(cfg.maxMinions() >= 1);

        Path res = Path.of("src/main/resources");
        Path assets = res.resolve("assets/solarion");
        String id = "library_deus_ex_machina";

        // GeckoLib geo + 512x512 textures + 10 animation clips
        JsonObject geo = JsonParser.parseString(Files.readString(assets.resolve("geo/" + id + ".geo.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject geometry = geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        JsonObject desc = geometry.getAsJsonObject("description");
        assertEquals(512, desc.get("texture_width").getAsInt());
        assertEquals(512, desc.get("texture_height").getAsInt());
        assertTrue(geometry.getAsJsonArray("bones").size() >= 12);
        for (String suffix : List.of(".png", "_glow.png")) {
            BufferedImage img = ImageIO.read(assets.resolve("textures/entity/" + id + suffix).toFile());
            assertEquals(512, img.getWidth());
            assertEquals(512, img.getHeight());
        }
        JsonObject anim = JsonParser.parseString(Files.readString(assets.resolve("animations/" + id + ".animation.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject clips = anim.getAsJsonObject("animations");
        List<String> expectedClips = List.of(
                "idle", "fly", "attack_arcane_array", "attack_orbital_beam", "attack_broom_sweep",
                "attack_summon_minions", "attack_clockwork_judgment", "phase_shift", "hurt", "death");
        for (String c : expectedClips) {
            String key = "animation." + id + "." + c;
            assertTrue("Missing animation clip: " + key, clips.has(key));
        }

        // Boss bar registration & exact sprite sizes
        JsonObject bars = JsonParser.parseString(Files.readString(res.resolve("solarion-boss-bars.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(bars.getAsJsonObject("themes").has("solarion:" + id));
        var wingsImg = ImageIO.read(assets.resolve("textures/gui/boss/deus/wings.png").toFile());
        assertEquals(80, wingsImg.getWidth());
        assertEquals(40, wingsImg.getHeight());
        var gearImg = ImageIO.read(assets.resolve("textures/gui/boss/deus/gear.png").toFile());
        assertEquals(28, gearImg.getWidth());
        assertEquals(13, gearImg.getHeight());
        var aetherImg = ImageIO.read(assets.resolve("textures/gui/boss/deus/aether.png").toFile());
        assertEquals(192, aetherImg.getWidth());
        assertEquals(10, aetherImg.getHeight());

        // 4 Deus sigils
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(WorldLibraryTest.class.getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            for (String sigil : List.of("deus_arcane_sigil", "deus_beam_sigil", "deus_summon_sigil", "deus_judgment_sigil")) {
                var pat = art.compile(sigil);
                assertFalse("Empty sigil near parts: " + sigil, pat.near().isEmpty());
                assertFalse("Empty sigil far parts: " + sigil, pat.far().isEmpty());
            }
        }

        // Encounter Lv.45, loot, spawn egg, testing creative tab, guide boss/tactics/drops, lang
        JsonObject enc = JsonParser.parseString(Files.readString(res.resolve("data/solarion/solarion_encounters/" + id + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(45, enc.get("level").getAsInt());
        assertEquals(4, enc.getAsJsonArray("factors").size());
        assertTrue(Files.exists(res.resolve("data/solarion/loot_tables/entities/" + id + ".json")));
        assertTrue(Files.exists(assets.resolve("models/item/" + id + "_spawn_egg.json")));

        JsonArray tabs = JsonParser.parseString(Files.readString(res.resolve("solarion-creative.json"), StandardCharsets.UTF_8)).getAsJsonArray();
        boolean inTesting = false;
        for (JsonElement el : tabs) {
            JsonObject obj = el.getAsJsonObject();
            if ("testing".equals(obj.get("id").getAsString())) {
                for (JsonElement item : obj.getAsJsonArray("items")) {
                    if ((id + "_spawn_egg").equals(item.getAsString())) inTesting = true;
                }
            }
        }
        assertTrue("Missing spawn egg in testing tab", inTesting);

        JsonObject guide = JsonParser.parseString(Files.readString(res.resolve("solarion-guide.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Set<String> bosses = new HashSet<>();
        for (JsonElement b : guide.getAsJsonArray("bosses")) bosses.add(b.getAsString());
        assertTrue(bosses.contains("solarion:" + id));
        assertTrue(guide.getAsJsonObject("tactics").has("solarion:" + id));
        assertTrue(guide.getAsJsonObject("additionalDrops").has("solarion:" + id));

        for (String lang : List.of("ja_jp.json", "en_us.json")) {
            String raw = Files.readString(assets.resolve("lang/" + lang), StandardCharsets.UTF_8).replaceAll(",\\s*}", "}");
            JsonObject map = JsonParser.parseString(raw).getAsJsonObject();
            assertTrue(map.has("entity.solarion." + id));
            assertTrue(map.has("item.solarion." + id + "_spawn_egg"));
            assertTrue(map.has("guide.solarion.tactic." + id));
            assertTrue(map.has("guide.solarion.tip." + id));
        }
    }
}
