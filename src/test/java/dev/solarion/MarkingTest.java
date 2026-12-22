package dev.solarion;

import org.junit.Test;
import static org.junit.Assert.*;

public class MarkingTest {
    @Test public void releaseBeyondRadiusOrAtExpiry() {
        assertTrue(Marking.keep(599,600,24*24,24));
        assertFalse(Marking.keep(599,600,24*24+.01,24));
        assertFalse(Marking.keep(600,600,0,24));
        assertFalse(Marking.keep(601,600,0,24));
    }

    @Test public void leadAndReachAreBothRequired() {
        assertTrue(Marking.inWindow(10,10,121,11));
        assertFalse(Marking.inWindow(11,10,121,11));
        assertFalse(Marking.inWindow(1,10,122,11));
        assertTrue(Marking.inWindow(0,0,9,3));
    }
}
