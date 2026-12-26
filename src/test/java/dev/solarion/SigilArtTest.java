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
        assertEquals("crimson_pillar",wand.slot(1).circle());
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
            int runeCount=0;
            boolean hasIdleSpin=false;
            for(var plane:design.style().planes()) for(var p:plane.parts()){
                assertFalse("Small sigil must omit clutter: "+p.type(),
                        Set.of("rays","diamonds","symbols","bloom").contains(p.type()));
                if(p.type().equals("runes")) runeCount+=p.count();
                if(Math.abs(p.idleSpin())>0.0) hasIdleSpin=true;
            }
            assertTrue("Small sigil runes must be <= 12, got "+runeCount,runeCount<=12);
            assertTrue("Layers must keep rotating while active",hasIdleSpin);
            // Higher-tier scale styles compile cleanly
            assertEquals(4,art.compile("crimson_pillar").style().planes().size());
            assertEquals(5,art.compile("grand_sanctum").style().planes().size());
            assertEquals(5,art.compile("red_crystal_domain").style().planes().size());
            assertEquals(6,art.compile("demon_grimoire_sigil").style().planes().size());
            assertEquals(6,art.compile("satarat_summon_circle").style().planes().size());
            // World-fixed anchor helper produces 4 distinct deterministic coordinates
            var base=new Vec3(10,64,20);
            var a0=SpellCasting.circleAnchor(base,45f,10f,volley.orbit(),0,4,SpellCasting.CIRCLE_FORWARD);
            var a1=SpellCasting.circleAnchor(base,45f,10f,volley.orbit(),1,4,SpellCasting.CIRCLE_FORWARD);
            assertEquals(a0,SpellCasting.circleAnchor(base,45f,10f,volley.orbit(),0,4,SpellCasting.CIRCLE_FORWARD));
            assertTrue(a0.distanceTo(a1)>0.5);
            for(var part:design.near()) for(var stroke:part.strokes()){
                assertTrue(stroke.begin()>=0 && stroke.end()>stroke.begin() && stroke.end()<=1.000001);
                assertTrue(Double.isFinite(stroke.a().x()) && Double.isFinite(stroke.b().y()));
            }
        }
    }
}
