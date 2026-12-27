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
            assertEquals(4, apoc.style().planes().size());
            assertTrue(apoc.style().scale() >= 12.0);
            assertTrue(apoc.style().depth() >= 0.45 && apoc.style().depth() <= 0.65);
            var grimoire = art.compile("demon_grimoire_sigil");
            assertEquals(6, grimoire.style().planes().size());
            assertTrue(grimoire.style().depth() >= 0.65 && grimoire.style().depth() <= 1.00);
        }

        // Creative tab ordering verification for Elisabeth rewards
        var tabs = CreativeCatalog.load();
        var weaponsTab = tabs.stream().filter(t -> t.id().equals("solarion")).findFirst().orElseThrow();
        var exploreTab = tabs.stream().filter(t -> t.id().equals("exploration")).findFirst().orElseThrow();
        assertTrue(weaponsTab.items().contains("demon_lord_spear"));
        assertTrue(exploreTab.items().contains("luxurious_wings"));
        assertTrue(exploreTab.items().contains("elisabeth_heart"));
    }

    @Test public void queensRoseFormAndRecipeAreValid() throws Exception {
        var spec = QueensRoseForm.loadSpec();
        assertEquals("solarion:elisabeth_queen", spec.id());
        assertEquals(-1, spec.duration());
        assertTrue(spec.removable());
        assertFalse(spec.theme().supplies());
        assertEquals(5, spec.skills().size());
        assertNotNull(spec.normal());
        assertEquals(18.0, spec.normal().damage(), 0.001);
        assertEquals(0, spec.normal().mana());

        var s0 = spec.skills().get(0);
        assertEquals("form.solarion.queen_blood_sea", s0.label());
        assertEquals(33.0, s0.damage(), 0.001);
        assertEquals(40, s0.mana());
        assertEquals(120, s0.delay());

        var s1 = spec.skills().get(1);
        assertEquals("form.solarion.queen_vampire_sword", s1.label());
        assertTrue(s1.damage() > 0);
        assertEquals(60, s1.mana());
        assertEquals(80, s1.delay());
        assertEquals(5, s1.count());

        var s2 = spec.skills().get(2);
        assertEquals("form.solarion.queen_red_mist", s2.label());
        assertEquals(100, s2.mana());
        assertEquals(400, s2.delay());
        assertEquals(10, s2.count());

        var s3 = spec.skills().get(3);
        assertEquals("form.solarion.queen_red_devil", s3.label());
        assertTrue(s3.damage() > 0);
        assertEquals(100, s3.mana());
        assertEquals(300, s3.delay());
        assertEquals(5, s3.count());

        var s4 = spec.skills().get(4);
        assertEquals("form.solarion.queen_apocalypse", s4.label());
        assertEquals(120.0, s4.damage(), 0.001);
        assertEquals(150, s4.mana());
        assertEquals(400, s4.delay());
        assertEquals(13, s4.count());

        assertEquals(144, spec.theme().atlasWidth());
        assertEquals(5, spec.theme().emblem());

        // Actually build FormDefinitions.Skill / Gauge / Theme so runtime bounds are enforced in unit tests
        assertNotNull(spec.gauge());
        assertNotNull(spec.theme());
        assertNotNull(spec.normal().build(java.util.Map.of()));
        for (var sk : spec.skills()) {
            assertNotNull(sk.build(java.util.Map.of()));
        }

        // Recipe verification (exact 3x3 shaped pattern)
        var recipe = FormDefinitions.read("/data/solarion/recipes/queens_rose.json", JsonObject.class);
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        var pat = recipe.getAsJsonArray("pattern");
        assertEquals(" H ", pat.get(0).getAsString());
        assertEquals("OBO", pat.get(1).getAsString());
        assertEquals("GOG", pat.get(2).getAsString());
        var key = recipe.getAsJsonObject("key");
        assertEquals("solarion:elisabeth_heart", key.getAsJsonObject("H").get("item").getAsString());
        assertEquals("solarion:nosferatu_orb", key.getAsJsonObject("O").get("item").getAsString());
        assertEquals("solarion:noble_blood", key.getAsJsonObject("B").get("item").getAsString());
        assertEquals("solarion:crimson_gem", key.getAsJsonObject("G").get("item").getAsString());

        // Craft guide verification
        var guide = FormDefinitions.read("/solarion-guide.json", JsonObject.class);
        String guideStr = guide.getAsJsonArray("recipes").toString();
        assertTrue(guideStr.contains("solarion:queens_rose"));
        assertTrue(guideStr.contains("solarion:elisabeth_heart"));

        // Creative tab verification
        var equipTab = CreativeCatalog.load().stream()
                .filter(t -> t.id().equals("equipment")).findFirst().orElseThrow();
        assertTrue(equipTab.items().contains("queens_rose"));

        // Item texture, mcmeta, model, HUD atlas & motif
        for (String res : List.of(
                "/assets/solarion/textures/item/queens_rose.png",
                "/assets/solarion/textures/item/queens_rose.png.mcmeta",
                "/assets/solarion/models/item/queens_rose.json",
                "/assets/solarion/textures/gui/queens_rose_abilities.png",
                "/assets/solarion/textures/gui/queens_rose_motif.png")) {
            try (var in = getClass().getResourceAsStream(res)) {
                assertNotNull("Missing Queen's Rose asset: " + res, in);
            }
        }
        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/queens_rose.png")) {
            var img = ImageIO.read(in);
            assertEquals(32, img.getWidth());
            assertEquals(256, img.getHeight());
        }
        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/gui/queens_rose_abilities.png")) {
            var img = ImageIO.read(in);
            assertEquals(144, img.getWidth());
            assertEquals(24, img.getHeight());
        }

        // Strict tooltip & lang keys
        var jp = FormDefinitions.read("/assets/solarion/lang/ja_jp.json", JsonObject.class);
        var en = FormDefinitions.read("/assets/solarion/lang/en_us.json", JsonObject.class);
        assertEquals("復活の時…", jp.get("tooltip.solarion.queens_rose").getAsString());
        assertEquals("女王のバラ", jp.get("item.solarion.queens_rose").getAsString());
        for (String k : List.of(
                "item.solarion.queens_rose", "tooltip.solarion.queens_rose",
                "form.solarion.queen_blood_orb", "form.solarion.queen_blood_sea",
                "form.solarion.queen_vampire_sword", "form.solarion.queen_red_mist",
                "form.solarion.queen_red_devil", "form.solarion.queen_apocalypse")) {
            assertTrue("Missing lang key: " + k, jp.has(k) && en.has(k));
        }

        // Pure helper math verification
        assertEquals(0f, QueensRoseForm.computeBloodSeaHealRatio(0, 0.12, 1.0), 0.0001f);
        assertEquals(0.36f, QueensRoseForm.computeBloodSeaHealRatio(3, 0.12, 1.0), 0.0001f);
        assertTrue(QueensRoseForm.computeBloodSeaHealRatio(3, 0.12, 1.5)
                > QueensRoseForm.computeBloodSeaHealRatio(3, 0.12, 1.0));

        double spd = 0.42;
        for (int i = 0; i < 100; i++) {
            spd = QueensRoseForm.stepFlightSpeed(spd, 0.42, 2.25, 0.024, 2.0, 8.0);
        }
        assertTrue("Accelerating flight should exceed firework Elytra (>1.8 blk/t)", spd > 1.8);
        assertEquals(2.25, spd, 0.0001);
        assertEquals(0.42, QueensRoseForm.stepFlightSpeed(spd, 0.42, 2.25, 0.024, 25.0, 25.0), 0.0001);
        assertEquals(0.42, QueensRoseForm.stepFlightSpeed(spd, 0.42, 2.25, 0.024, 10.0, 55.0), 0.0001);

        assertEquals(0, QueensRoseForm.computeMpAbsorb(0f, 0.18, 2, 12));
        assertEquals(2, QueensRoseForm.computeMpAbsorb(4f, 0.18, 2, 12));
        assertEquals(6, QueensRoseForm.computeMpAbsorb(33f, 0.18, 2, 12));
        assertEquals(12, QueensRoseForm.computeMpAbsorb(120f, 0.18, 2, 12));

        assertEquals(1.0f, QueensRoseForm.mistGaugeRatio(200f, 200), 0.0001f);
        assertEquals(0.5f, QueensRoseForm.mistGaugeRatio(100f, 200), 0.0001f);
        assertEquals(0.0f, QueensRoseForm.mistGaugeRatio(-10f, 200), 0.0001f);
        assertEquals(1.0f, QueensRoseForm.mistGaugeRatio(250f, 200), 0.0001f);
        assertEquals(0.0f, QueensRoseForm.mistGaugeRatio(50f, 0), 0.0001f);
        assertEquals("10.0s", QueensRoseForm.formatMistSeconds(200f));
        assertEquals("2.5s", QueensRoseForm.formatMistSeconds(50f));
        assertEquals("0.0s", QueensRoseForm.formatMistSeconds(-5f));
        var pkt = new QueensRoseForm.QueenVisualStatePacket(java.util.UUID.randomUUID(), true, false, 0f, 0, 0, 140, 200);
        assertEquals(140, pkt.mistRemaining());
        assertEquals(200, pkt.mistTotal());

        assertTrue(QueensRoseForm.shouldGrantNightVision(0));
        assertTrue(QueensRoseForm.shouldGrantNightVision(7));
        assertFalse(QueensRoseForm.shouldGrantNightVision(8));
        assertFalse(QueensRoseForm.shouldGrantNightVision(15));
    }

    @Test public void nocturneArmorEvolutionIsValid() throws Exception {
        var rules = CastleMobsRules.load();
        var tk = rules.tokoyami();
        var nc = rules.nocturne();
        assertNotNull(nc);
        assertEquals(0, nc.durabilityMultiplier());
        assertTrue(nc.veilDefense() > tk.crownDefense());
        assertTrue(nc.coatDefense() > tk.coatDefense());
        assertTrue(nc.slacksDefense() > tk.greavesDefense());
        assertTrue(nc.bootsDefense() > tk.bootsDefense());
        assertTrue(nc.toughness() > tk.toughness());
        assertTrue(nc.veilManaRegenMultiplier() > tk.crownManaRegenMultiplier());
        assertTrue(nc.coatBonusHp() > tk.coatBonusHp());
        assertTrue(nc.coatChaosResistance() < tk.coatChaosResistance());
        assertTrue(nc.slacksKnockbackResistance() > tk.greavesKnockbackResistance());
        assertTrue(nc.slacksRangedResistance() < tk.greavesRangedResistance());
        assertTrue(nc.bootsSpeedBonus() > tk.bootsSpeedBonus());
        assertTrue(nc.bootsFallReduction() > tk.bootsFallReduction());
        assertTrue(nc.fullSetChaosDamageBonus() > tk.fullSetChaosDamageBonus());
        assertTrue(nc.coatFlightSpeed() >= 0.40 && nc.coatFlightSpeed() <= 0.85);
        assertEquals(nc.coatFlightSpeed(), QueensRoseForm.computeCoatFlightSpeed(nc.coatFlightSpeed()), 0.0001);

        for (String tex : List.of("nocturne_armor_3d.png", "nocturne_armor_3d_glow.png")) {
            try (var in = getClass().getResourceAsStream("/assets/solarion/textures/models/armor/" + tex)) {
                assertNotNull("Missing armor texture: " + tex, in);
                var img = ImageIO.read(in);
                assertEquals(512, img.getWidth());
                assertEquals(512, img.getHeight());
            }
        }

        var equipTab = CreativeCatalog.load().stream()
                .filter(t -> t.id().equals("equipment")).findFirst().orElseThrow();
        var guideStr = FormDefinitions.read("/solarion-guide.json", JsonObject.class)
                .getAsJsonArray("recipes").toString();
        var jp = FormDefinitions.read("/assets/solarion/lang/ja_jp.json", JsonObject.class);
        var en = FormDefinitions.read("/assets/solarion/lang/en_us.json", JsonObject.class);

        for (var entry : List.of(
                new String[]{"nocturne_veil", "tokoyami_crown"},
                new String[]{"nocturne_coat", "tokoyami_coat"},
                new String[]{"nocturne_slacks", "tokoyami_greaves"},
                new String[]{"nocturne_boots", "tokoyami_boots"})) {
            String name = entry[0], base = entry[1];
            assertTrue(equipTab.items().contains(name));
            assertTrue(guideStr.contains("solarion:" + name));
            assertTrue("Missing lang: " + name, jp.has("item.solarion." + name) && en.has("item.solarion." + name));
            try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/" + name + ".png")) {
                assertNotNull("Missing item icon: " + name, in);
            }
            try (var in = getClass().getResourceAsStream("/assets/solarion/models/item/" + name + ".json")) {
                assertNotNull("Missing item model: " + name, in);
            }
            var recipe = FormDefinitions.read("/data/solarion/recipes/" + name + ".json", JsonObject.class);
            String rStr = recipe.toString();
            assertTrue(rStr.contains("solarion:luxurious_wings"));
            assertTrue(rStr.contains("solarion:" + base));
            assertTrue(rStr.contains("solarion:nosferatu_orb"));
        }
    }

    @Test public void luxuriousWingsRecipesAreValid() throws Exception {
        var rw = CastleMobsRules.load().rewards();
        assertTrue(rw.nightwingMantleMana() > 0 && rw.nightwingMantleCooldownTicks() > 0);
        assertTrue(rw.nightwingMantleDashSpeed() > 1.0 && rw.nightwingMantleGlideTicks() > 0);
        assertTrue(rw.crimsonFanMeleeDamage() > 0 && rw.crimsonFanFeatherCount() == 5);
        assertTrue(rw.crimsonFanBleedDamage() > 0 && rw.crimsonFanBackstepSpeed() > 0);

        float[] angles = CastleRewards.computeFeatherSpreadAngles(5, 44f);
        assertEquals(5, angles.length);
        assertEquals(-22f, angles[0], 0.001f);
        assertEquals(0f, angles[2], 0.001f);
        assertEquals(22f, angles[4], 0.001f);
        assertEquals(-0.09, CastleRewards.clampGlideVelocityY(-0.8, false), 0.0001);
        assertEquals(-0.8, CastleRewards.clampGlideVelocityY(-0.8, true), 0.0001);

        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/nightwing_mantle.png")) {
            var img = ImageIO.read(in);
            assertEquals(32, img.getWidth());
            assertEquals(256, img.getHeight());
        }
        try (var in = getClass().getResourceAsStream("/assets/solarion/textures/item/crimson_wing_fan.png")) {
            var img = ImageIO.read(in);
            assertEquals(128, img.getWidth());
            assertEquals(128, img.getHeight());
        }
        var fanModel = FormDefinitions.read("/assets/solarion/models/item/crimson_wing_fan.json", JsonObject.class);
        assertTrue(fanModel.getAsJsonArray("elements").size() >= 25);

        var weaponsTab = CreativeCatalog.load().stream().filter(t -> t.id().equals("solarion")).findFirst().orElseThrow();
        var equipTab = CreativeCatalog.load().stream().filter(t -> t.id().equals("equipment")).findFirst().orElseThrow();
        assertTrue(equipTab.items().contains("nightwing_mantle"));
        assertTrue(weaponsTab.items().contains("crimson_wing_fan"));

        var guideStr = FormDefinitions.read("/solarion-guide.json", JsonObject.class).getAsJsonArray("recipes").toString();
        var jp = FormDefinitions.read("/assets/solarion/lang/ja_jp.json", JsonObject.class);
        var en = FormDefinitions.read("/assets/solarion/lang/en_us.json", JsonObject.class);
        for (String id : List.of("nightwing_mantle", "crimson_wing_fan")) {
            assertTrue(guideStr.contains("solarion:" + id));
            assertTrue(jp.has("item.solarion." + id) && en.has("item.solarion." + id));
            var rec = FormDefinitions.read("/data/solarion/recipes/" + id + ".json", JsonObject.class);
            assertTrue(rec.toString().contains("solarion:luxurious_wings"));
            assertTrue(rec.toString().contains("solarion:nosferatu_orb"));
        }
    }
}
