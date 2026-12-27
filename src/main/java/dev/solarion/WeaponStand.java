package dev.solarion;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.registries.*;

final class WeaponStand extends Block implements EntityBlock {
    static final String ID="weapon_stand";
    static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,Solarion.ID);
    static final RegistryObject<BlockEntityType<Display>> TYPE=TYPES.register(ID,
            ()->BlockEntityType.Builder.of(Display::new,Meadow.STAND.get()).build(null));
    private static final VoxelShape BASE=box(0,0,0,16,7,16);
    private static final VoxelShape OCCUPIED=Shapes.or(BASE,box(3,7,3,13,16,13));

    WeaponStand(){
        super(Properties.copy(Blocks.STONE_BRICKS).noOcclusion().dynamicShape().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(BlockStateProperties.HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,ctx.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState s,Rotation rot){
        return s.setValue(BlockStateProperties.HORIZONTAL_FACING,rot.rotate(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override public BlockState mirror(BlockState s,Mirror mirror){
        return rotate(s,mirror.getRotation(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext c){
        if(level.getBlockEntity(pos) instanceof Display d && !d.item.isEmpty()) return d.glass?Shapes.block():OCCUPIED;
        return BASE;
    }
    @Override public VoxelShape getCollisionShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return BASE;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Display(pos,state);}

    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,
                                            InteractionHand hand,BlockHitResult hit){
        if(!(level.getBlockEntity(pos) instanceof Display d) || player.isSpectator() || !player.mayBuild())
            return InteractionResult.PASS;
        var held=player.getItemInHand(hand);
        if(d.item.isEmpty() && (held.isEmpty() || held.is(Items.GLASS) || held.is(Meadow.STAND.get().asItem())))
            return InteractionResult.PASS;
        if(!d.item.isEmpty() && !held.isEmpty() && (!held.is(Items.GLASS) || d.glass))
            return InteractionResult.sidedSuccess(level.isClientSide);
        if(level.isClientSide) return InteractionResult.SUCCESS;
        if(d.item.isEmpty()){
            d.item=held.copyWithCount(1);
            if(!player.getAbilities().instabuild) held.shrink(1);
            d.mode=0;
        }else if(!held.isEmpty()){
            d.glass=true;
            if(!player.getAbilities().instabuild) held.shrink(1);
        }else if(d.glass){
            d.glass=false;
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS));
        }else if(player.isShiftKeyDown()){
            d.mode=(d.mode+1)%4;
        }else{
            var take=d.item;
            d.item=ItemStack.EMPTY;
            player.setItemInHand(hand,take);
        }
        d.setChanged();
        level.sendBlockUpdated(pos,state,state,Block.UPDATE_ALL);
        return InteractionResult.CONSUME;
    }

    @Override public void onRemove(BlockState s,Level w,BlockPos pos,BlockState next,boolean moving){
        if(!s.is(next.getBlock()) && !w.isClientSide && w.getBlockEntity(pos) instanceof Display d){
            popResource(w,pos,d.item);
            if(d.glass) popResource(w,pos,new ItemStack(Items.GLASS));
            d.item=ItemStack.EMPTY;
            d.glass=false;
        }
        super.onRemove(s,w,pos,next,moving);
    }

    static final class Display extends BlockEntity {
        ItemStack item=ItemStack.EMPTY;
        boolean glass;
        int mode;
        Display(BlockPos pos,BlockState state){super(TYPE.get(),pos,state);}
        @Override protected void saveAdditional(CompoundTag tag){
            super.saveAdditional(tag);
            if(!item.isEmpty()) tag.put("Item",item.save(new CompoundTag()));
            tag.putBoolean("Glass",glass);
            tag.putInt("Mode",mode);
        }
        @Override public void load(CompoundTag tag){
            super.load(tag);
            item=ItemStack.of(tag.getCompound("Item"));
            glass=tag.getBoolean("Glass") && !item.isEmpty();
            mode=Math.floorMod(tag.getInt("Mode"),4);
        }
        @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
        @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(1.5,0,1.5).expandTowards(0,3,0);}
    }
}