package dev.solarion;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;
import static dev.solarion.UnderwaterRules.DATA;

public class UnderwaterTest {
    private final DeepSeaRules.Area area=DeepSeaRules.DATA.at(new BlockPos(-280,-16,88));

    @Test public void legacyPlayersGetOnlyMissingPiecesOnce() {
        var id=UUID.randomUUID();
        var old=new CompoundTag();
        var rewards=new CompoundTag();
        rewards.putBoolean(id.toString(),true);
        old.put("rewards",rewards);
        var city=new DeepSeaCity(old);
        assertEquals(List.of("solarion:tide_helm","solarion:tide_mail","solarion:tide_leggings"),DATA.legacyArmor());
        assertFalse(city.completeLegacySet(id,()->false));
        assertTrue(city.completeLegacySet(id,()->true));
        assertFalse(new DeepSeaCity(city.save(new CompoundTag())).completeLegacySet(id,()->true));
    }

    @Test public void fullSetAndFiveLocalSources() {
        assertEquals(5,DATA.first().size());
        assertTrue(DATA.first().containsAll(List.of("solarion:tide_helm","solarion:tide_mail",
                "solarion:tide_leggings","solarion:tide_fins","solarion:tide_blade")));
        for(String mob:List.of("squid","shark","angler","jellyfish","isopod")) {
            assertTrue(DATA.sources().contains("solarion:deep_sea_"+mob));
            assertTrue(DeepSeaMobRules.DATA.population().caps().get(mob)>0);
        }
    }

    @Test public void populationKeepsApproachAndBossClear() {
        assertFalse(DeepSeaPopulation.allowed(area,area.entrance().south(5)));
        assertFalse(DeepSeaPopulation.allowed(area,area.center().north(2)));
        assertFalse(DeepSeaPopulation.allowed(area,area.boss().north(8)));
        assertFalse(DeepSeaPopulation.allowed(area,area.center().south(area.radius()+1)));
        assertTrue(DeepSeaPopulation.allowed(area,area.center().south(10)));
    }

    @Test public void dropsRequireTheSiteAndStayBelowSeaLevel() {
        var pos=area.center();
        assertFalse(DATA.nearby(null,pos,63));
        assertTrue(DATA.nearby(area,area.entrance().atY(40),63));
        assertFalse(DATA.nearby(area,pos.atY(63),63));
        assertFalse(DATA.nearby(area,pos.below(area.halfHeight()+1),63));
        assertFalse(DATA.nearby(area,pos.west(area.radius()+DATA.margin()+1),63));
    }

    @Test public void materialHasTimedBenchProductAndSwordUsesCatalog() {
        var recipe=BenchRules.DATA.match(DATA.drop(),"minecraft:glass_bottle");
        assertNotNull(recipe);
        assertEquals("solarion:tide_elixir",recipe.output());
        for (String effect:List.of("minecraft:water_breathing","minecraft:night_vision"))
            assertTrue(DATA.effects().stream().anyMatch(e->e.id().equals(effect) && e.ticks()>0));
        assertEquals(UnderwaterRules.blade().power(),UnderwaterRules.bladeDamage(),0);
        assertTrue(UnderwaterRules.blade().attackSpeed()>0);
        assertEquals(Integer.valueOf(0),UnderwaterRules.blade().mana());
    }

    @Test public void pendingRematchIsPersonalAndDoesNotConsumeFirstClaim() {
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),boss=UUID.randomUUID();
        var t=new CompoundTag();
        t.putBoolean("generated",true);
        t.put("area",area.save());
        var city=new DeepSeaCity(t);
        assertTrue(city.spawn(boss,area.boss()));
        assertTrue(city.defeat(boss,List.of(a,a,b)));
        assertFalse(city.claim(a,()->false));
        assertTrue(city.claim(b,()->true));
        var saved=city.save(new CompoundTag());
        assertTrue(saved.getCompound("rematches").isEmpty());
        saved.getCompound("rematches").putInt(a.toString(),1);
        city=new DeepSeaCity(saved);
        assertFalse(city.claimRematch(b,()->true));
        assertFalse(city.claimRematch(a,()->true));
        assertTrue(city.claim(a,()->true));
        assertFalse(city.claimRematch(a,()->false));
        assertTrue(city.claimRematch(a,()->true));
        assertFalse(city.claimRematch(a,()->true));
        assertFalse(city.claim(a,()->true));
    }
}
