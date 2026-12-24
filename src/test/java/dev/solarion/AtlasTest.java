package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;
import static dev.solarion.PlayerSync.Route.*;

public class AtlasTest {
    @Test public void guidesOnlyOwnedMarkersAndClearsStaleTargets() {
        var a=new CompoundTag();
        var dim=net.minecraft.resources.ResourceLocation.tryParse("minecraft:overworld");
        var pin=new PlayerSync.MapEdit(PlayerSync.MapAction.GUIDE_PIN,dim,30L);
        var death=new PlayerSync.MapEdit(PlayerSync.MapAction.GUIDE_DEATH,dim,44L);
        assertFalse(Navigation.marker(a,pin));
        assertFalse(Navigation.marker(a,death));
        Navigation.pin(a,dim.toString(),30L,true);
        assertTrue(Navigation.marker(a,pin));
        assertEquals("PIN",a.getString("route"));
        Navigation.recordDeath(a,dim.toString(),44L);
        assertTrue(Navigation.marker(a,death));
        assertEquals("DEATH",a.getString("route"));
        assertFalse(a.contains("pin"));
        Navigation.recordDeath(a,dim.toString(),55L);
        assertFalse(a.contains("route"));
        assertFalse(Navigation.marker(a,death));
        Navigation.marker(a,pin);
        Navigation.marker(a,pin);
        assertFalse(a.contains("route"));
        Navigation.marker(a,pin);
        Navigation.pin(a,dim.toString(),30L,false);
        assertFalse(a.contains("route"));
    }

    @Test public void stylesAreBoundToExistingPins() {
        var a=new CompoundTag();
        var dim=net.minecraft.resources.ResourceLocation.tryParse("minecraft:overworld");
        var style=new PlayerSync.MapEdit(PlayerSync.MapAction.STYLE,dim,1L,"  Camp  ",3);
        assertFalse(Navigation.marker(a,style));
        Navigation.pin(a,dim.toString(),1L,true);
        assertTrue(Navigation.marker(a,style));
        assertFalse(Navigation.marker(a,new PlayerSync.MapEdit(PlayerSync.MapAction.STYLE,dim,1L,"bad",-1)));
        assertFalse(Navigation.marker(a,new PlayerSync.MapEdit(PlayerSync.MapAction.STYLE,dim,1L,"a\nb",0)));
        var saved=a.getCompound("styles").getCompound(dim.toString());
        assertEquals("Camp",saved.getCompound("1").getString("name"));
        assertEquals(3,saved.getCompound("1").getInt("tint"));
        Navigation.pin(a,dim.toString(),1L,false);
        assertTrue(saved.isEmpty());
    }

    @Test public void onlyLatestDeathCanBeClearedInItsOwnDimension() {
        var a=new CompoundTag();
        Navigation.recordDeath(a,"overworld",1);
        Navigation.recordDeath(a,"overworld",2);
        assertFalse(Navigation.reached(a,"overworld",1));
        Navigation.recordDeath(a,"castle",2);
        assertFalse(Navigation.reached(a,"overworld",2));
        assertTrue(Navigation.reached(a,"castle",2));
        assertFalse(a.contains("death"));
        assertFalse(a.contains("deathDim"));
        Navigation.recordDeath(a,"castle",2);
        assertTrue(Navigation.reached(a,"castle",2));
    }

    @Test public void pinsAreIndependentOfDeathDimensionAndOwner() {
        var a=new CompoundTag();
        var b=new CompoundTag();
        for(int i=0;i<AtlasRules.DATA.maxPins();i++) assertTrue(Navigation.pin(a,"overworld",i,true));
        assertFalse(Navigation.pin(a,"overworld",-1,true));
        assertTrue(Navigation.pin(a,"castle",0,true));
        assertTrue(Navigation.pin(b,"overworld",0,true));
        Navigation.recordDeath(a,"overworld",0);
        Navigation.reached(a,"overworld",0);
        assertTrue(a.getCompound("pins").getCompound("overworld").contains("0"));
        Navigation.pin(a,"overworld",0,false);
        assertFalse(a.getCompound("pins").getCompound("overworld").contains("0"));
        assertTrue(a.getCompound("pins").getCompound("castle").contains("0"));
        assertTrue(b.getCompound("pins").getCompound("overworld").contains("0"));
    }

    @Test public void mapRefinementVisitsEveryPixelExactlyOnce() {
        for (int radius:new int[]{8,31,64,128,256}) {
            int size=(radius+1)*(radius+1);
            int step=Terrain.stride(size);
            var seen=new java.util.BitSet(size);
            int index=0;
            for (int n=0;n<size;n++) {
                assertFalse(seen.get(index));
                seen.set(index);
                index=(index+step)%size;
            }
            assertEquals(0,index);
            assertEquals(size,seen.cardinality());
        }
    }

    @Test public void oldStripesAreFilledOnlyBetweenKnownPixels() {
        int[] row={0,1,0,0,2,0,0,0,3,0,0,0,0,4,0,0};
        Terrain.repairStripes(row);
        assertArrayEquals(new int[]{0,1,1,2,2,0,0,0,3,0,0,0,0,4,0,0},row);
    }

    @Test public void previewRespectsTileEdges() {
        var tile=new Terrain.Tile(0,0);
        int start=Terrain.pixel(-8,-8),end=Terrain.pixel(-2,-2);
        tile.put(-4,-4,0xff112233,"plains");
        assertTrue(tile.missing(start,end));
        tile.preview(start,end,0xff445566);
        assertFalse(tile.missing(start,end));
        assertTrue(tile.missing(Terrain.pixel(-10,-8),end));
        assertTrue(tile.missing(Terrain.pixel(0,0),Terrain.pixel(6,6)));
    }

    @Test public void meadowSearchCoversEachRingOnce() {
        var seen=new java.util.HashSet<net.minecraft.core.BlockPos>();
        for (int i=0;i<81;i++) {
            var p=MeadowSearch.offset(i);
            assertTrue(seen.add(p));
            assertTrue(Math.max(Math.abs(p.getX()),Math.abs(p.getZ()))<=4);
        }
    }

    @Test public void destinationsArePersonalAndExclusive() {
        var a=new CompoundTag();
        var b=new CompoundTag();
        Navigation.toggle(a,CAVE);
        assertEquals("CAVE",a.getString("route"));
        assertFalse(b.contains("route"));
        Navigation.toggle(b,CAVE);
        Navigation.toggle(a,VAULT);
        assertEquals("VAULT",a.getString("route"));
        Navigation.toggle(a,WARP);
        assertEquals("VAULT",a.getString("route"));
        Navigation.toggle(a,VAULT);
        assertFalse(a.contains("route"));
        assertEquals("CAVE",b.getString("route"));
    }

    @Test public void searchCanResumeAndRetryWithAnotherPattern() {
        var tag=new CompoundTag();
        tag.putInt("attempt",AtlasRules.DATA.attempts());
        var site=new CaveSite(tag);
        assertTrue(site.failed());
        site.request(false);
        assertTrue(site.failed());
        site.request(true);
        assertFalse(site.failed());
        assertEquals(1,site.save(new CompoundTag()).getInt("round"));
    }

    @Test public void savedDestinationIsNeverReassigned() {
        var tag=new CompoundTag();
        tag.putLong("entrance",net.minecraft.core.BlockPos.asLong(-257,80,310));
        var site=new CaveSite(tag);
        site.request(true);
        assertEquals(-257,site.entrance().getX());
        assertEquals(312,CaveSite.crystal(site.entrance()).getZ());
        assertEquals(tag.getLong("entrance"),site.save(new CompoundTag()).getLong("entrance"));
    }
}
