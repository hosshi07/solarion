package dev.solarion;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.solarion.TownQuarter.CFG;

/** The plaza, roads and lots use the same ground datum (the air block above the floor). */
final class TownTerrain {
    private TownTerrain() {}

    static int extent() {
        return CFG.radius()+Math.max(CFG.maxCut(),CFG.maxFill());
    }

    private static boolean soil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL)
                || s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES)
                || s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.SNOW_BLOCK)
                || s.is(Blocks.CLAY) || s.is(Blocks.MUD) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE);
    }

    // Replaceability is not a provenance check: signs, crops and other fragile decorations must survive.
    private static boolean vegetation(BlockState s) {
        return s.isAir() || s.is(Blocks.WATER) || s.is(Blocks.SNOW) || s.is(Blocks.GRASS)
                || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN)
                || s.is(Blocks.DEAD_BUSH) || s.is(Blocks.VINE) || s.is(Blocks.SEAGRASS)
                || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.TALL_SEAGRASS) || s.is(Blocks.LILY_PAD)
                || s.getBlock() instanceof FlowerBlock || s.getBlock() instanceof TallFlowerBlock
                || s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT);
    }

    // Check every block that clearing, construction or backfilling can touch before the first write.
    static BlockPos obstruction(ServerLevel w,BlockPos floor) {
        if(!w.getWorldBorder().isWithinBounds(floor) || w.isOutsideBuildHeight(floor.above(23)))return floor;
        int top=Math.max(floor.getY()+23,w.getHeight(Heightmap.Types.WORLD_SURFACE,floor.getX(),floor.getZ())-1);
        var p=new BlockPos.MutableBlockPos();
        for(int y=top;y>=floor.getY()-CFG.maxFill();y--) {
            p.set(floor.getX(),y,floor.getZ());
            var s=w.getBlockState(p);
            if(s.hasBlockEntity() || s.is(BlockTags.CROPS) || s.is(Blocks.FARMLAND))return p.immutable();
            if(vegetation(s))continue;
            if(!soil(s) || y>=floor.getY()+CFG.maxCut())return p.immutable();
            if(y<floor.getY())return null;
        }
        return p.immutable();
    }

    static void grade(ServerLevel w,BlockPos feet,Block surface) {
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
        int top=w.getHeight(Heightmap.Types.WORLD_SURFACE,feet.getX(),feet.getZ());
        for(int y=top-1;y>=feet.getY();y--){
            var p=feet.atY(y);
            if(!w.isEmptyBlock(p))w.setBlock(p,Blocks.AIR.defaultBlockState(),flags);
        }
        if(!w.getBlockState(feet.below()).isSolid()){
            for(int i=2;i<=CFG.maxFill();i++){
                var p=feet.below(i);
                if(!vegetation(w.getBlockState(p)))break;
                w.setBlock(p,Blocks.DIRT.defaultBlockState(),flags);
            }
        }
        w.setBlock(feet.below(),surface.defaultBlockState(),flags);
    }

    // Plan the whole footprint while the search tickets are held. A rejected site makes no edits.
    static BlockPos prepare(ServerLevel w,BlockPos center) {
        int r=CFG.radius(), reach=extent(), size=reach*2+1;
        int[] heights=new int[size*size];
        int[] inner=new int[(r*2+1)*(r*2+1)];
        int count=0, low=w.getMinBuildHeight()+CFG.maxFill();
        var p=new BlockPos.MutableBlockPos();
        for(int x=-reach;x<=reach;x++)for(int z=-reach;z<=reach;z++){
            int gap=Math.max(Math.abs(x),Math.abs(z))-r;
            int wx=center.getX()+x,wz=center.getZ()+z;
            int y=w.getHeight(Heightmap.Types.WORLD_SURFACE,wx,wz);
            boolean leaves=false;
            int water=w.getMinBuildHeight();
            while(y>w.getMinBuildHeight()){
                p.set(wx,y-1,wz);
                var s=w.getBlockState(p);
                if(s.hasBlockEntity() || s.is(BlockTags.CROPS) || s.is(Blocks.FARMLAND))return null;
                if(siteGround(s))break;
                if(!s.getFluidState().isEmpty())water=Math.max(water,y);
                if(s.is(BlockTags.LOGS)){
                    if(!leaves)return null;
                }else if(!vegetation(s) && !wildGrowth(s))return null;
                if(s.getBlock() instanceof LeavesBlock)leaves=true;
                y--;
            }
            if(y<=w.getMinBuildHeight())return null;
            heights[(x+reach)*size+z+reach]=y;
            if(gap<=0)inner[count++]=y;
            int slope=Math.max(0,gap);
            low=Math.max(low,Math.max(water,y-CFG.maxCut())-slope);
        }
        Arrays.sort(inner);
        // Rare cave mouths need a continuous road deck, not a lower datum for the whole district.
        int median=inner[inner.length/2];
        int level=Math.max(low,median);
        if(w.isOutsideBuildHeight(center.atY(level+23)) || level-median>TradeCatalog.DATA.relief())return null;
        // A few holes can be spanned. Do not put most of the town on deep fill.
        if(level-inner[r*2]>CFG.maxFill())return null;
        for(var m:TradeCatalog.DATA.merchants()){
            int ground=heights[(m.x()+reach)*size+m.z()+reach];
            if(Math.abs(level-ground)>TradeCatalog.DATA.relief())return null;
        }
        for(int x=-reach;x<=reach;x++)for(int z=-reach;z<=reach;z++){
            int gap=Math.max(Math.abs(x),Math.abs(z))-r;
            int index=(x+reach)*size+z+reach;
            int ground=heights[index];
            int target=level;
            if(gap>0){
                target=Math.max(level-gap,Math.min(level+gap,ground));
                if(target==ground){
                    heights[index]=Integer.MIN_VALUE;
                    continue;
                }
            }
            // A thin dirt roof can hide a cellar. Check the cut down to and including the new floor.
            for(int y=ground-2;y>=target-1;y--){
                p.set(center.getX()+x,y,center.getZ()+z);
                var s=w.getBlockState(p);
                if(s.hasBlockEntity() || s.is(Blocks.FARMLAND) || s.is(BlockTags.CROPS)
                        || !siteGround(s) && !vegetation(s))return null;
            }
            heights[index]=target;
        }
        for(int x=-reach;x<=reach;x++)for(int z=-reach;z<=reach;z++){
            int target=heights[(x+reach)*size+z+reach];
            if(target!=Integer.MIN_VALUE)grade(w,center.offset(x,0,z).atY(target),Blocks.GRASS_BLOCK);
        }
        return center.atY(level);
    }

    private static boolean siteGround(BlockState s){
        return soil(s) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.DRIPSTONE_BLOCK)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.CORAL_BLOCKS);
    }

    private static boolean wildGrowth(BlockState s){
        return s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)
                || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.PUMPKIN) || s.is(Blocks.BUBBLE_COLUMN)
                || s.is(BlockTags.CORALS) || s.is(Blocks.CACTUS) || s.is(Blocks.SEA_PICKLE)
                || s.getBlock() instanceof HereticForest.AshenPlantBlock;
    }
}
