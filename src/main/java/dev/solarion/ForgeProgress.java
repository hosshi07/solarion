package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import java.util.UUID;

/** Progress is personal across all volcanoes. An old save without this section starts at the first guardian. */
final class ForgeProgress {
    static final String KEY="solarion_volcano_forge";
    static int stage(CompoundTag player){
        return Math.min(3,Math.max(0,player.getCompound(KEY).getInt("stage")));
    }
    static boolean canEnter(CompoundTag player,int layer){
        return layer>=0 && layer<3 && stage(player)>=layer;
    }
    static void checkpoint(CompoundTag player,int layer,BlockPos floor){
        if(layer>=0 && layer<stage(player))
            player.getCompound(KEY).putLong("arena"+layer,floor.asLong());
    }
    static BlockPos arena(CompoundTag player,int layer){
        var data=player.getCompound(KEY);
        return layer>=0 && layer<stage(player) && data.contains("arena"+layer)
                ?BlockPos.of(data.getLong("arena"+layer)):null;
    }
    static UUID stopId(int layer){
        return UUID.nameUUIDFromBytes(("solarion:forge_arena_"+layer).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    static boolean complete(CompoundTag player,int defeated){
        if(defeated<0 || defeated>=3 || stage(player)!=defeated)return false;
        var state=player.getCompound(KEY);
        state.putInt("stage",defeated+1);
        if(defeated==2){
            state.putBoolean("equipmentUpgrade",true);
            state.putBoolean("statUpgrade",true);
            state.putBoolean("traitSelection",true);
            state.putBoolean("volcanoEquipment",true);
        }
        player.put(KEY,state);
        return true;
    }
}