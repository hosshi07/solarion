package dev.solarion;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class CrystalMarkersTest {
    @Test public void stackedPinRemainsSelectableAndGemFollowsZoom() {
        var pos=new BlockPos(10,70,0);
        var gem=new CrystalMarkers.Stop(pos,UUID.randomUUID(),"Hill");
        var chart=new CompoundTag();
        var pins=new CompoundTag();
        pins.putLong("pin",new BlockPos(10,0,0).asLong());
        chart.put("pins",pins);
        for(double zoom:new double[]{.5,1,3}) {
            var view=new Atlas.View(0,0,100,100,.5,.5,zoom);
            var icons=CrystalMarkers.project(view,List.of(gem),chart);
            int x=view.px(10.5);
            assertNull(CrystalMarkers.at(icons,x,50));
            assertSame(gem,CrystalMarkers.at(icons,icons.get(0).x(),icons.get(0).y()));
        }
    }

    @Test public void onlyRegisteredAndVisibleGemsAreClickable(){
        var directory=new TravelCrystal.Directory();
        long pos=new BlockPos(-1,60,2).asLong();
        var owner=UUID.randomUUID();
        directory.name(pos,"Lake");
        directory.register(pos,owner);
        assertTrue(CrystalMarkers.read(directory.list(UUID.randomUUID())).isEmpty());
        var stops=CrystalMarkers.read(directory.list(owner));
        var view=new Atlas.View(0,0,100,100,.5,.5,2);
        assertEquals(directory.get(pos).getUUID("id"),
                CrystalMarkers.at(CrystalMarkers.project(view,stops,new CompoundTag()),48,54).id());
        var far=new Atlas.View(0,0,100,100,500,500,1);
        assertTrue(CrystalMarkers.project(far,stops,new CompoundTag()).isEmpty());
        directory.remove(pos);
        assertTrue(CrystalMarkers.read(directory.list(owner)).isEmpty());
    }
}
