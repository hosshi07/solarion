package dev.solarion;

import org.junit.Test;
import static dev.solarion.SubmarineRules.*;
import static org.junit.Assert.*;

public class SubmarineTest {
    @Test public void helmCannotScaleSpeedOrMoveThroughMenuBits() {
        assertEquals(0,DATA.movement(CARGO|CRAFT,0).length(),0);
        assertEquals(0,DATA.movement(FORWARD|BACK|DIVE|RISE,75).length(),0);
        assertEquals(0,DATA.turn(LEFT|RIGHT),0);
        assertEquals(-DATA.turn(LEFT),DATA.turn(RIGHT),0);
        assertEquals(DATA.speed(),DATA.movement(FORWARD,-90).x,1e-8);
        assertEquals(-DATA.speed(),DATA.movement(BACK,0).z,1e-8);
        assertEquals(DATA.verticalSpeed(),DATA.movement(RISE,0).y,0);
        assertEquals(-DATA.verticalSpeed(),DATA.movement(DIVE,0).y,0);
    }

    @Test public void loadedRulesAllowVerticalDescentInsideTrench() {
        var sea=DeepSeaRules.DATA;
        assertTrue(sea.shaftWidth()>2 && sea.shaftLength()>2);
        int ticks=(int)Math.ceil((63-sea.centerY())/DATA.verticalSpeed());
        double depth=63+ticks*DATA.movement(DIVE,180).y;
        assertEquals(sea.centerY(),depth,DATA.verticalSpeed());
        assertTrue(DATA.storageRows()>=1 && DATA.storageRows()<=6);
    }

    @Test(expected=IllegalArgumentException.class) public void rejectOversizedChest() {
        new SubmarineRules(.2,.2,5,7,10,4,74,79,72,.5,2,1);
    }
}
