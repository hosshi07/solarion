package dev.solarion;

import com.google.gson.JsonObject;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import static org.junit.Assert.*;

public class CastleTest {
    @Test public void riftTexturesMatchApertureMapping() throws Exception {
        String root="/assets/solarion/textures/environment/";
        var gate=javax.imageio.ImageIO.read(getClass().getResource(root+"castle_rift.png"));
        var home=javax.imageio.ImageIO.read(getClass().getResource(root+"return_rift.png"));
        assertEquals(3*gate.getHeight(),2*gate.getWidth());
        assertEquals(2*home.getWidth(),home.getHeight());
    }

    @Test public void castleMoonMasksCloudsAndFitsDefaultFieldOfView() throws Exception {
        var settings=FormDefinitions.read("/solarion-castle.json",Castle.Settings.class);
        String root="/assets/solarion/textures/environment/";
        var moon=javax.imageio.ImageIO.read(getClass().getResource(root+"castle_moon.png"));
        var sky=javax.imageio.ImageIO.read(getClass().getResource(root+"castle_night.png"));
        assertEquals(sky.getHeight()*2,sky.getWidth());
        int half=moon.getWidth()/2;
        int radius=(int)(moon.getWidth()*.27)-1;
        for(int y=-radius;y<=radius;y++) for(int x=-radius;x<=radius;x++)
            if(x*x+y*y<radius*radius) assertEquals(255,moon.getRGB(half+x,half+y)>>>24);
        double angularRadius=Math.toDegrees(Math.atan(.27*16/20));
        assertTrue(Math.abs(settings.moonElevation()+settings.arrivalPitch())+angularRadius<35);
    }

    @Test public void riftEffectsHaveAudioAndLocalizedSubtitles() throws Exception {
        var sounds=FormDefinitions.read("/assets/solarion/sounds.json",JsonObject.class);
        var jp=FormDefinitions.read("/assets/solarion/lang/ja_jp.json",JsonObject.class);
        var en=FormDefinitions.read("/assets/solarion/lang/en_us.json",JsonObject.class);
        for(String name:new String[]{"rift_open","rift_enter","rift_loop","rift_close"}) {
            var event=sounds.getAsJsonObject(name);
            var key=event.get("subtitle").getAsString();
            assertTrue(jp.has(key) && en.has(key));
            assertEquals("solarion:"+name,event.getAsJsonArray("sounds").get(0).getAsString());
            try(var in=getClass().getResourceAsStream("/assets/solarion/sounds/"+name+".ogg")) {
                assertNotNull(in);
                assertArrayEquals(new byte[]{'O','g','g','S'},in.readNBytes(4));
            }
        }
    }

    @Test public void invitationIsGuaranteedByOneIndependentPool() {
        var table=FormDefinitions.read("/data/solarion/loot_tables/chests/heretic_ruin.json",JsonObject.class);
        int count=0;
        for(var pool:table.getAsJsonArray("pools")) {
            var p=pool.getAsJsonObject();
            var entries=p.getAsJsonArray("entries");
            for(var entry:entries) {
                var item=entry.getAsJsonObject();
                if(!"solarion:elisabeth_invitation".equals(item.get("name").getAsString())) continue;
                assertEquals(1,p.get("rolls").getAsInt());
                assertEquals(1,entries.size());
                assertFalse(p.has("conditions") || item.has("conditions") || item.has("functions"));
                count++;
            }
        }
        assertEquals(1,count);
    }

    @Test public void gatehouseHasEntranceMirrorAndNoLootOrEnemies() throws Exception {
        var settings=FormDefinitions.read("/solarion-castle.json",Castle.Settings.class);
        try(var stream=getClass().getResourceAsStream("/data/"+settings.template().replace(":","/structures/")+".nbt")) {
            var tag=NbtIo.readCompressed(stream);
            assertTrue(tag.getList("entities",Tag.TAG_COMPOUND).isEmpty());
            var palette=tag.getList("palette",Tag.TAG_COMPOUND);
            var blocks=tag.getList("blocks",Tag.TAG_COMPOUND);
            boolean mirror=false,floor=false;
            for(int i=0;i<blocks.size();i++) {
                var block=blocks.getCompound(i);
                var name=palette.getCompound(block.getInt("state")).getString("Name");
                if(name.equals("solarion:return_mirror")) mirror=true;
                assertFalse(name.contains("chest"));
                var pos=block.getList("pos",Tag.TAG_INT);
                int[] start=settings.origin(), entry=settings.arrival();
                if(pos.getInt(0)+start[0]==entry[0] && pos.getInt(2)+start[2]==entry[2]) {
                    int y=pos.getInt(1)+start[1];
                    if(y==entry[1]-1) floor=true;
                    assertTrue(y<entry[1]+1 || y>entry[1]+2);
                }
            }
            assertTrue(mirror && floor);
        }
    }
}
