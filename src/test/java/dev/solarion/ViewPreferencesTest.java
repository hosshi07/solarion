package dev.solarion;

import org.junit.Test;
import static org.junit.Assert.*;

public class ViewPreferencesTest {
    @Test public void sizeMaintainsDefaultAndBounds(){
        for(int[] resolution:new int[][]{{320,240},{426,240},{640,360},{960,540}}){
            int w=resolution[0],h=resolution[1],last=0;
            assertEquals(Math.min(90,Math.min(w/5,h/4)),ViewPreferences.side(w,h,100));
            for(int percent:ViewPreferences.SIZES){
                int side=ViewPreferences.side(w,h,percent);
                assertTrue(side>last && side<=w/3 && side<h/2);
                last=side;
            }
        }
    }
    @Test public void optionsStayInTheirRespectiveLists(){
        assertTrue(ViewPreferences.ENEMIES.contains(ViewPreferences.Order.XP));
        assertFalse(ViewPreferences.RECIPES.contains(ViewPreferences.Order.XP));
        assertTrue(ViewPreferences.RECIPES.contains(ViewPreferences.Order.MISSING));
        assertFalse(ViewPreferences.ENEMIES.contains(ViewPreferences.Order.MISSING));
    }
}
