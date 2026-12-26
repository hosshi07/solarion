package dev.solarion;

import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;
import static org.junit.Assert.*;

public class BossBarsTest {
    @Test public void themesHaveAllLayers() throws IOException {
        for(String id:new String[]{"solarion:flower_guardian","solarion:elisabeth","solarion:crystal_golem"}){
            var theme=BossBars.DATA.themes().get(ResourceLocation.tryParse(id));
            assertNotNull(theme);
            assertTrue(theme.waveTicks()>0);
            art(theme.ends(),80,40);
            art(theme.center(),28,13);
            art(theme.fill(),192,10);
            assertTrue(theme.waves()>0);
        }
    }
    private static void art(ResourceLocation key,int w,int h) throws IOException {
        try(var stream=BossBarsTest.class.getResourceAsStream("/assets/"+key.getNamespace()+"/"+key.getPath())){
            assertNotNull(key.toString(),stream);
            var img=ImageIO.read(stream);
            assertEquals(w,img.getWidth());
            assertEquals(h,img.getHeight());
        }
    }
    @Test public void trailHoldsDrainsAndNeverFallsBehindHealing(){
        assertEquals(1,BossBars.trail(1,.5f,6,6,16),.001f);
        assertEquals(.75,BossBars.trail(1,.5f,14,6,16),.001f);
        assertEquals(.5,BossBars.trail(1,.5f,24,6,16),.001f);
        assertEquals(1,BossBars.trail(.2f,1,1,6,16),.001f);
        assertEquals(.5,BossBars.trail(1,.5f,0,6,0),.001f);
    }
}
