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
import static dev.solarion.VolcanoRules.WORKS;
import static dev.solarion.VolcanoBlocks.*;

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
            works(chunk,cursor,dx,dz,r);
            serviceRoute(chunk,cursor,dx,dz,r);
            partitions(chunk,cursor,dx,dz,r);
            if(dx==-DATA.shaft()-WORKS.depth()+2 && dz==0){
                for(int lap=0;lap<3;lap++){
                    cursor.setY(DATA.path(dx,dz,lap)+1);
                    if(world.isEmptyBlock(cursor)){
                        world.setBlock(cursor,Blocks.BARREL.defaultBlockState(),2);
                        net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity.setLootTable(
                                world,ctx.random(),cursor,Meadow.id("chests/forge_cache"));
                    }
                }
            }
        }
        var gate=DATA.gateway(center.getX(),center.getZ());
        if((gate.getX()&~15)==sx && (gate.getZ()&~15)==sz){
            cursor.set(gate);
            put(chunk,cursor,gate.getY(),Meadow.WARP.get());
        }
        for(var anchor:DATA.anchors(center)){
            var p=anchor.floor();
            if((p.getX()&~15)!=sx || (p.getZ()&~15)!=sz)continue;
            cursor.set(p);
            put(chunk,cursor,p.getY()-1,Blocks.SHROOMLIGHT);
            put(chunk,cursor,p.getY(),PEDESTAL.get());
        }
        return true;
    }

    // Reinforced inspection decks. Keep the descending stairs and their headroom open.
    private static void partitions(ChunkAccess chunk,BlockPos.MutableBlockPos p,int x,int z,double r){
        if(r<=DATA.lavaRadius()+1 || r>DATA.shaft())return;
        int inner=DATA.shaft()-DATA.width();
        for(int lap=1;lap<=2;lap++){
            int y=DATA.entrance()-lap*DATA.drop();
            int below=DATA.path(x,z,lap);
            if((r<inner || below<y-6) && chunk.getBlockState(p.setY(y-1)).isAir()){
                boolean spoke=x==0 || z==0 || Math.abs(x)==Math.abs(z);
                Block material=spoke?GRATE.get():Math.abs(r-DATA.arenaRadius())<.6?CORE.get():
                        r<inner-1?GLASS.get():CASING.get();
                put(chunk,p,y-1,material);
            }
            if(z==DATA.gateZ() && x>=inner-1){
                boolean post=x==inner-1 || x==DATA.shaft()-1;
                for(int h=1;h<=6;h++)
                    put(chunk,p,y+h,post || h==6 ? (h==1 || h==5?CORE.get():CASING.get()) : SEAL.get());
            }
        }
    }

    // Neighboring tree features can still write into a finished column before its first load.
    // Touch only fresh volcano columns, through the supplied chunk, never player-built areas.
    static void clearCanopy(ChunkAccess chunk){
        int sx=chunk.getPos().getMinBlockX(),sz=chunk.getPos().getMinBlockZ();
        var c=DATA.center(sx+8,sz+8);
        if(Math.hypot(sx+8-c.getX(),sz+8-c.getZ())>DATA.shaft()+12)return;
        var p=new BlockPos.MutableBlockPos();
        for(int x=sx;x<sx+16;x++)for(int z=sz;z<sz+16;z++){
            int dx=x-c.getX(),dz=z-c.getZ();
            if(Math.hypot(dx,dz)>DATA.shaft())continue;
            p.set(x,DATA.floor(),z);
            if(!chunk.getBlockState(p).is(BRICK.get()) && !chunk.getBlockState(p).is(SCORIA.get())
                    && !chunk.getBlockState(p).is(GRATE.get()) && !chunk.getBlockState(p).is(Blocks.MAGMA_BLOCK)
                    && !chunk.getBlockState(p).is(CORE.get()) && !chunk.getBlockState(p).is(Blocks.BLACKSTONE))continue;
            for(int y=DATA.floor()+1;y<=DATA.summit();y++){
                var old=chunk.getBlockState(p.setY(y));
                if(old.is(net.minecraft.tags.BlockTags.LEAVES) || old.is(net.minecraft.tags.BlockTags.LOGS))
                    put(chunk,p,y,Blocks.AIR);
            }
        }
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
            else if(y==top && access)block=Math.abs(z)==DATA.entryWidth()/2?GRATE.get():BRICK.get();
            else if(y>=top-3)block=ridge>2?SCORIA.get():ridge>0?Blocks.BLACKSTONE:BASALT.get();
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
            else if(y==floor)block=r<=DATA.arenaRadius()?BRICK.get():Blocks.BLACKSTONE;
            else if(y<=DATA.summit()){
                if(r<=DATA.lavaRadius())block=Blocks.LAVA;
                else if(r<=DATA.lavaRadius()+1)block=GLASS.get();
            }
            if(y==floor && Math.abs(r-DATA.arenaRadius())<.58)block=Blocks.SHROOMLIGHT;
            put(chunk,p,y,block);
        }
        int inner=DATA.shaft()-DATA.width();
        int ax=Math.abs(x),az=Math.abs(z);
        int axis=Math.min(ax,az);
        int major=Math.max(ax,az);
        // Crucible bands, inspection windows and eight radial feed channels on the arena floor.
        if(r<=DATA.lavaRadius()+1){
            if(r>DATA.lavaRadius())for(int y=floor+1;y<=DATA.summit();y++){
                int band=(y-floor)%DATA.drop();
                if(band==0 || band==1 || band==DATA.drop()-1 || axis==0)
                    put(chunk,p,y,band==0?CORE.get():CASING.get());
            }
            return;
        }
        if(r<=inner){
            if(axis==0 || ax==az)put(chunk,p,floor,GRATE.get());
            else if(Math.abs(r-DATA.arenaRadius())<.65)put(chunk,p,floor,CORE.get());
            else if(r>DATA.arenaRadius()+1)put(chunk,p,floor,axis<=2?BRICK.get():SCORIA.get());
            if(r<inner && x==-DATA.arenaRadius()+2 && az==3)put(chunk,p,floor+1,BENCH.get());
            // Slag baths on the outside of the central arena, crossed by the feed channels.
            if(r>DATA.arenaRadius()+2 && r<inner-1 && axis>2 && Math.abs(ax-az)>1){
                put(chunk,p,floor-1,MOLTEN.get());
                put(chunk,p,floor,Blocks.MAGMA_BLOCK);
            }
        }
        if(r<inner && x>0 && Math.abs(z)<=DATA.entryWidth()/2+2 && x>=inner-4){
            for(int lap=0;lap<3;lap++){
                int y=DATA.entrance()-lap*DATA.drop();
                put(chunk,p,y-1,CASING.get());
                put(chunk,p,y,BRICK.get());
            }
        }
        // Four trussed furnace stacks bracket the arena and carry the lower galleries.
        int pier=(int)Math.round((inner-2)*.7071);
        int shell=Math.max(Math.abs(ax-pier),Math.abs(az-pier));
        if(shell<=1 && r>DATA.arenaRadius()+1 && r<inner){
            for(int y=floor+1;y<=DATA.entrance()-DATA.drop();y++){
                int row=(y-floor)%DATA.drop();
                put(chunk,p,y,row==1||row==DATA.drop()-1?GRATE.get():
                        row%5==0?Blocks.POLISHED_BLACKSTONE_BRICKS:ax==pier||az==pier?CORE.get():CASING.get());
            }
        }
        if(r<inner)return;
        for(int lap=0;lap<3;lap++){
            int y=DATA.path(x,z,lap);
            if(y<=floor)continue;
            boolean landing=x>0 && az<=DATA.entryWidth()/2+1;
            int lane=DATA.shaft()-DATA.width()/2;
            double angle=Math.atan2(z,x);
            // Keep a full centre lane through every enemy marker. Quarter-turn bridges span open air.
            boolean bridge=!landing && Math.cos(angle*8)<-.48 && lap!=0;
            if(bridge && Math.abs(r-lane)>WORKS.bridgeHalf()+.5)continue;
            put(chunk,p,y-1,lap==0?BASALT.get():CASING.get());
            Block top=bridge?GRATE.get():lap==0 && !landing?BASALT.get():BRICK.get();
            if(!bridge && !landing && r<inner+1)top=CURB.get();
            if(lap==2 && !landing && Math.abs(r-lane)>2 && axis>3)top=Blocks.MAGMA_BLOCK;
            if(lap==1 && !bridge && !landing && Math.abs(r-lane)>3)top=GRATE.get();
            put(chunk,p,y,top);
            if(!bridge && !landing && r>DATA.shaft()-1 && axis>4 && major%5==0){
                for(int k=1;k<=3+lap;k++)put(chunk,p,y+k,k==3+lap?CORE.get():CASING.get());
            }
        }
        if(x>0 && Math.abs(z)<=DATA.entryWidth()/2)
            put(chunk,p,DATA.entrance(),BRICK.get());
    }

    // Two alternative routes through the rock: south to west on the smelting
    // floor, then west to north on the forging floor. They meet at the barrel bays.
    private static void serviceRoute(ChunkAccess chunk,BlockPos.MutableBlockPos p,int x,int z,double r){
        int shaft=DATA.shaft();
        if(r<shaft-2 || r>shaft+WORKS.depth()+1)return;
        int u=Math.min(Math.abs(x),Math.abs(z));
        if(r<=shaft && u>WORKS.roomHalf()+1 && x<shaft-3){
            // Vertical intake slots behind the bridges. The frames widen into structural feet.
            int spoke=(int)Math.round(Math.atan2(z,x)*8/Math.PI);
            double offset=r*Math.abs(Math.sin(Math.atan2(z,x)-spoke*Math.PI/8));
            if(offset<1.6 && r>shaft-1.25){
                for(int y=DATA.floor()+1;y<DATA.entrance();y++){
                    int rise=y-DATA.floor();
                    int section=(DATA.entrance()-y)/DATA.drop();
                    if(Math.abs(y-DATA.path(x,z,section))<=2)continue;
                    Block b=rise%DATA.drop()<2?GRATE.get():offset<.6?MOLTEN.get():CASING.get();
                    put(chunk,p,y,b);
                }
            }
        }
        if(x>0 || z==0)return;
        int lap=z>0?1:2;
        int track=shaft+WORKS.depth()/2+2;
        if(Math.abs(r-track)>3 || u<WORKS.roomHalf()-2)return;
        int y=DATA.path(x,z,lap);
        int side=Math.max(Math.abs(x),Math.abs(z))-shaft;
        // Break through the side of the workshop, keeping its main aisle and equipment intact.
        if(u<=WORKS.roomHalf()+1){
            if(side<WORKS.depth()/2 || side>WORKS.depth()/2+2)return;
            y=DATA.path(x< -Math.abs(z)?-shaft:0,x< -Math.abs(z)?0:Integer.signum(z)*shaft,lap);
        }
        boolean rib=(Math.abs(x)+2*Math.abs(z))%8==0;
        for(int j=0;j<=5;j++){
            Block b=Blocks.AIR;
            if(j==0)b=Math.abs(r-track)<.6?GRATE.get():BRICK.get();
            else if(j==5)b=rib?CORE.get():CASING.get();
            else if(Math.abs(r-track)>2.15 && u>WORKS.roomHalf()+2)
                b=j==2?GRATE.get():rib?BRICK.get():BASALT.get();
            put(chunk,p,y+j,b);
        }
    }

    // Local wall coordinates: d grows into the mountain, u runs along the gallery.
    private static void works(ChunkAccess chunk,BlockPos.MutableBlockPos p,int x,int z,double r){
        int shaft=DATA.shaft(), half=WORKS.roomHalf(), depth=WORKS.depth();
        int a=Math.abs(z);
        if(x>0 && x>=shaft-2 && a<=DATA.entryWidth()/2+2){
            int edge=DATA.entryWidth()/2+1;
            int y=DATA.entrance();
            if(x<=shaft){
                if(a==edge)for(int k=0;k<=8;k++)put(chunk,p,y+k,k%4==0?CORE.get():CASING.get());
                if(a<=edge)put(chunk,p,y+8-Math.max(0,a-2),a==0?CORE.get():CASING.get());
            }else if(x<DATA.radius()-1 && (x-shaft)%12==0 && a==edge-1){
                for(int k=1;k<=3;k++)put(chunk,p,DATA.ramp(x)+k,k==3?CORE.get():CASING.get());
            }
            return;
        }
        int radial=Math.max(Math.abs(x),a), u=Math.min(Math.abs(x),a);
        int d=radial-shaft;
        if(x==radial || u>half+1 || d < -3 || d>depth+1)return;
        int vault=WORKS.height()-Math.max(0,u-half+3);
        boolean chimney=d>=depth-3 && d<=depth-1 && u>=3 && u<=5;
        if(chimney){
            int end=DATA.summit()+WORKS.flueHeight();
            for(int y=DATA.entrance()-DATA.drop();y<=end;y++)
                put(chunk,p,y,y==end-1?GRATE.get():u==4 && d==depth-2?MOLTEN.get():CASING.get());
        }
        for(int lap=0;lap<3;lap++){
            int y=DATA.path(x,z,lap);
            // A gently stepped threshold meets a level hall behind each portal.
            int landing=DATA.path(x==-radial?-shaft:0,x==-radial?0:Integer.signum(z)*shaft,lap);
            if(d>=1)y=landing;
            if(d<0 && u>half-2)continue;
            if(d<=0){
                if(r>shaft){
                    put(chunk,p,y,BRICK.get());
                    for(int k=1;k<vault;k++)put(chunk,p,y+k,Blocks.AIR);
                }
                if(u==half-2 || d==0 && u==half-3){
                    for(int h=1;h<=vault;h++)put(chunk,p,y+h,h==2||h==vault-1?GRATE.get():CASING.get());
                }
                if(d>=-1)put(chunk,p,y+vault,lap==0?BASALT.get():BRICK.get());
                continue;
            }
            boolean wall=d==depth+1 || u==half+1;
            boolean rib=d==1 || d==depth/2 || d==depth;
            boolean pillar=rib && u==half-1;
            boolean duct=lap>0 && u==3 && d>2 && d<depth;
            boolean ramp=lap==0 && d>=depth/2 && u>3;
            int h=wall?WORKS.height():vault;
            for(int k=-1;k<=h+1;k++){
                Block b=Blocks.AIR;
                if(k<0)b=duct?MOLTEN.get():BASALT.get();
                else if(k==0)b=duct?GRATE.get():lap==0?BASALT.get():BRICK.get();
                else if(k>=h || wall || pillar){
                    b=lap==0?BASALT.get():CASING.get();
                    if(k==2 || k==h-1)b=lap==0?SCORIA.get():GRATE.get();
                    if(rib && k>=h)b=BRICK.get();
                }else if(lap==0){
                    // Mining galleries: ore faces, stepped spoil heaps and a suspended chain hoist.
                    if(ramp && k<=(d+u)%3+1)b=(d+u+k)%4==0?Blocks.DEEPSLATE_IRON_ORE:SCORIA.get();
                    if(d==5 && u==3 && k>=3)b=k==3?GRATE.get():Blocks.CHAIN;
                    if(d==3 && u==4 && k==1)b=Blocks.RAW_IRON_BLOCK;
                }else if(lap==1){
                    // Paired smelters, observation ports and exposed channels between the crossings.
                    if(u>=half-2 && d>2 && d<depth-1 && !(x<=0 && z>0 && d>=depth/2 && d<=depth/2+2))
                        b=d%4==0?CASING.get():k<=2?Blocks.BLAST_FURNACE:k<=4?CORE.get():BRICK.get();
                    if(duct && d%4!=0 && Math.abs(d-depth/2-2)>1 && k==1)b=Blocks.MAGMA_BLOCK;
                    if(u==4 && d%4==0 && Math.abs(d-depth/2-2)>1 && k==1)b=Blocks.CAULDRON;
                }else{
                    // Hammer bays: hanging rams face anvils across the aisle.
                    if(u>=4 && u<=6 && (d==4 || d==depth-3)){
                        if(k>=5)b=k==5?GRATE.get():CASING.get();
                        if(k==4)b=Blocks.IRON_BLOCK;
                        if(k==1)b=u==5?Blocks.ANVIL:BRICK.get();
                    }
                    if(d==depth-1 && u==2 && k==1)b=BENCH.get();
                    if(duct && d%4==0 && k==1)b=Blocks.MAGMA_BLOCK;
                }
                put(chunk,p,y+k,b);
            }
        }
    }

    private static void put(ChunkAccess chunk,BlockPos.MutableBlockPos p,int y,Block block){
        p.setY(y);
        var old=chunk.getBlockState(p);
        if(old.is(block) || old.is(Blocks.BEDROCK) || old.hasBlockEntity())return;
        chunk.setBlockState(p,block.defaultBlockState(),false);
    }
}