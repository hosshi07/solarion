package dev.solarion;

import org.junit.Test;
import java.util.List;
import java.util.Map;

import static dev.solarion.Growth.*;
import static org.junit.Assert.*;

public class GrowthTest {
    private static final Rules RULES = new Rules(50, 80, 100, 1, 2, 3, 1, 2);

    private static PlayerData player(int points, int hp) {
        return new PlayerData(1, 0, points, hp, 0, 0, 0, 0, 0,
                Map.of("other:existing", 2), List.of(new PlayerData.Evolution(10, PlayerData.Affinity.ORDER)));
    }

    @Test public void migrateOnceWithoutLosingBranches() {
        var old = new PlayerData(5,100,3,0,0,2,0,0,0,
                Map.of("solarion:trunk",1,Node.NATURE.id,1),List.of());
        var next = RULES.migrate(old);
        assertEquals(4,next.points());
        assertTrue(Node.NATURE.owned(next));
        assertFalse(next.passives().containsKey("solarion:trunk"));
        assertSame(next,RULES.migrate(next));
    }

    @Test public void manaAlwaysCostsOneEvenAcrossOtherStatBands() {
        for (int rank : List.of(0,49,50,79,80,99)) {
            var p=new PlayerData(1,0,1,0,rank,0,0,0,0,Map.of(),List.of());
            var next=RULES.allocate(p,Stat.MP,rank);
            assertEquals(rank+1,next.mp());
            assertEquals(0,next.points());
        }
    }

    @Test public void togglesRetainChildrenAndSaveIndividualChoices() {
        var p=player(12,0);
        assertSame(p,Node.SCAN.setEnabled(p,false));
        var children=List.of(Node.VITALS,Node.TREASURE,Node.FORECAST);
        for (var node:children) assertSame(p,RULES.learn(p,node,0));
        p=RULES.learn(p,Node.SCAN,0);
        for (var node:children) p=RULES.learn(p,node,0);
        p=Node.TREASURE.setEnabled(p,false);
        p=Node.SCAN.setEnabled(p,false);
        assertSame(p,Node.SCAN.setEnabled(p,false));
        for (var node:children) {
            assertTrue(node.owned(p));
            assertEquals(0,node.value(p));
        }
        var restored=Node.SCAN.setEnabled(PlayerData.load(p.save()),true);
        assertTrue(Node.VITALS.active(restored));
        assertTrue(Node.FORECAST.active(restored));
        assertFalse(Node.TREASURE.active(restored));
        assertEquals(8,restored.points());
        assertEquals(1,Node.TREASURE.rank(restored));
    }

    @Test public void commonRanksAreAtomicAndRequireScanForDetails() {
        var before = player(200,0);
        assertSame(before,RULES.learn(before,Node.VITALS,0));
        var d = before;
        for (var node : Node.values()) {
            if (node.affinity!=null) continue;
            for (int i=0;i<3;i++) {
                var next = RULES.learn(d,node,i);
                assertEquals(i+1,node.rank(next));
                assertEquals(d.points()-i-1,next.points());
                assertSame(next,RULES.learn(next,node,i));
                d=next;
            }
            assertSame(d,RULES.learn(d,node,3));
        }
        assertEquals(68,d.points());
        assertEquals(d,PlayerData.load(d.save()));
    }

    @Test public void fractionalManaAndBonusOdds() {
        int credit=0,spent=0;
        for (int i=0;i<20;i++) {
            var price=MagicState.price(3,5,credit);
            spent+=price.cost();
            credit=price.remainder();
        }
        assertEquals(57,spent);
        assertEquals(0,credit);
        assertEquals(.375,.25+.75*Encounters.retry(.25,.5),1e-8);
    }

