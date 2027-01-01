package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.solarion.DeepSeaRules.DATA;

/** Server-thread terrain pass. Never load chunks or change blocks during the preflight. */
final class DeepSeaTerrain {
    private DeepSeaTerrain() {}

    static boolean ocean(ServerLevel w,BlockPos center) {
        var source=w.getChunkSource();
        var biomes=source.getGenerator().getBiomeSource();
        int r=DATA.extent();
        if (w.getWorldBorder().getDistanceToBorder(center.getX()+DATA.bossOffset(),center.getZ())<=DATA.bossRadius()+2
                || w.getWorldBorder().getDistanceToBorder(center.getX(),center.getZ())<=r
                || center.getY()-DATA.halfHeight()-1<w.getMinBuildHeight()
                || center.getY()+DATA.halfHeight()+1>=w.getSeaLevel()-DATA.minDepth()) return false;
        // Only the shaft opens to the sea. The buried wings may cross an ocean biome boundary.
        for (int x:new int[]{-DATA.entranceOffset(),0}) {
            var b=biomes.getNoiseBiome(QuartPos.fromBlock(center.getX()+x),QuartPos.fromBlock(w.getSeaLevel()),
                    QuartPos.fromBlock(center.getZ()),source.randomState().sampler());
            if (!(b.is(Biomes.DEEP_OCEAN) || b.is(Biomes.DEEP_COLD_OCEAN) || b.is(Biomes.DEEP_LUKEWARM_OCEAN))) return false;
        }
        return true;
    }

    static int east() { return DATA.bossOffset()+DATA.bossRadius()+2; }

    static boolean touches(BlockPos center,int cx,int cz) {
        int x=cx*16-center.getX(), z=cz*16-center.getZ();
        int dz=Math.max(0,Math.max(z,-z-15));
        int bx=x-DATA.bossOffset();
        return Math.hypot(Math.max(0,Math.max(x,-x-15)),dz)<=DATA.extent()
                || Math.hypot(Math.max(0,Math.max(bx,-bx-15)),dz)<=DATA.bossRadius()+2
                || x<=DATA.bossOffset() && x+15>=0 && dz<=DATA.passageRadius()+1;
    }

    // Skip inhabited chunks without asking the server to generate missing neighbours.
    static boolean occupied(ServerLevel w,BlockPos center) {
        int r=DATA.extent();
        var min=new ChunkPos(center.offset(-r,0,-r));
        var max=new ChunkPos(center.offset(east(),0,r));
        for(int x=min.x;x<=max.x;x++) for(int z=min.z;z<=max.z;z++) {
            if(!touches(center,x,z)) continue;
            var c=w.getChunkSource().getChunkNow(x,z);
            if (c!=null && c.getInhabitedTime()!=0) return true;
        }
        return false;
    }

    enum Check { WAIT, UNSAFE, READY }
    static Check chunks(ServerLevel w,BlockPos center,boolean reserved) {
        int r=DATA.extent();
        boolean waiting=false;
        var min=new ChunkPos(center.offset(-r,0,-r));
        var max=new ChunkPos(center.offset(east(),0,r));
        for(int x=min.x;x<=max.x;x++) for(int z=min.z;z<=max.z;z++) {
            if(!touches(center,x,z)) continue;
            var c=w.getChunkSource().getChunkNow(x,z);
            if (c==null) { waiting=true; continue; }
            if(reserved) continue;
            if (c.getInhabitedTime()!=0) return Check.UNSAFE;
            // A shipwreck above the sealed roof does not intersect the excavation.
            for(var start:c.getAllStarts().values()) if(start.isValid()) {
                var box=start.getBoundingBox();
                if(box.maxY()>=center.getY()-DATA.halfHeight()-1 && box.minY()<=center.getY()+DATA.halfHeight()+1)
                    return Check.UNSAFE;
            }
        }
        return waiting?Check.WAIT:Check.READY;
    }

    static boolean safeColumn(ServerLevel w,BlockPos center,int x,int z) {
        int sea=w.getSeaLevel();
        boolean trench=shaft(x,z,1)<=1.5;
        int wx=center.getX()+x,wz=center.getZ()+z;
        var pos=new BlockPos.MutableBlockPos();
        if (trench && (w.getHeight(Heightmap.Types.WORLD_SURFACE,wx,wz)!=sea
                || w.getHeight(Heightmap.Types.OCEAN_FLOOR,wx,wz)>sea-DATA.minDepth()
                || !w.getFluidState(pos.set(wx,sea-1,wz)).is(net.minecraft.tags.FluidTags.WATER))) return false;
        int top=trench?sea:center.getY()+DATA.halfHeight()+2;
        for(int y=center.getY()-DATA.halfHeight()-1;y<top;y++)
            if (!natural(w.getBlockState(pos.set(wx,y,wz)))) return false;
        return true;
    }

