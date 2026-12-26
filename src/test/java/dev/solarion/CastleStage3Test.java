package dev.solarion;

import com.google.gson.JsonObject;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.Assert.*;

/** Validates Stage 3 Part 1 (3F Great Door & Queen Elisabeth 3D model) resources, config, and localization. */
public class CastleStage3Test {
    @Test public void stage3DoorAndElisabethAssetsAreValid() throws Exception {
        var el = CastleMobsRules.load().elisabeth();
        assertNotNull(el);
        assertTrue(el.hp() >= 500.0);
        assertTrue(el.height() >= 2.60 && el.height() <= 2.80);
        assertTrue(el.eyeHeight() > 0 && el.eyeHeight() < el.height());

        for (String tex : List.of(
                "castle_great_door.png",
                "castle_great_door_glow.png",
                "elisabeth.png",
                "elisabeth_glow.png")) {
            try (var in = getClass().getResourceAsStream("/assets/solarion/textures/entity/" + tex)) {
                assertNotNull("Missing texture: " + tex, in);
                var img = ImageIO.read(in);
                assertNotNull("Unreadable PNG: " + tex, img);
                assertEquals(512, img.getWidth());
                assertEquals(512, img.getHeight());
            }
        }

        try (var in = getClass().getResourceAsStream("/data/solarion/solarion_encounters/elisabeth.json")) {
            assertNotNull("Missing elisabeth encounter JSON", in);
            var profile = new com.google.gson.Gson().fromJson(
                    new InputStreamReader(in, StandardCharsets.UTF_8), Encounters.Profile.class);
            assertTrue(profile.level() >= 45);
            assertEquals(4, profile.factors().size());
        }

        try (var in = getClass().getResourceAsStream("/data/solarion/loot_tables/entities/elisabeth.json")) {
            assertNotNull("Missing elisabeth loot table JSON", in);
            var json = com.google.gson.JsonParser.parseReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("minecraft:entity", json.get("type").getAsString());
            assertNotNull(json.getAsJsonArray("pools"));
        }

        var jp = FormDefinitions.read("/assets/solarion/lang/ja_jp.json", JsonObject.class);
        var en = FormDefinitions.read("/assets/solarion/lang/en_us.json", JsonObject.class);
        for (String key : List.of(
                "block.solarion.great_door_barrier",
                "entity.solarion.castle_great_door",
                "entity.solarion.elisabeth",
                "item.solarion.elisabeth_spawn_egg")) {
            assertTrue("Missing lang key: " + key, jp.has(key) && en.has(key));
        }
        assertEquals(9, CastleStage3.archTop(4));
        assertEquals(10, CastleStage3.archTop(3));
        assertEquals(11, CastleStage3.archTop(0));
    }
}