    @Test public void costsUseNewRankAndRespectCustomBands() {
        for (var rank : List.of(0, 49, 50, 79, 80, 99)) {
            var after = RULES.allocate(player(20, rank), Stat.HP, rank);
            assertEquals(rank + 1, after.hp());
            assertEquals(rank < 50 ? 19 : rank < 80 ? 18 : 17, after.points());
        }
        var custom = new Rules(1, 2, 3, 2, 4, 6, 2, 3);
        assertEquals(6, custom.allocate(player(10, 1), Stat.HP, 1).points());
    }

    @Test public void rejectStaleInsufficientAndOverLimit() {
        var before = player(2, 80);
        assertSame(before, RULES.allocate(before, Stat.HP, 80));
        assertSame(before, RULES.allocate(before, Stat.MP, -1));
        var capped = player(100, 100);
        assertSame(capped, RULES.allocate(capped, Stat.HP, 100));
        var after = RULES.allocate(before, Stat.MP, 0);
        assertSame(after, RULES.allocate(after, Stat.MP, 0));
        assertEquals(1, after.mp());
        assertEquals(1, after.points());
    }

    private static PlayerData branchPlayer(int affinity,int points,Map<String,Integer> flags){
        return new PlayerData(1,0,points,0,0,affinity,affinity,affinity,affinity,flags,List.of());
    }

    @Test public void branchStepsRequireAffinityPriorLearningAndPoints(){
        for(var stat:List.of(Stat.NATURE,Stat.SPACE,Stat.ORDER,Stat.CHAOS)){
            var empty=branchPlayer(100,14,Map.of());
            var d=empty;
            int tier=0;
            for(var node:Node.values()){
                if(node.affinity!=stat) continue;
                assertEquals(++tier,node.tier);
                int cost=List.of(1,1,2,2,3,5).get(tier-1);
                int need=List.of(10,10,30,30,60,90).get(tier-1);
                assertEquals(need,RULES.requirement(node));
                if(tier>1) assertSame(empty,RULES.learn(empty,node,0));
                var low=branchPlayer(need-1,20,d.passives());
                assertSame(low,RULES.learn(low,node,0));
                var poor=branchPlayer(need,cost-1,d.passives());
                assertSame(poor,RULES.learn(poor,node,0));
                int points=d.points();
                d=RULES.learn(d,node,0);
                assertTrue(node.active(d));
                assertEquals(points-cost,d.points());
                assertSame(d,RULES.learn(d,node,0));
                assertSame(d,RULES.learn(d,node,1));
                assertFalse(node.owned(empty));
            }
            assertEquals(6,tier);
            assertEquals(0,d.points());
            assertEquals(d,PlayerData.load(d.save()));
        }
    }

    @Test public void oldBranchesRefundOnceAndRememberIndependentSwitches(){
        var legacy=branchPlayer(2,10,Map.of("solarion:space",1,"solarion:space/off",1,
                "solarion:chaos",1,"other:existing",2));
        var migrated=RULES.migrate(legacy);
        assertSame(migrated,RULES.migrate(migrated));
        assertEquals(12,migrated.points());
        assertTrue(Node.SPACE.owned(migrated));
        assertFalse(Node.SPACE.enabled(migrated));
        assertTrue(Node.CHAOS.active(migrated));
        assertEquals(Integer.valueOf(2),migrated.passives().get("other:existing"));
        var d=branchPlayer(100,14,Map.of());
        for(var n:Node.values()) if(n.affinity==Stat.SPACE) d=RULES.learn(d,n,0);
        d=Node.SPACE4.setEnabled(Node.SPACE.setEnabled(d,false),false);
        d=PlayerData.load(d.save());
        assertTrue(Node.SPACE6.owned(d));
        assertFalse(Node.SPACE6.active(d));
        d=Node.SPACE.setEnabled(d,true);
        assertTrue(Node.SPACE3.active(d));
        assertFalse(Node.SPACE6.active(d));
        assertTrue(Node.SPACE6.active(Node.SPACE4.setEnabled(d,true)));
    }

