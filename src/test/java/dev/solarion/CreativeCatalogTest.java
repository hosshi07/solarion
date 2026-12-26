package dev.solarion;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import org.junit.Test;
import static org.junit.Assert.*;

public class CreativeCatalogTest {
    @Test public void eachListedItemHasOneHomeAndEachTabHasAnIconAndTitle() throws IOException {
        var tabs=CreativeCatalog.load();
        var ids=new HashSet<String>();
        var items=new HashSet<String>();
        for(var tab:tabs){
            assertTrue(ids.add(tab.id()));
            assertTrue(tab.items().contains(tab.icon()));
            for(String item:tab.items()) assertTrue(item,items.add(item));
        }
        for(String locale:new String[]{"ja_jp","en_us"}){
            try(var input=new InputStreamReader(getClass().getResourceAsStream(
                    "/assets/solarion/lang/"+locale+".json"),StandardCharsets.UTF_8)){
                var lang=JsonParser.parseReader(input).getAsJsonObject();
                for(var id:ids) assertTrue(id,lang.has("itemGroup.solarion."+id));
            }
        }
    }
}
