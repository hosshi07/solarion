package dev.solarion;

import java.util.Collection;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import static dev.solarion.DeepSeaRules.DATA;

/** One overworld site. The whale AI connects through the encounter methods below. */
final class DeepSeaCity extends SavedData {
    enum Phase { DORMANT, ACTIVE, RETURNING, RESETTING, DEFEATED, REVIVING }
    private DeepSeaRules.Area area;
    private int cursor, attempts;
    private BlockPos waystone;
    private boolean furnished;
    int searchStep() { return attempts+1; }
    int searchLimit() { return DATA.attempts(); }
    private DeepSeaGeneration generation;
    private boolean online;
    private Phase phase;
    private UUID boss;
    private final CompoundTag rewards, rematches, missingArmor;

    static DeepSeaCity get(ServerLevel world) {
        if (world.dimension()!=Level.OVERWORLD) throw new IllegalArgumentException("Overworld only");
        return world.getDataStorage().computeIfAbsent(DeepSeaCity::new,
                ()->new DeepSeaCity(new CompoundTag()),"solarion_deep_sea");
    }

    DeepSeaCity(CompoundTag t) {
        if (t.getBoolean("generated") && t.contains("area")) area=DeepSeaRules.Area.load(t.getCompound("area"));
        if(area!=null && t.contains("waystone"))waystone=BlockPos.of(t.getLong("waystone"));
        furnished=t.getBoolean("furnished");
        if(area==null && t.contains("work")) generation=DeepSeaGeneration.load(t.getCompound("work"));
        cursor=t.getInt("cursor");
        attempts=t.getInt("attempts");
        phase=t.contains("phase") ? Phase.valueOf(t.getString("phase")) : Phase.DORMANT;
        if (t.hasUUID("boss")) boss=t.getUUID("boss");
        rewards=t.getCompound("rewards").copy();
        missingArmor=t.getCompound("missingArmor").copy();
        if(!t.contains("missingArmor")) {
            for(String id:rewards.getAllKeys()) if(rewards.getBoolean(id)) missingArmor.putBoolean(id,true);
        }
        rematches=t.getCompound("rematches").copy();
    }
    @Override public CompoundTag save(CompoundTag t) {
        t.putBoolean("generated",area!=null);
        if (area!=null) t.put("area",area.save());
        if(waystone!=null)t.putLong("waystone",waystone.asLong());
        t.putBoolean("furnished",furnished);
        if(generation!=null) t.put("work",generation.save());
        t.putInt("cursor",cursor);
        t.putInt("attempts",attempts);
        t.putString("phase",phase.name());
        if (boss!=null) t.putUUID("boss",boss);
        t.put("missingArmor",missingArmor.copy());
        t.put("rewards",rewards.copy());
        t.put("rematches",rematches.copy());
        return t;
    }

    BlockPos waystone() {
        return area==null?null:waystone!=null?waystone:DeepSeaWaystone.position(area);
    }

    boolean ensureWaystone(ServerLevel w,boolean load) {
        if(waystone!=null)return true;
        var pos=waystone();
        if(pos==null || !DeepSeaWaystone.place(w,pos,load))return false;
        waystone=pos;
        setDirty();
        return true;
    }

    DeepSeaRules.Area area() { return area; }
    BlockPos destination() {
        if(area!=null) return area.entrance();
        return generation==null?null:generation.entrance();
    }
    boolean failed() { return area==null && attempts>=DATA.attempts(); }
    void retry() {
        if (failed()) { attempts=0; setDirty(); }
    }
    void tick(ServerLevel w,boolean playersOnline) {
        if (area!=null) {
            if (!furnished && DeepSeaBuildings.canInspect(w,area) && area.equals(DATA.at(area.center()))) {
                furnished=DeepSeaBuildings.upgrade(w,area.center());
                if (furnished) setDirty();
            }
            if(waystone==null && w.getGameTime()%DeepSeaMobRules.DATA.population().interval()==0)
                ensureWaystone(w,false);
            DeepSeaPopulation.tick(w,area);
            if(phase==Phase.DORMANT || phase==Phase.REVIVING)trySpawnWhale(w);
            if(boss!=null && phase==Phase.RETURNING && w.getEntity(boss) instanceof DeepSeaWhaleEntity whale
                    && whale.isAlive() && !whale.isReturning() && area.arena(whale.blockPosition())){
                reset(boss);
                ready(boss,whale.blockPosition());
            }
            if (boss!=null && phase==Phase.ACTIVE && w.getEntity(boss) instanceof Mob mob
                    && mob.isAlive() && !area.arena(mob.blockPosition())) {
                mob.setTarget(null);
                mob.getNavigation().stop();
                if(requestReturn(boss) && mob instanceof DeepSeaWhaleEntity whale)whale.setReturning(true);
            }
            return;
        }
        if(!playersOnline) {
            if(generation!=null) generation.pause(w);
            online=false;
            return;
        }
        // One bounded search per session. Explicit retry still works after exhaustion.
        if(!online) { online=true; retry(); }
        if(failed()) return;
        if(generation!=null) {
            var result=generation.step(w);
            if(result==DeepSeaGeneration.Result.COMPLETE || result==DeepSeaGeneration.Result.UNSAFE) {
                generation.pause(w);
                if(result==DeepSeaGeneration.Result.COMPLETE) {
                    area=DATA.at(generation.center);
                    ensureWaystone(w,false);
                    furnished=true;
                    Solarion.LOGGER.info("Deep sea city at {}, trench {}",area.center(),area.entrance());
                } else attempts++;
                generation=null;
            }
            if(result!=DeepSeaGeneration.Result.WAIT) setDirty();
            return;
        }
        var spawn=w.getSharedSpawnPos();
        for (int i=0;i<DATA.samplesPerTick();i++) {
            var offset=MeadowSearch.offset(cursor++).multiply(DATA.stride());
            int distance=Math.max(Math.abs(offset.getX()),Math.abs(offset.getZ()));
            if (distance>DATA.searchMax()) {
                cursor=0;
                attempts=DATA.attempts();
                break;
            }
            if (distance<DATA.searchMin()) continue;
            var pos=new ChunkPos(spawn.offset(offset)).getMiddleBlockPosition(DATA.centerY());
            if (!DeepSeaTerrain.ocean(w,pos) || DeepSeaTerrain.occupied(w,pos)) continue;
            generation=new DeepSeaGeneration(pos);
            break;
        }
        setDirty();
    }

