package dev.solarion;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;
import static dev.solarion.DeepPressure.State.*;

public class DeepPressureTest {
    @Test public void exposureIsLimitedToUnprotectedVisitors() {
        assertEquals(OUTSIDE,DeepPressure.resolve(false,true,true,100));
        assertEquals(EXPOSED,DeepPressure.resolve(true,false,false,0));
        assertEquals(WARD,DeepPressure.resolve(true,false,false,1));
        assertEquals(CABIN,DeepPressure.resolve(true,false,true,100));
        assertEquals(CABIN,DeepPressure.resolve(true,false,true,0));
        assertEquals(CLEARED,DeepPressure.resolve(true,true,false,0));
        assertEquals(CLEARED,DeepPressure.resolve(true,true,true,20));
    }

    @Test public void oldDimensionsAndPersonalImmunitySurviveReloadBeforeClaim() {
        var c=new BlockPos(100,-16,-136);
        var old=new DeepSeaRules.Area(c,21,10,c.west(12),c.east(6),13);
        var tag=new CompoundTag();
        tag.putBoolean("generated",true);
        tag.put("area",old.save());
        var city=new DeepSeaCity(tag);
        UUID boss=UUID.randomUUID(),winner=UUID.randomUUID(),visitor=UUID.randomUUID();
        assertTrue(city.spawn(boss,old.boss()));
        assertTrue(city.defeat(boss,List.of(winner)));
        assertTrue(city.revive());
        var restored=new DeepSeaCity(city.save(new CompoundTag()));
        assertEquals(old,restored.area());
        assertFalse(restored.claimed(winner));
        assertEquals(CLEARED,DeepPressure.resolve(true,restored.won(winner),false,0));
        assertEquals(EXPOSED,DeepPressure.resolve(true,restored.won(visitor),false,0));
        assertFalse(restored.area().inside(c.east(22)));
        assertTrue(DeepSeaRules.DATA.at(c).inside(c.east(22)));
    }

    @Test public void sameElixirIsPurchasableAndCraftable() {
        var recipe=BenchRules.DATA.match(UnderwaterRules.DATA.drop(),"minecraft:glass_bottle");
        var offer=TradeCatalog.DATA.offers().stream().filter(o->o.id().equals("con_tide_elixir")).findFirst().orElseThrow();
        assertEquals("consumables",offer.merchant());
        assertEquals(recipe.output(),offer.item());
        assertTrue(offer.wins().isEmpty());
        assertTrue(offer.price()>0);
        assertTrue(DeepPressure.DATA.protectionTicks()>DeepPressure.DATA.interval());
    }
}
