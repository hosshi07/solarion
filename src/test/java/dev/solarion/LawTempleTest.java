package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class LawTempleTest {
    @Test public void pendingAndClaimedRewardsBothBlockDuplicateKills(){
        var site=new LawTemple(new CompoundTag());
        var ledger=new CompoundTag();
        assertTrue(TempleRewards.reserve(ledger,"a"));
        assertTrue(TempleRewards.reserve(ledger,"b"));
        ledger.putBoolean("a",false);
        site.trials.put("lawReward",ledger);
        site.trials.putLong("readysanctum",12000);
        var restored=new LawTemple(site.save(new CompoundTag()));
        var claims=restored.trials.getCompound("lawReward");
        assertFalse(TempleRewards.reserve(claims,"a"));
        assertFalse(TempleRewards.reserve(claims,"b"));
        assertFalse(claims.getBoolean("a"));
        assertTrue(claims.getBoolean("b"));
        assertEquals(12000,restored.trials.getLong("readysanctum"));
    }

    @Test public void firstRewardCoversTheFiveRecipesAndEachNeedsBossLoot() throws Exception {
        var required=new java.util.HashMap<String,Integer>();
        for(String id:java.util.List.of("sword_of_light","chalk_helmet","chalk_chestplate","chalk_leggings","chalk_boots")){
            var recipe=CraftJournal.BY_ID.get("solarion:"+id);
            assertNotNull(recipe);
            assertTrue(recipe.materials().keySet().stream().anyMatch(k->k.startsWith("solarion:archangel_")));
            recipe.materials().forEach((k,v)->required.merge(k.substring(9),v,Integer::sum));
        }
        try(var reader=new java.io.InputStreamReader(getClass().getResourceAsStream("/solarion-law-temple-content.json"))){
            var reward=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("firstReward");
            required.forEach((k,v)->assertEquals(k,v.intValue(),reward.get(k).getAsInt()));
        }
    }

    @Test public void beamIncludesEveryIslandButNotTheTempleFloor(){
        var cfg=TempleRules.DATA;
        var center=cfg.candidate(new BlockPos(25,65,96),0);
        assertTrue(cfg.below(center,center.getX()+.5,64,center.getZ()+.5+cfg.extent()));
        assertFalse(cfg.below(center,center.getX()+.5,center.getY(),center.getZ()+.5));
        assertFalse(cfg.below(center,center.getX()+.6+cfg.activationRadius(),64,center.getZ()+.5));
        assertTrue(cfg.retryStride()>2*cfg.extent());
    }
    @Test public void sharedSealsSurviveReloadWithoutUnlockingOtherPlayers(){
        for(int mask=0;mask<8;mask++){
            var tag=new CompoundTag();
            tag.putLong("center",new BlockPos(-24,220,16).asLong());
            tag.putLongArray("seals",new long[]{4,5,6});
            tag.putLongArray("gate",new long[]{7,8});
            tag.putInt("mask",mask);
            var saved=new LawTemple(tag).save(new CompoundTag());
            var copy=new LawTemple(saved);
            assertEquals(Integer.bitCount(mask),copy.count());
            assertEquals(mask==7,copy.open());
            assertArrayEquals(tag.getLongArray("seals"),saved.getLongArray("seals"));
            assertArrayEquals(tag.getLongArray("gate"),saved.getLongArray("gate"));
        }
        var a=new CompoundTag();
        var b=new CompoundTag();
        var wins=new CompoundTag();
        wins.putBoolean("solarion:crystal_golem",true);
        a.put("wins",wins);
        assertTrue(Navigation.templeGoal(a,new CompoundTag()));
        assertFalse(Navigation.templeGoal(b,new CompoundTag()));
        Navigation.toggle(b,PlayerSync.Route.TEMPLE);
        Navigation.toggle(b,PlayerSync.Route.TEMPLE_WARP);
        assertEquals("TEMPLE",b.getString("route"));
    }
}
