package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;

import java.util.List;

import static dev.solarion.WorldLibraryRules.DATA;

/** 21 original custom blocks, lighting, recessed 3D bookshelves, and arcane decor for the World Library. */
final class WorldLibraryBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);

    private static final DustParticleOptions CYAN_DUST = new DustParticleOptions(new Vector3f(0.45f, 0.89f, 1.0f), 0.72f);
    private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(new Vector3f(0.95f, 0.84f, 0.48f), 0.68f);

    static final RegistryObject<Block> IVORY_STONE = BLOCKS.register("library_ivory_stone", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.QUARTZ).mapColor(MapColor.SAND).strength(2.4f, 7.0f)));

    static final RegistryObject<Block> IVORY_BRICK = BLOCKS.register("library_ivory_brick", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.QUARTZ).mapColor(MapColor.SAND).strength(2.6f, 7.5f)));

    static final RegistryObject<Block> IVORY_STAIRS = BLOCKS.register("library_ivory_stairs", () ->
            new StairBlock(() -> IVORY_STONE.get().defaultBlockState(),
                    BlockBehaviour.Properties.copy(BlocksRef.QUARTZ).mapColor(MapColor.SAND).strength(2.4f, 7.0f)));

    static final RegistryObject<Block> IVORY_SLAB = BLOCKS.register("library_ivory_slab", () ->
            new SlabBlock(BlockBehaviour.Properties.copy(BlocksRef.QUARTZ).mapColor(MapColor.SAND).strength(2.4f, 7.0f)));

    static final RegistryObject<Block> SLATE_TILE = BLOCKS.register("library_slate_tile", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.DEEPSLATE_TILES).mapColor(MapColor.COLOR_BLUE).strength(2.8f, 8.0f)));

    static final RegistryObject<Block> GILDED_PILLAR = BLOCKS.register("library_gilded_pillar", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.copy(BlocksRef.QUARTZ).mapColor(MapColor.GOLD).strength(2.8f, 8.0f)));

    static final RegistryObject<Block> CARVED_CORNICE = BLOCKS.register("library_carved_cornice", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.QUARTZ).mapColor(MapColor.GOLD).strength(2.6f, 7.5f)));

    static final RegistryObject<Block> CARPET_INDIGO = BLOCKS.register("library_carpet_indigo", () ->
            new CarpetBlock(BlockBehaviour.Properties.copy(BlocksRef.BLUE_CARPET).mapColor(MapColor.COLOR_BLUE).strength(0.3f)));

    static final RegistryObject<Block> STAINED_GLASS = BLOCKS.register("library_stained_glass", () ->
            new LibraryGlassBlock(BlockBehaviour.Properties.copy(BlocksRef.BLUE_GLASS)
                    .mapColor(MapColor.COLOR_BLUE).noOcclusion().strength(1.2f, 4.0f)
                    .lightLevel(s -> DATA.lights().stainedGlass())));

    static final RegistryObject<Block> DOME_GLASS = BLOCKS.register("library_dome_glass", () ->
            new LibraryGlassBlock(BlockBehaviour.Properties.copy(BlocksRef.BLUE_GLASS)
                    .mapColor(MapColor.COLOR_PURPLE).noOcclusion().strength(1.8f, 6.0f)
                    .lightLevel(s -> DATA.lights().domeGlass())));

    static final RegistryObject<Block> BRASS_RAILING = BLOCKS.register("library_brass_railing", () ->
            new IronBarsBlock(BlockBehaviour.Properties.copy(BlocksRef.IRON_BARS)
                    .mapColor(MapColor.GOLD).noOcclusion().strength(2.2f, 6.0f).sound(SoundType.METAL)));

    static final RegistryObject<Block> WALNUT_PLANKS = BLOCKS.register("library_walnut_planks", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.DARK_OAK_PLANKS).mapColor(MapColor.COLOR_BROWN).strength(2.2f, 5.0f)));

    static final RegistryObject<Block> BOOKSHELF = BLOCKS.register("library_bookshelf", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.BOOKSHELF).mapColor(MapColor.COLOR_BROWN).strength(2.0f, 5.0f)));

    static final RegistryObject<Block> ARCANE_BOOKSHELF = BLOCKS.register("library_arcane_bookshelf", () ->
            new ArcaneBookshelfBlock(BlockBehaviour.Properties.copy(BlocksRef.BOOKSHELF)
                    .mapColor(MapColor.COLOR_PURPLE).strength(2.4f, 6.0f)
                    .lightLevel(s -> DATA.lights().arcaneBookshelf())));

    static final RegistryObject<Block> STAR_LANTERN = BLOCKS.register("library_star_lantern", () ->
            new StarLanternBlock(BlockBehaviour.Properties.copy(BlocksRef.LANTERN)
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).noOcclusion().strength(1.8f, 5.0f)
                    .lightLevel(s -> DATA.lights().starLantern())));

    static final RegistryObject<Block> CANDELABRA = BLOCKS.register("library_candelabra", () ->
            new CandelabraBlock(BlockBehaviour.Properties.copy(BlocksRef.LANTERN)
                    .mapColor(MapColor.GOLD).noOcclusion().strength(1.6f, 4.0f).sound(SoundType.METAL)
                    .lightLevel(s -> DATA.lights().candelabra())));

    static final RegistryObject<Block> RUNE_FLOOR_LAMP = BLOCKS.register("library_rune_floor_lamp", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.DEEPSLATE_TILES)
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.6f, 8.0f)
                    .lightLevel(s -> DATA.lights().runeLamp())));

    static final RegistryObject<Block> SIGIL_FLOOR = BLOCKS.register("library_sigil_floor", () ->
            new Block(BlockBehaviour.Properties.copy(BlocksRef.DEEPSLATE_TILES)
                    .mapColor(MapColor.GOLD).strength(3.0f, 9.0f)
                    .lightLevel(s -> DATA.lights().sigilFloor())));

    static final RegistryObject<Block> GRIMOIRE_LECTERN = BLOCKS.register("library_grimoire_lectern", () ->
            new GrimoireLecternBlock(BlockBehaviour.Properties.copy(BlocksRef.DARK_OAK_PLANKS)
                    .mapColor(MapColor.COLOR_BROWN).noOcclusion().strength(2.2f, 6.0f)
                    .lightLevel(s -> DATA.lights().lectern())));

    static final RegistryObject<Block> BOOK_STACK = BLOCKS.register("library_book_stack", () ->
            new BookStackBlock(BlockBehaviour.Properties.copy(BlocksRef.BOOKSHELF)
                    .mapColor(MapColor.COLOR_BLUE).noOcclusion().strength(0.8f, 2.0f)));

    static final RegistryObject<Block> CELESTIAL_ORRERY = BLOCKS.register("library_celestial_orrery", () ->
            new CelestialOrreryBlock(BlockBehaviour.Properties.copy(BlocksRef.IRON_BLOCK)
                    .mapColor(MapColor.GOLD).noOcclusion().strength(2.8f, 8.0f).sound(SoundType.METAL)
                    .lightLevel(s -> DATA.lights().orrery())));

    static final List<RegistryObject<Block>> ALL = List.of(
            IVORY_STONE, IVORY_BRICK, IVORY_STAIRS, IVORY_SLAB,
            SLATE_TILE, GILDED_PILLAR, CARVED_CORNICE, CARPET_INDIGO,
            STAINED_GLASS, DOME_GLASS, BRASS_RAILING, WALNUT_PLANKS,
            BOOKSHELF, ARCANE_BOOKSHELF, STAR_LANTERN, CANDELABRA,
            RUNE_FLOOR_LAMP, SIGIL_FLOOR, GRIMOIRE_LECTERN, BOOK_STACK,
            CELESTIAL_ORRERY
    );

    static void register(IEventBus bus) {
        for (var block : ALL) {
            ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
        }
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    /** Avoid verbose net.minecraft.world.level.block.Blocks prefix everywhere. */
    private static final class BlocksRef {
        static final Block QUARTZ = net.minecraft.world.level.block.Blocks.QUARTZ_BLOCK;
        static final Block DEEPSLATE_TILES = net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES;
        static final Block BLUE_CARPET = net.minecraft.world.level.block.Blocks.BLUE_CARPET;
        static final Block BLUE_GLASS = net.minecraft.world.level.block.Blocks.BLUE_STAINED_GLASS;
        static final Block IRON_BARS = net.minecraft.world.level.block.Blocks.IRON_BARS;
        static final Block DARK_OAK_PLANKS = net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS;
        static final Block BOOKSHELF = net.minecraft.world.level.block.Blocks.BOOKSHELF;
        static final Block LANTERN = net.minecraft.world.level.block.Blocks.LANTERN;
        static final Block IRON_BLOCK = net.minecraft.world.level.block.Blocks.IRON_BLOCK;
    }

    static final class LibraryGlassBlock extends GlassBlock {
        LibraryGlassBlock(Properties properties) {
            super(properties);
        }
    }

    static final class ArcaneBookshelfBlock extends Block {
        ArcaneBookshelfBlock(Properties properties) {
            super(properties);
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.09f) {
                level.addParticle(ParticleTypes.ENCHANT,
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.4,
                        pos.getY() + 0.5 + random.nextDouble() * 0.8,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.4,
                        (random.nextDouble() - 0.5) * 0.15,
                        0.08 + random.nextDouble() * 0.1,
                        (random.nextDouble() - 0.5) * 0.15);
            }
        }
    }

    static final class StarLanternBlock extends Block {
        static final BooleanProperty HANGING = BlockStateProperties.HANGING;
        private static final VoxelShape STAND_SHAPE = Shapes.or(
                Block.box(4.2, 0, 4.2, 11.8, 10.5, 11.8),
                Block.box(6.5, 10.5, 6.5, 9.5, 12.6, 9.5));
        private static final VoxelShape HANG_SHAPE = Shapes.or(
                Block.box(4.2, 1.0, 4.2, 11.8, 11.5, 11.8),
                Block.box(7.0, 11.5, 7.0, 9.0, 16.0, 9.0));

        StarLanternBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(HANGING, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(HANGING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            boolean hang = ctx.getClickedFace() == Direction.DOWN;
            return defaultBlockState().setValue(HANGING, hang);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return state.getValue(HANGING) ? HANG_SHAPE : STAND_SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.18f) {
                double y = state.getValue(HANGING) ? 0.35 : 0.28;
                level.addParticle(CYAN_DUST,
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.35,
                        pos.getY() + y + random.nextDouble() * 0.25,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.35,
                        0, 0.02, 0);
            }
        }
    }

    static final class CandelabraBlock extends Block {
        private static final VoxelShape SHAPE = Shapes.or(
                Block.box(4, 0, 4, 12, 3, 12),
                Block.box(7, 3, 7, 9, 14, 9),
                Block.box(2.5, 9, 7, 13.5, 13, 9),
                Block.box(7, 9, 2.5, 9, 13, 13.5));

        CandelabraBlock(Properties properties) {
            super(properties);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.22f) {
                double[][] tips = {{0.5, 0.99, 0.5}, {0.19, 0.89, 0.5}, {0.81, 0.89, 0.5}, {0.5, 0.89, 0.19}, {0.5, 0.89, 0.81}};
                double[] t = tips[random.nextInt(tips.length)];
                level.addParticle(random.nextBoolean() ? CYAN_DUST : GOLD_DUST,
                        pos.getX() + t[0], pos.getY() + t[1], pos.getZ() + t[2],
                        0, 0.015, 0);
            }
        }
    }

    static final class GrimoireLecternBlock extends HorizontalDirectionalBlock {
        private static final VoxelShape SHAPE = Shapes.or(
                Block.box(3, 0, 3, 13, 3, 13),
                Block.box(5.5, 3, 5.5, 10.5, 11, 10.5),
                Block.box(1.5, 10.5, 2, 14.5, 15.5, 14));

        GrimoireLecternBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.2f) {
                level.addParticle(ParticleTypes.ENCHANT,
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.6,
                        pos.getY() + 1.15 + random.nextDouble() * 0.35,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.6,
                        (random.nextDouble() - 0.5) * 0.08, 0.06, (random.nextDouble() - 0.5) * 0.08);
            }
        }
    }

    static final class BookStackBlock extends HorizontalDirectionalBlock {
        private static final VoxelShape SHAPE = Block.box(2, 0, 2.8, 14, 5.2, 13.2);

        BookStackBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }
    }

    static final class CelestialOrreryBlock extends Block {
        private static final VoxelShape SHAPE = Shapes.or(
                Block.box(3, 0, 3, 13, 3.2, 13),
                Block.box(6.5, 3.2, 6.5, 9.5, 5.2, 9.5),
                Block.box(2.2, 4.5, 2.2, 13.8, 16, 13.8));

        CelestialOrreryBlock(Properties properties) {
            super(properties);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.2f) {
                double a = random.nextDouble() * Math.PI * 2;
                level.addParticle(random.nextFloat() < 0.5f ? GOLD_DUST : CYAN_DUST,
                        pos.getX() + 0.5 + Math.cos(a) * 0.42,
                        pos.getY() + 0.65 + (random.nextDouble() - 0.5) * 0.35,
                        pos.getZ() + 0.5 + Math.sin(a) * 0.42,
                        0, 0.025, 0);
            }
        }
    }
}
