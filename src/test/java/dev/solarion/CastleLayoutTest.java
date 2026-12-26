package dev.solarion;

import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** Validates Elisabeth's 3-story Castle structure bounds, marker counts, and 3D player walkability via BFS. */
public class CastleLayoutTest {
    record Hall(String id, String role, int floor, int[] center, int[] bounds) {}
    record Marker(String id, int floor, String room, int[] pos) {}
    record Door(int[] min, int[] max, int[] center, int[] trigger) {}
    record Throne(int[] arenaCenter, int[] thronePos, int[] bossSpawn, int[] bounds) {}
    record Layout(int[] origin, int[] dims, int[] arrival, int[] returnMirror,
                  Map<String, Integer> floors, List<Hall> lieutenantHalls,
                  List<Marker> chests, List<Marker> mobZones,
                  Door greatDoor, Throne throneRoom) {}

    private static final Set<String> PASSABLE = Set.of(
            "minecraft:air",
            "minecraft:red_carpet",
            "solarion:crimson_velvet_carpet",
            "solarion:vampire_banner",
            "solarion:pale_nightshade"
    );

    private static String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    private static boolean inBounds(int[] p, Layout l) {
        return p[0] >= l.origin()[0] && p[0] < l.origin()[0] + l.dims()[0]
                && p[1] >= l.origin()[1] && p[1] < l.origin()[1] + l.dims()[1]
                && p[2] >= l.origin()[2] && p[2] < l.origin()[2] + l.dims()[2];
    }

