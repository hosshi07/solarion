package dev.solarion;

import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class DebugBuildTest {
    private final Growth.Rules rules=new Growth.Rules(50,80,100,1,2,3,1,1);
    private final PlayerData saved=new PlayerData(32,800,7,11,12,13,14,15,16,
            Map.of(Growth.Node.SCAN.id,1,Growth.Node.SCAN.disabledKey,1,Growth.Node.ORDER6.id,1),
            List.of(new PlayerData.Evolution(10,PlayerData.Affinity.NATURE)));

    @Test public void maximumEnablesAllNodesWithoutSpendingPoints(){
        var max=DebugBuild.create(DebugBuild.MAX,saved,rules).view();
        for(var stat:Growth.Stat.values())assertEquals(rules.limit(),stat.rank(max));
        for(var node:Growth.Node.values()){
            assertTrue(node.active(max));
            assertEquals(node.limit(),node.rank(max));
        }
        assertEquals(saved.evolutions(),max.evolutions());
        assertEquals(saved.points(),max.points());
        assertEquals(saved.level(),max.level());
        assertFalse(Growth.Node.SCAN.enabled(saved));
        assertSame(saved,DebugBuild.preview(saved,0,rules));
    }

    @Test public void tierReplacesOnlyAffinityBranches(){
        for(int i=1;i<=BranchRules.DATA.affinity().size();i++){
            var data=DebugBuild.preview(saved,i,rules);
            assertEquals(saved.hp(),data.hp());
            assertEquals(saved.mp(),data.mp());
            assertFalse(Growth.Node.SCAN.enabled(data));
            for(var node:Growth.Node.values()){
                if(node.affinity==null)continue;
                assertEquals(node.tier<=i,node.active(data));
                if(node.tier==i)assertEquals(rules.requirement(node),node.affinity.rank(data));
            }
        }
        assertTrue(Growth.Node.ORDER6.owned(saved));
    }

    @Test public void modelsAndTexturesPresent(){
        for(String id:List.of("max","affinity","warp")){
            assertNotNull(getClass().getResource("/assets/solarion/models/item/debug_"+id+".json"));
            assertNotNull(getClass().getResource("/assets/solarion/textures/item/debug_"+id+".png"));
        }
    }
}
