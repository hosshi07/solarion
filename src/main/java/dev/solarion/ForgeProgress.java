package dev.solarion;

import net.minecraft.nbt.CompoundTag;

/** Progress is personal across all volcanoes. An old save without this section starts at the first guardian. */
final class ForgeProgress {
    static final String KEY="solarion_volcano_forge";
    static int stage(CompoundTag player){
        return Math.min(3,Math.max(0,player.getCompound(KEY).getInt("stage")));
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