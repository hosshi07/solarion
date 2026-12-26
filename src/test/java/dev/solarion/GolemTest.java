package dev.solarion;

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
}
