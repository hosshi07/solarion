package dev.solarion;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

final class DeepSeaWaystone {
    static final UUID STOP=UUID.nameUUIDFromBytes("solarion:deep_sea".getBytes(StandardCharsets.UTF_8));

    static boolean unlocked(CompoundTag state) {
        return state.getBoolean("seaVisited") || state.getBoolean("seaWarp");
    }

    // Keep the shaft axis clear for submarines. The crystal sits against the south window.
    static BlockPos position(DeepSeaRules.Area area) {
        return area.entrance().above(area.halfHeight()+3).south(DeepSeaRules.DATA.shaftLength()-3);
    }

    static boolean place(ServerLevel w,BlockPos crystal,boolean load) {
        var center=crystal.north();
        var min=center.offset(-2,-1,-2);
        var max=center.offset(2,3,2);
        if(!w.getWorldBorder().isWithinBounds(min) || !w.getWorldBorder().isWithinBounds(max)
                || w.isOutsideBuildHeight(min) || w.isOutsideBuildHeight(max)
                || !load && !w.hasChunksAt(min,max))return false;
        // Upgrade existing cities only in open water, preserving player builds.
        for(var pos:BlockPos.betweenClosed(min,max)){
            var state=w.getBlockState(pos);
            if(!state.is(Blocks.WATER) || !state.getFluidState().isSource())return false;
        }
        if(!w.getEntities(null,new AABB(min,max.offset(1,1,1))).isEmpty())return false;
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            boolean edge=Math.abs(x)==2 || Math.abs(z)==2;
            var base=center.offset(x,0,z);
            // Open only underneath, so water cannot flow into the air pocket.
            if(edge || z!=-1)w.setBlock(base.below(),(edge?DeepSeaBlocks.VIOLET_BRICK:DeepSeaBlocks.MOSAIC_TILE).get().defaultBlockState(),flags);
            w.setBlock(base.above(3),(edge?DeepSeaBlocks.GILDED_CORNICE:
                    x==0 && z==0?DeepSeaBlocks.CANAL_MARKER:DeepSeaBlocks.STAINED_GLASS).get().defaultBlockState(),flags);
            if(edge){
                Block wall=Math.abs(x)==2 && Math.abs(z)==2 ? DeepSeaBlocks.PILLAR.get()
                        : z==2 ? DeepSeaBlocks.STAINED_GLASS.get() : Blocks.GLASS;
                for(int y=0;y<=2;y++)w.setBlock(base.above(y),wall.defaultBlockState(),flags);
            }
        }
        for(var pos:BlockPos.betweenClosed(center.offset(-1,0,-1),center.offset(1,2,1)))
            w.setBlock(pos,Blocks.AIR.defaultBlockState(),flags);
        return w.setBlock(crystal,Meadow.WARP.get().defaultBlockState(),flags);
    }
}
