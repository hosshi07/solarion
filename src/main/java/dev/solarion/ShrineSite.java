package dev.solarion;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import static dev.solarion.ShrineRules.DATA;

/** Coordinates are feet positions, including the chest block and the hall threshold. */
public record ShrineSite(BlockPos center,BlockPos hall,BlockPos chest,List<BlockPos> shrines,
                         BlockPos boss,List<BlockPos> patrol){
    CompoundTag save(){
        var t=new CompoundTag();
        t.putLong("center",center.asLong());
        t.putLong("hall",hall.asLong());
        t.putLong("chest",chest.asLong());
        t.putLong("boss",boss.asLong());
        t.putLongArray("shrines",shrines.stream().mapToLong(BlockPos::asLong).toArray());
        t.putLongArray("patrol",patrol.stream().mapToLong(BlockPos::asLong).toArray());
        return t;
    }
    static ShrineSite read(CompoundTag t){
        return new ShrineSite(BlockPos.of(t.getLong("center")),BlockPos.of(t.getLong("hall")),BlockPos.of(t.getLong("chest")),
                Arrays.stream(t.getLongArray("shrines")).mapToObj(BlockPos::of).toList(),BlockPos.of(t.getLong("boss")),
                Arrays.stream(t.getLongArray("patrol")).mapToObj(BlockPos::of).toList());
    }
    boolean loaded(ServerLevel w){
        return w.hasChunkAt(center) && w.hasChunkAt(hall) && w.hasChunkAt(chest) && w.hasChunkAt(boss)
                && shrines.stream().allMatch(w::hasChunkAt) && patrol.stream().allMatch(w::hasChunkAt);
    }
    boolean inside(BlockPos p){
        return Math.abs(p.getX()-hall.getX())<=DATA.hallRadius() && Math.abs(p.getZ()-hall.getZ())<=DATA.hallRadius()
                && p.getY()>=Math.min(hall.getY(),chest.getY())-1 && p.getY()<Math.max(hall.getY(),chest.getY())+DATA.hallHeight();
    }

    static ShrineSite layout(List<BlockPos> targets,int y){
        var points=targets.stream().map(p->new BlockPos(p.getX(),y,p.getZ())).toList();
        return new ShrineSite(points.get(0),points.get(1).above(),points.get(2).above(),
                List.copyOf(points.subList(4,7)),points.get(3),List.copyOf(points.subList(7,points.size())));
    }
    // Include the southern approach, spirit cedars and grading, not only the hall.
    static final int HALF_WIDTH=38, NORTH=26, SOUTH=46;

    static boolean conflictsWithTown(BlockPos shrine,BlockPos town){
        if(town==null)return false;
        int margin=TownTerrain.extent()+TownQuarter.CFG.shrineBuffer();
        int dz=town.getZ()-shrine.getZ();
        return Math.abs(town.getX()-shrine.getX())<=HALF_WIDTH+margin
                && dz>=-NORTH-margin && dz<=SOUTH+margin;
    }

    static final class Search {
        private static final TicketType<ChunkPos> REGION=TicketType.create("solarion_shrine",Comparator.comparingLong(ChunkPos::toLong));
        private final List<ChunkPos> pending=new ArrayList<>();
        private long started;
        private List<BlockPos> targets;

        // One candidate at a time. Never force synchronous generation on the server thread.
        boolean advance(ServerLevel w,BlockPos spawn,int attempt){
            if(targets==null){
                var c=DATA.candidate(spawn,w.getSeed(),attempt);
                targets=new ArrayList<>();
                targets.add(c);
                Function<List<Integer>,BlockPos> offset=v->c.offset(v.get(0),0,v.get(1));
                targets.add(offset.apply(DATA.hall()));
                targets.add(offset.apply(DATA.chest()));
                targets.add(offset.apply(DATA.boss()));
                DATA.shrines().forEach(v->targets.add(offset.apply(v)));
                DATA.patrol().forEach(v->targets.add(offset.apply(v)));
                started=w.getGameTime();
                if(conflictsWithTown(c,TradeTown.get(w).center()))return true;
                if(targets.stream().anyMatch(p->!w.getWorldBorder().isWithinBounds(p)))return true;
                var min=new ChunkPos(c.offset(-HALF_WIDTH,0,-NORTH));
                var max=new ChunkPos(c.offset(HALF_WIDTH,0,SOUTH));
                if(!w.getWorldBorder().isWithinBounds(min) || !w.getWorldBorder().isWithinBounds(max))return true;
                ChunkPos.rangeClosed(min,max).forEach(pos->{
                    pending.add(pos);
                    w.getChunkSource().addRegionTicket(REGION,pos,0,pos);
                });
            }
            return w.getGameTime()-started>DATA.chunkWait() ||
                    pending.stream().allMatch(pos->w.getChunkSource().getChunkNow(pos.x,pos.z)!=null);
        }
        ShrineSite finish(ServerLevel w){
            try{
                if(pending.isEmpty() || w.getGameTime()-started>DATA.chunkWait())return null;
                // The town may have finished loading while these tickets were outstanding.
                if(conflictsWithTown(targets.get(0),TradeTown.get(w).center()))return null;
                var points=new ArrayList<BlockPos>();
                for(var target:targets){
                    var pos=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,target);
                    var ground=w.getBlockState(pos.below());
                    if(w.isOutsideBuildHeight(pos.above()) || !ground.getFluidState().isEmpty()
                            || ground.is(BlockTags.LOGS) || !ground.isFaceSturdy(w,pos.below(),Direction.UP)
                            || w.getBlockEntity(pos.below())!=null || !w.getBlockState(pos).canBeReplaced()
                            || !w.getBlockState(pos.above()).canBeReplaced()
                            || !points.isEmpty() && Math.abs(pos.getY()-points.get(0).getY())>DATA.maxRelief())return null;
                    points.add(pos);
                }
                var center=points.get(0);
                if(w.isOutsideBuildHeight(center.above(22)))return null;
                // Reject steep ridges along the entire approach, not just the mob anchors.
                for(int x=-36;x<=36;x+=4)for(int z=-24;z<=44;z+=4){
                    if(Math.abs(x)>(z< -12?14:z>6?22:36))continue;
                    var surface=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,center.offset(x,0,z));
                    if(Math.abs(surface.getY()-center.getY())>DATA.maxRelief())return null;
                }
                var site=layout(targets,center.getY());
                return site.inside(site.chest()) && !site.inside(site.boss())?site:null;
            }finally{
                for(var pos:pending)w.getChunkSource().removeRegionTicket(REGION,pos,0,pos);
                pending.clear();
                targets=null;
            }
        }
    }
}
