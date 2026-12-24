package dev.solarion;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;
import static org.junit.Assert.*;

public class PixelLibraryTest {
    private PixelLibrary load() throws IOException {
        try(var reader=new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream(
                "/assets/solarion/vfx/pixel.json")),StandardCharsets.UTF_8)) {
            return PixelLibrary.read(reader);
        }
    }

    @Test public void exampleChannelsAndModelsResolve() throws IOException {
        var lib=load();
        var wand=SpellBook.BOOKS.get("black_branch");
        assertTrue(lib.effects().get(wand.normal().visual()).stream().anyMatch(l->l.accepts("BOLT")));
        for(String channel:List.of("BOLT","HIT"))
            assertTrue(lib.effects().get(wand.slot(0).visual()).stream().anyMatch(l->l.accepts(channel)));
        assertTrue(lib.effects().get(wand.slot(1).visual()).stream().anyMatch(l->l.shape()==PixelLibrary.Shape.BEAM));
        assertNull(wand.slot(2).visual());
        assertEquals(2,lib.effects().get("heavy_demo").stream().filter(l->l.shape()==PixelLibrary.Shape.RING).count());
        assertTrue(lib.effects().get("model_demo").stream().allMatch(l->lib.meshes().containsKey(l.model())));
        for(String s:List.of("square","cross","diamond","shard","ember","droplet","leaf","petal","ash","smoke","rock",
                "orb","glass","flash","butterfly_wing","rose_bloom","blood_moon","fang","reaper_eye"))
            assertTrue("Missing sprite: "+s,lib.sprites().containsKey(s));
        for(String m:List.of("tooth","thorn_rose","ward_panel","butterfly_crest","blood_moon_orb","crystal_spire"))
            assertTrue("Missing 3D mesh: "+m,lib.meshes().containsKey(m));
        for(String e:List.of("scythe_slash","sword_slash","hellfire_slam","hellfire_plunge"))
            assertTrue("Missing weapon VFX effect: "+e,lib.effects().containsKey(e));
    }

    @Test public void contactAndVisualSurviveNetwork() {
        var shape=new SpellCasting.Shape(SpellBook.Kind.BOLT,Vec3.ZERO,new Vec3(2,3,4),.1f,0x112233,"prism",true);
        var frame=new SpellCasting.Frame(37,16,30,0x88ff88,List.of(shape));
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            frame.write(buf);
            assertEquals(frame,SpellCasting.Frame.read(buf));
            assertEquals(0,buf.readableBytes());
        } finally {buf.release();}
    }
}
