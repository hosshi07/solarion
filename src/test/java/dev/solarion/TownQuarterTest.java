package dev.solarion;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class TownQuarterTest {
    @Test public void shrineAndTownReserveTheirEntireFootprints(){
        var center=net.minecraft.core.BlockPos.ZERO;
        int extra=TownTerrain.extent()+TownQuarter.CFG.shrineBuffer();
        assertTrue(ShrineSite.conflictsWithTown(center,center.above(100)));
        assertTrue(ShrineSite.conflictsWithTown(center,center.south(extra+ShrineSite.SOUTH)));
        assertFalse(ShrineSite.conflictsWithTown(center,center.south(extra+ShrineSite.SOUTH+1)));
        assertTrue(ShrineSite.conflictsWithTown(center,center.north(extra+ShrineSite.NORTH)));
        assertFalse(ShrineSite.conflictsWithTown(center,center.north(extra+ShrineSite.NORTH+1)));
        assertTrue(ShrineSite.conflictsWithTown(center,center.east(extra+ShrineSite.HALF_WIDTH)));
        assertFalse(ShrineSite.conflictsWithTown(center,center.west(extra+ShrineSite.HALF_WIDTH+1)));
    }
    @Test public void chartsHaveArtAndAreCheaperThanBooks(){
        var prices=new HashMap<String,Integer>();
        for(var o:TradeCatalog.DATA.offers())prices.put(o.id(),o.price());
        var references=List.of("meadow","heretic","heretic","heretic","shrine","astral");
        int i=0;
        for(var map:TownChart.Chart.ALL){
            var sale=TradeCatalog.DATA.offers().stream().filter(o->o.item().equals("solarion:"+map.key())).findFirst().orElseThrow();
            assertEquals("books",sale.merchant());
            assertTrue(sale.wins().isEmpty());
            if(map.route()==PlayerSync.Route.CHART_LIBRARY){
                assertEquals(50,sale.price());
                assertEquals(1,sale.count());
            }else assertTrue(sale.price()>0 && sale.price()<prices.get("book_"+references.get(i++)));
            assertNotNull(getClass().getResource("/assets/solarion/textures/item/"+map.key()+".png"));
            assertNotNull(getClass().getResource("/assets/solarion/models/item/"+map.key()+".json"));
        }
        assertEquals(references.size(),i);
    }
    @Test public void oldPlazasExpandOnceAndKeepProgress(){
        var old=new CompoundTag();
        old.putBoolean("built",true);
        var migration=TradeTownContent.BuiltState.load(old);
        assertTrue(migration.oldTown);
        assertEquals(0,migration.quarter);
        migration.quarter=11;
        migration.pending.set(5);
        var saved=TradeTownContent.BuiltState.load(migration.save(new CompoundTag()));
        assertEquals(11,saved.quarter);
        assertEquals(migration.pending,saved.pending);
        assertFalse(saved.pending.get(6));
        assertTrue(saved.oldTown);
    }
    @Test public void streetsAndLotsDoNotOverlap(){
        var cfg=TownQuarter.CFG;
        var used=new HashSet<Integer>();
        for(int x:cfg.lots())for(int u=x-5;u<=x+5;u++){
            assertTrue(Math.abs(u)>2);
            assertTrue(Math.abs(u)<cfg.avenue()+4);
            assertTrue(used.add(u));
        }
    }
}
