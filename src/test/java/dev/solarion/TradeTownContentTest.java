package dev.solarion;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class TradeTownContentTest {
    private static final Set<String> FORBIDDEN_GOODS = Set.of(
            "solarion:guardian_core",
            "solarion:guiding_petal",
            "solarion:flower_box",
            "solarion:radiant_violet_core",
            "solarion:crystal_golem_gauntlet",
            "solarion:archangel_core",
            "solarion:archangel_halo_fragment",
            "solarion:elisabeth_heart",
            "solarion:luxurious_wings",
            "solarion:demon_lord_spear",
            "solarion:pseudo_neutron_star",
            "solarion:pseudo_black_hole",
            "solarion:shrine_fox_form",
            "solarion:large_skill_crystal",
            "solarion:small_skill_crystal",
            "solarion:guardian_seed",
            "solarion:star_mantle",
            "solarion:ascension_beacon",
            "solarion:magic_workbench",
            "solarion:travel_crystal",
            "solarion:pocket_key",
            "solarion:elisabeth_invitation"
    );

    private static final Set<String> PROTECTED_TEST_RECIPES = Set.of(
            "solarion:guardian_seed",
            "solarion:star_mantle",
            "solarion:shale_scree",
            "solarion:banded_shale",
            "solarion:azure_crystal"
    );

    private static final List<String> UTILITY_ITEMS = List.of(
            "merchant_satchel",
            "wayfarer_lantern",
            "town_compass",
            "miner_charm",
            "collector_magnet"
    );

    private static final List<String> ROLES = List.of("consumables", "materials", "books", "utilities");

    @Test
    public void offersExcludeBossRewardsAndProgressionItems() {
        var data = TradeCatalog.DATA;
        assertFalse("Offers should be populated", data.offers().isEmpty());
        for (var o : data.offers()) {
            assertFalse("Forbidden offer item: " + o.item(), FORBIDDEN_GOODS.contains(o.item()));
            if (o.price() > 0) {
                assertTrue("Buyback exceeds price on " + o.id(), o.buyback() <= o.price());
            }
            if (o.merchant().equals("materials")) {
                assertTrue("Materials offer should support buyback: " + o.id(), o.buyback() > 0);
            }
        }
    }

    @Test
    public void everyRegionalBossOpensMaterialsAndABook(){
        var data=TradeCatalog.DATA;
        for(var boss:BossBars.DATA.themes().keySet()){
            if(!boss.getNamespace().equals("solarion"))continue;
            String id=boss.toString();
            // Deep Sea crafting recipes and TradeTown offers are scheduled in a later step.
            if("solarion:deep_sea_whale".equals(id))continue;
            // World Library rooftop boss TradeTown offers/books are out of scope for this task.
            if("solarion:library_deus_ex_machina".equals(id))continue;
            assertTrue(id,data.offers().stream().anyMatch(o->o.merchant().equals("materials") && o.wins().contains(id)));
            assertTrue(id,data.offers().stream().anyMatch(o->!o.book().isEmpty()
                    && o.wins().contains(id) && data.books().get(o.book()).wins().equals(o.wins())));
        }
    }

    @Test
    public void packSizesCannotBypassBuybackCeiling(){
        var sale=new TradeCatalog.Offer("sale","test","minecraft:stone","",1,4,3,-1,List.of());
        var bulk=new TradeCatalog.Offer("bulk","test","minecraft:stone","",2,5,0,-1,List.of());
        assertThrows(IllegalArgumentException.class,()->new TradeCatalog(20,30,9,9,5,20,2,4,
                List.of(new TradeCatalog.Merchant("test",1,1)),List.of(sale,bulk),java.util.Map.of()));
    }

    @Test
    public void recipeBooksReferenceValidJournalAndRecipes() throws IOException {
        var data = TradeCatalog.DATA;
        assertEquals(Set.of(
                "meadow_recipes", "heretic_recipes", "cave_recipes", "temple_recipes",
                "castle_recipes", "astral_recipes", "shrine_recipes", "kiln_recipes",
                "smelter_recipes", "furnace_recipes", "library_recipes"), data.books().keySet());
        for (var entry : data.books().entrySet()) {
            String key = entry.getKey();
            var group = entry.getValue();
            for (var win : group.wins()) {
                assertTrue("Unexpected boss win ID " + win,
                        BossBars.DATA.themes().containsKey(net.minecraft.resources.ResourceLocation.tryParse(win)));
            }
            for (var j : group.journal()) {
                assertFalse("Protected GuideMenuTest recipe in book " + key + ": " + j,
                        PROTECTED_TEST_RECIPES.contains(j));
                assertTrue("Missing CraftJournal key " + j + " in book " + key,
                        CraftJournal.BY_ID.containsKey(j));
            }
            for (var r : group.recipes()) {
                String path = "/data/" + r.split(":")[0] + "/recipes/" + r.split(":")[1] + ".json";
                assertNotNull("Missing recipe JSON " + path, getClass().getResource(path));
            }
        }
        for (String locale : List.of("ja_jp", "en_us")) {
            try (var in = new InputStreamReader(
                    getClass().getResourceAsStream("/assets/solarion/lang/" + locale + ".json"),
                    StandardCharsets.UTF_8)) {
                var lang = JsonParser.parseReader(in).getAsJsonObject();
                for (String key : data.books().keySet()) {
                    assertTrue(locale + " missing trade.solarion.book." + key,
                            lang.has("trade.solarion.book." + key));
                }
                for (String role : ROLES) {
                    assertTrue(locale + " missing entity.solarion.trade_merchant." + role,
                            lang.has("entity.solarion.trade_merchant." + role));
                }
            }
        }
    }

    @Test
    public void utilityItemsHaveNoCraftingRecipes() {
        for (String id : UTILITY_ITEMS) {
            Path recipe = Path.of("src/main/resources/data/solarion/recipes/" + id + ".json");
            assertFalse("Utility item must not be craftable: " + id, Files.exists(recipe));
            assertNotNull("Missing item model for " + id,
                    getClass().getResource("/assets/solarion/models/item/" + id + ".json"));
            assertNotNull("Missing item texture for " + id,
                    getClass().getResource("/assets/solarion/textures/item/" + id + ".png"));
        }
    }

    @Test
    public void allFourMerchantModelsAndTexturesExist() {
        for (String role : ROLES) {
            String base = "merchant_" + role;
            assertNotNull("Missing geo model for " + base,
                    getClass().getResource("/assets/solarion/models/entity/" + base + ".geo.json"));
            assertNotNull("Missing texture for " + base,
                    getClass().getResource("/assets/solarion/textures/entity/" + base + ".png"));
            assertNotNull("Missing glow texture for " + base,
                    getClass().getResource("/assets/solarion/textures/entity/" + base + "_glow.png"));
        }
        assertNotNull(getClass().getResource("/assets/solarion/models/item/trade_recipe_book.json"));
        for (String suf : List.of("", "_meadow", "_heretic", "_cave", "_temple")) {
            assertNotNull(getClass().getResource("/assets/solarion/textures/item/trade_recipe_book" + suf + ".png"));
        }
    }
}
