package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import static dev.solarion.VolcanoRules.DATA;

/** The seal belongs to the terrain, but passage is evaluated for each traveller. */
final class ForgeSeal extends Block {
    static final String CLIENT_STAGE="solarion_visual_forge_stage";
    ForgeSeal(){super(Properties.copy(Blocks.BARRIER).dynamicShape().noOcclusion().noLootTable());}

    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
    @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
        if(context instanceof EntityCollisionContext c && c.getEntity() instanceof Player p){
            int cleared=p instanceof ServerPlayer server ? ForgeProgress.stage(Solarion.persisted(server))
                    : p.getPersistentData().getInt(CLIENT_STAGE);
            if(p.isSpectator() || p instanceof ServerPlayer sp && DebugAccess.mapping(sp) || pos.getY()>DATA.entrance()-cleared*DATA.drop())return Shapes.empty();
        }
        return Shapes.block();
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
        return getShape(state,world,pos,context);
    }
}
