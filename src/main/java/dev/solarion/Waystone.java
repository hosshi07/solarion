package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class Waystone extends Block {
    Waystone() { super(Properties.copy(Blocks.BEDROCK).noOcclusion().noCollission().lightLevel(s->15).noLootTable()); }
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext ctx) {
        return box(2,0,2,14,16,14);
    }
    @Override public void entityInside(BlockState s,Level w,BlockPos pos,Entity e) {
        if (e instanceof ServerPlayer p) Navigation.unlock(p,pos);
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit) {
        if (p instanceof ServerPlayer server) Navigation.unlock(server,pos);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
}
