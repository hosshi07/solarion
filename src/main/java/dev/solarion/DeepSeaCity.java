package dev.solarion;

import java.util.Collection;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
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
    private boolean furnished;
    int searchStep() { return attempts+1; }
    int searchLimit() { return DATA.attempts(); }
    private BlockPos candidate;
    private long started;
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
        furnished=t.getBoolean("furnished");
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
        t.putBoolean("furnished",furnished);
        t.putInt("cursor",cursor);
        t.putInt("attempts",attempts);
        t.putString("phase",phase.name());
        if (boss!=null) t.putUUID("boss",boss);
        t.put("missingArmor",missingArmor.copy());
        t.put("rewards",rewards.copy());
        t.put("rematches",rematches.copy());
        return t;
    }

    DeepSeaRules.Area area() { return area; }
    boolean failed() { return area==null && attempts>=DATA.attempts(); }
    void retry() {
        if (failed()) { attempts=0; setDirty(); }
    }
    private static int ticketRadius() {
        return 1+Math.floorDiv(DATA.extent()+8,16);
    }
    private void tickets(ServerLevel w,boolean add) {
        // Cover both basins and the joining channel without loading the full enclosing square.
        int step=DATA.cityRadius();
        for(int x=0;x<DATA.bossOffset();x+=step) ticket(w,candidate.east(x),ticketRadius(),add);
        ticket(w,candidate.east(DATA.bossOffset()),2+(DATA.bossRadius()+1)/16,add);
    }
    private static void ticket(ServerLevel w,BlockPos p,int radius,boolean add) {
        if(add) w.getChunkSource().addRegionTicket(TicketType.PORTAL,new ChunkPos(p),radius,p);
        else w.getChunkSource().removeRegionTicket(TicketType.PORTAL,new ChunkPos(p),radius,p);
    }
    private void release(ServerLevel w) {
        if (candidate!=null) {
            tickets(w,false);
            candidate=null;
        }
    }
    void tick(ServerLevel w,boolean requested) {
        if (area!=null) {
            if (!furnished && DeepSeaBuildings.canInspect(w,area) && area.equals(DATA.at(area.center()))) {
                furnished=DeepSeaBuildings.upgrade(w,area.center());
                if (furnished) setDirty();
            }
            DeepSeaPopulation.tick(w,area);
            if (boss!=null && phase==Phase.ACTIVE && w.getEntity(boss) instanceof Mob mob
                    && mob.isAlive() && !area.arena(mob.blockPosition())) {
                mob.setTarget(null);
                mob.getNavigation().stop();
                requestReturn(boss);
            }
            return;
        }
        if (!requested || failed()) { release(w); return; }
        if (candidate!=null) {
            var check=DeepSeaTerrain.tryGenerate(w,candidate);
            if (check==DeepSeaTerrain.Check.WAIT && w.getGameTime()-started<DATA.waitTicks()) return;
            try {
                if (check==DeepSeaTerrain.Check.GENERATED) {
                    area=DATA.at(candidate);
                    furnished=true;
                    Solarion.LOGGER.info("Deep sea city at {}, trench {}",area.center(),area.entrance());
                } else attempts++;
                setDirty();
            } finally { release(w); }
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
            candidate=pos;
            started=w.getGameTime();
            tickets(w,true);
            break;
        }
        setDirty();
    }

    // Server-only encounter contract. The adapter checks allowed() before movement
    // and follows home() during RETURNING. No boss model or respawn timer is implied.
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