    static boolean natural(BlockState s) {
        if (s.hasBlockEntity()) return false;
        return s.is(Blocks.LAVA) || s.is(Blocks.RAW_COPPER_BLOCK) || s.is(Blocks.RAW_IRON_BLOCK) || s.isAir() || s.is(Blocks.WATER) || s.is(Blocks.BUBBLE_COLUMN) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)
                || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS) || s.is(Blocks.GLOW_LICHEN)
                || s.is(Blocks.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.DIRT)
                || s.is(Blocks.SANDSTONE) || s.is(Blocks.STONE) || s.is(Blocks.ANDESITE)
                || s.is(Blocks.DIORITE) || s.is(Blocks.GRANITE) || s.is(Blocks.DEEPSLATE)
                // Vanilla geodes intersect the enlarged underground chamber.
                || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST)
                || s.is(Blocks.SMALL_AMETHYST_BUD) || s.is(Blocks.MEDIUM_AMETHYST_BUD)
                || s.is(Blocks.LARGE_AMETHYST_BUD) || s.is(Blocks.AMETHYST_CLUSTER)
                || s.is(Blocks.TUFF) || s.is(Blocks.CALCITE) || s.is(Blocks.MAGMA_BLOCK)
                || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.POINTED_DRIPSTONE)
                || s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES)
                || s.is(BlockTags.GOLD_ORES) || s.is(BlockTags.REDSTONE_ORES) || s.is(BlockTags.LAPIS_ORES)
                || s.is(BlockTags.DIAMOND_ORES) || s.is(BlockTags.EMERALD_ORES);
    }

    // Widen towards the sea floor. The inner shaft never narrows below its configured cross-section.
    static double shaft(int x,int z,double fraction) {
        double dx=(x+DATA.entranceOffset())/(DATA.shaftWidth()+DATA.flare()*fraction*fraction);
        double dz=z/(DATA.shaftLength()+DATA.flare()*fraction*fraction);
        return dx*dx+dz*dz;
    }

    static boolean shell(int x,int z) {
        return Math.hypot(x,z)<=DATA.cityRadius()+1
                || Math.hypot(x-DATA.bossOffset(),z)<=DATA.bossRadius()+2
                || x>=0 && x<=DATA.bossOffset() && Math.abs(z)<=DATA.passageRadius()+1;
    }

    static int floor(int x,int z) {
        double waves=.42*Math.sin(.116*x+.073*z)+.34*Math.cos(.157*z-.061*x)
                +.17*Math.sin(.32*x-.23*z)+.07*Math.cos(.81*z+.7*x);
        double base=-DATA.floorDepth()+waves*DATA.relief();
        double weight=0, sum=0;
        for(var p:DeepSeaArchitecture.CITY) {
            int dx=Math.max(0,Math.max(p.x()-x,x-p.maxX()));
            int dz=Math.max(0,Math.max(p.z()-z,z-p.maxZ()));
            if(dx==0 && dz==0) return p.floorSupportY();
            double d=Math.hypot(dx,dz);
            if(d>=DATA.terraceBlend()) continue;
            double k=DATA.terraceBlend()/d-1;
            sum+=k*k*p.floorSupportY();
            weight+=k*k;
        }
        return (int)Math.round((base+sum)/(1+weight));
    }

    private static BlockState rock(int x,int y,int z,boolean surface) {
        double band=Math.sin(x*.23+y*.44)+Math.cos(z*.26-y*.32)+Math.sin((x+z)*.12);
        if(surface && band>1.75) return Blocks.CALCITE.defaultBlockState();
        if(band>1) return Blocks.TUFF.defaultBlockState();
        if(band<-.85) return Blocks.SMOOTH_BASALT.defaultBlockState();
        return Blocks.DEEPSLATE.defaultBlockState();
    }

    static void buildColumn(ServerLevel w,BlockPos center,int x,int z,java.util.Map<BlockPos,BlockState> buildings) {
        int h=DATA.halfHeight(), top=w.getSeaLevel()-center.getY()-1;
        var pos=new BlockPos.MutableBlockPos();
        var water=Blocks.WATER.defaultBlockState();
        var light=DeepSeaBlocks.CANAL_MARKER.get().defaultBlockState();
        var trim=DeepSeaBlocks.GILDED_CORNICE.get().defaultBlockState();
        boolean trench=shaft(x,z,1)<=1.5;
        double d=Math.hypot(x,z), b=Math.hypot(x-DATA.bossOffset(),z);
        boolean city=d<=DATA.cityRadius(), arena=b<=DATA.bossRadius();
        boolean passage=x>=0 && x<=DATA.bossOffset() && Math.abs(z)<=DATA.passageRadius();
        int arch=passage?(int)Math.sqrt(DATA.passageRadius()*DATA.passageRadius()-z*z):-1;
        int floor=city?floor(x,z):-arch-1;
        int roof=city?h-(int)Math.round(3+2*Math.sin(x*.13)+Math.cos(z*.17)):arch;
        if(city && passage && d>DATA.cityRadius()-DATA.terraceBlend()) {
            double f=(DATA.cityRadius()-d)/DATA.terraceBlend();
            floor=(int)Math.round(f*floor-(1-f)*(arch+1));
            roof=(int)Math.round(f*roof+(1-f)*arch);
        }
        if(arena) {
            floor=-h-1+(int)Math.round(1.5+Math.sin(x*.16)+.5*Math.cos(z*.32));
            roof=h;
        }
        double angle=Math.atan2(z,x-DATA.bossOffset());
        // Inlaid tidal rose and scalloped bands are flush with the seabed.
        double scale=b/DATA.bossRadius();
        double petal=.41+.18*Math.cos(8*angle);
        boolean ring=arena && (Math.abs(b-DATA.bossRadius()+3)<.65
                || Math.abs(scale-petal)<.014 || Math.abs(scale-.68)<.012 || b<2);
        boolean mosaic=arena && (scale<petal || scale>.68 && scale<.75);
        boolean fluted=!arena && b<=DATA.bossRadius()+2;
        double pier=Math.abs(Math.sin(angle*12));
        int crown=(int)Math.round(h*(.42+.32*Math.cos(angle*24)));
        boolean path=z==0 && x>=-DATA.entranceOffset() && !arena;
        boolean beacon=x%DATA.beaconSpacing()==0;
        boolean rib=passage && !city && !arena && beacon;
        int high=d>DATA.cityRadius()+1 && b>DATA.bossRadius()+2?DATA.passageRadius()+1:h+1;
        for(int y=-high;y<=(trench?top:high);y++) {
            pos.setWithOffset(center,x,y,z);
            var old=w.getBlockState(pos);
            // The full preflight rejected artificial blocks before reservation. Between batches
            // water can turn lava into cobble or obsidian. Only accept these products in untouched
            // chunks, and never skip an entire column when one protected block has appeared.
            if(!natural(old)) {
                if(!old.is(Blocks.COBBLESTONE) && !old.is(Blocks.OBSIDIAN)) continue;
                var chunk=w.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
                if(chunk==null || chunk.getInhabitedTime()!=0) continue;
            }
            BlockState next;
            if(trench && y>=0 && shaft(x,z,Math.max(0,(y-h)/(double)(top-h)))<=1) next=water;
            else if(y>high) {
                if(!old.isAir() && !old.is(Blocks.GRAVEL) && !old.is(Blocks.SAND)) continue;
                if(old.isAir() && center.getY()+y>=w.getSeaLevel()-DATA.minDepth()) continue;
                next=Blocks.STONE.defaultBlockState();
            } else if(y>floor && y<=roof && (city || arena || passage)) next=water;
            else if(y==floor && (path || ring)) next=beacon || ring?light:trim;
            else if(rib && Math.abs(Math.hypot(y,z)-DATA.passageRadius()-1)<.8) next=light;
            else if(arena && y==floor && mosaic)
                next=pier<.18?trim:DeepSeaBlocks.MOSAIC_TILE.get().defaultBlockState();
            else if(fluted && (Math.abs(y)==crown || pier<.15 && y%6==0)) next=light;
            else if(fluted && (Math.abs(Math.abs(y)-crown)==1 || pier<.28)) next=trim;
            else if(fluted && Math.abs(y)<crown) next=DeepSeaBlocks.CARVED_RELIEF.get().defaultBlockState();
            else next=rock(x,y,z,y==floor);
            // Write the final state once, including any template block at this height.
            if(next==water) next=buildings.getOrDefault(pos,water);
            if (old!=next) w.setBlock(pos,next,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