    @Test public void castleLayoutIsCompleteAndWalkableFromArrival() throws Exception {
        var settings = FormDefinitions.read("/solarion-castle.json", Castle.Settings.class);
        var layout = FormDefinitions.read("/solarion-castle-layout.json", Layout.class);

        assertArrayEquals(settings.origin(), layout.origin());
        assertArrayEquals(settings.arrival(), layout.arrival());
        assertEquals(4, layout.lieutenantHalls().size());
        assertEquals(8, layout.chests().size());
        assertEquals(8, layout.mobZones().size());
        assertNotNull(layout.greatDoor());
        assertNotNull(layout.throneRoom());

        // Verify all markers lie inside structure bounds
        assertTrue(inBounds(layout.arrival(), layout));
        assertTrue(inBounds(layout.returnMirror(), layout));
        assertTrue(inBounds(layout.greatDoor().center(), layout));
        assertTrue(inBounds(layout.greatDoor().trigger(), layout));
        assertTrue(inBounds(layout.throneRoom().arenaCenter(), layout));
        assertTrue(inBounds(layout.throneRoom().thronePos(), layout));
        for (var h : layout.lieutenantHalls()) assertTrue(h.id(), inBounds(h.center(), layout));
        for (var c : layout.chests()) assertTrue(c.id(), inBounds(c.pos(), layout));
        for (var m : layout.mobZones()) assertTrue(m.id(), inBounds(m.pos(), layout));

        // Load NBT into world-space block map
        Map<String, String> world = new HashMap<>();
        Map<String, net.minecraft.nbt.CompoundTag> propsWorld = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        List<int[]> bloodPositions = new ArrayList<>();
        int southBottomStairs = 0;
        try (var stream = getClass().getResourceAsStream("/data/" + settings.template().replace(":", "/structures/") + ".nbt")) {
            assertNotNull(stream);
            var tag = NbtIo.readCompressed(stream);
            assertTrue("Step 1 NBT must contain no entities", tag.getList("entities", Tag.TAG_COMPOUND).isEmpty());
            var palette = tag.getList("palette", Tag.TAG_COMPOUND);
            var blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
            var sizeList = tag.getList("size", Tag.TAG_INT);
            int[] size = {sizeList.getInt(0), sizeList.getInt(1), sizeList.getInt(2)};
            assertArrayEquals(layout.dims(), size);
            for (int i = 0; i < blocks.size(); i++) {
                var b = blocks.getCompound(i);
                var entry = palette.getCompound(b.getInt("state"));
                var name = entry.getString("Name");
                assertFalse("No chest blocks allowed in Step 1 NBT", name.toLowerCase(Locale.ROOT).contains("chest"));
                counts.merge(name, 1, Integer::sum);
                var props = entry.getCompound("Properties");
                if (name.equals("solarion:crimson_carpet_stairs") || name.equals("solarion:obsidian_castle_stairs")) {
                    if ("south".equals(props.getString("facing")) && "bottom".equals(props.getString("half"))) {
                        southBottomStairs++;
                    }
                }
                var pos = b.getList("pos", Tag.TAG_INT);
                int wx = pos.getInt(0) + layout.origin()[0];
                int wy = pos.getInt(1) + layout.origin()[1];
                int wz = pos.getInt(2) + layout.origin()[2];
                String k = key(wx, wy, wz);
                world.put(k, name);
                propsWorld.put(k, props);
                if (name.equals("solarion:crimson_blood")) {
                    bloodPositions.add(new int[]{wx, wy, wz});
                }
            }
        }
        assertEquals("No vanilla lava allowed", 0, (int) counts.getOrDefault("minecraft:lava", 0));
        assertEquals("No vanilla shroomlight allowed", 0, (int) counts.getOrDefault("minecraft:shroomlight", 0));
        assertEquals("No vanilla ochre_froglight allowed", 0, (int) counts.getOrDefault("minecraft:ochre_froglight", 0));
        assertTrue("Expected smooth south-facing StairBlocks for no-jump climbing", southBottomStairs >= 80);
        for (String required : List.of(
                "solarion:obsidian_ashlar", "solarion:gilded_obsidian_trim", "solarion:crimson_marble_tile",
                "solarion:obsidian_pillar", "solarion:blood_slate_roof", "solarion:crimson_velvet_carpet",
                "solarion:crimson_carpet_stairs", "solarion:obsidian_castle_stairs",
                "solarion:bloodflame_lantern", "solarion:bloodflame_brazier", "solarion:gothic_chandelier",
                "solarion:arcane_bookshelf", "solarion:bloodmoon_stained_glass", "solarion:castle_balustrade",
                "solarion:vampire_banner", "solarion:royal_pedestal",
                "solarion:crimson_blood", "solarion:crimson_lumina",
                "solarion:blood_velvet_block", "solarion:elisabeth_throne_crest")) {
            assertTrue("Missing custom castle block in NBT: " + required, counts.getOrDefault(required, 0) > 0);
        }
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (var bp : bloodPositions) {
            String below = world.getOrDefault(key(bp[0], bp[1] - 1, bp[2]), "minecraft:air");
            assertFalse("Blood fluid unsealed below at " + Arrays.toString(bp) + " (" + below + ")",
                    PASSABLE.contains(below) || below.equals("solarion:crimson_blood"));
            for (var d : dirs) {
                String side = world.getOrDefault(key(bp[0] + d[0], bp[1], bp[2] + d[1]), "minecraft:air");
                assertFalse("Blood fluid unsealed horizontally at " + Arrays.toString(bp) + " -> " + side,
                        PASSABLE.contains(side));
            }
        }
        int[][] stairSpecs = {
                {-10, -9, 62, 65}, // 1F->2F West Grand Stair
                {9, 10, 62, 65},   // 1F->2F East Grand Stair
                {-33, -31, 63, 65},// 1F->2F West Wing Stair
                {31, 33, 63, 65},  // 1F->2F East Wing Stair
                {-2, 2, 37, 79},   // 2F->3F Imperial Stairway Bridge
        };
        for (var st : stairSpecs) {
            for (int x = st[0]; x <= st[1]; x++) {
                for (int i = 0; i < 14; i++) {
                    int y = st[3] + i;
                    int z = st[2] + i;
                    String k = key(x, y, z);
                    assertEquals("Missing/wrong stair step at (" + x + "," + y + "," + z + ")",
                            "solarion:crimson_carpet_stairs", world.get(k));
                    assertEquals("south", propsWorld.get(k).getString("facing"));
                    assertEquals("bottom", propsWorld.get(k).getString("half"));
                    assertTrue("Blocked headroom above stair step (" + x + "," + y + "," + z + ")",
                            PASSABLE.contains(world.getOrDefault(key(x, y + 1, z), "minecraft:air")));
                }
            }
        }

        // Helper predicates for player standing position (feet at x,y,z)
        java.util.function.Function<int[], Boolean> passable = p -> {
            var name = world.getOrDefault(key(p[0], p[1], p[2]), "minecraft:air");
            return PASSABLE.contains(name);
        };
        java.util.function.Function<int[], Boolean> solid = p -> {
            var name = world.getOrDefault(key(p[0], p[1], p[2]), "minecraft:air");
            return !PASSABLE.contains(name) && !name.equals("minecraft:lava")
                    && !name.equals("solarion:crimson_blood")
                    && !name.equals("minecraft:lantern") && !name.equals("minecraft:soul_lantern")
                    && !name.equals("solarion:bloodflame_lantern") && !name.equals("solarion:gothic_chandelier");
        };
        java.util.function.Function<int[], Boolean> canStand = p ->
                solid.apply(new int[]{p[0], p[1] - 1, p[2]})
                        && passable.apply(p)
                        && passable.apply(new int[]{p[0], p[1] + 1, p[2]});

        // 3D BFS from arrival (step-up <= 1, step-down <= 2)
        int[] start = layout.arrival();
        assertTrue("Arrival position must be standable: " + Arrays.toString(start), canStand.apply(start));

        Set<String> visited = new HashSet<>();
        Deque<int[]> queue = new ArrayDeque<>();
        visited.add(key(start[0], start[1], start[2]));
        queue.add(start);
        while (!queue.isEmpty()) {
            var cur = queue.poll();
            for (var d : dirs) {
                int nx = cur[0] + d[0];
                int nz = cur[2] + d[1];
                for (int dy : new int[]{0, 1, -1, -2}) {
                    int ny = cur[1] + dy;
                    if (ny < layout.origin()[1] + 1 || ny > layout.origin()[1] + layout.dims()[1] - 3) continue;
                    String k = key(nx, ny, nz);
                    if (visited.contains(k)) continue;
                    if (canStand.apply(new int[]{nx, ny, nz})) {
                        visited.add(k);
                        queue.add(new int[]{nx, ny, nz});
                        break;
                    }
                }
            }
        }

        // Helper: check exact tile or horizontally adjacent tile (for pedestals/mirror) is reachable
        java.util.function.BiConsumer<String, int[]> assertReachable = (label, p) ->
                assertTrue("Unreachable from arrival: " + label + " " + Arrays.toString(p),
                        visited.contains(key(p[0], p[1], p[2])));
        java.util.function.BiConsumer<String, int[]> assertAdjacentReachable = (label, p) -> {
            boolean ok = false;
            for (var d : dirs) {
                for (int dy : new int[]{0, -1, -2}) {
                    if (visited.contains(key(p[0] + d[0], p[1] + dy, p[2] + d[1]))) {
                        ok = true;
                        break;
                    }
                }
            }
            assertTrue("No reachable tile adjacent to " + label + " " + Arrays.toString(p), ok);
        };

        assertAdjacentReachable.accept("returnMirror", layout.returnMirror());
        for (var h : layout.lieutenantHalls()) assertReachable.accept("hall:" + h.id(), h.center());
        for (var c : layout.chests()) assertAdjacentReachable.accept("chest:" + c.id(), c.pos());
        for (var m : layout.mobZones()) assertReachable.accept("mobZone:" + m.id(), m.pos());
        assertReachable.accept("greatDoor.trigger", layout.greatDoor().trigger());
        assertReachable.accept("greatDoor.center", layout.greatDoor().center());
        assertReachable.accept("throneRoom.arenaCenter", layout.throneRoom().arenaCenter());
        assertReachable.accept("throneRoom.bossSpawn", layout.throneRoom().bossSpawn());
        assertAdjacentReachable.accept("throneRoom.thronePos", layout.throneRoom().thronePos());
    }

