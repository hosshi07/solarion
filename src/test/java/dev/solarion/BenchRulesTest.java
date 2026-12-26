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
}
