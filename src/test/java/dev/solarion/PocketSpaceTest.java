package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class PocketSpaceTest {
    private com.google.gson.JsonObject resource(String path) throws Exception {
        try(var stream=getClass().getResourceAsStream(path)){
            assertNotNull(path,stream);
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(
                    stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test public void skyIsVisibleThroughShellAndSealHasAnInteriorFace() throws Exception {
        assertEquals("solarion:pocket_space",resource("/data/solarion/dimension_type/pocket_space.json")
                .get("effects").getAsString());
        assertNotNull(getClass().getResource("/assets/solarion/textures/environment/pocket_nebula.png"));
        for(var entry:Map.of("wall","up","seal","south").entrySet()){
            var model=resource("/assets/solarion/models/block/pocket_"+entry.getKey()+".json");
            var faces=new HashSet<String>();
            for(var part:model.getAsJsonArray("elements"))
                faces.addAll(part.getAsJsonObject().getAsJsonObject("faces").keySet());
            assertEquals(Set.of(entry.getValue()),faces);
        }
    }

    @Test public void bothDirectionsHaveLayeredSigilsAndAudio() throws Exception {
        try(var input=getClass().getResourceAsStream("/assets/solarion/vfx/sigils.json");
            var reader=new java.io.InputStreamReader(input,java.nio.charset.StandardCharsets.UTF_8)){
            var art=SigilArt.read(reader);
            var seal=art.compile("pocket_seal").near();
            assertTrue(seal.stream().map(SigilArt.Piece::depth).distinct().count()>=3);
            assertTrue(seal.stream().anyMatch(p->p.part().type().equals("runes")
                    && p.part().axis()!=null && p.part().idleSpin()<0));
            assertTrue(seal.stream().anyMatch(p->p.part().type().equals("star")
                    && p.part().axis()!=null && p.part().idleSpin()>0));
            for(String id:List.of("pocket_fold","pocket_unfold")){
                var pattern=art.compile(id);
                assertTrue(pattern.near().stream().map(SigilArt.Piece::depth).distinct().count()>=3);
                assertFalse(pattern.far().isEmpty());
            }
        }
        for(String sound:List.of("pocket_fold","pocket_unfold","pocket_drift")){
            try(var file=getClass().getResourceAsStream("/assets/solarion/sounds/"+sound+".ogg")){
                assertNotNull(sound,file);
                assertArrayEquals(new byte[]{'O','g','g','S'},file.readNBytes(4));
            }
        }
    }

    @Test public void glassFloorKeepsStarsVisibleAndHasALuminousPerimeter() throws Exception {
        var wall=resource("/assets/solarion/models/block/pocket_wall.json");
        assertEquals("minecraft:translucent",wall.get("render_type").getAsString());
        assertEquals("solarion:block/pocket_floor",wall.getAsJsonObject("textures").get("top").getAsString());
        var glass=javax.imageio.ImageIO.read(getClass().getResource("/assets/solarion/textures/block/pocket_floor.png"));
        int opacity=glass.getRGB(glass.getWidth()/2,glass.getHeight()/2)>>>24;
        assertTrue(opacity>0 && opacity<128);
        var rim=javax.imageio.ImageIO.read(getClass().getResource("/assets/solarion/textures/environment/pocket_rim.png"));
        int mid=rim.getWidth()/2;
        assertEquals(0,rim.getRGB(mid,mid)>>>24);
        assertTrue((rim.getRGB(mid,0)>>>24)>opacity);
    }

    @Test public void keyRequiresChaosOnTheLeftAndSpaceOnTheRight() throws Exception {
        var recipe=resource("/data/solarion/recipes/pocket_key.json");
        assertEquals("solarion:pocket_key",recipe.get("type").getAsString());
        var pattern=recipe.getAsJsonArray("pattern");
        assertEquals(3,pattern.size());
        assertEquals("G G",pattern.get(0).getAsString());
        assertEquals("CDS",pattern.get(1).getAsString());
        assertEquals("G G",pattern.get(2).getAsString());
        var key=recipe.getAsJsonObject("key");
        Map.of("G","minecraft:gold_ingot","D","minecraft:diamond",
                "C","solarion:chaos_prism","S","solarion:space_prism").forEach((letter,item)->
                assertEquals(item,key.getAsJsonObject(letter).get("item").getAsString()));
    }

    @Test public void growthPreservesEveryInteriorCellAndClosesAllFaces(){
        var anchor=new net.minecraft.core.BlockPos(1032,64,2056);
        assertEquals(3,PocketSpace.Room.requested(9,10,191));
        for(int size=3;size<=13;size++){
            assertEquals(size,PocketSpace.Room.requested((size-3)*10,10,191));
            var room=new PocketSpace.Room(anchor,size);
            var next=new PocketSpace.Room(anchor,size+1);
            var shell=new HashSet<net.minecraft.core.BlockPos>();
            room.boundary(p->assertTrue(shell.add(p)));
            assertEquals((size+2)*(size+2)*(size+2)-size*size*size,shell.size());
            assertTrue(shell.contains(room.seal()));
            for(var p:net.minecraft.core.BlockPos.betweenClosed(anchor.offset(room.low(),0,room.low()),
                    anchor.offset(room.high(),size-1,room.high()))){
                assertTrue(room.contains(p));
                assertTrue(next.contains(p));
                assertFalse(shell.contains(p));
                assertEquals(anchor,PocketSpace.Room.nearestAnchor(p));
            }
        }
    }

    @Test public void oldRoomsStartAtThreeAndKeepTheirLargestSizePerOwner(){
        var first=UUID.randomUUID();
        var second=UUID.randomUUID();
        var original=new PocketSpace.Rooms();
        var anchor=original.center(first);
        var legacy=original.save(new CompoundTag());
        legacy.remove("Sides");
        var rooms=new PocketSpace.Rooms(legacy);
        assertEquals(3,rooms.side(first));
        rooms.remember(first,13);
        rooms.remember(first,4);
        var loaded=new PocketSpace.Rooms(rooms.save(new CompoundTag()));
        assertEquals(anchor,loaded.center(first));
        assertEquals(13,loaded.side(first));
        assertEquals(3,loaded.side(second));
    }

    @Test public void personalRoomsRetainAddressesAcrossReload(){
        var rooms=new PocketSpace.Rooms();
        Map<UUID,Long> assigned=new HashMap<>();
        for(int i=0;i<1024;i++){
            var id=new UUID(42,i);
            var pos=rooms.center(id);
            assertEquals(8,pos.getX()&15);
            assertEquals(8,pos.getZ()&15);
            assigned.put(id,pos.asLong());
        }
        assertEquals(assigned.size(),new HashSet<>(assigned.values()).size());
        var restored=new PocketSpace.Rooms(rooms.save(new CompoundTag()));
        assigned.forEach((id,at)->assertEquals(at.longValue(),restored.center(id).asLong()));
        assertFalse(assigned.containsValue(restored.center(new UUID(43,0)).asLong()));
    }
}
