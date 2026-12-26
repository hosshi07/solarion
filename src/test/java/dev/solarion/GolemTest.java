package dev.solarion;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class GolemTest {
    @Test public void resonanceOnlyReachesFinalStageAtThreshold(){
        var rules=GolemRules.DATA;
        assertEquals(0,rules.stage(0));
        assertEquals(1,rules.stage(rules.kills()/2));
        assertEquals(2,rules.stage(rules.kills()-1));
        assertEquals(3,rules.stage(rules.kills()));
        assertEquals(3,rules.stage(rules.kills()+1));
    }

    @Test public void dodgeBeyondTelegraphedArea(){
        var rules=GolemRules.DATA;
        for(var attack:new GolemRules.Attack[]{rules.slam(),rules.eruption()}){
            assertTrue(rules.within(attack,0,0,attack.radius()));
            assertFalse(rules.within(attack,attack.radius(),0,attack.radius()));
            assertFalse(rules.within(attack,0,rules.vertical()+.1,0));
            assertFalse(rules.within(attack,0,-rules.vertical()-.1,0));
        }
    }

    @Test public void registeredForBossScan(){
        assertTrue(GuideData.DATA.bosses().contains("solarion:crystal_golem"));
        assertEquals("crystal_golem",GuideData.DATA.tactics().get("solarion:crystal_golem"));
    }

    @Test public void sweepAndChargeConfiguredAndArcCheckWorks(){
        var rules=GolemRules.DATA;
        assertTrue(rules.sweep().damage()>0 && rules.sweep().windup()>0 && rules.sweep().rest()>0);
        assertTrue(rules.charge().damage()>0 && rules.charge().rushTicks()>0 && rules.charge().speed()>0);
        assertTrue(rules.withinArc(0,0,3.0,rules.sweep().radius(),0,1,rules.sweep().arcDegrees()));
        assertFalse(rules.withinArc(0,0,-3.0,rules.sweep().radius(),0,1,rules.sweep().arcDegrees()));
        assertFalse(rules.withinArc(0,0,rules.sweep().radius()+0.5,rules.sweep().radius(),0,1,rules.sweep().arcDegrees()));
        assertTrue(rules.withinArc(0,0,-1.0,rules.sweep().radius(),0,1,rules.sweep().arcDegrees()));
        assertEquals(0.60,rules.rewards().coreChance(),1e-6);
        assertEquals(0.25,rules.rewards().gauntletChance(),1e-6);
        assertTrue(rules.rewards().emeraldsMax()>=rules.rewards().emeraldsMin());
    }

    @Test public void progressionResistancesAndAssetsValid() throws IOException {
        try(var in=new InputStreamReader(getClass().getResourceAsStream("/data/solarion/solarion_encounters/crystal_golem.json"),StandardCharsets.UTF_8)){
            var json=JsonParser.parseReader(in).getAsJsonObject();
            assertEquals(450,json.get("xp").getAsInt());
            var factors=json.getAsJsonArray("factors");
            assertEquals(1.0,factors.get(0).getAsDouble(),1e-6);
            assertEquals(0.5,factors.get(1).getAsDouble(),1e-6);
            assertEquals(0.9,factors.get(2).getAsDouble(),1e-6);
            assertEquals(1.2,factors.get(3).getAsDouble(),1e-6);
        }
        try(var in=new InputStreamReader(getClass().getResourceAsStream("/data/solarion/solarion_encounters/progression.json"),StandardCharsets.UTF_8)){
            var boss=JsonParser.parseReader(in).getAsJsonObject()
                    .getAsJsonObject("bosses").getAsJsonObject("solarion:crystal_golem");
            assertNotNull(boss);
            assertEquals(40,boss.get("cap").getAsInt());
            assertEquals(0.03,boss.get("chance").getAsDouble(),1e-6);
        }
        for(String path:List.of(
                "/assets/solarion/models/item/crystal_golem_gauntlet.json",
                "/assets/solarion/textures/item/crystal_golem_gauntlet.png",
                "/assets/solarion/textures/item/crystal_golem_gauntlet_anim.png",
                "/assets/solarion/textures/item/crystal_golem_gauntlet_anim.png.mcmeta",
                "/assets/solarion/models/item/radiant_violet_core.json",
                "/assets/solarion/textures/item/radiant_violet_core.png",
                "/assets/solarion/textures/item/radiant_violet_core.png.mcmeta")){
            assertNotNull("Missing asset: "+path,getClass().getResourceAsStream(path));
        }
        for(String locale:List.of("ja_jp","en_us")){
            try(var in=new InputStreamReader(getClass().getResourceAsStream("/assets/solarion/lang/"+locale+".json"),StandardCharsets.UTF_8)){
                var lang=JsonParser.parseReader(in).getAsJsonObject();
                for(String key:List.of(
                        "message.solarion.golem_sweep","message.solarion.golem_charge",
                        "item.solarion.radiant_violet_core","tooltip.solarion.radiant_violet_core",
                        "guide.solarion.source.radiant_violet_core",
                        "item.solarion.crystal_golem_gauntlet","tooltip.solarion.crystal_golem_gauntlet")){
                    assertTrue(locale+" missing "+key,lang.has(key));
                }
            }
        }
    }
}
