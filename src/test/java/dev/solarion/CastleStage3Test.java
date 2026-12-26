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

        // Combat parameters (Blood Orb, Crimson Mist Teleport, Red Devil Ultimate)
        assertTrue(el.bloodOrbDamage() > 0 && el.bloodOrbRange() >= 20.0);
        assertTrue(el.mistHazardDamage() > 0 && el.mistHazardRadius() >= 2.0 && el.mistVanishTicks() >= 10);
        assertTrue(el.redDevilDamage() >= 30.0 && el.redDevilGateCount() >= 3);
        assertTrue(el.redDevilWaveRadius() > el.redDevilBlastRadius());

        var sounds = FormDefinitions.read("/assets/solarion/sounds.json", JsonObject.class);
        for (String s : List.of(
                "elisabeth_blood_orb", "elisabeth_mist_vanish", "elisabeth_mist_appear",
                "elisabeth_red_devil_charge", "elisabeth_red_devil_throw", "elisabeth_red_devil_impact")) {
            var ev = sounds.getAsJsonObject(s);
            assertNotNull("Missing sound entry: " + s, ev);
            String subKey = ev.get("subtitle").getAsString();
            assertTrue("Missing subtitle key: " + subKey, jp.has(subKey) && en.has(subKey));
            try (var in = getClass().getResourceAsStream("/assets/solarion/sounds/" + s + ".ogg")) {
                assertNotNull("Missing ogg: " + s, in);
                assertArrayEquals(new byte[]{'O', 'g', 'g', 'S'}, in.readNBytes(4));
            }
        }

        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var gate = SigilArt.read(reader).compile("red_devil_gate");
            assertEquals(4, gate.style().planes().size());
            assertTrue(gate.style().scale() >= 2.0);
        }
    }
}
