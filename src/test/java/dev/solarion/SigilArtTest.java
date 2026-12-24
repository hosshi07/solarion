package dev.solarion;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SigilArtTest {
    @Test public void startIsOneCompactDescriptionForWholeCast(){
        var start=new SigilStart("filigree",123456789L,7,new Vec3(100.25,85,-3000.5),-60,28,Long.MIN_VALUE);
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            start.write(buf);
            assertEquals(start,SigilStart.read(buf));
            assertFalse(buf.isReadable());
        } finally {buf.release();}
    }

    @Test public void prismaticVolleyKeepsTimingAndBuildsTwoLevelsOfDetail() throws IOException {
        var wand=SpellBook.BOOKS.get("black_branch");
        var volley=wand.slot(0);
        assertNull(wand.normal().circle());
        assertNull(wand.slot(1).circle());
        assertNull(wand.slot(2).circle());
        assertEquals(20,volley.mana());
        assertEquals(120,volley.cooldown());
        assertEquals(7,volley.damage(),0);
        assertEquals(30,volley.range(),0);
        int[] shots=new int[volley.circles()];
        for(int tick=0;tick<volley.cooldown();tick++){
            assertEquals(tick<=22 && tick%2==0,volley.firing(tick));
            if(volley.firing(tick)) shots[tick/volley.interval()%shots.length]++;
        }
        assertArrayEquals(new int[]{3,3,3,3},shots);
        try(var reader=new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream(
                "/assets/solarion/vfx/sigils.json")),StandardCharsets.UTF_8)){
            var art=SigilArt.read(reader);
            var design=art.compile(volley.circle());
            assertEquals(3,design.style().planes().size());
            assertTrue(design.style().assemble()<volley.circles()*volley.interval());
            assertTrue(design.near().stream().mapToInt(p->p.strokes().size()).sum()>
                    design.far().stream().mapToInt(p->p.strokes().size()).sum());
            for(var part:design.near()) for(var stroke:part.strokes()){
                assertTrue(stroke.begin()>=0 && stroke.end()>stroke.begin() && stroke.end()<=1.000001);
                assertTrue(Double.isFinite(stroke.a().x()) && Double.isFinite(stroke.b().y()));
            }
        }
    }
}
