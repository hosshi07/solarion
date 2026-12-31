package dev.solarion;

import com.google.gson.JsonObject;
import org.junit.Test;
import static dev.solarion.SummonOrders.Order;
import static org.junit.Assert.*;

public class SummonOrdersTest {
    @Test public void ordersCycleAndMissingSaveDataKeepsExistingBehavior(){
        assertEquals(Order.FOLLOW,Order.read(""));
        assertEquals(Order.FOLLOW,Order.read("unknown"));
        assertEquals(Order.WAIT,Order.FOLLOW.next());
        assertEquals(Order.PASSIVE,Order.WAIT.next());
        assertEquals(Order.FOLLOW,Order.PASSIVE.next());
        for(var o:Order.values())assertSame(o,Order.read(o.id));
    }

    @Test public void recipeModelAndOrderNamesAreAvailable(){
        var recipe=FormDefinitions.read("/data/solarion/recipes/summon_baton.json",JsonObject.class);
        assertEquals("solarion:summon_baton",recipe.getAsJsonObject("result").get("item").getAsString());
        assertEquals(3,recipe.getAsJsonArray("pattern").size());
        var model=FormDefinitions.read("/assets/solarion/models/item/summon_baton.json",JsonObject.class);
        assertTrue(model.getAsJsonArray("elements").size()>0);
        assertNotNull(getClass().getResource("/assets/solarion/textures/item/summon_baton.png"));
        for(var locale:new String[]{"ja_jp","en_us"}){
            var lang=FormDefinitions.read("/assets/solarion/lang/"+locale+".json",JsonObject.class);
            assertTrue(lang.has("item.solarion.summon_baton"));
            for(var order:Order.values())assertTrue(lang.has("order.solarion."+order.id));
        }
    }
}
