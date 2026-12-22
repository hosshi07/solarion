package dev.solarion;

import org.junit.Test;
import java.util.List;
import java.util.Map;

import static dev.solarion.Growth.*;
import static org.junit.Assert.*;

public class GrowthTest {
    private static final Rules RULES = new Rules(50, 80, 100, 1, 2, 3, 1, 2, 2);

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
        var custom = new Rules(1, 2, 3, 2, 4, 6, 2, 3, 5);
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

    @Test public void eachBranchRequiresTrunkAndItsOwnAffinity() {
        for (var node : Node.values()) {
            if (node.affinity == null) continue;
            var d = player(5, 0);
            var withoutTrunk = RULES.allocate(RULES.allocate(d, node.affinity, 0), node.affinity, 1);
            assertSame(withoutTrunk, RULES.learn(withoutTrunk, node, 0));
            var trunk = RULES.learn(d, Node.SCAN, 0);
            var one = RULES.allocate(trunk, node.affinity, 0);
            assertSame(one, RULES.learn(one, node, 0));
            var two = RULES.allocate(one, node.affinity, 1);
            var learned = RULES.learn(two, node, 0);
            assertTrue(node.owned(learned));
            assertSame(learned, RULES.learn(learned, node, 0));
            assertEquals(0, learned.points());
            assertEquals(Integer.valueOf(2), learned.passives().get("other:existing"));
            assertEquals(d.evolutions(), learned.evolutions());
            assertEquals(learned, PlayerData.load(learned.save()));
            assertFalse(node.owned(d));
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