    @Test public void firstTwoBonusesRespectTheirOwnBranchAndSwitch(){
        var d=branchPlayer(100,8,Map.of());
        for(var node:Node.values()) if(node.tier==1 || node.tier==2) d=RULES.learn(d,node,0);
        assertEquals(1.15,BranchEffects.reach(d,PlayerData.Affinity.SPACE),.001);
        assertEquals(1.15,BranchEffects.reach(d,PlayerData.Affinity.NATURE),.001);
        assertEquals(1,BranchEffects.reach(d,PlayerData.Affinity.CHAOS),.001);
        assertEquals(120,BranchEffects.duration(d,PlayerData.Affinity.NATURE,100));
        assertEquals(120,BranchEffects.duration(d,PlayerData.Affinity.CHAOS,100));
        assertEquals(120,BranchEffects.buff(d,100));
        assertEquals(1.15,BranchEffects.healing(d),.001);
        assertEquals(11.5,BranchEffects.support(d,10),.001);
        assertEquals(1.15,BranchEffects.curse(d),.001);
        assertEquals(100,BranchEffects.buff(Node.ORDER.setEnabled(d,false),100));
        assertEquals(100,BranchEffects.duration(Node.NATURE.setEnabled(d,false),PlayerData.Affinity.NATURE,100));
    }

    @Test public void everyBranchSwitchPausesOnlyItsOwnTail(){
        var all=branchPlayer(100,56,Map.of());
        for(var node:Node.values()) if(node.tier>0) all=RULES.learn(all,node,0);
        assertEquals(0,all.points());
        assertEquals(24,all.passives().size());
        for(var gate:Node.values()){
            if(gate.tier==0) continue;
            var paused=PlayerData.load(gate.setEnabled(all,false).save());
            for(var node:Node.values()){
                if(node.tier==0)continue;
                assertTrue(node.owned(paused));
                assertEquals(node.affinity!=gate.affinity || node.tier<gate.tier,node.active(paused));
            }
            assertEquals(all,gate.setEnabled(paused,true));
        }
    }

    @Test public void branchRatesAndSharedArtAreValid() throws Exception {
        var cfg=BranchRules.DATA;
        assertEquals(.1,cfg.space().chance(),1e-8);
        assertEquals(.15,cfg.nature().heartRatio(),1e-6);
        assertTrue(cfg.chaos().bossCap()>0);
        try(var a=new java.io.InputStreamReader(getClass().getResourceAsStream("/assets/solarion/vfx/pixel.json"));
            var b=new java.io.InputStreamReader(getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json"))){
            var art=SigilArt.read(b);
            var pixels=PixelLibrary.read(a);
            for(var id:List.of("garden","rift","guard","judgment","hex")){
                assertFalse(pixels.effects().get("branch_"+id).isEmpty());
                assertFalse(art.compile("branch_"+id).near().isEmpty());
            }
        }
    }

    @Test public void cannotBuyNodeWithoutPointsOrBuyTwice() {
        var empty = player(0, 0);
        assertSame(empty, RULES.learn(empty, Node.SCAN, 0));
        var acquired = RULES.learn(player(9, 0), Node.SCAN, 0);
        assertSame(acquired, RULES.learn(acquired, Node.SCAN, 0));
        assertEquals(8, acquired.points());
    }

    @Test public void reconcileSavedXpOnceAcrossLevelBoundaries() {
        var d = player(0, 0);
        assertSame(d, advance(d, 25, 2, 10));
        var level10 = advance(d.awardResearch(225), 25, 2, 10);
        assertEquals(10, level10.level());
        assertEquals(18, level10.points());
        var spent = RULES.allocate(level10, Stat.HP, 0);
        assertSame(spent, advance(spent, 25, 2, 10));
        var next = advance(spent.awardResearch(25), 25, 2, 10);
        assertEquals(20, next.points());
        assertEquals(250, next.experience());
        assertEquals(648, advance(d.awardResearch(2475), 25, 2, 10).points());
    }
}
