package dev.solarion;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;
import static dev.solarion.DeepSeaRules.DATA;

public class DeepSeaTest {
    private final DeepSeaRules.Area area=DATA.at(new BlockPos(-312,DATA.centerY(),456));
    private final UUID boss=UUID.randomUUID(), a=UUID.randomUUID(), b=UUID.randomUUID();

    private DeepSeaCity generated() {
        var t=new CompoundTag();
        t.putBoolean("generated",true);
        t.put("area",area.save());
        return new DeepSeaCity(t);
    }

    @Test public void waystoneUsesSavedTrenchAndPersonalDiscovery() {
        assertNull(new DeepSeaCity(new CompoundTag()).waystone());
        var city=generated();
        var gate=city.waystone();
        var landing=gate.north();
        assertFalse(area.inside(landing));
        assertFalse(area.arena(landing));
        assertEquals(area.entrance().getX(),landing.getX());
        assertTrue(landing.getZ()-area.entrance().getZ()>2);
        for(int dx : new int[]{-2,2})for(int dz : new int[]{-2,2})
            assertTrue(DeepSeaTerrain.shaft(landing.getX()+dx-area.center().getX(),
                    landing.getZ()+dz-area.center().getZ(),0)<=1);
        var saved=city.save(new CompoundTag());
        saved.putLong("waystone",gate.east().asLong());
        var reloaded=new DeepSeaCity(saved);
        assertEquals(gate.east(),reloaded.waystone());
        assertEquals(gate.east().asLong(),reloaded.save(new CompoundTag()).getLong("waystone"));
        var visitor=new CompoundTag();
        visitor.putBoolean("seaVisited",true);
        assertTrue(DeepSeaWaystone.unlocked(visitor));
        var newcomer=new CompoundTag();
        newcomer.putBoolean("seaKnown",true);
        assertFalse(DeepSeaWaystone.unlocked(newcomer));
        newcomer.putBoolean("seaWarp",true);
        assertTrue(DeepSeaWaystone.unlocked(newcomer));
        assertFalse(newcomer.getBoolean("seaVisited"));
    }

    @Test public void onlyRegisteredVictoriesPersistAndPreventRespawn() {
        var site=generated();
        assertTrue(site.spawn(boss,area.boss()));
        assertFalse(site.defeat(b,List.of(a)));
        site.abandon(b);
        assertEquals(boss,site.boss());
        site.abandon(boss);
        assertFalse(site.won(a));
        assertTrue(site.spawn(boss,area.boss()));
        assertTrue(site.defeat(boss,List.of(a)));
        site.abandon(boss);
        var loaded=new DeepSeaCity(site.save(new CompoundTag()));
        assertTrue(loaded.won(a));
        assertFalse(loaded.won(b));
        assertFalse(loaded.spawn(b,area.boss()));
    }

    @Test public void emptySaveAndRetry() {
        var t=new CompoundTag();
        var empty=new DeepSeaCity(t);
        assertNull(empty.area());
        assertFalse(empty.spawn(boss,area.boss()));
        t.putInt("attempts",DATA.attempts());
        t.putInt("cursor",43);
        var site=new DeepSeaCity(t);
        assertTrue(site.failed());
        site.retry();
        assertFalse(site.failed());
        assertEquals(43,site.save(new CompoundTag()).getInt("cursor"));
    }

    @Test public void reservationIsNavigableButDoesNotEnableAnUnfinishedCity() {
        var work=new DeepSeaGeneration(area.center()).save();
        var tag=new CompoundTag();
        tag.put("work",work);
        var searching=new DeepSeaCity(tag);
        assertNull(searching.destination());
        assertNull(searching.area());
        work.putBoolean("reserved",true);
        work.putInt("built",DeepSeaGeneration.COLUMNS/2);
        var building=new DeepSeaCity(tag);
        assertEquals(area.entrance(),building.destination());
        assertNull(building.area());
        assertNull(building.home());
        assertFalse(building.spawn(boss,area.boss()));
        var saved=building.save(new CompoundTag());
        assertFalse(saved.getBoolean("generated"));
        assertEquals(work,saved.getCompound("work"));
        var resumed=new DeepSeaCity(saved);
        assertEquals(building.destination(),resumed.destination());
        assertNull(resumed.area());
    }

