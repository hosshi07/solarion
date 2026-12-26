package dev.solarion;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BenchRulesTest {
    @Test public void optionMustMatchExactly(){
        var rules=BenchRules.load();
        assertEquals("refine",rules.match("minecraft:raw_iron",null).type());
        assertEquals("crystallize",rules.match("minecraft:raw_iron","minecraft:quartz").type());
        assertEquals("infuse",rules.match("minecraft:amethyst_shard","minecraft:redstone").type());
        assertNull(rules.match("minecraft:raw_iron","minecraft:redstone"));
        assertNull(rules.match("minecraft:amethyst_shard",null));
    }
    @Test public void slotsFollowNewDefinitionsInEitherOrder(){
        var rules=new BenchRules(100,Map.of("fuel",20),List.of(
                new BenchRules.Recipe("a","ore","powder","bar",10,10),
                new BenchRules.Recipe("b","rock","water","gem",10,10),
                new BenchRules.Recipe("c","rock",null,"dust",10,10)));
        assertTrue(rules.accepts(0,"fuel",null,null));
        assertFalse(rules.accepts(0,"ore",null,null));
        assertTrue(rules.accepts(1,"ore",null,null));
        assertTrue(rules.accepts(2,"powder",null,null));
        assertTrue(rules.accepts(1,"ore",null,"powder"));
        assertTrue(rules.accepts(2,"water","rock",null));
        assertFalse(rules.accepts(1,"rock",null,"powder"));
        assertFalse(rules.accepts(2,"powder","rock",null));
        assertFalse(rules.accepts(1,"water",null,null));
        assertFalse(rules.accepts(2,"ore",null,null));
        assertFalse(rules.accepts(3,"gem",null,null));
        for(int i=0;i<4;i++) assertFalse(rules.accepts(i,"unknown",null,null));
        assertEquals(-1,rules.destination("water","ore",null));
        assertEquals(-1,rules.destination("ore",null,"water"));
        assertEquals(1,rules.destination("ore",null,"powder"));
        assertEquals(2,rules.destination("powder","ore",null));
    }
    @Test public void ambiguousShiftTargetsStayInInventory(){
        var rules=new BenchRules(100,Map.of("fuel",25),List.of(
                new BenchRules.Recipe("a","ore","dust","bar",10,10),
                new BenchRules.Recipe("b","dust","gem","powder",20,10)));
        assertEquals(0,rules.destination("fuel"));
        assertEquals(1,rules.destination("ore"));
        assertEquals(2,rules.destination("gem"));
        assertEquals(-1,rules.destination("dust"));
        assertEquals(-1,rules.destination("unrelated"));
    }
    @Test(expected=IllegalArgumentException.class) public void duplicateCombinationsFailFast(){
        var r=new BenchRules.Recipe("a","ore",null,"bar",10,10);
        new BenchRules(100,Map.of("fuel",25),List.of(r,r));
    }
    @Test public void multiOutputAndMagicSwordRecipesLoad(){
        var rules=BenchRules.load();
        assertEquals(1,rules.match("minecraft:raw_iron",null).outputCount());
        var conc=rules.match("solarion:radiant_violet_core","solarion:chaos_essence");
        assertNotNull(conc);
        assertEquals("solarion:mana_concentrate",conc.output());
        assertEquals(16,conc.outputCount());
        assertEquals(100,conc.energy());
        var pure=rules.match("solarion:radiant_violet_core","solarion:order_essence");
        assertNotNull(pure);
        assertEquals("solarion:pure_crystal",pure.output());
        assertEquals(4,pure.outputCount());
        assertEquals(100,pure.energy());
        for(String el:List.of("nature","space","order","chaos")){
            var sw=rules.match("minecraft:iron_sword","solarion:"+el+"_prism");
            assertNotNull("Missing sword bench recipe for "+el,sw);
            assertEquals("solarion:"+el+"_magic_sword",sw.output());
            assertEquals(70,sw.energy());
            assertEquals(1,sw.outputCount());
        }
        var pbox=rules.match("solarion:white_box","solarion:radiant_violet_core");
        assertNotNull(pbox);
        assertEquals("solarion:purple_box",pbox.output());
        assertEquals(120,pbox.energy());
        assertEquals(1,pbox.outputCount());
    }
}
