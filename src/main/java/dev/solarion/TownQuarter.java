package dev.solarion;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import static dev.solarion.TradeTownContent.*;

final class TownQuarter {
    record Settings(int radius,int shrineBuffer,int avenue,List<Integer> lots,int maxCut,int maxFill,int residentsPerHouse,
                    int buildInterval,int samples,int searchRadius,int structureRings,int fallbackDistance){
        Settings {
            if(shrineBuffer<0 || shrineBuffer>128 || fallbackDistance<0 || fallbackDistance>4096 || radius<avenue+15 || radius>52 || avenue<21 || lots.isEmpty() || maxCut<0 || maxFill<1
                    || residentsPerHouse<0 || residentsPerHouse>2 || buildInterval<1 || samples<1 || searchRadius<1 || structureRings<1)
                throw new IllegalArgumentException("Invalid town expansion");
            lots=List.copyOf(lots);
            for(int i=0;i<lots.size();i++){
                int x=lots.get(i);
                if(Math.abs(x)<8 || Math.abs(x)>avenue-2 || i>0 && x-lots.get(i-1)<11)
                    throw new IllegalArgumentException("Overlapping street plots");
            }
        }
    }
    static final Settings CFG=FormDefinitions.read("/solarion-town-quarter.json",Settings.class);
    static final UUID STOP=UUID.nameUUIDFromBytes("solarion:fountain".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static BlockPos waystone(ServerLevel w){
        var c=TradeTown.get(w).center();
        return c==null?null:c.above(2);
    }
    private final ServerLevel w;
    private final BlockPos origin;
    private final Direction out,right;
    private final int lane=CFG.avenue();
    private TownQuarter(ServerLevel w,BlockPos c,Direction facing){
        this.w=w;origin=c;out=facing;right=out.getClockWise();
    }
    private BlockPos at(int x,int y,int z){return origin.relative(out,z).relative(right,x).above(y);}
    private void put(int x,int y,int z,Block block){set(x,y,z,block.defaultBlockState());}
    private void set(int x,int y,int z,BlockState block){
        w.setBlock(at(x,y,z),block,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    static void grow(ServerLevel w,BlockPos c,BuiltState state){
        int n=CFG.lots().size(),last=4*(n+2);
        if(!w.hasChunkAt(c))return;
        boolean retry=state.quarter>last;
        int phase=state.quarter;
        if(retry){
            if(state.pending.isEmpty() || w.getGameTime()<state.retryAt)return;
            state.retryAt=w.getGameTime()+TradeCatalog.DATA.waitTicks();
            phase=state.pending.nextSetBit(state.retryCursor);
            if(phase<0)phase=state.pending.nextSetBit(1);
            if(phase<1 || phase>last)return;
            state.retryCursor=phase+1;
        }
        if(phase==0){
            var stone=waystone(w);
            if(w.getBlockState(stone).is(STREETLAMP.get()) && w.getBlockState(c).is(STONE_PLINTH.get()))
                w.setBlockAndUpdate(stone,Meadow.WARP.get().defaultBlockState());
        }else{
            int i=phase-1;
            var district=new TownQuarter(w,c,Direction.from2DDataValue(i%4));
            int lot=i/4-1;
            int x=lot<0?0:lot==n?CFG.avenue()+9:CFG.lots().get(lot);
            int z=lot<0?CFG.avenue():CFG.avenue()+9;
            int half=lot<0?CFG.avenue()+3:5;
            int front=lot<0?14-z:-5,back=lot<0?CFG.radius()-z:5;
            var a=district.at(x-half,0,z+front);
            var b=district.at(x+half,0,z+back);
            if(!w.hasChunksAt(Math.min(a.getX(),b.getX()),Math.min(a.getZ(),b.getZ()),
                    Math.max(a.getX(),b.getX()),Math.max(a.getZ(),b.getZ())))return;
            BlockPos blocked=lot<0?district.streetObstacle():district.plotObstacle(x,z);
            if(blocked!=null){
                if(retry)return;
                Solarion.LOGGER.info("Trade town phase {} at {} deferred: protected block or terrain limit at {} ({})",
                        phase,district.at(x,0,z),blocked,w.getBlockState(blocked));
                state.pending.set(phase);
            }else{
                state.pending.clear(phase);
                if(lot<0)district.street();
                else {
                    for(int u=-5;u<=5;u++)for(int v=-5;v<=5;v++)
                        district.grade(x+u,z+v,Math.abs(u)<=1 && v<0?COBBLE.get():Blocks.GRASS_BLOCK);
                    if(lot==n)district.tower(x,z,i%4);
                    else district.house(x,z,(lot+i%4)%4);
                }
            }
        }
        if(!retry)state.quarter++;
        state.setDirty();
    }
    private BlockPos plotObstacle(int x,int z){
        for(int u=-5;u<=5;u++)for(int v=-5;v<=5;v++){
            var blocked=TownTerrain.obstruction(w,at(x+u,0,z+v));
            if(blocked!=null)return blocked;
        }
        return null;
    }
    private void grade(int x,int z,Block top){
        TownTerrain.grade(w,at(x,0,z),top);
    }
    // Divide diagonals between adjacent sides. Never overwrite the plaza's existing paving.
    private boolean streetCell(int x,int z){
        int d=Math.abs(x);
        if(d>z || x<0 && d==z || z>lane+3 && d>2)return false;
        if(z<lane-4 && d>2)return false;
        if(z<=17 && d<=3){
            var floor=w.getBlockState(at(x,-1,z));
            if(floor.is(COBBLE.get()) || floor.is(STONE_PLINTH.get()))return false;
        }
        return true;
    }
    private BlockPos streetObstacle(){
        for(int z=14;z<=CFG.radius();z++)for(int x=-lane-3;x<=lane+3;x++){
            if(!streetCell(x,z))continue;
            var blocked=TownTerrain.obstruction(w,at(x,0,z));
            if(blocked!=null)return blocked;
        }
        return null;
    }
    private void street(){
        for(int x=-lane-3;x<=lane+3;x++)for(int z=14;z<=lane+3;z++){
            if(!streetCell(x,z))continue;
            int d=Math.abs(x);
            boolean road=d<=2 || Math.abs(z-lane)<=2;
            grade(x,z,road?(d==2 || z==lane && d%4==0?COBBLE_MOSAIC.get():COBBLE.get()):Blocks.GRASS_BLOCK);
            if(d==4 && z==lane+3 || d==lane-3 && z==lane-3){
                put(x,0,z,STONE_PLINTH.get());put(x,1,z,Blocks.POLISHED_BLACKSTONE_WALL);
                put(x,2,z,STREETLAMP.get());put(x,4,z,SPIRIT_LIGHT.get());
            }else if(z==lane-3 && d>=6 && d<lane-4){
                set(x,0,z,Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true));
                if(d%4==0)put(x,2,z,SPIRIT_LIGHT.get());
            }else if(z==lane+3 && d>4 && d%6==0)put(x,0,z,Blocks.ALLIUM);
        }
        int end=CFG.radius()-2;
        for(int x=-2;x<=2;x++)for(int z=lane+4;z<=CFG.radius();z++)
            grade(x,z,Math.abs(x)==2?STONE_PLINTH.get():COBBLE.get());
        for(int x:new int[]{-2,2}){
            for(int y=0;y<=7;y++)put(x,y,end,y==0 || y==5?STONE_PLINTH.get():TIMBER_BEAM.get());
            put(x,8,end,STREETLAMP.get());
        }
        for(int x=-1;x<=1;x++){
            put(x,6,end,Blocks.DARK_OAK_PLANKS);
            put(x,7,end,ROOF_TILE.get());
        }
        put(0,5,end,Blocks.CHAIN);
        put(0,4,end,Blocks.SOUL_LANTERN);
    }

    private static BooleanProperty connection(Direction side){
        return switch(side){
            case NORTH->FenceBlock.NORTH;
            case SOUTH->FenceBlock.SOUTH;
            case WEST->FenceBlock.WEST;
            default->FenceBlock.EAST;
        };
    }
    private void house(int x,int z,int style){
        Block wall=switch(style){case 1->Blocks.TERRACOTTA;case 2->Blocks.CALCITE;case 3->Blocks.YELLOW_TERRACOTTA;default->PLASTER_WALL.get();};
        Block roof=switch(style){case 1->Blocks.DEEPSLATE_TILE_STAIRS;case 2->Blocks.WARPED_STAIRS;case 3->Blocks.DARK_OAK_STAIRS;default->ROOF_STAIRS.get();};
        Block dye=switch(style){case 1->AWNING_PLUM.get();case 2->AWNING_EMERALD.get();case 3->AWNING_OCHRE.get();default->AWNING_COBALT.get();};
        int h=style==1?5:8;
        for(int u=-4;u<=4;u++)for(int v=-4;v<=4;v++){
            boolean edge=Math.abs(u)==4 || Math.abs(v)==4;
            put(x+u,-1,z+v,edge?STONE_PLINTH.get():Blocks.SPRUCE_PLANKS);
            if(h>5 && (u!=3 || v!=2))put(x+u,3,z+v,Blocks.DARK_OAK_PLANKS);
            if(!edge)continue;
            int along=Math.abs(v)==4?u:v;
            for(int y=0;y<h;y++){
                boolean beam=along%4==0 || y==3 || y==h-1;
                boolean window=Math.abs(along)==2 && (y==1 || y==2 || y==5 || y==6);
                put(x+u,y,z+v,beam?TIMBER_BEAM.get():window?Blocks.LIGHT_BLUE_STAINED_GLASS:y==0?Blocks.STONE_BRICKS:wall);
            }
        }
        // The half-timbered upper storey projects above the lane on carved brackets.
        for(int sign:new int[]{-1,1}){
            for(int v=-3;v<=3;v++){
                int u=sign*5;
                if(v%2!=0){
                    var shutter=Blocks.DARK_OAK_TRAPDOOR.defaultBlockState()
                            .setValue(TrapDoorBlock.OPEN,true).setValue(TrapDoorBlock.FACING,sign>0?right:right.getOpposite());
                    set(x+u,1,z+v,shutter);
                    if(h>5)set(x+u,5,z+v,shutter);
                }else if(v!=0){
                    put(x+u,0,z+v,Blocks.MOSS_BLOCK);
                    put(x+u,1,z+v,style%2==0?Blocks.OXEYE_DAISY:Blocks.ALLIUM);
                }
                if(h>5)put(x+u,3,z+v,Blocks.DARK_OAK_SLAB);
            }
            if(h>5){
                for(int u=1;u<=3;u++){
                    var fence=Blocks.SPRUCE_FENCE.defaultBlockState()
                            .setValue(connection(sign>0?right.getOpposite():right),u>1)
                            .setValue(connection(sign>0?right:right.getOpposite()),u<3);
                    set(x+u*sign,4,z-5,fence);
                }
                put(x+sign*3,5,z-5,STREETLAMP.get());
            }
        }
        var door=Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,out.getOpposite());
        set(x,0,z-4,door);set(x,1,z-4,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        for(int u=-3;u<=3;u++){
            put(x+u,3,z-5,Math.abs(u)%2==0?dye:Blocks.SMOOTH_SANDSTONE);
            if(Math.abs(u)==3)put(x+u,2,z-5,STREETLAMP.get());
            if(Math.abs(u)==2){
                put(x+u,0,z-5,Blocks.GRASS_BLOCK);
                put(x+u,1,z-5,style%2==0?Blocks.CORNFLOWER:Blocks.POPPY);
            }
        }
        for(int y=0;y<5;y++){
            int width=4-y;
            for(int v:new int[]{-4,4})for(int u=-width;u<=width;u++)
                put(x+u,h+y,z+v,u==0 || Math.abs(u)==width?TIMBER_BEAM.get():wall);
            for(int v=-5;v<=5;v++)for(int sign:new int[]{-1,1})
                set(x+sign*(5-y),h-1+y,z+v,roof.defaultBlockState().setValue(StairBlock.FACING,sign>0?right.getOpposite():right));
        }
        for(int v=-5;v<=5;v++)put(x,h+4,z+v,TIMBER_BEAM.get());
        for(int y=0;y<h+5;y++)put(x-3,y,z+2,Blocks.BRICKS);
        put(x-3,h+5,z+2,Blocks.BRICK_WALL);
        put(x,h+1,z-4,Blocks.OCHRE_FROGLIGHT);
        set(x,h+1,z-5,Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING,out.getOpposite()));
        if(Math.abs(x)==8){
            put(x,5,z-5,SPIRIT_LIGHT.get());
            put(x,6,z-5,Blocks.DARK_OAK_SLAB);
        }
        put(x,2,z,STREETLAMP.get());
        if(h>5){
            for(int y=0;y<=4;y++)set(x+3,y,z+2,Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,right.getOpposite()));
            put(x,6,z,STREETLAMP.get());
            for(int u=-3;u<=3;u++)put(x+u,4,z+3,Blocks.BOOKSHELF);
        }
        put(x+2,0,z+3,switch(style){case 0->Blocks.LECTERN;case 1->Blocks.CARTOGRAPHY_TABLE;
            case 2->Blocks.FLETCHING_TABLE;default->Blocks.LOOM;});
        put(x-3,0,z-1,Blocks.BOOKSHELF);put(x-3,1,z-1,Blocks.BOOKSHELF);
        put(x+2,0,z-1,Blocks.DARK_OAK_FENCE);
        put(x+2,1,z-1,Blocks.DARK_OAK_PRESSURE_PLATE);
        for(int i=0;i<CFG.residentsPerHouse();i++){
            var bed=Blocks.BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,out);
            set(x-2+i,0,z+2,bed);set(x-2+i,0,z+3,bed.setValue(BedBlock.PART,BedPart.HEAD));
            var pos=at(x+i,0,z-2);
            Villager citizen=EntityType.VILLAGER.create(w);
            if(citizen!=null){
                citizen.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,out.getOpposite().toYRot(),0);
                citizen.finalizeSpawn(w,w.getCurrentDifficultyAt(pos),MobSpawnType.STRUCTURE,null,null);
                citizen.setPersistenceRequired();
                w.addFreshEntity(citizen);
            }
        }
    }
    private void tower(int x,int z,int style){
        int height=style%2==0?13:16;
        for(int u=-5;u<=5;u++)for(int v=-5;v<=5;v++){
            int r=Math.max(Math.max(Math.abs(u),Math.abs(v)),(Math.abs(u)+Math.abs(v)+2)/2);
            if(r<=4){
                put(x+u,-1,z+v,COBBLE_MOSAIC.get());
                for(int y=0;y<height;y++){
                    boolean band=y%5==0 || y==height-1;
                    if(r==4)put(x+u,y,z+v,band?STONE_PLINTH.get():
                            (u==0 || v==0) && y%5>=2 ? Blocks.CYAN_STAINED_GLASS:Blocks.STONE_BRICKS);
                    else if(y%5==4)put(x+u,y,z+v,Blocks.DARK_OAK_PLANKS);
                }
            }
            if(r<=5)put(x+u,height+5-r,z+v,r==0?Blocks.SEA_LANTERN:
                    r==5?Blocks.CUT_COPPER:style%2==0?Blocks.WARPED_PLANKS:Blocks.DEEPSLATE_TILES);
        }
        for(int sign:new int[]{-1,1})for(int j:new int[]{-2,2}){
            for(int y=0;y<height;y++){
                Block pillar=y%5==0?Blocks.POLISHED_ANDESITE:TIMBER_BEAM.get();
                put(x+sign*4,y,z+j,pillar);put(x+j,y,z+sign*4,pillar);
            }
            put(x+sign*4,height,z+j,STREETLAMP.get());
            put(x+j,height,z+sign*4,STREETLAMP.get());
        }
        for(int y=0;y<height;y+=5)put(x,y+2,z,Blocks.SEA_LANTERN);
        for(int y=0;y<3;y++)put(x,y,z-4,Blocks.AIR);
        put(x,3,z-4,STREETLAMP.get());
        put(x,height+6,z,Blocks.AMETHYST_CLUSTER);
        put(x,height+7,z,SPIRIT_LIGHT.get());
    }
}