    @Test public void completedSiteTakesPrecedenceOverStaleWork() {
        var tag=generated().save(new CompoundTag());
        var work=new DeepSeaGeneration(area.center().east(400)).save();
        work.putBoolean("reserved",true);
        tag.put("work",work);
        var loaded=new DeepSeaCity(tag);
        assertEquals(area.entrance(),loaded.destination());
        assertFalse(loaded.save(new CompoundTag()).contains("work"));
    }

    @Test public void submergedEntranceAndArena() {
        assertEquals(area,generated().area());
        assertFalse(area.inside(area.entrance().atY(63)));
        assertTrue(area.inside(area.entrance()));
        assertFalse(area.arena(area.boss().above(area.halfHeight()+1)));
        assertTrue(area.arena(area.boss().east(area.bossRadius())));
        assertTrue(area.inside(area.boss().east(area.bossRadius())));
        assertFalse(area.arena(area.boss().east(area.bossRadius()+1)));
        for(int i=0;i<=10;i++) assertEquals(0,DeepSeaTerrain.shaft(-DATA.entranceOffset(),0,i/10.0),0);
    }

    @Test public void separateChambersShareAnUnbrokenSubmarineRoute() {
        assertTrue(DATA.bossOffset()-area.bossRadius()>area.radius());
        assertFalse(area.city(area.boss()));
        var tunnel=area.center().east((DATA.bossOffset()-area.bossRadius()+area.radius())/2);
        assertTrue(area.inside(tunnel));
        assertFalse(area.arena(tunnel));
        assertFalse(area.inside(tunnel.north(DATA.passageRadius()+1)));
        assertTrue(area.inside(tunnel.above(DATA.passageRadius())));
        assertFalse(DeepSeaPopulation.allowed(area,tunnel.south(6)));
        assertTrue(UnderwaterRules.DATA.nearby(area,area.boss(),63));
        for(int x=-DATA.entranceOffset();x<=DATA.bossOffset();x++) {
            assertTrue(area.inside(area.center().east(x)));
            assertTrue(DeepSeaTerrain.shell(x,0));
        }
        var old=area.save();
        old.remove("passage");
        assertFalse(DeepSeaRules.Area.load(old).inside(tunnel));
    }

    @Test public void everyExcavatedColumnHasItsChunkChecked() {
        for(int x=-DATA.extent();x<=DATA.bossOffset()+DATA.bossRadius()+2;x++)
            for(int z=-DATA.extent();z<=DATA.extent();z++)
                if(DeepSeaTerrain.shell(x,z) || DeepSeaTerrain.shaft(x,z,1)<=1.5)
                    assertTrue(DeepSeaTerrain.touches(area.center(),(area.center().getX()+x)>>4,(area.center().getZ()+z)>>4));
    }

    @Test public void encounterAndPersonalRewardsSurviveReload() {
        var site=generated();
        assertFalse(site.spawn(boss,area.boss().atY(63)));
        assertTrue(site.spawn(boss,site.home()));
        assertFalse(site.spawn(a,site.home()));
        assertTrue(site.allowed(boss,site.home()));
        assertFalse(site.allowed(boss,area.boss().north(area.bossRadius()+1)));
        assertFalse(site.requestReturn(a));
        assertTrue(site.requestReturn(boss));
        site=new DeepSeaCity(site.save(new CompoundTag()));
        assertEquals(DeepSeaCity.Phase.RETURNING,site.phase());
        assertFalse(site.allowed(boss,site.home()));
        assertTrue(site.reset(boss));
        assertFalse(site.ready(boss,site.home().atY(63)));
        assertTrue(site.ready(boss,site.home()));
        assertTrue(site.defeat(boss,List.of(a,b)));
        assertFalse(site.spawn(boss,site.home()));
        assertFalse(site.claim(boss,()->true));
        assertFalse(site.claim(a,()->false));
        assertTrue(site.claim(a,()->true));
        site=new DeepSeaCity(site.save(new CompoundTag()));
        assertTrue(site.won(b));
        assertFalse(site.claimed(b));
        assertTrue(site.revive());
        assertTrue(site.spawn(boss,site.home()));
        assertTrue(site.defeat(boss,List.of(a)));
        assertFalse(site.claim(a,()->true));
        assertTrue(site.claim(b,()->true));
    }
}