    @Test public void castleMobsConfigEncountersLootAndAudioValid() throws Exception {
        var cfg = CastleMobsRules.load();
        assertEquals(3, cfg.regular().size());
        assertTrue(cfg.agra().hp() > 200);
        assertTrue(cfg.satarat().hp() > 200);
        assertTrue(cfg.guapal().hp() > 250);
        assertTrue(cfg.abyssalDemon().hp() > 300);

        var gson = new com.google.gson.Gson();
        var mobs = List.of("dark_knight", "eima", "arcane_tome", "agra", "satarat", "guapal", "abyssal_demon");
        for (String id : mobs) {
            try (var in = getClass().getResourceAsStream("/data/solarion/solarion_encounters/" + id + ".json")) {
                assertNotNull("Missing encounter JSON: " + id, in);
                var profile = gson.fromJson(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8),
                        Encounters.Profile.class);
                assertTrue("Castle mobs must be far stronger than Heretic Forest: " + id, profile.level() >= 34);
                assertEquals(4, profile.factors().size());
            }
            try (var in = getClass().getResourceAsStream("/data/solarion/loot_tables/entities/" + id + ".json")) {
                assertNotNull("Missing loot table JSON: " + id, in);
                var json = com.google.gson.JsonParser.parseReader(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(json.getAsJsonArray("pools").size() >= 3);
            }
        }
        for (String chest : List.of("elisabeth_castle_gallery", "elisabeth_castle_sanctum")) {
            try (var in = getClass().getResourceAsStream("/data/solarion/loot_tables/chests/" + chest + ".json")) {
                assertNotNull("Missing chest loot table: " + chest, in);
                var json = com.google.gson.JsonParser.parseReader(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(json.getAsJsonArray("pools").size() >= 3);
            }
        }

        var sounds = FormDefinitions.read("/assets/solarion/sounds.json", com.google.gson.JsonObject.class);
        var jp = FormDefinitions.read("/assets/solarion/lang/ja_jp.json", com.google.gson.JsonObject.class);
        var en = FormDefinitions.read("/assets/solarion/lang/en_us.json", com.google.gson.JsonObject.class);
        for (String s : List.of("dark_knight_slash", "eima_dagger", "arcane_tome_cast", "agra_cast",
                "satarat_slash", "satarat_mirage", "guapal_scythe", "guapal_curse", "demon_slam",
                "castle_lieutenant_death")) {
            var ev = sounds.getAsJsonObject(s);
            assertNotNull("Missing sound entry: " + s, ev);
            String key = ev.get("subtitle").getAsString();
            assertTrue("Missing subtitle key: " + key, jp.has(key) && en.has(key));
            try (var in = getClass().getResourceAsStream("/assets/solarion/sounds/" + s + ".ogg")) {
                assertNotNull("Missing ogg: " + s, in);
                assertArrayEquals(new byte[]{'O', 'g', 'g', 'S'}, in.readNBytes(4));
            }
        }

        // Stage 2 weapon specs & black_branch SpellBook contract
        var rewards = CastleMobsRules.DATA.rewards();
        assertEquals(2.0, rewards.guapalScytheSpeed(), 1e-6);
        assertEquals(35, rewards.guapalScytheMana());
        assertEquals(80, rewards.guapalScytheCooldownTicks());
        assertEquals(45.0, rewards.guapalScytheThrowDamage(), 1e-6);
        assertEquals(34.0, rewards.guapalScytheThrowRange(), 1e-6);
        assertEquals(10.0, rewards.demonGreatswordLineRange(), 1e-6);
        assertEquals(100, rewards.demonGreatswordMana());
        assertEquals(100, rewards.demonGreatswordCooldownTicks());
        assertEquals(60.0, rewards.demonGreatswordWaveDamage(), 1e-6);

        var branch = SpellBook.BOOKS.get("black_branch");
        assertNotNull("Missing black_branch SpellBook", branch);
        assertEquals(0, branch.normal().mana());
        assertEquals(10.0f, branch.normal().damage(), 1e-6);
        assertEquals(PlayerData.Affinity.CHAOS, branch.normal().affinity());
        assertTrue(branch.normal().homing());
        assertEquals(3, branch.skills().size());
        assertEquals("barrage", branch.slot(0).id());
        assertEquals(20, branch.slot(0).mana());
        assertEquals(120, branch.slot(0).cooldown());
        assertEquals("beam", branch.slot(1).id());
        assertEquals(100, branch.slot(1).mana());
        assertEquals(300, branch.slot(1).cooldown());
        assertEquals("ward", branch.slot(2).id());
        assertEquals(60, branch.slot(2).mana());
        assertEquals(400, branch.slot(2).cooldown());
        assertEquals(30.0f, branch.slot(2).hp(), 1e-6);
        assertEquals(1200, branch.slot(2).duration());

        // Stage 3 respawn config, Dark Knight's Sword specs, drop/chest loot tables, and translations
        var respawn = cfg.respawn();
        assertNotNull(respawn);
        assertEquals(320, respawn.intervalTicks());
        assertEquals(22, respawn.maxRegularMobs());
        assertEquals(10.0, rewards.darkKnightSwordDamage(), 1e-6);
        assertEquals(15, rewards.darkKnightSwordMana());
        assertEquals(40, rewards.darkKnightSwordCooldownTicks());
        assertEquals(14.0, rewards.darkKnightSwordWaveDamage(), 1e-6);
        assertTrue(rewards.darkKnightSwordDurability() > 0);

        for (String chest : List.of("elisabeth_castle_gallery", "elisabeth_castle_sanctum")) {
            try (var in = getClass().getResourceAsStream("/data/solarion/loot_tables/chests/" + chest + ".json")) {
                assertNotNull(in);
                var json = com.google.gson.JsonParser.parseReader(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                boolean found = false;
                for (var poolEl : json.getAsJsonArray("pools")) {
                    var pool = poolEl.getAsJsonObject();
                    if (pool.has("conditions")) continue;
                    var entries = pool.getAsJsonArray("entries");
                    if (entries.size() == 1 && "solarion:nosferatu_orb".equals(entries.get(0).getAsJsonObject().get("name").getAsString())) {
                        found = true;
                    }
                }
                assertTrue("Missing guaranteed nosferatu_orb in chest " + chest, found);
            }
        }

        for (var entry : Map.of(
                "dark_knight", new Object[]{"solarion:dark_knight_sword", 0.05},
                "arcane_tome", new Object[]{"solarion:torn_grimoire", 0.40},
                "eima", new Object[]{"solarion:vampire_fang", 0.20}
        ).entrySet()) {
            try (var in = getClass().getResourceAsStream("/data/solarion/loot_tables/entities/" + entry.getKey() + ".json")) {
                assertNotNull(in);
                var json = com.google.gson.JsonParser.parseReader(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                boolean found = false;
                for (var poolEl : json.getAsJsonArray("pools")) {
                    var pool = poolEl.getAsJsonObject();
                    if (!pool.has("conditions")) continue;
                    double chance = pool.getAsJsonArray("conditions").get(0).getAsJsonObject().get("chance").getAsDouble();
                    String item = pool.getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString();
                    if (entry.getValue()[0].equals(item) && Math.abs(chance - (double) entry.getValue()[1]) < 1e-6) {
                        found = true;
                    }
                }
                assertTrue("Missing expected drop pool in " + entry.getKey(), found);
            }
        }
        for (String key : List.of("item.solarion.dark_knight_sword", "item.solarion.torn_grimoire",
                "item.solarion.vampire_fang", "item.solarion.nosferatu_orb",
                "item.solarion.kurenai", "item.solarion.red_crystal",
                "tooltip.solarion.dark_knight_sword", "tooltip.solarion.torn_grimoire",
                "tooltip.solarion.vampire_fang", "tooltip.solarion.nosferatu_orb",
                "tooltip.solarion.kurenai", "tooltip.solarion.red_crystal",
                "guide.solarion.about.kurenai", "guide.solarion.about.red_crystal")) {
            assertTrue("Missing lang key: " + key, jp.has(key) && en.has(key));
        }

        // Kurenai & Red Crystal reward specs, 12m sigil style, and shockwave VFX
        assertEquals(10.0, rewards.kurenaiMeleeDamage(), 1e-6);
        assertEquals(30, rewards.kurenaiBowMana());
        assertEquals(40.0, rewards.kurenaiBowDamage(), 1e-6);
        assertEquals(40, rewards.kurenaiBowCooldownTicks());
        assertEquals(3.0, rewards.kurenaiBowRadius(), 1e-6);
        assertEquals(80, rewards.redCrystalMana());
        assertEquals(200, rewards.redCrystalCooldownTicks());
        assertEquals(12.0, rewards.redCrystalRadius(), 1e-6);
        assertEquals(10.0, rewards.redCrystalDamage(), 1e-6);
        assertEquals(100, rewards.redCrystalFreezeTicks());

        try (var reader = new java.io.InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                java.nio.charset.StandardCharsets.UTF_8)) {
            var domain = SigilArt.read(reader).compile("red_crystal_domain");
            assertEquals(5, domain.style().planes().size());
            assertEquals(20.0, domain.style().assemble(), 1e-6);
            assertEquals(12.0, domain.style().scale(), 1e-6);
        }
        try (var reader = new java.io.InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/pixel.json")),
                java.nio.charset.StandardCharsets.UTF_8)) {
            assertTrue(PixelLibrary.read(reader).effects().containsKey("kurenai_shockwave"));
        }
    }
}
