package dev.solarion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.Assert.*;

/** Pure resource & schema checks for Volcano Forge visual content assets. */
public class VolcanoContentTest {
    private static JsonObject readJson(String path) throws IOException {
        try (var stream = VolcanoContentTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing JSON: " + path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertImage(String path, int expectedW, int expectedH) throws IOException {
        try (var stream = VolcanoContentTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing image: " + path, stream);
            var img = ImageIO.read(stream);
            assertNotNull("Unreadable image: " + path, img);
            assertEquals("Width mismatch: " + path, expectedW, img.getWidth());
            assertEquals("Height mismatch: " + path, expectedH, img.getHeight());
        }
    }

    @Test
    public void entityGeoModelsAndTexturesAreValid() throws IOException {
        for (String id : List.of(
                "forge_upper", "forge_middle", "forge_deep",
                "forge_guardian_one", "forge_guardian_two", "furnace_heart")) {
            var geo = readJson("/assets/solarion/models/entity/" + id + ".geo.json");
            int tw = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int th = geo.getAsJsonArray("texture_size").get(1).getAsInt();
            assertEquals(512, tw);
            assertEquals(512, th);
            var parts = geo.getAsJsonArray("parts");
            assertTrue(id + " must have multiple articulated parts", parts.size() >= 6);
            int totalBoxes = 0;
            for (var el : parts) {
                var boxes = el.getAsJsonObject().getAsJsonArray("boxes");
                totalBoxes += boxes.size();
                for (var bEl : boxes) {
                    var uv = bEl.getAsJsonObject().getAsJsonArray("uv");
                    int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
                    assertTrue(id + " UV out of bounds", u >= 0 && u < tw && v >= 0 && v < th);
                }
            }
            int minBoxes = id.startsWith("forge_guardian") || "furnace_heart".equals(id) ? 50 : 30;
            assertTrue(id + " expected >= " + minBoxes + " sculpted boxes, got " + totalBoxes, totalBoxes >= minBoxes);
            assertImage("/assets/solarion/textures/entity/" + id + ".png", 512, 512);
            assertImage("/assets/solarion/textures/entity/" + id + "_glow.png", 512, 512);
        }
    }

    @Test
    public void blockFluidAndMaterialAssetsExist() throws IOException {
        for (String blk : List.of(
                "volcano_basalt", "volcano_scoria", "volcano_spiral_brick",
                "volcano_spiral_curb", "volcano_anchor_pedestal", "furnace_casing",
                "furnace_grate", "furnace_core_block", "volcano_glass", "volcano_lava_still")) {
            assertNotNull("blockstate " + blk, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/blockstates/" + blk + ".json"));
            assertNotNull("block model " + blk, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/block/" + blk + ".json"));
            assertNotNull("item model " + blk, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + blk + ".json"));
        }
        assertImage("/assets/solarion/textures/block/volcano_lava_still.png", 16, 256);
        assertImage("/assets/solarion/textures/block/volcano_lava_flow.png", 32, 512);
        assertNotNull("lava still mcmeta", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/block/volcano_lava_still.png.mcmeta"));
        assertNotNull("lava flow mcmeta", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/block/volcano_lava_flow.png.mcmeta"));

        for (String mat : List.of("volcano_slag_shard", "forged_ember_ingot", "magma_beast_fang")) {
            assertImage("/assets/solarion/textures/item/" + mat + ".png", 32, 32);
            assertNotNull("item model " + mat, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + mat + ".json"));
        }
        for (String amat : List.of("smith_spirit_ember", "furnace_heart_core", "tempering_catalyst")) {
            assertImage("/assets/solarion/textures/item/" + amat + ".png", 32, 256);
            assertNotNull("mcmeta " + amat, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/item/" + amat + ".png.mcmeta"));
            assertNotNull("item model " + amat, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + amat + ".json"));
        }
    }

    @Test
    public void furnaceHeartCoreIsAnimated2dBossRelic() throws IOException {
        var model = readJson("/assets/solarion/models/item/furnace_heart_core.json");
        assertEquals("minecraft:item/generated", model.get("parent").getAsString());
        assertEquals("solarion:item/furnace_heart_core",
                model.getAsJsonObject("textures").get("layer0").getAsString());
        assertFalse("furnace_heart_core should be a 2D generated item model", model.has("elements"));
        assertNotNull("furnace_heart_core.png.mcmeta missing",
                VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/item/furnace_heart_core.png.mcmeta"));

        assertImage("/assets/solarion/textures/item/furnace_heart_core.png", 32, 256);
        try (var stream = VolcanoContentTest.class.getResourceAsStream("/assets/solarion/textures/item/furnace_heart_core.png")) {
            var strip = ImageIO.read(Objects.requireNonNull(stream));
            var peakColors = new java.util.HashSet<Integer>();
            int[] f0 = strip.getRGB(0, 0, 32, 32, null, 0, 32);
            int[] f4 = strip.getRGB(0, 4 * 32, 32, 32, null, 0, 32);
            int changed = 0;
            for (int i = 0; i < f4.length; i++) {
                if (((f4[i] >>> 24) & 0xFF) > 180) peakColors.add(f4[i] & 0xFFFFFF);
                if (f0[i] != f4[i]) changed++;
            }
            assertTrue("furnace_heart_core peak frame expected >= 20 colors, got " + peakColors.size(), peakColors.size() >= 20);
            assertTrue("furnace_heart_core should animate between rest and peak frames", changed >= 40);
        }
    }

    @Test
    public void weaponsArmorAndUpgradeBenchAssetsAreComplete() throws IOException {
        for (String w : List.of("volcano_greathammer", "volcano_magma_blade")) {
            var m = readJson("/assets/solarion/models/item/" + w + ".json");
            var display = m.getAsJsonObject("display");
            for (String view : List.of("gui", "ground", "fixed", "firstperson_righthand", "thirdperson_righthand")) {
                assertTrue(w + " missing display." + view, display.has(view));
            }
            assertTrue(w + " must be multi-element 3D", m.getAsJsonArray("elements").size() >= 12);
            assertImage("/assets/solarion/textures/item/" + w + ".png", 64, 64);
            assertImage("/assets/solarion/textures/item/" + w + "_anim.png", 32, 256);
        }

        var armorGeo = readJson("/assets/solarion/models/armor/volcano_armor_3d.geo.json");
        assertTrue(armorGeo.getAsJsonArray("parts").size() >= 6);
        assertImage("/assets/solarion/textures/models/armor/volcano_armor_3d.png", 256, 256);
        assertImage("/assets/solarion/textures/models/armor/volcano_armor_3d_glow.png", 256, 256);
        for (String piece : List.of("volcano_helmet", "volcano_chestplate", "volcano_leggings", "volcano_boots")) {
            assertImage("/assets/solarion/textures/item/" + piece + ".png", 32, 32);
            assertNotNull("armor icon model " + piece, VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/" + piece + ".json"));
        }

        assertNotNull("bench blockstate", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/blockstates/forge_upgrade_bench.json"));
        assertNotNull("bench model", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/block/forge_upgrade_bench.json"));
        assertNotNull("bench item", VolcanoContentTest.class.getResourceAsStream("/assets/solarion/models/item/forge_upgrade_bench.json"));
        assertImage("/assets/solarion/textures/gui/forge_upgrade/panel.png", 388, 380);
        assertImage("/assets/solarion/textures/gui/forge_upgrade/light.png", 388, 380);
        assertImage("/assets/solarion/textures/gui/forge_upgrade/icons.png", 388, 380);
        assertImage("/assets/solarion/textures/gui/forge_upgrade/traits.png", 120, 24);
        var theme = readJson("/assets/solarion/volcano_upgrade_theme.json");
        assertEquals(5, theme.getAsJsonObject("traitIcons").size());
    }

    @Test
    public void bossBarsSigilsAndPixelVfxCompile() throws IOException {
        for (String id : List.of("solarion:forge_guardian_one", "solarion:forge_guardian_two", "solarion:furnace_heart")) {
            var theme = BossBars.DATA.themes().get(ResourceLocation.tryParse(id));
            assertNotNull("Missing boss bar theme: " + id, theme);
            assertImage("/assets/" + theme.ends().getNamespace() + "/" + theme.ends().getPath(), 80, 40);
            assertImage("/assets/" + theme.center().getNamespace() + "/" + theme.center().getPath(), 28, 13);
            assertImage("/assets/" + theme.fill().getNamespace() + "/" + theme.fill().getPath(), 192, 10);
        }

        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            for (String s : List.of(
                    "forge_upper_sigil", "forge_middle_sigil", "forge_deep_sigil",
                    "forge_guardian_beast", "forge_guardian_smith", "furnace_heart_core")) {
                assertNotNull("Missing sigil: " + s, art.compile(s));
            }
        }

        var pixel = readJson("/assets/solarion/vfx/pixel.json").getAsJsonObject("effects");
        for (String e : List.of(
                "forge_upper_ember", "forge_middle_burst", "forge_deep_eruption",
                "forge_guardian_beast_slam", "forge_guardian_smith_strike", "furnace_heart_eruption")) {
            assertTrue("Missing pixel VFX: " + e, pixel.has(e));
        }
    }

    @Test
    public void volcanoAttackRulesAudioAndFloatingWeaponWiringValid() throws IOException {
        var atk = VolcanoAttackRules.DATA;
        assertTrue(atk.upper().tossCooldown() > atk.upper().tossWindup());
        assertTrue(atk.middle().fanCount() >= 3);
        assertTrue(atk.deep().waveRange() >= 8.0);
        assertTrue(atk.guardianOne().chargeDashTicks() >= 4);
        assertTrue(atk.guardianTwo().waveCount() >= 3);
        assertTrue(atk.furnaceHeart().tempestMaxRadius() >= 8.0);

        var sounds = readJson("/assets/solarion/sounds.json");
        for (String key : List.of(
                "volcano_weapon_launch", "volcano_hammer_smash",
                "volcano_beast_roar", "volcano_arsenal_unleash")) {
            assertTrue("Missing sounds.json entry: " + key, sounds.has(key));
            assertNotNull("Missing audio file: " + key,
                    VolcanoContentTest.class.getResourceAsStream("/assets/solarion/sounds/" + key + ".ogg"));
            for (String locale : List.of("ja_jp", "en_us")) {
                var lang = readJson("/assets/solarion/lang/" + locale + ".json");
                assertTrue(locale + " missing subtitle.solarion." + key, lang.has("subtitle.solarion." + key));
            }
        }
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = readJson("/assets/solarion/lang/" + locale + ".json");
            assertTrue(locale + " missing entity.solarion.volcano_weapon", lang.has("entity.solarion.volcano_weapon"));
            assertTrue(locale + " missing entity.solarion.volcano_hazard", lang.has("entity.solarion.volcano_hazard"));
        }

        // Verify furnace_heart.geo.json exposes all 4 floating weapons for VolcanoWeaponRenderer
        var fh = readJson("/assets/solarion/models/entity/furnace_heart.geo.json");
        var names = new java.util.HashSet<String>();
        for (var pEl : fh.getAsJsonArray("parts")) names.add(pEl.getAsJsonObject().get("name").getAsString());
        for (String w : List.of("weapon_1", "weapon_2", "weapon_3", "weapon_4")) {
            assertTrue("Missing floating weapon bone: " + w, names.contains(w));
        }
    }

    @Test
    public void forgeDeepSwordIsVerticalAndAllTiersRotateMovesAtFullHp() throws IOException {
        var deepGeo = readJson("/assets/solarion/models/entity/forge_deep.geo.json");
        boolean foundBlade = false, foundGuard = false;
        for (var pEl : deepGeo.getAsJsonArray("parts")) {
            var part = pEl.getAsJsonObject();
            if (!"right_arm".equals(part.get("name").getAsString())) continue;
            for (var bEl : part.getAsJsonArray("boxes")) {
                var sz = bEl.getAsJsonObject().getAsJsonArray("size");
                float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
                if (szD >= 26.0f && szD <= 28.0f) {
                    assertTrue("forge_deep sword blade must be vertical (sizeY > sizeX): " + sx + "x" + sy, sy > sx);
                    foundBlade = true;
                }
                if (sy >= 10.0f && szD <= 4.0f) {
                    assertTrue("forge_deep sword crossguard must be vertical (sizeY > sizeX): " + sx + "x" + sy, sy > sx);
                    foundGuard = true;
                }
            }
        }
        assertTrue("forge_deep blade box not found", foundBlade);
        assertTrue("forge_deep crossguard box not found", foundGuard);

        int[] expectedDistinct = {2, 2, 3, 3, 3, 4};
        for (int tier = 0; tier < expectedDistinct.length; tier++) {
            var seen = new java.util.HashSet<Integer>();
            for (int cycle = 0; cycle < expectedDistinct[tier] * 2; cycle++) {
                int act = VolcanoAttackRules.selectAction(tier, cycle, false);
                assertTrue("tier " + tier + " returned ACT_NONE", act > VolcanoAttackRules.ACT_NONE);
                seen.add(act);
            }
            assertEquals("tier " + tier + " must rotate all moves even at 100% HP", expectedDistinct[tier], seen.size());
        }
    }

    @Test
    public void volcanoCoreWeaponsAndAbilitiesValid() throws IOException {
        var cfg = VolcanoCoreWeapons.DATA;
        assertEquals(11.0, cfg.blade().attackDamage(), 0.001);
        assertEquals(2, cfg.blade().armsRainCount());
        assertEquals(0.20, cfg.blade().forgeAttackBonus(), 0.001);
        assertEquals(0.20, cfg.blade().forgeDefenseBonus(), 0.001);
        assertEquals(240, cfg.blade().forgeDurationTicks());
        assertEquals(15.0, cfg.hammer().attackDamage(), 0.001);
        assertEquals(2.0, cfg.hammer().blastRadius(), 0.001);
        assertEquals(1.5, cfg.hammer().eruptionRadius(), 0.001);
        assertEquals(8.0f, cfg.hammer().eruptionDamage(), 0.001f);
        assertEquals(4, cfg.hammer().eruptionStepsPerDir());

        // Forge core recipe gating (weapons only; armor untouched)
        assertTrue(ForgingRules.DATA.requiresCore("volcano_magma_blade"));
        assertTrue(ForgingRules.DATA.requiresCore("volcano_greathammer"));
        assertFalse(ForgingRules.DATA.requiresCore("volcano_helmet"));
        assertFalse(ForgingRules.DATA.requiresCore("volcano_leggings"));
        assertFalse(ForgingRules.DATA.requiresCore("volcano_boots"));

        // Arms Rain pure targeting logic for 0, 1, 2, 3, 5 enemies
        assertEquals(List.of(-1, -1, -1, -1), VolcanoCoreWeapons.assignArmsRainTargets(4, List.of()));
        var e1 = new VolcanoCoreWeapons.AimCandidate(10, 0.95, 9.0);
        var e2 = new VolcanoCoreWeapons.AimCandidate(20, 0.60, 16.0);
        var e3 = new VolcanoCoreWeapons.AimCandidate(30, 0.80, 25.0);
        var e4 = new VolcanoCoreWeapons.AimCandidate(40, 0.40, 4.0);
        var e5 = new VolcanoCoreWeapons.AimCandidate(50, 0.90, 12.0);
        assertEquals(List.of(10, 10, 10, 10), VolcanoCoreWeapons.assignArmsRainTargets(4, List.of(e1)));
        assertEquals(List.of(10, 20, 10, 10), VolcanoCoreWeapons.assignArmsRainTargets(4, List.of(e2, e1)));
        assertEquals(List.of(10, 30, 20, 10), VolcanoCoreWeapons.assignArmsRainTargets(4, List.of(e2, e3, e1)));
        assertEquals(List.of(10, 50, 30, 20), VolcanoCoreWeapons.assignArmsRainTargets(4, List.of(e4, e2, e3, e5, e1)));

        // Eruption generates exactly 16 positions (4 cardinal dirs x 4 chained)
        var spots = VolcanoCoreWeapons.eruptionPositions(net.minecraft.world.phys.Vec3.ZERO, 0f, 4, 2.8);
        assertEquals(16, spots.size());

        // New sigils compile & pixel VFX exist
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json")),
                StandardCharsets.UTF_8)) {
            var art = SigilArt.read(reader);
            for (String s : List.of("volcano_arms_rain_sigil", "volcano_forge_buff_sigil", "volcano_eruption_sigil")) {
                assertNotNull("Missing sigil: " + s, art.compile(s));
            }
        }
        var pixel = readJson("/assets/solarion/vfx/pixel.json").getAsJsonObject("effects");
        for (String e : List.of("volcano_blade_slash", "volcano_arms_rain_hit", "volcano_forge_buff", "volcano_hammer_blast")) {
            assertTrue("Missing pixel VFX: " + e, pixel.has(e));
        }

        // Buff icon exists at 18x18 & spell profile exists with normal==null
        assertImage("/assets/solarion/textures/mob_effect/forge_empower.png", 18, 18);
        var book = SpellBook.BOOKS.get("volcano_magma_blade");
        assertNotNull("Missing SpellBook volcano_magma_blade", book);
        assertNull("volcano_magma_blade left-click must remain normal melee", book.normal());
        assertEquals(2, book.skills().size());
        assertEquals("arms_rain", book.skills().get(0).id());
        assertEquals(30, book.skills().get(0).mana());
        assertEquals(160, book.skills().get(0).cooldown());
        assertEquals("forge_buff", book.skills().get(1).id());
        assertEquals(40, book.skills().get(1).mana());
        assertEquals(760, book.skills().get(1).cooldown());

        // Model element counts & mcmeta crisp frame stepping
        for (String w : List.of("volcano_magma_blade", "volcano_greathammer")) {
            var m = readJson("/assets/solarion/models/item/" + w + ".json");
            assertTrue(w + " expected >= 40 sculpted cuboids", m.getAsJsonArray("elements").size() >= 40);
            var mcmeta = readJson("/assets/solarion/textures/item/" + w + "_anim.png.mcmeta").getAsJsonObject("animation");
            assertFalse(w + " anim must use crisp pixel frames (interpolate=false)", mcmeta.get("interpolate").getAsBoolean());
        }
    }

    @Test
    public void firstPersonTransformsMatchReferenceFramingAndMirroring() throws IOException {
        for (String w : List.of("volcano_magma_blade", "volcano_greathammer", "red_flower_blade")) {
            var display = readJson("/assets/solarion/models/item/" + w + ".json").getAsJsonObject("display");
            var right = display.getAsJsonObject("firstperson_righthand");
            var left = display.getAsJsonObject("firstperson_lefthand");
            assertNotNull(w + " missing firstperson_righthand", right);
            assertNotNull(w + " missing firstperson_lefthand", left);
            // Minecraft 1.20.1 mirrors lefthand automatically; manual negation would double-mirror.
            assertEquals(w + " firstperson_lefthand must match righthand", right, left);
            var t = right.getAsJsonArray("translation");
            assertTrue(w + " firstperson translation[0] should stay right-anchored >= 1.0, got " + t.get(0).getAsDouble(),
                    t.get(0).getAsDouble() >= 1.0);
            assertTrue(w + " firstperson translation[2] should keep depth <= -3.5, got " + t.get(2).getAsDouble(),
                    t.get(2).getAsDouble() <= -3.5);
        }
    }

    @Test public void furnaceFormsHaveDedicatedModelsAndSpells() throws IOException {
        var rules=ForgingRules.DATA;
        assertEquals(3,rules.forms().size());
        var validAngles = java.util.Set.of(-45.0, -22.5, 0.0, 22.5, 45.0);
        for(String id:rules.coreRecipes()){
            assertEquals(1,rules.recipes().get(id).intValue());
            var base=readJson("/assets/solarion/models/item/"+id+".json");
            var override=base.getAsJsonArray("overrides").get(0).getAsJsonObject();
            assertEquals(1,override.getAsJsonObject("predicate").get("solarion:furnace_core").getAsInt());
            assertEquals("solarion:item/"+id+"_core",override.get("model").getAsString());
            var model=readJson("/assets/solarion/models/item/"+id+"_core.json");
            if("volcano_chestplate".equals(id)){
                // Inventory uses a 2D animated icon; worn armor uses 3D coreOnly plates.
                assertEquals("minecraft:item/generated",model.get("parent").getAsString());
                assertEquals("solarion:item/volcano_chestplate_core",
                        model.getAsJsonObject("textures").get("layer0").getAsString());
                assertFalse(model.has("elements"));
                assertImage("/assets/solarion/textures/item/volcano_chestplate_core.png",32,256);
                var cm=readJson("/assets/solarion/textures/item/volcano_chestplate_core.png.mcmeta").getAsJsonObject("animation");
                assertFalse(cm.get("interpolate").getAsBoolean());
            }else{
                assertTrue(id+"_core expected >= 60 sculpted elements",model.getAsJsonArray("elements").size()>=60);
                var texObj=model.getAsJsonObject("textures");
                for(var entry:texObj.entrySet()){
                    String val=entry.getValue().getAsString();
                    assertFalse(id+"_core must not use vanilla minecraft:block texture: "+val,val.contains("minecraft:block/"));
                }
                for(var el:model.getAsJsonArray("elements")){
                    var obj=el.getAsJsonObject();
                    if(obj.has("rotation")){
                        double ang=obj.getAsJsonObject("rotation").get("angle").getAsDouble();
                        assertTrue(id+"_core invalid rotation angle "+ang,validAngles.contains(ang));
                    }
                }
                var disp=model.getAsJsonObject("display");
                assertEquals(disp.getAsJsonObject("firstperson_righthand"),disp.getAsJsonObject("firstperson_lefthand"));
                assertImage("/assets/solarion/textures/item/"+id+"_core.png",64,64);
                assertImage("/assets/solarion/textures/item/"+id+"_core_anim.png",32,256);
                var am=readJson("/assets/solarion/textures/item/"+id+"_core_anim.png.mcmeta").getAsJsonObject("animation");
                assertFalse(am.get("interpolate").getAsBoolean());
            }
        }
        // Verify worn 3D evolved chestplate coreOnly plates live in dedicated y>=68 atlas region
        var geo=readJson("/assets/solarion/models/armor/volcano_armor_3d.geo.json");
        int bodyCore=0, rArmCore=0, lArmCore=0;
        for(var pEl:geo.getAsJsonArray("parts")){
            var part=pEl.getAsJsonObject();
            String name=part.get("name").getAsString();
            for(var bEl:part.getAsJsonArray("boxes")){
                var bx=bEl.getAsJsonObject();
                if(!bx.has("coreOnly") || !bx.get("coreOnly").getAsBoolean())continue;
                var uv=bx.getAsJsonArray("uv");
                int u=uv.get(0).getAsInt(), v=uv.get(1).getAsInt();
                assertTrue("coreOnly UV out of bounds/base region: "+u+","+v, u>=0 && u<256 && v>=68 && v<256);
                if("body".equals(name))bodyCore++;
                else if("right_arm".equals(name))rArmCore++;
                else if("left_arm".equals(name))lArmCore++;
            }
        }
        assertTrue("body coreOnly boxes expected >= 20, got "+bodyCore, bodyCore>=20);
        assertTrue("right_arm coreOnly boxes expected >= 8, got "+rArmCore, rArmCore>=8);
        assertTrue("left_arm coreOnly boxes expected >= 8, got "+lArmCore, lArmCore>=8);

        int blades=VolcanoCoreWeapons.DATA.blade().armsRainCount();
        assertEquals(blades,SpellBook.BOOKS.get("volcano_magma_blade").skills().get(0).shots());
        assertEquals(4,blades+rules.forms().get("volcano_magma_blade").extraBlades());
        assertTrue(rules.forms().get("volcano_greathammer").diagonal());
        assertTrue(rules.forms().get("volcano_chestplate").igniteSeconds()>0);
        var vfx=readJson("/assets/solarion/vfx/sigils.json").getAsJsonObject("styles");
        for(String id:List.of("core_rain","core_buff","core_eruption","core_nova","core_guard"))
            assertTrue(vfx.getAsJsonObject(id).getAsJsonArray("planes").size()>1);
    }

    @Test
    public void volcanoEncountersHaveBalancedResistancesAndGuideDrops() throws IOException {
        var expectedDrops = java.util.Map.of(
                "solarion:forge_upper", List.of("solarion:volcano_slag_shard", "solarion:magma_beast_fang", "solarion:tempering_catalyst"),
                "solarion:forge_middle", List.of("solarion:volcano_slag_shard", "solarion:tempering_catalyst"),
                "solarion:forge_deep", List.of("solarion:volcano_slag_shard", "solarion:tempering_catalyst"),
                "solarion:forge_guardian_one", List.of("solarion:magma_beast_fang", "solarion:forged_ember_ingot"),
                "solarion:forge_guardian_two", List.of("solarion:smith_spirit_ember", "solarion:forged_ember_ingot"),
                "solarion:furnace_heart", List.of("solarion:furnace_heart_core", "solarion:forged_ember_ingot")
        );
        var guide = readJson("/solarion-guide.json").getAsJsonObject("additionalDrops");

        for (String name : List.of(
                "forge_upper", "forge_middle", "forge_deep",
                "forge_guardian_one", "forge_guardian_two", "furnace_heart")) {
            var enc = readJson("/data/solarion/solarion_encounters/" + name + ".json");
            var f = enc.getAsJsonArray("factors");
            assertEquals(name + " factors length", 4, f.size());
            double nature = f.get(0).getAsDouble();
            double space = f.get(1).getAsDouble();
            double order = f.get(2).getAsDouble();
            double chaos = f.get(3).getAsDouble();
            for (double v : new double[]{nature, space, order, chaos}) {
                assertTrue(name + " non-finite factor", Double.isFinite(v));
            }
            assertTrue(name + " nature should be resistant [0.55, 0.85], got " + nature, nature >= 0.55 && nature <= 0.85);
            assertTrue(name + " space should be weak [1.15, 1.35], got " + space, space >= 1.15 && space <= 1.35);
            assertTrue(name + " order should stay moderate [0.80, 1.15], got " + order, order >= 0.80 && order <= 1.15);
            assertTrue(name + " chaos should stay moderate [0.80, 1.15], got " + chaos, chaos >= 0.80 && chaos <= 1.15);

            String id = "solarion:" + name;
            assertTrue("Missing additionalDrops for " + id, guide.has(id));
            var arr = guide.getAsJsonArray(id);
            var actual = new java.util.ArrayList<String>();
            for (var el : arr) actual.add(el.getAsString());
            assertEquals("additionalDrops mismatch for " + id, expectedDrops.get(id), actual);

            var entry = new net.minecraft.nbt.CompoundTag();
            Guide.volcanoDrops(entry, id);
            var drops = entry.getList("drops", net.minecraft.nbt.Tag.TAG_STRING);
            assertEquals(expectedDrops.get(id).size(), drops.size());
            // Calling twice must not duplicate drops
            Guide.volcanoDrops(entry, id);
            assertEquals(expectedDrops.get(id).size(), entry.getList("drops", net.minecraft.nbt.Tag.TAG_STRING).size());

            var rates = entry.getCompound("rates");
            switch (id) {
                case "solarion:forge_upper" -> {
                    assertEquals(1.0, rates.getDouble("solarion:volcano_slag_shard"), 0.0001);
                    assertEquals(1.0, rates.getDouble("solarion:magma_beast_fang"), 0.0001);
                    assertEquals(0.15, rates.getDouble("solarion:tempering_catalyst"), 0.0001);
                }
                case "solarion:forge_middle", "solarion:forge_deep" -> {
                    assertEquals(1.0, rates.getDouble("solarion:volcano_slag_shard"), 0.0001);
                    assertEquals(0.15, rates.getDouble("solarion:tempering_catalyst"), 0.0001);
                }
                case "solarion:furnace_heart" -> {
                    assertEquals(1.0, rates.getDouble("solarion:furnace_heart_core"), 0.0001);
                    assertFalse("forged_ember_ingot should stay conditional", rates.contains("solarion:forged_ember_ingot"));
                }
                default -> {
                    assertFalse("first-clear guardian ingot should stay conditional", rates.contains("solarion:forged_ember_ingot"));
                }
            }
        }
    }
}
