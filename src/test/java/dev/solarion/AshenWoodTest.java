package dev.solarion;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public class AshenWoodTest {
    private static final List<String> NEW_BLOCKS = List.of(
            "ashen_wood", "stripped_ashen_log", "stripped_ashen_wood",
            "ashen_stairs", "ashen_slab", "ashen_fence", "ashen_fence_gate",
            "ashen_door", "ashen_trapdoor", "ashen_pressure_plate", "ashen_button", "ashen_chest"
    );

    private static String readText(String path) throws IOException {
        try (var stream = AshenWoodTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing resource: " + path, stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void tagsCoverVanillaWoodAndChestBehavior() throws IOException {
        for (String kind : List.of("blocks", "items")) {
            assertTrue(kind + " planks", readText("/data/minecraft/tags/" + kind + "/planks.json").contains("solarion:ashen_planks"));
            assertTrue(kind + " logs_that_burn", readText("/data/minecraft/tags/" + kind + "/logs_that_burn.json").contains("#solarion:ashen_logs"));
            assertTrue(kind + " logs", readText("/data/minecraft/tags/" + kind + "/logs.json").contains("#solarion:ashen_logs"));
            assertTrue(kind + " ashen_logs", readText("/data/solarion/tags/" + kind + "/ashen_logs.json").contains("solarion:stripped_ashen_wood"));
            assertTrue(kind + " wooden_stairs", readText("/data/minecraft/tags/" + kind + "/wooden_stairs.json").contains("solarion:ashen_stairs"));
            assertTrue(kind + " wooden_slabs", readText("/data/minecraft/tags/" + kind + "/wooden_slabs.json").contains("solarion:ashen_slab"));
            assertTrue(kind + " wooden_fences", readText("/data/minecraft/tags/" + kind + "/wooden_fences.json").contains("solarion:ashen_fence"));
            assertTrue(kind + " fence_gates", readText("/data/minecraft/tags/" + kind + "/fence_gates.json").contains("solarion:ashen_fence_gate"));
            assertTrue(kind + " wooden_doors", readText("/data/minecraft/tags/" + kind + "/wooden_doors.json").contains("solarion:ashen_door"));
            assertTrue(kind + " wooden_trapdoors", readText("/data/minecraft/tags/" + kind + "/wooden_trapdoors.json").contains("solarion:ashen_trapdoor"));
            assertTrue(kind + " wooden_buttons", readText("/data/minecraft/tags/" + kind + "/wooden_buttons.json").contains("solarion:ashen_button"));
            assertTrue(kind + " wooden_pressure_plates", readText("/data/minecraft/tags/" + kind + "/wooden_pressure_plates.json").contains("solarion:ashen_pressure_plate"));
            assertTrue(kind + " forge chests/wooden", readText("/data/forge/tags/" + kind + "/chests/wooden.json").contains("solarion:ashen_chest"));
        }
        String axe = readText("/data/minecraft/tags/blocks/mineable/axe.json");
        for (String id : NEW_BLOCKS) {
            assertTrue("mineable/axe missing " + id, axe.contains("solarion:" + id));
        }
    }

    @Test
    public void recipesAndChestFallbackValid() throws IOException {
        for (String id : List.of("ashen_planks", "ashen_wood", "stripped_ashen_wood",
                "ashen_stairs", "ashen_slab", "ashen_fence", "ashen_fence_gate",
                "ashen_door", "ashen_trapdoor", "ashen_pressure_plate", "ashen_button", "ashen_chest")) {
            var json = JsonParser.parseString(readText("/data/solarion/recipes/" + id + ".json")).getAsJsonObject();
            assertEquals("solarion:" + id, json.getAsJsonObject("result").get("item").getAsString());
        }
        var vanillaChest = JsonParser.parseString(readText("/data/minecraft/recipes/chest.json")).getAsJsonObject();
        assertEquals("solarion:vanilla_chest_fallback", vanillaChest.get("type").getAsString());
        assertEquals("minecraft:chest", vanillaChest.getAsJsonObject("result").get("item").getAsString());
    }

    @Test
    public void isAllAshenPlanksSeparatesPureFromMixedAndVanilla() {
        List<String> pure = List.of("a", "a", "a", "a", "", "a", "a", "a", "a");
        List<String> mixed = List.of("a", "a", "a", "a", "", "a", "a", "a", "oak");
        List<String> vanilla = List.of("oak", "oak", "oak", "oak", "", "oak", "oak", "oak", "oak");
        List<String> incomplete = List.of("a", "a", "a", "a", "", "a", "a", "a", "");
        assertTrue(HereticForestRules.isAllAshen(pure, String::isEmpty, "a"::equals));
        assertFalse(HereticForestRules.isAllAshen(mixed, String::isEmpty, "a"::equals));
        assertFalse(HereticForestRules.isAllAshen(vanilla, String::isEmpty, "a"::equals));
        assertFalse(HereticForestRules.isAllAshen(incomplete, String::isEmpty, "a"::equals));
    }

    @Test
    public void bespokeModelsTexturesLootTablesCreativeAndLangPresent() throws IOException {
        var creative = readText("/solarion-creative.json");
        var ja = JsonParser.parseString(readText("/assets/solarion/lang/ja_jp.json")).getAsJsonObject();
        var en = JsonParser.parseString(readText("/assets/solarion/lang/en_us.json")).getAsJsonObject();

        assertTrue("ja container title", ja.has("container.solarion.ashen_chest"));
        assertTrue("en container title", en.has("container.solarion.ashen_chest"));

        for (String id : NEW_BLOCKS) {
            assertNotNull("blockstate " + id, AshenWoodTest.class.getResourceAsStream("/assets/solarion/blockstates/" + id + ".json"));
            String modelName = switch (id) {
                case "ashen_fence" -> "ashen_fence_post";
                case "ashen_door" -> "ashen_door_top_left";
                case "ashen_trapdoor" -> "ashen_trapdoor_bottom";
                default -> id;
            };
            assertNotNull("block model " + modelName, AshenWoodTest.class.getResourceAsStream("/assets/solarion/models/block/" + modelName + ".json"));
            assertNotNull("item model " + id, AshenWoodTest.class.getResourceAsStream("/assets/solarion/models/item/" + id + ".json"));
            assertNotNull("loot table " + id, AshenWoodTest.class.getResourceAsStream("/data/solarion/loot_tables/blocks/" + id + ".json"));
            assertTrue("creative tab " + id, creative.contains("\"" + id + "\""));
            assertTrue("ja block " + id, ja.has("block.solarion." + id));
            assertTrue("en block " + id, en.has("block.solarion." + id));
        }

        // Verify bespoke multi-element 3D geometry on door, fence, fence gate, and builtin/entity on chest
        var doorModel = JsonParser.parseString(readText("/assets/solarion/models/block/ashen_door_top_left.json")).getAsJsonObject();
        assertTrue("Door must have rich 3D elements", doorModel.getAsJsonArray("elements").size() >= 10);
        var fencePost = JsonParser.parseString(readText("/assets/solarion/models/block/ashen_fence_post.json")).getAsJsonObject();
        assertTrue("Fence post must have custom gothic elements", fencePost.getAsJsonArray("elements").size() >= 5);
        var fenceGate = JsonParser.parseString(readText("/assets/solarion/models/block/ashen_fence_gate.json")).getAsJsonObject();
        assertTrue("Fence gate must have arched double-leaf elements", fenceGate.getAsJsonArray("elements").size() >= 10);
        var chestItem = JsonParser.parseString(readText("/assets/solarion/models/item/ashen_chest.json")).getAsJsonObject();
        assertEquals("minecraft:builtin/entity", chestItem.get("parent").getAsString());

        // Verify textures
        for (String path : List.of(
                "/assets/solarion/textures/block/stripped_ashen_log.png",
                "/assets/solarion/textures/block/stripped_ashen_log_top.png",
                "/assets/solarion/textures/block/ashen_door_top.png",
                "/assets/solarion/textures/block/ashen_door_bottom.png",
                "/assets/solarion/textures/block/ashen_trapdoor.png",
                "/assets/solarion/textures/block/ashen_fence_detail.png",
                "/assets/solarion/textures/item/ashen_door.png",
                "/assets/solarion/textures/entity/chest/ashen_single.png",
                "/assets/solarion/textures/entity/chest/ashen_double.png")) {
            assertNotNull("Missing texture: " + path, AshenWoodTest.class.getResourceAsStream(path));
        }
    }
}
