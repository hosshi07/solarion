package dev.solarion;

import com.google.gson.JsonObject;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import static org.junit.Assert.*;

public class CastleTest {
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