    // Preserve undersized legacy arenas. Only a dormant or explicitly revived site can spawn a boss.
    private void trySpawnWhale(ServerLevel w) {
        var cfg=DeepSeaWhaleRules.DATA;
        if(w.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL
                || area.bossRadius()<cfg.defaultArenaRadius() || area.halfHeight()<cfg.defaultHalfHeight()
                || w.players().stream().noneMatch(p->p.isAlive() && !p.isSpectator() && area.arena(p.blockPosition())))return;
        var home=area.boss();
        if(!w.hasChunkAt(home) || !w.getFluidState(home).is(net.minecraft.tags.FluidTags.WATER))return;
        var whale=DeepSeaEntities.DEEP_SEA_WHALE.get().create(w);
        if(whale==null)return;
        whale.setArenaHome(home,area.bossRadius(),cfg.defaultHalfHeight());
        whale.moveTo(home.getX()+0.5,home.getY(),home.getZ()+0.5,90,0);
        if(!w.noCollision(whale) || !w.addFreshEntity(whale))return;
        if(!spawn(whale.getUUID(),home))whale.discard();
    }

    Phase phase() { return phase; }
    UUID boss() { return boss; }
    BlockPos home() { return area==null?null:area.boss(); }
    boolean allowed(UUID id,BlockPos destination) {
        return area!=null && id!=null && id.equals(boss) && phase==Phase.ACTIVE && area.arena(destination);
    }
    boolean spawn(UUID id,BlockPos at) {
        if (area==null || id==null || !area.arena(at) || (phase!=Phase.DORMANT && phase!=Phase.REVIVING)) return false;
        boss=id;
        phase=Phase.ACTIVE;
        setDirty();
        return true;
    }
    boolean requestReturn(UUID id) {
        if (phase!=Phase.ACTIVE || !id.equals(boss)) return false;
        phase=Phase.RETURNING;
        setDirty();
        return true;
    }
    boolean reset(UUID id) {
        if ((phase!=Phase.RETURNING && phase!=Phase.ACTIVE) || !id.equals(boss)) return false;
        phase=Phase.RESETTING;
        setDirty();
        return true;
    }
    boolean ready(UUID id,BlockPos at) {
        if (phase!=Phase.RESETTING || !id.equals(boss) || !area.arena(at)) return false;
        phase=Phase.ACTIVE;
        setDirty();
        return true;
    }
    void abandon(UUID id) {
        if(!id.equals(boss))return;
        boss=null;
        phase=Phase.DORMANT;
        setDirty();
    }
    boolean defeat(UUID id,Collection<UUID> participants) {
        if (phase!=Phase.ACTIVE || !id.equals(boss)) return false;
        for (UUID player:java.util.Set.copyOf(participants)) {
            String key=player.toString();
            if (!won(player)) rewards.putBoolean(key,false);
            else if (!UnderwaterRules.DATA.rematch().isEmpty()) rematches.putInt(key,rematches.getInt(key)+1);
        }
        phase=Phase.DEFEATED;
        boss=null;
        setDirty();
        return true;
    }
    boolean revive() {
        if (phase!=Phase.DEFEATED) return false;
        phase=Phase.REVIVING;
        setDirty();
        return true;
    }
    boolean won(UUID player) { return rewards.contains(player.toString()); }
    boolean claimed(UUID player) { return rewards.getBoolean(player.toString()); }
    boolean completeLegacySet(UUID player,java.util.function.BooleanSupplier deliver) {
        String key=player.toString();
        if(!missingArmor.getBoolean(key) || !deliver.getAsBoolean()) return false;
        missingArmor.remove(key);
        setDirty();
        return true;
    }
    boolean claimRematch(UUID player,java.util.function.BooleanSupplier deliver) {
        String key=player.toString();
        int pending=rematches.getInt(key);
        if (!claimed(player) || pending<=0 || !deliver.getAsBoolean()) return false;
        if (pending==1) rematches.remove(key);
        else rematches.putInt(key,pending-1);
        setDirty();
        return true;
    }
    boolean claim(UUID player,java.util.function.BooleanSupplier deliver) {
        if (!won(player) || claimed(player)) return false;
        rewards.putBoolean(player.toString(),true);
        boolean delivered=false;
        try {
            delivered=deliver.getAsBoolean();
            if (delivered) setDirty();
            return delivered;
        } finally {
            if (!delivered) rewards.putBoolean(player.toString(),false);
        }
    }
}
