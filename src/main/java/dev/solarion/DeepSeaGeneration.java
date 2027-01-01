package dev.solarion;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import static dev.solarion.DeepSeaRules.DATA;

/** A single resumable overworld job. World access stays on the server thread. */
final class DeepSeaGeneration {
    enum Result { WAIT, PROGRESS, UNSAFE, COMPLETE }
    private static final TicketType<BlockPos> REGION=TicketType.create("solarion_deep_sea",BlockPos::compareTo);
    private static final int WIDTH=2*DATA.extent()+1;
    static final int COLUMNS=(DATA.extent()+DeepSeaTerrain.east()+1)*WIDTH;
    final BlockPos center;
    private final Map<BlockPos,BlockState> buildings=new HashMap<>();
    private int template, checked, built;
    private boolean reserved, tickets, loaded, missingTemplate;
    private long started;

    DeepSeaGeneration(BlockPos center) { this.center=center; }

    static DeepSeaGeneration load(CompoundTag tag) {
        var job=new DeepSeaGeneration(BlockPos.of(tag.getLong("center")));
        job.reserved=tag.getBoolean("reserved");
        job.built=job.reserved?Math.max(0,Math.min(COLUMNS,tag.getInt("built"))):0;
        return job;
    }

    CompoundTag save() {
        var tag=new CompoundTag();
        tag.putLong("center",center.asLong());
        tag.putBoolean("reserved",reserved);
        tag.putInt("built",built);
        return tag;
    }

    BlockPos entrance() { return reserved?center.west(DATA.entranceOffset()):null; }

    private void ticket(ServerLevel w,BlockPos p,int radius,boolean add) {
        if(add) w.getChunkSource().addRegionTicket(REGION,new ChunkPos(p),radius,p);
        else w.getChunkSource().removeRegionTicket(REGION,new ChunkPos(p),radius,p);
    }

    private void pin(ServerLevel w,boolean add) {
        // Pin the two basins separately and only a narrow strip for the connecting passage.
        ticket(w,center,1+(DATA.extent()+8)/16,add);
        ticket(w,center.east(DATA.bossOffset()),2+(DATA.bossRadius()+1)/16,add);
        int radius=1+(DATA.passageRadius()+9)/16;
        for(int x=DATA.cityRadius();x<=DATA.bossOffset()-DATA.bossRadius();x+=16)
            ticket(w,center.east(x),radius,add);
        tickets=add;
    }

    void pause(ServerLevel w) {
        if(tickets) pin(w,false);
        loaded=false;
        checked=0;
    }

    Result step(ServerLevel w) {
        if(missingTemplate) return Result.WAIT;
        if(!tickets) {
            if(!reserved && !DeepSeaTerrain.ocean(w,center)) return Result.UNSAFE;
            started=w.getGameTime();
            pin(w,true);
            return Result.WAIT;
        }
        if(!loaded) {
            var status=DeepSeaTerrain.chunks(w,center,reserved);
            if(status==DeepSeaTerrain.Check.UNSAFE) return Result.UNSAFE;
            if(status==DeepSeaTerrain.Check.WAIT) {
                if(w.getGameTime()-started<DATA.waitTicks()) return Result.WAIT;
                // A committed build must never move to a second site on a slow reload.
                if(!reserved) return Result.UNSAFE;
                pause(w);
                return Result.WAIT;
            }
            loaded=true;
        }
        if(!reserved && checked<COLUMNS) return columns(w,false);
        if(template<DeepSeaArchitecture.CITY.size()) {
            var placement=DeepSeaArchitecture.CITY.get(template);
            if(!DeepSeaBuildings.append(w,center,placement,buildings)) {
                if(!reserved) return Result.UNSAFE;
                // Keep the committed checkpoint for a restart with repaired resources.
                missingTemplate=true;
                pause(w);
                return Result.WAIT;
            }
            template++;
            return Result.WAIT;
        }
        if(!reserved) {
            if(DeepSeaTerrain.occupied(w,center)) return Result.UNSAFE;
            reserved=true;
            Solarion.LOGGER.info("Reserved deep sea entrance at {}",entrance());
            return Result.PROGRESS;
        }
        return columns(w,true);
    }

    private Result columns(ServerLevel w,boolean write) {
        long deadline=System.nanoTime()+DATA.budgetMicros()*1000L;
        int count=write?DATA.buildColumns():DATA.checkColumns();
        int index=write?built:checked;
        // Excavate east to west, so the entrance opens near the end of the build.
        do {
            int x=DeepSeaTerrain.east()-index/WIDTH,z=index%WIDTH-DATA.extent();
            if(DeepSeaTerrain.shell(x,z) || DeepSeaTerrain.shaft(x,z,1)<=1.5) {
                if(write) DeepSeaTerrain.buildColumn(w,center,x,z,buildings);
                else if(!DeepSeaTerrain.safeColumn(w,center,x,z)) return Result.UNSAFE;
                count--;
            }
            index++;
        } while(index<COLUMNS && count>0 && System.nanoTime()<deadline);
        if(!write) {
            checked=index;
            return Result.WAIT;
        }
        built=index;
        return built==COLUMNS?Result.COMPLETE:Result.PROGRESS;
    }
}
