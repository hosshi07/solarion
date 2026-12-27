package dev.solarion;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class UpgradeRulesTest {
    @Test public void choiceAndCostAreOneOperation(){
        var rules=UpgradeRules.DATA;
        var track=rules.resolve("solarion:butterfly_wand","unknown");
        var blank=new CompoundTag();
        var first=UpgradeRules.plan(track,blank);
        assertTrue(first.allowed(-1));
        assertFalse(first.allowed(0));
        var one=UpgradeRules.apply(blank,first,-1);
        assertTrue(blank.isEmpty());
        var milestone=UpgradeRules.plan(track,one);
        assertFalse(milestone.allowed(-1));
        assertFalse(milestone.allowed(milestone.choices().size()));
        assertThrows(IllegalArgumentException.class,()->UpgradeRules.apply(one,milestone,-1));
        var two=UpgradeRules.apply(one,milestone,milestone.choices().indexOf("mana_cost"));
        assertEquals(1,UpgradeRules.rank(one));
        assertEquals(2,UpgradeRules.rank(two));
        assertEquals(List.of("mana_cost"),UpgradeRules.selected(two.copy()));
        assertEquals(.15,rules.bonus(track,two,"mana_cost"),1e-8);
        assertEquals(.08,rules.bonus(track,two,"attack"),1e-8);
        assertEquals(0,rules.bonus(List.of(),two,"attack"),0);
        assertEquals("unsupported",UpgradeRules.plan(List.of(),two).error());
        assertEquals("changed",UpgradeRules.plan(track.subList(0,1),two).error());
        assertEquals(List.of("mana_cost"),UpgradeRules.selected(two));
    }
    @Test public void customStagesAndLegacyPendingChoice(){
        var track=List.of(new UpgradeRules.Step(Map.of("minecraft:iron_ingot",2,"minecraft:gold_ingot",3),
                Map.of("range",.06,"armor",1.25),List.of("range")));
        var tag=new CompoundTag();
        var plan=UpgradeRules.plan(track,tag);
        assertEquals(2,plan.materials().size());
        assertFalse(plan.allowed(-1));
        tag.putInt("rank",1);
        var legacy=UpgradeRules.plan(track,tag);
        assertTrue(legacy.materials().isEmpty());
        var repaired=UpgradeRules.apply(tag,legacy,0);
        assertEquals(1,UpgradeRules.rank(repaired));
        assertEquals(.21,UpgradeRules.DATA.bonus(track,repaired,"range"),1e-8);
        assertEquals(1.25,UpgradeRules.DATA.bonus(track,repaired,"armor"),0);
        assertEquals("max",UpgradeRules.plan(track,repaired).error());
    }
}
