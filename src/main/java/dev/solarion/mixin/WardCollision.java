package dev.solarion.mixin;

import dev.solarion.Wards;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Entity.class)
abstract class WardCollision {
    // Mojang development name and Forge production name, MC 1.20.1.
    @ModifyVariable(method={"collideBoundingBox","m_198894_"},at=@At("HEAD"),argsOnly=true,remap=false)
    private static List<VoxelShape> solarion$walls(List<VoxelShape> original,Entity entity,Vec3 step,
                                                    AABB body,Level level,List<VoxelShape> shapes){
        if(entity==null || level.dimension()!=Level.OVERWORLD)return original;
        Player player=entity instanceof Player p?p:entity.getControllingPassenger() instanceof Player rider?rider:null;
        return player==null?original:Wards.collisions(player,body,step,original);
    }
}
