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
            var pools = json.getAsJsonArray("pools");
            assertNotNull(pools);
            assertEquals(5, pools.size());
            String lootStr = json.toString();
            assertTrue(lootStr.contains("solarion:large_skill_crystal"));
            assertTrue(lootStr.contains("solarion:luxurious_wings"));
            assertTrue(lootStr.contains("solarion:demon_lord_spear"));
            assertTrue(lootStr.contains("solarion:elisabeth_heart"));
            assertTrue(lootStr.contains("minecraft:emerald"));
            assertTrue(lootStr.contains("0.3"));
        }

        var jp = FormDefinitions.read("/assets/solarion/lang/ja_jp.json", JsonObject.class);
        var en = FormDefinitions.read("/assets/solarion/lang/en_us.json", JsonObject.class);
        for (String key : List.of(
                "block.solarion.great_door_barrier",
                "entity.solarion.castle_great_door",
                "entity.solarion.elisabeth",
                "item.solarion.elisabeth_spawn_egg",
                "item.solarion.luxurious_wings",
                "item.solarion.elisabeth_heart",
                "item.solarion.demon_lord_spear",
                "tooltip.solarion.luxurious_wings",
                "tooltip.solarion.elisabeth_heart",
                "tooltip.solarion.demon_lord_spear")) {
            assertTrue("Missing lang key: " + key, jp.has(key) && en.has(key));
        }

        // Reward weapon config & assets (Demon Lord's Spear, Luxurious Wings, Elisabeth's Heart)
        var rw = CastleMobsRules.load().rewards();
        assertEquals(30.0, rw.demonLordSpearMeleeDamage(), 0.001);
        assertTrue(rw.demonLordSpearImpactDamage() > rw.demonLordSpearMeleeDamage());
        assertTrue(rw.demonLordSpearFinalDamage() > rw.demonLordSpearDotDamage());
        assertEquals(260, rw.demonLordSpearDebuffTicks());
        assertTrue(rw.demonLordSpearHealRatio() > 0.0);

        for (String res : List.of(
                "/assets/solarion/models/item/demon_lord_spear.json",
                "/assets/solarion/models/item/luxurious_wings.json",
                "/assets/solarion/models/item/elisabeth_heart.json",
                "/assets/solarion/textures/item/demon_lord_spear.png",
                "/assets/solarion/textures/item/demon_lord_spear_fx.png",
                "/assets/solarion/textures/item/demon_lord_spear_fx.png.mcmeta",
                "/assets/solarion/textures/item/luxurious_wings.png",
                "/assets/solarion/textures/item/elisabeth_heart.png",
                "/assets/solarion/textures/item/elisabeth_heart.png.mcmeta")) {
            try (var in = getClass().getResourceAsStream(res)) {
                assertNotNull("Missing reward asset: " + res, in);
            }
        }
        assertEquals(9, CastleStage3.archTop(4));
        assertEquals(10, CastleStage3.archTop(3));
        assertEquals(11, CastleStage3.archTop(0));

        // Combat parameters (Blood Orb, Travelling Crimson Mist, Red Devil, Blood Sea, Vampire Sword, Apocalypse)
        assertTrue(el.bloodOrbDamage() > 0 && el.bloodOrbRange() >= 20.0);
        assertTrue(el.mistTravelTicks() >= 10 && el.mistBodyRadius() >= 1.2 && el.mistTouchDamage() > 0);
        assertTrue(el.redDevilDamage() >= 30.0 && el.redDevilGateCount() >= 3);
        assertTrue(el.redDevilWaveRadius() > el.redDevilBlastRadius());
        assertTrue(el.bloodSeaRadius() >= 6.0 && el.bloodSeaDamage() > 0 && el.bloodSeaHealRatio() > 0);
        assertEquals(5, el.vampireSwordCount());
        assertTrue(el.vampireSwordDamage() > 0 && el.vampireSwordRange() >= 20.0);
        assertEquals(0.50, el.apocalypseHpThreshold(), 0.001);
        assertEquals(260, el.apocalypseDurationTicks());
        assertTrue(el.apocalypsePillarRadius() >= 0.45 && el.apocalypsePillarRadius() <= 0.85);
        assertTrue(el.apocalypsePillarDamage() > 0);

        var sounds = FormDefinitions.read("/assets/solarion/sounds.json", JsonObject.class);
        for (String s : List.of(
                "elisabeth_blood_orb", "elisabeth_mist_vanish", "elisabeth_mist_appear",
                "elisabeth_red_devil_charge", "elisabeth_red_devil_throw", "elisabeth_red_devil_impact",
                "elisabeth_blood_sea", "elisabeth_vampire_sword_cast", "elisabeth_vampire_sword_fire",
                "elisabeth_apocalypse_deploy", "elisabeth_apocalypse_pillar",
                "demon_lord_spear_charge", "demon_lord_spear_throw", "demon_lord_spear_impale",
                "demon_lord_spear_drain", "demon_lord_spear_burst")) {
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
            var art = SigilArt.read(reader);
            var gate = art.compile("red_devil_gate");
            assertEquals(4, gate.style().planes().size());
            assertTrue(gate.style().scale() >= 2.0);
            var swordGate = art.compile("vampire_sword_gate");
            assertEquals(4, swordGate.style().planes().size());
            assertTrue(swordGate.style().scale() >= 1.2);
            var apoc = art.compile("apocalypse_sky_sigil");
            assertEquals(6, apoc.style().planes().size());
            assertTrue(apoc.style().scale() >= 12.0);
            assertTrue(apoc.style().depth() <= 0.12);
            var grimoire = art.compile("demon_grimoire_sigil");
            assertTrue(grimoire.style().depth() <= 0.30);
        }

        // Creative tab ordering verification for Elisabeth rewards
        var tabs = CreativeCatalog.load();
        var weaponsTab = tabs.stream().filter(t -> t.id().equals("solarion")).findFirst().orElseThrow();
        var exploreTab = tabs.stream().filter(t -> t.id().equals("exploration")).findFirst().orElseThrow();
        assertTrue(weaponsTab.items().contains("demon_lord_spear"));
        assertTrue(exploreTab.items().contains("luxurious_wings"));
        assertTrue(exploreTab.items().contains("elisabeth_heart"));
    }
}
