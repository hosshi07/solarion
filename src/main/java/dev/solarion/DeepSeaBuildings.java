package dev.solarion;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static dev.solarion.DeepSeaArchitecture.*;
import static dev.solarion.DeepSeaRules.DATA;

final class DeepSeaBuildings {
    // Read the bundled single-palette structures before touching terrain. Ignore water filler.
    static Map<BlockPos,BlockState> plan(ServerLevel w,BlockPos center) {
        var result=new LinkedHashMap<BlockPos,BlockState>();
        for(var p:CITY) if(!append(w,center,p,result)) return Map.of();
        return result;
    }

    static boolean append(ServerLevel w,BlockPos center,Placement p,Map<BlockPos,BlockState> result) {
        var lookup=w.registryAccess().lookupOrThrow(Registries.BLOCK);
        try (var in=DeepSeaBuildings.class.getResourceAsStream("/data/solarion/structures/deep_sea/"+p.template()+".nbt")) {
            if (in==null) throw new IOException("Missing template");
            var tag=NbtIo.readCompressed(in);
            var palette=tag.getList("palette",Tag.TAG_COMPOUND);
            var states=new BlockState[palette.size()];
            for(int i=0;i<states.length;i++) states[i]=NbtUtils.readBlockState(lookup,palette.getCompound(i));
            for(var entry:tag.getList("blocks",Tag.TAG_COMPOUND)) {
                var block=(CompoundTag)entry;
                var state=states[block.getInt("state")];
                if(state.is(Blocks.WATER)) continue;
                var local=block.getList("pos",Tag.TAG_INT);
                int x=p.x()+local.getInt(0),y=p.y()+local.getInt(1),z=p.z()+local.getInt(2);
                if(state.isAir() || state.hasBlockEntity() || !fitsInCity(x,y,z,DATA)
                        || !avoidsTrench(x,z,DATA) || !avoidsBossArena(x,z,DATA)
                        || !preservesSubmarineChannel(x,y,z,DATA)
                        || result.put(center.offset(x,y,z),state)!=null)
                    throw new IOException("Invalid placement at "+x+","+y+","+z);
            }
        } catch(IOException | RuntimeException ex) {
            Solarion.LOGGER.error("Cannot place "+p.id(),ex);
            return false;
        }
        return true;
    }

    static void place(ServerLevel w,Map<BlockPos,BlockState> plan) {
        plan.forEach((pos,state)->w.setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
    }

    static boolean canInspect(ServerLevel w,DeepSeaRules.Area a) {
        int r=a.radius();
        return w.getGameTime()%DeepSeaMobRules.DATA.population().interval()==0 && w.hasChunksAt(a.center().offset(-r,0,-r),a.center().offset(r,0,r));
    }

    static boolean upgrade(ServerLevel w,BlockPos center) {
        // Never overwrite construction, entomb a player or bury a parked submarine.
        for(var p:CITY) {
            var min=p.anchor(center);
            var max=center.offset(p.maxX(),p.maxY(),p.maxZ());
            if(!w.getEntities(null,new AABB(min,max.offset(1,1,1))).isEmpty()) return false;
            for(var pos:BlockPos.betweenClosed(min,max))
                if (!w.getBlockState(pos).is(Blocks.WATER) || !w.getFluidState(pos).isSource()) return false;
        }
        var blocks=plan(w,center);
        if(blocks.isEmpty()) return false;
        place(w,blocks);
        return true;
    }
}
