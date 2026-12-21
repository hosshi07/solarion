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
            if (node == Node.TRUNK) continue;
            var d = player(5, 0);
            var withoutTrunk = RULES.allocate(RULES.allocate(d, node.affinity, 0), node.affinity, 1);
            assertSame(withoutTrunk, RULES.learn(withoutTrunk, node));
            var trunk = RULES.learn(d, Node.TRUNK);
            var one = RULES.allocate(trunk, node.affinity, 0);
            assertSame(one, RULES.learn(one, node));
            var two = RULES.allocate(one, node.affinity, 1);
            var learned = RULES.learn(two, node);
            assertTrue(node.owned(learned));
            assertSame(learned, RULES.learn(learned, node));
            assertEquals(0, learned.points());
            assertEquals(Integer.valueOf(2), learned.passives().get("other:existing"));
            assertEquals(d.evolutions(), learned.evolutions());
            assertEquals(learned, PlayerData.load(learned.save()));
            assertFalse(node.owned(d));
        }
    }

    @Test public void cannotBuyNodeWithoutPointsOrBuyTwice() {
        var empty = player(0, 0);
        assertSame(empty, RULES.learn(empty, Node.TRUNK));
        var acquired = RULES.learn(player(9, 0), Node.TRUNK);
        assertSame(acquired, RULES.learn(acquired, Node.TRUNK));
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
