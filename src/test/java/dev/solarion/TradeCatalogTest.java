package dev.solarion;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import org.junit.Test;
import static org.junit.Assert.*;

public class TradeCatalogTest {
    @Test public void fourDistinctMerchants(){
        var data=TradeCatalog.DATA;
        assertEquals(4,data.merchants().stream().map(TradeCatalog.Merchant::id).distinct().count());
        assertEquals(4,data.merchants().stream().map(m->List.of(m.x(),m.z())).distinct().count());
    }
    @Test public void townPreservesSavedLocations(){
        var data=new CompoundTag();
        var stalls=new CompoundTag();
        var center=new BlockPos(-13,92,221);
        data.putLong("center",center.asLong());
        stalls.putLong("sample",center.west().asLong());
        data.put("merchants",stalls);
        var town=new TradeTown(new TradeTown(data).save(new CompoundTag()));
        assertEquals(center,town.center());
        assertEquals(center.west(),town.merchant("sample"));
        assertNull(town.merchant("unregistered"));
    }
    @Test public void invalidPricesAndBooksFailClosed(){
        assertThrows(IllegalArgumentException.class,()->new TradeCatalog.Offer("a","b","minecraft:stone","",1,-1,0,1,List.of()));
        assertThrows(IllegalArgumentException.class,()->new TradeCatalog.Offer("a","b","","x",2,10,0,1,List.of()));
        assertThrows(IllegalArgumentException.class,()->new TradeCatalog.Group(List.of(),List.of(),List.of()));
    }
    @Test public void legacyAndLargeCounts(){
        var t=new CompoundTag();
        t.putString("id","minecraft:emerald");
        for(int n:new int[]{1,64,127,128,255,9999}){
            EmeraldCounts.save(t,"Count",n);
            assertEquals(n,EmeraldCounts.load(t,"Count"));
            assertEquals(n<=127?1:3,t.getTagType("Count"));
        }
        t.putString("id","minecraft:stone");
        EmeraldCounts.save(t,"Count",64);
        assertEquals(1,t.getTagType("Count"));
    }
}
