package dev.solarion;

import java.util.List;
import com.google.gson.JsonObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class SubModulesTest {
    private final SubModules rules=SubModules.DATA;

    @Test public void lampHasBoundedForwardCone() {
        var lamp=rules.find("solarion:sub_searchlight");
        assertEquals(SubModules.Kind.LIGHT,lamp.kind());
        assertEquals(1,lamp.intensity(1,1),0);
        assertEquals(0,lamp.intensity(lamp.range(),1),0);
        assertEquals(0,lamp.intensity(1,-1),0);
        assertEquals(0,lamp.intensity(1,Math.cos(Math.toRadians(lamp.halfAngle()+1))),0);
        assertTrue(lamp.intensity(lamp.range()*.9,1)<1);
    }

    @Test public void moduleDefinitionsHaveMatchingRecipesModelsAndLabels() {
        for(var spec:rules.modules()) {
            assertEquals(spec,rules.find(spec.id()));
            var recipe=FormDefinitions.read("/data/solarion/recipes/"+spec.item()+".json",JsonObject.class);
            assertEquals(spec.id(),recipe.getAsJsonObject("result").get("item").getAsString());
            var model=FormDefinitions.read("/assets/solarion/models/item/"+spec.item()+".json",JsonObject.class);
            assertTrue(model.getAsJsonArray("elements").size()>1);
            for(var lang:List.of("ja_jp","en_us"))
                assertTrue(FormDefinitions.read("/assets/solarion/lang/"+lang+".json",JsonObject.class).has("item.solarion."+spec.item()));
        }
        assertNull(rules.find(""));
        var drive=rules.find("solarion:sub_booster");
        assertTrue(drive.duration()>0 && drive.cooldown()>0 && drive.multiplier()>1 && drive.mana()>0);
    }

    @Test(expected=IllegalArgumentException.class) public void noDuplicateModuleIds() {
        var spec=rules.modules().get(0);
        new SubModules(85,89,List.of(spec,spec));
    }
}
