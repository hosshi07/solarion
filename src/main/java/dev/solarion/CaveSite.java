package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.state.BlockState;
import static dev.solarion.AtlasRules.DATA;

/** One destination per overworld. Check one loaded chunk at a time, never a synchronous locate loop. */
final class CaveSite extends SavedData {
    private BlockPos entrance;
    private int attempt,round;
    private BlockPos candidate;
    private long started;
    private boolean requested;

    static CaveSite get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(CaveSite::new,()->new CaveSite(new CompoundTag()),"solarion_cave");
    }
    CaveSite(CompoundTag tag) {
        if (tag.contains("entrance")) entrance=BlockPos.of(tag.getLong("entrance"));
        attempt=tag.getInt("attempt");
        round=tag.getInt("round");
    }
    @Override public CompoundTag save(CompoundTag out) {
        if (entrance!=null) out.putLong("entrance",entrance.asLong());
        out.putInt("attempt",attempt);
        out.putInt("round",round);
        return out;
    }
    BlockPos entrance() { return entrance; }
    boolean failed() { return entrance==null && attempt>=DATA.attempts(); }
    void request(boolean retry) {
        if (retry && failed()) { attempt=0; round++; setDirty(); }
        requested=true;
    }
    void tick(ServerLevel w) {
        if (!requested || entrance!=null || failed()) return;
        var chunks=w.getChunkSource();
        if (candidate==null) {
            var spawn=w.getSharedSpawnPos();
            double angle=(w.getSeed()&65535)*.001+attempt*2.399963+round*1.73;
            double radius=DATA.searchMin()+(DATA.searchMax()-DATA.searchMin())*(attempt+.5)/DATA.attempts();
            int x=spawn.getX()+(int)(Math.cos(angle)*radius);
            int z=spawn.getZ()+(int)(Math.sin(angle)*radius);
            candidate=new BlockPos((x&~15)+8,0,(z&~15)+8);
            if (w.getWorldBorder().getDistanceToBorder(candidate.getX(),candidate.getZ())<8) { candidate=null; attempt++; setDirty(); return; }
            started=w.getGameTime();
            chunks.addRegionTicket(TicketType.PORTAL,new ChunkPos(candidate),2,candidate);
            return;
        }
        var pos=new ChunkPos(candidate);
        var chunk=chunks.getChunkNow(pos.x,pos.z);
        if (chunk==null && w.getGameTime()-started<DATA.chunkWait()) return;
        if (chunk!=null && chunk.getInhabitedTime()==0 && chunk.getAllReferences().values().stream().allMatch(java.util.Set::isEmpty)
                && chunk.getBlockEntities().isEmpty()) {
            outer: for (int dx:new int[]{0,-3,3}) for (int dz:new int[]{0,-3,3}) {
                var base=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,candidate.offset(dx,0,dz));
                while (base.getY()>w.getMinBuildHeight() && w.getBlockState(base.below()).is(BlockTags.LOGS)) base=base.below();
                if (suitable(w,base)) {
                    build(w,base);
                    entrance=base;
                    break outer;
                }
            }
        }
        chunks.removeRegionTicket(TicketType.PORTAL,pos,2,candidate);
        candidate=null;
        attempt++;
        setDirty();
    }

    private static boolean natural(BlockState s) {
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK)
                || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.CLAY) || s.is(Blocks.GRAVEL) || s.is(Blocks.SAND) || s.is(Blocks.SANDSTONE)
                || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.PODZOL);
    }

    private static boolean suitable(ServerLevel w,BlockPos b) {
        if (b.getY()-6<=w.getMinBuildHeight() || b.getY()+10>=w.getMaxBuildHeight()) return false;
        for (var p:BlockPos.betweenClosed(b.offset(-4,-6,-5),b.offset(4,10,4))) {
            var s=w.getBlockState(p);
            int y=p.getY()-b.getY();
            if (!s.getFluidState().isEmpty() || s.hasBlockEntity()) return false;
            if (natural(s)) {
                if (y>3) return false;
            } else if (y < -4 || !(s.isAir() || s.is(BlockTags.LEAVES)
                    || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.DEAD_BUSH)
                    || s.is(BlockTags.LOGS) && y>=0 && !w.getBlockState(p.above(10-y)).is(BlockTags.LOGS)
                    || s.is(Blocks.GRASS) || s.is(Blocks.TALL_GRASS)
                    || s.is(Blocks.SNOW) || s.is(BlockTags.FLOWERS))) return false;
        }
        return true;
    }

    private static void build(ServerLevel w,BlockPos b) {
        for (int x=-4;x<=4;x++) for (int z=-5;z<=4;z++) {
            if (Math.abs(x)==4 && Math.abs(z)>=4) continue;
            int down=Math.abs(x)<=1 && z<=0 ? Math.min(4,1-z) : 0;
            for (int y=Math.min(-4,-2-down);y<=3;y++) {
                var block=y>=-down ? Blocks.AIR : y==-1-down ?
                        ((x+z)%3==0?Blocks.MOSSY_STONE_BRICKS:Blocks.STONE_BRICKS) : Blocks.STONE;
                w.setBlock(b.offset(x,y,z),block.defaultBlockState(),2);
            }
            for (int y=4;y<=10;y++) {
                var above=b.offset(x,y,z);
                if (w.getBlockState(above).is(BlockTags.LOGS) || w.getBlockState(above).is(BlockTags.LEAVES))
                    w.setBlock(above,Blocks.AIR.defaultBlockState(),3);
            }
            if (Math.abs(x)<=1 && z<=0 && z>=-3)
                w.setBlock(b.offset(x,-down,z),Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.StairBlock.FACING,net.minecraft.core.Direction.SOUTH),2);
        }
        for (int side:new int[]{-1,1}) {
            for (int z=-5;z<=0;z++) {
                int height=z==0?7:Math.max(1,5+z);
                for (int i=0;i<height;i++) w.setBlock(b.offset(2*side,i,z),
                        (i==height-2?Blocks.SEA_LANTERN:i==0?Blocks.CHISELED_STONE_BRICKS:Blocks.DEEPSLATE_BRICKS).defaultBlockState(),2);
            }
            w.setBlock(b.offset(3*side,0,0),Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),2);
            w.setBlock(b.offset(3*side,1,0),Blocks.AMETHYST_CLUSTER.defaultBlockState(),2);
            w.setBlock(b.offset(side,-4,-5),Blocks.SEA_LANTERN.defaultBlockState(),2);
        }
        for (int x=-1;x<=1;x++) w.setBlock(b.offset(x,7-Math.abs(x),0),Blocks.AMETHYST_BLOCK.defaultBlockState(),2);
        w.setBlock(b.above(8),Blocks.SEA_LANTERN.defaultBlockState(),2);
        w.setBlock(b.above(9),Blocks.AMETHYST_CLUSTER.defaultBlockState(),2);
        w.setBlock(b.offset(0,0,2),Meadow.WARP.get().defaultBlockState(),3);
    }

    static BlockPos crystal(BlockPos entrance) { return entrance.offset(0,0,2); }
}
