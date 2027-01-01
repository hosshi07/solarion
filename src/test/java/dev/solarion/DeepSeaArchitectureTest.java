package dev.solarion;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.Test;
import static org.junit.Assert.*;

public class DeepSeaArchitectureTest {
    private static final Set<String> WATERLOGGABLE_BLOCKS = Set.of(
            "solarion:deep_sea_violet_brick_stairs",
            "solarion:deep_sea_violet_brick_slab",
            "solarion:deep_sea_shell_roof_stairs",
            "solarion:deep_sea_shell_roof_slab",
            "solarion:deep_sea_balustrade",
            "solarion:deep_sea_violet_lantern",
            "solarion:deep_sea_amethyst_brazier",
            "solarion:deep_sea_luminous_coral",
            "solarion:deep_sea_abyss_anemone",
            "solarion:deep_sea_pearl_orb"
    );

    @Test public void allTwentyBlocksHaveAssetsLangAndCreativeTabEntry() throws IOException {
        assertEquals(20, DeepSeaArchitecture.ALL_BLOCK_IDS.size());
        var ja = loadJson("/assets/solarion/lang/ja_jp.json");
        var en = loadJson("/assets/solarion/lang/en_us.json");
        Set<String> building = new HashSet<>();
        for (var tab : CreativeCatalog.load()) {
            if ("building".equals(tab.id())) building.addAll(tab.items());
        }

        for (String id : DeepSeaArchitecture.ALL_BLOCK_IDS) {
            assertNotNull("Missing blockstate: " + id,
                    getClass().getResource("/assets/solarion/blockstates/" + id + ".json"));
            assertNotNull("Missing block model: " + id,
                    getClass().getResource("/assets/solarion/models/block/" + id + ".json"));
            assertNotNull("Missing item model: " + id,
                    getClass().getResource("/assets/solarion/models/item/" + id + ".json"));
            assertTrue("Missing ja_jp key: " + id, ja.has("block.solarion." + id));
            assertTrue("Missing en_us key: " + id, en.has("block.solarion." + id));
            assertTrue("Missing creative building tab entry: " + id, building.contains(id));
        }
    }

    @Test public void allStructureNbtsAreValidWaterloggedAndAirFree() throws IOException {
        List<String> templates = List.of(
                "grand_triumphal_gate",
                "aqueduct_arch_span",
                "sunken_palace_north",
                "tidal_observatory_south",
                "submarine_dock_north",
                "sunken_market_south",
                "arena_sentinel_pylon",
                "coral_promenade_garden",
                "grand_cathedral_nave",
                "sunken_canal_viaduct"
        );
        Set<String> validBlockIds = new HashSet<>();
        for (String id : DeepSeaArchitecture.ALL_BLOCK_IDS) validBlockIds.add("solarion:" + id);

        for (String name : templates) {
            CompoundTag nbt = loadNbt(name);
            assertEquals(name + " DataVersion", 3465, nbt.getInt("DataVersion"));
            ListTag palette = nbt.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
            assertTrue(name + " palette empty", !palette.isEmpty());
            assertTrue(name + " blocks empty", !blocks.isEmpty());

            for (int i = 0; i < palette.size(); i++) {
                CompoundTag entry = palette.getCompound(i);
                String blockName = entry.getString("Name");
                assertFalse(name + " contains forbidden air: " + blockName,
                        blockName.contains("air"));
                if ("minecraft:water".equals(blockName)) continue;
                assertTrue(name + " unexpected block: " + blockName, validBlockIds.contains(blockName));
                if (WATERLOGGABLE_BLOCKS.contains(blockName)) {
                    CompoundTag props = entry.getCompound("Properties");
                    assertEquals(name + " " + blockName + " must be waterlogged=true",
                            "true", props.getString("waterlogged"));
                }
            }
        }
    }

    @Test public void seaFloorHasReliefAndLevelTerraces() {
        var rules=DeepSeaRules.DATA;
        var heights=new java.util.HashSet<Integer>();
        for(int x=-rules.cityRadius();x<=rules.cityRadius();x++) for(int z=-rules.cityRadius();z<=rules.cityRadius();z++) {
            if(Math.hypot(x,z)>rules.cityRadius()) continue;
            int y=DeepSeaTerrain.floor(x,z);
            assertTrue(y>=-rules.halfHeight()-1 && y<-2);
            heights.add(y);
        }
        assertTrue(heights.size()>rules.relief());
        for(var p:DeepSeaArchitecture.CITY) {
            assertEquals(p.y()-1,p.floorSupportY());
            for(int x=p.x();x<=p.maxX();x++) for(int z=p.z();z<=p.maxZ();z++)
                assertEquals(p.id(),p.floorSupportY(),DeepSeaTerrain.floor(x,z));
        }
    }

    @Test public void corePlacementsFitWithinCityAndAvoidTrenchChannelArenaAndOverlap() throws IOException {
        var rules = DeepSeaRules.DATA;
        Map<String, String> occupied = new HashMap<>();

        for (var p : DeepSeaArchitecture.CITY) {
            CompoundTag nbt = loadNbt(p.template());
            ListTag size = nbt.getList("size", Tag.TAG_INT);
            assertEquals(p.id() + " sizeX", p.sizeX(), size.getInt(0));
            assertEquals(p.id() + " sizeY", p.sizeY(), size.getInt(1));
            assertEquals(p.id() + " sizeZ", p.sizeZ(), size.getInt(2));

            ListTag palette = nbt.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag b = blocks.getCompound(i);
                String bname = palette.getCompound(b.getInt("state")).getString("Name");
                if ("minecraft:water".equals(bname)) continue;

                ListTag pos = b.getList("pos", Tag.TAG_INT);
                int wx = p.x() + pos.getInt(0);
                int wy = p.y() + pos.getInt(1);
                int wz = p.z() + pos.getInt(2);

                assertTrue(p.id() + " outside city at " + wx + "," + wy + "," + wz,
                        DeepSeaArchitecture.fitsInCity(wx, wy, wz, rules));
                assertTrue(p.id() + " hits west trench at " + wx + "," + wy + "," + wz,
                        DeepSeaArchitecture.avoidsTrench(wx, wz, rules));
                assertTrue(p.id() + " blocks main channel at " + wx + "," + wy + "," + wz,
                        DeepSeaArchitecture.preservesSubmarineChannel(wx, wy, wz, rules));
                assertTrue(p.id() + " enters boss arena at " + wx + "," + wy + "," + wz,
                        DeepSeaArchitecture.avoidsBossArena(wx, wz, rules));

                String key = wx + "," + wy + "," + wz;
                String prev = occupied.put(key, p.id());
                assertNull("Overlap at " + key + " between " + prev + " and " + p.id(), prev);
            }
        }
    }

    private CompoundTag loadNbt(String name) throws IOException {
        try (var in = getClass().getResourceAsStream("/data/solarion/structures/deep_sea/" + name + ".nbt")) {
            assertNotNull("Missing structure NBT: " + name, in);
            return NbtIo.readCompressed(in);
        }
    }

    private com.google.gson.JsonObject loadJson(String path) throws IOException {
        try (var in = getClass().getResourceAsStream(path)) {
            assertNotNull("Missing JSON: " + path, in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
