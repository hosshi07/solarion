package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class VolcanoBlocks {
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Solarion.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Solarion.ID);
    static final RegistryObject<Block> BASALT=stone("volcano_basalt",0), SCORIA=stone("volcano_scoria",5),
            BRICK=stone("volcano_spiral_brick",0), CURB=stone("volcano_spiral_curb",4),
            PEDESTAL=stone("volcano_anchor_pedestal",9), CASING=stone("furnace_casing",0),
            GRATE=stone("furnace_grate",11), CORE=stone("furnace_core_block",15),
            MOLTEN=stone("volcano_lava_still",15);
    static final RegistryObject<Block> SEAL=BLOCKS.register("forge_seal",ForgeSeal::new);
    static final RegistryObject<Block> GLASS=BLOCKS.register("volcano_glass",()->
            new GlassBlock(Block.Properties.copy(Blocks.ORANGE_STAINED_GLASS).strength(2f).noOcclusion()));
    static final RegistryObject<Block> BENCH=BLOCKS.register("forge_upgrade_bench",()->
            new Block(Block.Properties.copy(Blocks.IRON_BLOCK).noOcclusion().lightLevel(s->10)){
                @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player p,
                                                       InteractionHand hand,BlockHitResult hit){
                    if(!level.isClientSide && p instanceof net.minecraft.server.level.ServerPlayer sp && !p.isSpectator())
                        ForgeGear.open(sp,pos);
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
            });
    private static RegistryObject<Block> stone(String id,int light){
        return BLOCKS.register(id,()->new Block(Block.Properties.copy(Blocks.POLISHED_BLACKSTONE_BRICKS)
                .lightLevel(s->light)));
    }
    static void register(IEventBus bus){
        for(var block:BLOCKS.getEntries())if(block!=SEAL)ITEMS.register(block.getId().getPath(),()->new BlockItem(block.get(),new Item.Properties()));
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}
