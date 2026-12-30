package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import static dev.solarion.WorldLibraryLayout.Kind;
import static dev.solarion.WorldLibraryRules.DATA;

/**
 * Chunk-safe Overworld generator for the World Library (世界の図書館).
 * Writes strictly inside the supplied 16x16 chunk, never triggers cascading chunk loads,
 * and extends stepped foundation stone down to natural terrain underneath.
 */
final class WorldLibraryFeature extends Feature<NoneFeatureConfiguration> {
    WorldLibraryFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var world = ctx.level();
        var origin = ctx.origin();
        if (world.getLevel().dimension() != Level.OVERWORLD
                || world.getMaxBuildHeight() <= DATA.maxY() + 4
                || world.getMinBuildHeight() >= DATA.minVaultY() - 2) {
            return false;
        }
        int sx = origin.getX() & ~15;
        int sz = origin.getZ() & ~15;
        BlockPos center = DATA.center(sx + 8, sz + 8);
        if (!near(sx,sz,center)) return false;

        ChunkAccess chunk = world.getChunk(origin);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int baseY = DATA.baseY();
        landscape(chunk,center,false);
        approach(world.getLevel(),chunk,center,false);

        for (int x = sx; x < sx + 16; x++) {
            for (int z = sz; z < sz + 16; z++) {
                int dx = x - center.getX();
                int dz = z - center.getZ();
                if (Math.abs(dx) > DATA.halfExtent() || Math.abs(dz) > DATA.halfExtent()) continue;

                boolean inFootprint = WorldLibraryLayout.inBuildingFootprint(dx, dz);
                boolean inVault = WorldLibraryLayout.inVault(dx, dz);
                if (!inFootprint && !inVault) continue;

                int ground = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                cursor.set(x, baseY, z);

                // Stepped terrain foundation beneath building footprint so nothing floats
                int minY = Math.max(chunk.getMinBuildHeight() + 1,
                        Math.min(ground, Math.min(DATA.plinthFloorMin(), baseY + WorldLibraryLayout.MIN_Y - 1)));
                BlockState plinth = WorldLibraryBlocks.IVORY_STONE.get().defaultBlockState();
                BlockState sub = WorldLibraryBlocks.SLATE_TILE.get().defaultBlockState();
                for (int y = minY; y < baseY + WorldLibraryLayout.MIN_Y - 1; y++) {
                    cursor.setY(y);
                    BlockState cur = chunk.getBlockState(cursor);
                    if (cur.isAir() || !cur.getFluidState().isEmpty() || cur.is(BlockTags.LEAVES) || cur.is(BlockTags.LOGS)) {
                        chunk.setBlockState(cursor, y < baseY - 16 ? sub : plinth, false);
                    }
                }

                // Write the complete shell, including its basement, in this chunk only.
                for (int dy = WorldLibraryLayout.MIN_Y - 1; dy <= WorldLibraryLayout.MAX_Y; dy++) {
                    int y = baseY + dy;
                    if (y < chunk.getMinBuildHeight() || y >= chunk.getMaxBuildHeight()) continue;
                    WorldLibraryLayout.Placement pl = WorldLibraryLayout.sample(dx, dy, dz);
                    cursor.setY(y);
                    BlockState state = toBlockState(pl, dx, dy, dz);
                    chunk.setBlockState(cursor, state, false);
                }

                // Do not leave a suspended cap of terrain above the roof on high hills.
                int clearTop = Math.min(chunk.getMaxBuildHeight() - 1, ground);
                for (int y = baseY + WorldLibraryLayout.MAX_Y + 1; y <= clearTop; y++) {
                    cursor.setY(y);
                    chunk.setBlockState(cursor, Blocks.AIR.defaultBlockState(), false);
                }
            }
        }
        return true;
    }

    private static boolean near(int sx,int sz,BlockPos center) {
        int x=Math.abs(sx+8-center.getX()), z=sz+8-center.getZ();
        int limit=DATA.terrainRadius()+8;
        return x<=limit && Math.abs(z)<=limit;
    }

    private static void landscape(ChunkAccess chunk,BlockPos center,boolean finishing){
        var pos=new BlockPos.MutableBlockPos();
        int sx=chunk.getPos().getMinBlockX(), sz=chunk.getPos().getMinBlockZ();
        for(int x=sx;x<sx+16;x++)for(int z=sz;z<sz+16;z++){
            int dx=x-center.getX(),dz=z-center.getZ();
            double r=Math.hypot(dx,dz);
            if(r>DATA.terrainRadius() || WorldLibraryLayout.inBuildingFootprint(dx,dz)
                    || (dz>=48 && dz<=WorldLibraryLayout.APPROACH_END && Math.abs(dx)<=5))continue;
            int cap=DATA.terrainCeiling(dx,dz);
            int surface=chunk.getHeight(finishing?Heightmap.Types.WORLD_SURFACE:Heightmap.Types.WORLD_SURFACE_WG,x&15,z&15);
            boolean plaza=r<=DATA.clearRadius();
            boolean paving=r<=DATA.halfExtent()+4 || Math.abs(r-DATA.clearRadius()+4)<1.6;
            if(!plaza && surface<=cap)continue;
            pos.set(x,cap,z);
            for(int y=surface;y>cap;y--){
                pos.setY(y);
                var block=chunk.getBlockState(pos);
                if(!block.isAir() && !block.hasBlockEntity())chunk.setBlockState(pos,Blocks.AIR.defaultBlockState(),false);
            }
            // Keep the outer slope natural and do not bridge valleys beyond the court.
            if(!plaza){
                pos.setY(cap);
                var ground=chunk.getBlockState(pos);
                if(ground.is(BlockTags.DIRT) || ground.is(BlockTags.BASE_STONE_OVERWORLD))
                    chunk.setBlockState(pos,Blocks.GRASS_BLOCK.defaultBlockState(),false);
                else if(ground.is(BlockTags.LEAVES) || ground.is(BlockTags.LOGS))
                    chunk.setBlockState(pos,Blocks.AIR.defaultBlockState(),false);
                continue;
            }
            for(int y=cap-1;y>=Math.max(chunk.getMinBuildHeight(),Math.min(surface,DATA.plinthFloorMin()));y--){
                pos.setY(y);
                var below=chunk.getBlockState(pos);
                if(below.isSolid() && !below.is(BlockTags.LOGS) && !below.is(BlockTags.LEAVES))break;
                chunk.setBlockState(pos,Blocks.DIRT.defaultBlockState(),false);
            }
            pos.setY(cap);
            var top=Blocks.GRASS_BLOCK.defaultBlockState();
            if(paving){
                boolean border=Math.abs(r-DATA.halfExtent()-3)<.7;
                boolean light=border && (Math.abs(dx)%10==0 || Math.abs(dz)%10==0);
                top=(light?WorldLibraryBlocks.RUNE_FLOOR_LAMP:border?WorldLibraryBlocks.CARVED_CORNICE:
                        WorldLibraryBlocks.SLATE_TILE).get().defaultBlockState();
            }
            if(!chunk.getBlockState(pos).is(top.getBlock()))chunk.setBlockState(pos,top,false);
        }
    }

    // Sample one fixed terrain point, independent of chunk generation order. Never load a neighbor.
    private static void approach(ServerLevel world,ChunkAccess chunk,BlockPos center,boolean finishing) {
        int sx=chunk.getPos().getMinBlockX(), sz=chunk.getPos().getMinBlockZ();
        int end=WorldLibraryLayout.APPROACH_END;
        if(Math.abs(sx+8-center.getX())>20 || sz+15<center.getZ()+48 || sz>center.getZ()+end)return;
        var source=world.getChunkSource();
        int target=source.getGenerator().getBaseHeight(center.getX(),center.getZ()+end,
                Heightmap.Types.WORLD_SURFACE_WG,world,source.randomState())-1;
        int start=DATA.baseY()-3;
        target=Math.max(world.getSeaLevel(),target);
        var pos=new BlockPos.MutableBlockPos();
        for(int z=sz;z<sz+16;z++){
            int dz=z-center.getZ();
            if(dz<48 || dz>end)continue;
            int floor=WorldLibraryLayout.approachY(dz,start,target);
            int previous=WorldLibraryLayout.approachY(dz-1,start,target);
            int next=WorldLibraryLayout.approachY(dz+1,start,target);
            for(int x=sx;x<sx+16;x++){
                int ax=Math.abs(x-center.getX());
                if(ax>5)continue;
                int y=floor;
                int surface=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
                pos.set(x,y,z);
                if(!finishing){
                    for(int h=Math.min(surface,DATA.plinthFloorMin());h<y;h++){
                        pos.setY(h);
                        var old=chunk.getBlockState(pos);
                        if(old.isAir() || !old.getFluidState().isEmpty() || old.is(BlockTags.LOGS) || old.is(BlockTags.LEAVES))
                            chunk.setBlockState(pos,WorldLibraryBlocks.IVORY_STONE.get().defaultBlockState(),false);
                    }
                }
                var top=WorldLibraryBlocks.SLATE_TILE.get().defaultBlockState();
                if(ax>=5)top=(ax==5 && dz%5==0?WorldLibraryBlocks.RUNE_FLOOR_LAMP:WorldLibraryBlocks.IVORY_BRICK).get().defaultBlockState();
                else if(previous<floor || next<floor)top=WorldLibraryBlocks.IVORY_STAIRS.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING,previous<floor?net.minecraft.core.Direction.SOUTH:net.minecraft.core.Direction.NORTH);
                pos.setY(y);
                if(!chunk.getBlockState(pos).is(top.getBlock()))chunk.setBlockState(pos,top,false);
                for(int h=y+1;h<=surface;h++){
                    pos.setY(h);
                    if(!chunk.getBlockState(pos).isAir())chunk.setBlockState(pos,Blocks.AIR.defaultBlockState(),false);
                }
            }
        }
    }

    // Decoration from surrounding chunks can punch holes or leave vegetation inside the shell.
    // Only newly generated chunks reach this pass. Never rebuild a saved or player-edited room.
    static void finishGeneration(ServerLevel world,ChunkAccess chunk) {
        int sx=chunk.getPos().getMinBlockX(),sz=chunk.getPos().getMinBlockZ();
        var center=DATA.center(sx+8,sz+8);
        if(!near(sx,sz,center) || world.getMaxBuildHeight()<=DATA.maxY()+4
                || world.getMinBuildHeight()>=DATA.minVaultY()-2)return;
        landscape(chunk,center,true);
        approach(world,chunk,center,true);
        var pos=new BlockPos.MutableBlockPos();
        for(int x=sx;x<sx+16;x++)for(int z=sz;z<sz+16;z++){
            int dx=x-center.getX(),dz=z-center.getZ();
            if(!WorldLibraryLayout.inBuildingFootprint(dx,dz))continue;
            for(int dy=WorldLibraryLayout.MIN_Y-1;dy<=WorldLibraryLayout.MAX_Y;dy++){
                pos.set(x,DATA.baseY()+dy,z);
                var old=chunk.getBlockState(pos);
                var plan=WorldLibraryLayout.sample(dx,dy,dz);
                if(plan.kind()==Kind.AIR && old.isAir())continue;
                var expected=toBlockState(plan,dx,dy,dz);
                if(!old.is(expected.getBlock()) && !old.hasBlockEntity())chunk.setBlockState(pos,expected,false);
            }
        }
    }

    private static boolean connectsRail(int dx, int dy, int dz) {
        Kind k = WorldLibraryLayout.sample(dx, dy, dz).kind();
        return k == Kind.BRASS_RAILING || k == Kind.GILDED_PILLAR || k == Kind.IVORY_STONE
                || k == Kind.IVORY_BRICK || k == Kind.SLATE_TILE || k == Kind.CARVED_CORNICE
                || k == Kind.BOOKSHELF || k == Kind.ARCANE_BOOKSHELF;
    }

    private static BlockState toBlockState(WorldLibraryLayout.Placement pl, int dx, int dy, int dz) {
        return switch (pl.kind()) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case IVORY_STONE -> WorldLibraryBlocks.IVORY_STONE.get().defaultBlockState();
            case IVORY_BRICK -> WorldLibraryBlocks.IVORY_BRICK.get().defaultBlockState();
            case IVORY_STAIRS -> WorldLibraryBlocks.IVORY_STAIRS.get().defaultBlockState()
                    .setValue(StairBlock.FACING, pl.facing());
            case IVORY_SLAB -> WorldLibraryBlocks.IVORY_SLAB.get().defaultBlockState()
                    .setValue(SlabBlock.TYPE, pl.flag() ? SlabType.TOP : SlabType.BOTTOM);
            case SLATE_TILE -> WorldLibraryBlocks.SLATE_TILE.get().defaultBlockState();
            case GILDED_PILLAR -> WorldLibraryBlocks.GILDED_PILLAR.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, pl.axis());
            case CARVED_CORNICE -> WorldLibraryBlocks.CARVED_CORNICE.get().defaultBlockState();
            case CARPET_INDIGO -> WorldLibraryBlocks.CARPET_INDIGO.get().defaultBlockState();
            case STAINED_GLASS -> WorldLibraryBlocks.STAINED_GLASS.get().defaultBlockState();
            case DOME_GLASS -> WorldLibraryBlocks.DOME_GLASS.get().defaultBlockState();
            case BRASS_RAILING -> WorldLibraryBlocks.BRASS_RAILING.get().defaultBlockState()
                    .setValue(IronBarsBlock.NORTH, connectsRail(dx, dy, dz - 1))
                    .setValue(IronBarsBlock.SOUTH, connectsRail(dx, dy, dz + 1))
                    .setValue(IronBarsBlock.WEST, connectsRail(dx - 1, dy, dz))
                    .setValue(IronBarsBlock.EAST, connectsRail(dx + 1, dy, dz));
            case WALNUT_PLANKS -> WorldLibraryBlocks.WALNUT_PLANKS.get().defaultBlockState();
            case BOOKSHELF -> WorldLibraryBlocks.BOOKSHELF.get().defaultBlockState();
            case ARCANE_BOOKSHELF -> WorldLibraryBlocks.ARCANE_BOOKSHELF.get().defaultBlockState();
            case STAR_LANTERN -> WorldLibraryBlocks.STAR_LANTERN.get().defaultBlockState()
                    .setValue(WorldLibraryBlocks.StarLanternBlock.HANGING, pl.flag());
            case CANDELABRA -> WorldLibraryBlocks.CANDELABRA.get().defaultBlockState();
            case RUNE_FLOOR_LAMP -> WorldLibraryBlocks.RUNE_FLOOR_LAMP.get().defaultBlockState();
            case SIGIL_FLOOR -> WorldLibraryBlocks.SIGIL_FLOOR.get().defaultBlockState();
            case GRIMOIRE_LECTERN -> WorldLibraryBlocks.GRIMOIRE_LECTERN.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, pl.facing());
            case BOOK_STACK -> WorldLibraryBlocks.BOOK_STACK.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, pl.facing());
            case CELESTIAL_ORRERY -> WorldLibraryBlocks.CELESTIAL_ORRERY.get().defaultBlockState();
        };
    }
}
