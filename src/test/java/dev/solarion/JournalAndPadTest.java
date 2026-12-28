package dev.solarion;

import java.util.HashSet;
import org.junit.Test;
import static org.junit.Assert.*;

public class JournalAndPadTest {
    @Test public void normalizeDisplayedNames(){
        assertEquals("魔石の洞窟",JournalArea.normalize(" 魔石　の洞窟"));
        assertEquals("abcヴァ",JournalArea.normalize("Ａb C ｳﾞｧ"));
    }

    @Test public void areaPriorityAndNamespace(){
        assertEquals("forest",JournalArea.of("solarion:elisabeth_invitation"));
        assertEquals("castle",JournalArea.of("solarion:elisabeth"));
        assertEquals("stone",JournalArea.of("solarion:space_elemental"));
        assertEquals("volcano",JournalArea.of("solarion:forge_guardian_two"));
        assertEquals("vanilla",JournalArea.of("minecraft:wither"));
        assertEquals("other",JournalArea.of("other:elisabeth"));
        assertTrue(ViewPreferences.ENEMIES.contains(ViewPreferences.Order.BOSS));
        assertFalse(ViewPreferences.RECIPES.contains(ViewPreferences.Order.BOSS));
    }

    @Test public void paddlesStayIndependentOfStandardAndViewBindings(){
        for(int i=0;i<4;i++)for(int j=0;j<4;j++){
            int mask=PadConfig.paddleBit(j);
            assertEquals(i==j,PadConfig.matches(PadConfig.EXTRA+i,mask,false));
            for(int code=0;code<PadConfig.EXTRA;code++)assertFalse(PadConfig.matches(code,mask,code>=PadConfig.BANK));
        }
    }
    @Test public void distinctSupportedButtons(){
        var seen=new HashSet<Integer>();
        for(var action:PadConfig.Action.values()){
            int key=action.initial;
            assertTrue(key>=0 && key<2*PadConfig.BANK);
            assertNotEquals(PadConfig.BACK,key%PadConfig.BANK);
            assertNotEquals(8,key%PadConfig.BANK);
            assertTrue(seen.add(key));
        }
    }
}
