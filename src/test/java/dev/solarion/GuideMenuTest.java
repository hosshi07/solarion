package dev.solarion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;
import net.minecraft.nbt.CompoundTag;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class GuideMenuTest {
    private JsonObject json(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void benchRecipesFollowTheStationAndUseSeparatePins() throws IOException {
        var routes=CraftJournal.ALL.stream().filter(r -> r.process()!=null).toList();
        assertEquals(BenchRules.DATA.recipes().stream().filter(r -> r.output().startsWith("solarion:")).toList(),
                routes.stream().map(GuideData.Recipe::process).toList());
        for(String locale:List.of("ja_jp","en_us")) {
            var lang=json("/assets/solarion/lang/"+locale+".json");
            for(var r:routes) {
                assertTrue(lang.has("guide.solarion.bench_"+r.process().type()));
                for(String input:r.materials().keySet())
                    assertTrue(input,lang.has("guide.solarion.source."+input.split(":")[1]));
            }
        }
        var book=new CompoundTag();
        var first=GuideData.Recipe.processing(BenchRules.DATA.match("solarion:shale_scree",null));
        var second=GuideData.Recipe.processing(BenchRules.DATA.match("solarion:banded_shale",null));
        assertEquals(first.item(),second.item());
        CraftJournal.discover(book,first.process().input());
        var known=book.getCompound(CraftJournal.RECIPES);
        assertTrue(CraftJournal.edit(known,first.journalKey(),CraftJournal.Action.PIN));
        assertFalse(known.contains(second.journalKey()));
        CraftJournal.discover(book,second.process().input());
        assertTrue(known.contains(second.journalKey()));
        assertFalse(known.getCompound(second.journalKey()).getBoolean("pin"));
        assertTrue(known.getCompound(first.journalKey()).getBoolean("pin"));
    }

    @Test public void benchDiscoveryNeedsBothIngredientsButNoFuel() {
        var book=new CompoundTag();
        var route=GuideData.Recipe.processing(BenchRules.DATA.match("solarion:azure_crystal","solarion:aether_bottle"));
        CraftJournal.discover(book,route.process().input());
        assertFalse(book.getCompound(CraftJournal.RECIPES).contains(route.journalKey()));
        CraftJournal.discover(book,route.process().option());
        assertTrue(book.getCompound(CraftJournal.RECIPES).contains(route.journalKey()));
        book.remove(CraftJournal.RECIPES);
        assertTrue(CraftJournal.unlock(book,CraftJournal.ALL));
        assertTrue(book.getCompound(CraftJournal.RECIPES).contains(route.journalKey()));
    }

    @Test public void discoveriesAreHistoricalAndPersonal() {
        var book = new CompoundTag();
        var other = new CompoundTag();
        assertFalse(CraftJournal.discover(book,"minecraft:stick"));
        assertTrue(CraftJournal.discover(book,"solarion:light_bloom"));
        assertFalse(CraftJournal.discover(book,"minecraft:amethyst_shard"));
        assertFalse(CraftJournal.discover(other,"minecraft:wheat_seeds"));
        var restored = book.copy();
        assertFalse(CraftJournal.discover(restored,"solarion:light_bloom"));
        assertFalse(CraftJournal.discover(restored,"minecraft:wheat_seeds"));
        assertFalse(other.getCompound(CraftJournal.RECIPES).contains("solarion:guardian_seed"));
        var known = restored.getCompound(CraftJournal.RECIPES);
        assertFalse(CraftJournal.edit(known,"solarion:unknown",CraftJournal.Action.PIN));
        assertFalse(CraftJournal.discover(restored,"minecraft:gold_ingot"));
        assertEquals(2,known.size());
        assertTrue(CraftJournal.edit(known,"solarion:guardian_seed",CraftJournal.Action.READ));
        assertTrue(CraftJournal.edit(known,"solarion:guardian_seed",CraftJournal.Action.PIN));
        var saved = known.copy();
        assertTrue(saved.getCompound("solarion:guardian_seed").getBoolean("pin"));
        assertFalse(saved.getCompound("solarion:star_mantle").getBoolean("read"));
        assertTrue(CraftJournal.edit(saved,"solarion:guardian_seed",CraftJournal.Action.UNPIN));
        assertTrue(saved.getCompound("solarion:guardian_seed").getBoolean("read"));
        assertFalse(saved.getCompound("solarion:guardian_seed").getBoolean("pin"));
    }

    @Test public void newlyAddedRecipesUseEarlierDiscoveries() {
        var book = new CompoundTag();
        CraftJournal.discover(book, "solarion:first");
        var newRecipe = new GuideData.Recipe("solarion:future", java.util.Map.of("solarion:first",3,"solarion:second",1,"minecraft:stick",3));
        var vanilla = new GuideData.Recipe("minecraft:ladder", java.util.Map.of("minecraft:stick",7));
        assertFalse(CraftJournal.unlock(book,List.of(newRecipe,vanilla)));
        CraftJournal.discover(book,"solarion:second");
        assertTrue(CraftJournal.unlock(book,List.of(newRecipe,vanilla)));
        assertFalse(CraftJournal.unlock(book,List.of(newRecipe,vanilla)));
        assertEquals(java.util.Set.of(newRecipe.item()),book.getCompound(CraftJournal.RECIPES).getAllKeys());
    }

    @Test public void existingMaterialHistoryUnlocksOnUpdate() {
        var old = new CompoundTag();
        var found = new CompoundTag();
        found.putBoolean("solarion:light_bloom",true);
        old.put("materials",found);
        assertTrue(CraftJournal.unlock(old,GuideData.DATA.recipes()));
        assertTrue(old.getCompound(CraftJournal.RECIPES).contains("solarion:guardian_seed"));
        assertFalse(CraftJournal.unlock(old,GuideData.DATA.recipes()));
        var basic = new GuideData.Recipe("solarion:basic",java.util.Map.of("minecraft:stick",1));
        assertTrue(CraftJournal.unlock(new CompoundTag(),List.of(basic)));
    }

    @Test public void enemyMarksRequireResearchAndSurviveUpdates() {
        var book = new CompoundTag();
        String id = "minecraft:zombie";
        assertFalse(CraftJournal.editEnemy(book,id,CraftJournal.Action.PIN));
        assertTrue(Guide.record(book,id,new CompoundTag()));
        assertFalse(book.getCompound("enemyMarks").getCompound(id).getBoolean("read"));
        assertTrue(CraftJournal.editEnemy(book,id,CraftJournal.Action.READ));
        assertTrue(CraftJournal.editEnemy(book,id,CraftJournal.Action.PIN));
        var saved = book.copy();
        assertFalse(Guide.record(saved,id,new CompoundTag()));
        saved.getCompound("entries").put(id,new CompoundTag());
        var flags = saved.getCompound("enemyMarks").getCompound(id);
        assertTrue(flags.getBoolean("read"));
        assertTrue(flags.getBoolean("pin"));
        assertTrue(CraftJournal.editEnemy(saved,id,CraftJournal.Action.UNPIN));
        assertFalse(flags.getBoolean("pin"));
        assertTrue(flags.getBoolean("read"));
        assertTrue(book.getCompound("enemyMarks").getCompound(id).getBoolean("pin"));
    }

    @Test public void everyGuideItemHasDescriptionAndSourceHints() throws IOException {
        for (String locale : List.of("ja_jp", "en_us")) {
            var lang = json("/assets/solarion/lang/" + locale + ".json");
            var seen = new HashSet<String>();
            for (var guide : GuideData.DATA.recipes()) {
                assertTrue(seen.add(guide.item()));
                assertTrue(guide.item(), lang.has("guide.solarion.about." + guide.item().split(":")[1]));
                for (String id : guide.materials().keySet())
                    assertTrue(id, lang.has("guide.solarion.source." + id.split(":")[1]));
            }
        }
    }

    @Test public void solarionGuideCountsMatchCraftingRecipes() throws IOException {
        for (var guide : GuideData.DATA.recipes()) {
            assertTrue(guide.item().startsWith("solarion:"));
            var recipe = json("/data/solarion/recipes/" + guide.item().split(":")[1] + ".json");
            assertEquals(guide.item(), recipe.getAsJsonObject("result").get("item").getAsString());
            var counts = new HashMap<String, Integer>();
            if (recipe.has("pattern")) {
                var keys = recipe.getAsJsonObject("key");
                for (var row : recipe.getAsJsonArray("pattern")) {
                    for (char symbol : row.getAsString().toCharArray()) {
                        if (symbol == ' ') continue;
                        String item = keys.getAsJsonObject(String.valueOf(symbol)).get("item").getAsString();
                        counts.merge(item, 1, Integer::sum);
                    }
                }
            } else {
                for (var ingredient : recipe.getAsJsonArray("ingredients"))
                    counts.merge(ingredient.getAsJsonObject().get("item").getAsString(), 1, Integer::sum);
            }
            assertEquals(guide.materials(), counts);
        }
    }
}
