package dev.solarion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Original purple-themed building blocks and bioluminescent flora for the Deep Sea Sunken City. */
final class DeepSeaBlocks {
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);

    private static BlockBehaviour.Properties stone(MapColor color, float destroy, float blast, SoundType sound, int light) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .strength(destroy, blast)
                .sound(sound)
                .lightLevel(s -> light);
    }

    private static RegistryObject<Block> reg(String id, java.util.function.Supplier<Block> factory) {
        var block = BLOCKS.register(id, factory);
        ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    // Solid masonry & royal purple trims
    static final RegistryObject<Block> ABYSSAL_STONE = reg("deep_sea_abyssal_stone",
            () -> new Block(stone(MapColor.COLOR_BLUE, 3.0f, 9.0f, SoundType.DEEPSLATE, 0)));
    static final RegistryObject<Block> VIOLET_BRICK = reg("deep_sea_violet_brick",
            () -> new Block(stone(MapColor.COLOR_PURPLE, 2.8f, 8.0f, SoundType.DEEPSLATE_BRICKS, 0)));
    static final RegistryObject<Block> CRACKED_BRICK = reg("deep_sea_cracked_brick",
            () -> new Block(stone(MapColor.COLOR_PURPLE, 2.4f, 6.5f, SoundType.DEEPSLATE_BRICKS, 0)));
    static final RegistryObject<Block> VIOLET_BRICK_STAIRS = reg("deep_sea_violet_brick_stairs",
            () -> new StairBlock(() -> VIOLET_BRICK.get().defaultBlockState(),
                    stone(MapColor.COLOR_PURPLE, 2.8f, 8.0f, SoundType.DEEPSLATE_BRICKS, 0)));
    static final RegistryObject<Block> VIOLET_BRICK_SLAB = reg("deep_sea_violet_brick_slab",
            () -> new SlabBlock(stone(MapColor.COLOR_PURPLE, 2.8f, 8.0f, SoundType.DEEPSLATE_BRICKS, 0)));
    static final RegistryObject<Block> CARVED_RELIEF = reg("deep_sea_carved_relief",
            () -> new Block(stone(MapColor.COLOR_PURPLE, 3.0f, 8.5f, SoundType.DEEPSLATE_BRICKS, 2)));
    static final RegistryObject<Block> PILLAR = reg("deep_sea_pillar",
            () -> new RotatedPillarBlock(stone(MapColor.COLOR_PURPLE, 3.0f, 8.5f, SoundType.DEEPSLATE_BRICKS, 0)));
    static final RegistryObject<Block> GILDED_CORNICE = reg("deep_sea_gilded_cornice",
            () -> new Block(stone(MapColor.COLOR_PURPLE, 3.0f, 9.0f, SoundType.AMETHYST, 2)));
    static final RegistryObject<Block> MOSAIC_TILE = reg("deep_sea_mosaic_tile",
            () -> new Block(stone(MapColor.COLOR_MAGENTA, 2.6f, 7.5f, SoundType.DEEPSLATE_TILES, 2)));
    static final RegistryObject<Block> CANAL_MARKER = reg("deep_sea_canal_marker",
            () -> new Block(stone(MapColor.COLOR_MAGENTA, 2.6f, 7.5f, SoundType.AMETHYST, 8)));

    // Scalloped violet palace roofing
    static final RegistryObject<Block> SHELL_ROOF = reg("deep_sea_shell_roof",
            () -> new Block(stone(MapColor.COLOR_MAGENTA, 2.5f, 7.0f, SoundType.DEEPSLATE_TILES, 0)));
    static final RegistryObject<Block> SHELL_ROOF_STAIRS = reg("deep_sea_shell_roof_stairs",
            () -> new StairBlock(() -> SHELL_ROOF.get().defaultBlockState(),
                    stone(MapColor.COLOR_MAGENTA, 2.5f, 7.0f, SoundType.DEEPSLATE_TILES, 0)));
    static final RegistryObject<Block> SHELL_ROOF_SLAB = reg("deep_sea_shell_roof_slab",
            () -> new SlabBlock(stone(MapColor.COLOR_MAGENTA, 2.5f, 7.0f, SoundType.DEEPSLATE_TILES, 0)));

    // Translucent palace glazing
    static final RegistryObject<Block> STAINED_GLASS = reg("deep_sea_stained_glass",
            () -> new GlassBlock(stone(MapColor.COLOR_PURPLE, 0.8f, 2.0f, SoundType.GLASS, 3).noOcclusion()));

    // Sculpted waterloggable fixtures & bioluminescent deep-sea flora
    static final RegistryObject<Block> BALUSTRADE = reg("deep_sea_balustrade",
            () -> new WaterloggedDecorBlock(stone(MapColor.COLOR_PURPLE, 2.2f, 6.0f, SoundType.DEEPSLATE_BRICKS, 0).noOcclusion(),
                    Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0)));
    static final RegistryObject<Block> VIOLET_LANTERN = reg("deep_sea_violet_lantern",
            () -> new WaterloggedDecorBlock(stone(MapColor.COLOR_MAGENTA, 1.5f, 5.0f, SoundType.LANTERN, 14).noOcclusion(),
                    Block.box(4.0, 0.0, 4.0, 12.0, 14.0, 12.0)));
    static final RegistryObject<Block> AMETHYST_BRAZIER = reg("deep_sea_amethyst_brazier",
            () -> new WaterloggedDecorBlock(stone(MapColor.COLOR_MAGENTA, 2.0f, 6.0f, SoundType.AMETHYST, 15).noOcclusion(),
                    Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0)));
    static final RegistryObject<Block> LUMINOUS_CORAL = reg("deep_sea_luminous_coral",
            () -> new WaterloggedDecorBlock(stone(MapColor.COLOR_MAGENTA, 0.3f, 0.5f, SoundType.CORAL_BLOCK, 11).noCollission().noOcclusion().instabreak(),
                    Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0)));
    static final RegistryObject<Block> ABYSS_ANEMONE = reg("deep_sea_abyss_anemone",
            () -> new WaterloggedDecorBlock(stone(MapColor.COLOR_PURPLE, 0.3f, 0.5f, SoundType.WET_GRASS, 12).noCollission().noOcclusion().instabreak(),
                    Block.box(3.0, 0.0, 3.0, 13.0, 11.0, 13.0)));
    static final RegistryObject<Block> PEARL_ORB = reg("deep_sea_pearl_orb",
            () -> new WaterloggedDecorBlock(stone(MapColor.COLOR_MAGENTA, 1.6f, 6.0f, SoundType.AMETHYST, 15).noOcclusion(),
                    Block.box(3.0, 2.0, 3.0, 13.0, 14.0, 13.0)));

    static final List<String> ALL_IDS = DeepSeaArchitecture.ALL_BLOCK_IDS;

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    static final class WaterloggedDecorBlock extends Block implements SimpleWaterloggedBlock {
        static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
        private final VoxelShape shape;

        WaterloggedDecorBlock(BlockBehaviour.Properties props, VoxelShape shape) {
            super(props);
            this.shape = shape;
            registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return shape;
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            boolean water = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
            return defaultBlockState().setValue(WATERLOGGED, water);
        }

        @Override public FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
        }

        @Override public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor,
                                                LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
            if (state.getValue(WATERLOGGED)) {
                level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            }
            return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(WATERLOGGED);
        }
    }

    private DeepSeaBlocks() {}
}
