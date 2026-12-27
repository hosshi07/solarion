package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import static dev.solarion.VolcanoRules.DATA;

/** Top-layer feature. Never loads a neighbour or edits already generated chunks. */
final class VolcanoFeature extends Feature<NoneFeatureConfiguration> {
    VolcanoFeature(){super(NoneFeatureConfiguration.CODEC);}

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var world=ctx.level();
        var origin=ctx.origin();
        if(world.getLevel().dimension()!=Level.OVERWORLD || world.getMaxBuildHeight()<=DATA.summit()
                || world.getMinBuildHeight()>=DATA.foot())return false;
        int sx=origin.getX()&~15,sz=origin.getZ()&~15;
        var center=DATA.center(sx+8,sz+8);
        int radius=DATA.radius();
        if(Math.hypot(sx+8-center.getX(),sz+8-center.getZ())>radius+12)return false;
        var chunk=world.getChunk(origin);
        var cursor=new BlockPos.MutableBlockPos();
        for(int x=sx;x<sx+16;x++)for(int z=sz;z<sz+16;z++){
            int dx=x-center.getX(),dz=z-center.getZ();
            double r=Math.hypot(dx,dz);
            if(r>radius)continue;
            int ground=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            cursor.set(x,0,z);
            if(r<=DATA.shaft()) interior(chunk,cursor,dx,dz,r,ground);
            else exterior(chunk,cursor,dx,dz,r,ground);
        }
        for(var anchor:DATA.anchors(center)){
            var p=anchor.floor();
            if((p.getX()&~15)!=sx || (p.getZ()&~15)!=sz)continue;
            cursor.set(p);
            put(chunk,cursor,p.getY()-1,Blocks.SHROOMLIGHT);
            put(chunk,cursor,p.getY(),Blocks.CHISELED_POLISHED_BLACKSTONE);
        }
        return true;
    }

    private static void exterior(ChunkAccess chunk,BlockPos.MutableBlockPos p,int x,int z,double r,int ground){
        double t=(DATA.radius()-r)/(DATA.radius()-DATA.shaft());
        double a=Math.atan2(z,x);
        double ridge=(Math.sin(a*9+r*.06)+.55*Math.cos(a*17-r*.12))*DATA.rim()*.5;
        int top=(int)Math.round(DATA.foot()+t*(DATA.summit()-DATA.foot())+ridge*Math.sin(t*Math.PI));
        boolean access=x>0 && Math.abs(z)<=DATA.entryWidth()/2;
        if(access)top=DATA.ramp(x);
        else top=Math.max(top,ground);
        int base=Math.max(chunk.getMinBuildHeight(),Math.min(ground-1,DATA.foot()-1));
        if(!access && top<=ground)return;
        for(int y=base;y<=Math.max(ground,top);y++){
            Block block=Blocks.BASALT;
            if(y>top)block=Blocks.AIR;
            else if(y==top && access)block=Math.abs(z)==DATA.entryWidth()/2?Blocks.OCHRE_FROGLIGHT:Blocks.POLISHED_BLACKSTONE_BRICKS;
            else if(y>=top-3)block=ridge>0?Blocks.BLACKSTONE:Blocks.SMOOTH_BASALT;
            put(chunk,p,y,block);
        }
    }

    private static void interior(ChunkAccess chunk,BlockPos.MutableBlockPos p,int x,int z,double r,int ground){
        int floor=DATA.floor();
        int base=Math.max(chunk.getMinBuildHeight(),Math.min(ground-1,DATA.foot()-1));
        int ceiling=Math.max(ground,DATA.summit());
        for(int y=base;y<=ceiling;y++){
            Block block=Blocks.AIR;
            if(y<floor)block=Blocks.BASALT;
            else if(y==floor)block=r<=DATA.arenaRadius()?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.BLACKSTONE;
            else if(y<=DATA.summit()){
                if(r<=DATA.lavaRadius())block=Blocks.LAVA;
                else if(r<=DATA.lavaRadius()+1)block=Blocks.ORANGE_STAINED_GLASS;
            }
            if(y==floor && Math.abs(r-DATA.arenaRadius())<.58)block=Blocks.SHROOMLIGHT;
            put(chunk,p,y,block);
        }
        if(r<DATA.shaft()-DATA.width())return;
        for(int lap=0;lap<3;lap++){
            int y=DATA.path(x,z,lap);
            if(y<=floor)continue;
            put(chunk,p,y-1,Blocks.BLACKSTONE);
            Block top=r<DATA.shaft()-DATA.width()+1?Blocks.OCHRE_FROGLIGHT:Blocks.POLISHED_BLACKSTONE_BRICKS;
            put(chunk,p,y,top);
        }
        if(x>0 && Math.abs(z)<=DATA.entryWidth()/2)
            put(chunk,p,DATA.entrance(),Blocks.POLISHED_BLACKSTONE_BRICKS);
    }

    private static void put(ChunkAccess chunk,BlockPos.MutableBlockPos p,int y,Block block){
        p.setY(y);
        var old=chunk.getBlockState(p);
        if(old.is(block) || old.is(Blocks.BEDROCK) || old.hasBlockEntity())return;
        chunk.setBlockState(p,block.defaultBlockState(),false);
    }
}