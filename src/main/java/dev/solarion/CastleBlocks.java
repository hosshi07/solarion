package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.function.Consumer;

/** High-contrast custom Gothic building blocks & 3D decor for Elisabeth's Castle. */
final class CastleBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, Solarion.ID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, Solarion.ID);

    static final RegistryObject<FluidType> BLOOD_FLUID_TYPE = FLUID_TYPES.register("crimson_blood", () ->
            new FluidType(FluidType.Properties.create()
                    .lightLevel(6)
                    .density(1400)
                    .viscosity(2200)
                    .temperature(310)) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        private static final ResourceLocation STILL = HereticForest.id("block/crimson_blood_still");
                        private static final ResourceLocation FLOW = HereticForest.id("block/crimson_blood_flow");

                        @Override public ResourceLocation getStillTexture() { return STILL; }
                        @Override public ResourceLocation getFlowingTexture() { return FLOW; }
                        @Override public int getTintColor() { return 0xFFFFFFFF; }
                    });
                }
            });

    static final RegistryObject<FlowingFluid> BLOOD_SOURCE = FLUIDS.register("crimson_blood",
            () -> new ForgeFlowingFluid.Source(bloodProperties()));
    static final RegistryObject<FlowingFluid> BLOOD_FLOWING = FLUIDS.register("flowing_crimson_blood",
            () -> new ForgeFlowingFluid.Flowing(bloodProperties()));

    static final RegistryObject<LiquidBlock> BLOOD_BLOCK = BLOCKS.register("crimson_blood", () ->
            new LiquidBlock(BLOOD_SOURCE, BlockBehaviour.Properties.copy(Blocks.WATER)
                    .mapColor(MapColor.COLOR_RED).lightLevel(s -> 6)));

    private static ForgeFlowingFluid.Properties bloodProperties() {
        return new ForgeFlowingFluid.Properties(BLOOD_FLUID_TYPE, BLOOD_SOURCE, BLOOD_FLOWING)
                .block(BLOOD_BLOCK)
                .slopeFindDistance(2)
                .levelDecreasePerBlock(2);
    }

    static final RegistryObject<Block> OBSIDIAN_ASHLAR = BLOCKS.register("obsidian_ashlar", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.POLISHED_BLACKSTONE_BRICKS)
                    .mapColor(MapColor.COLOR_BLACK).strength(2.4f, 8.0f)));

    static final RegistryObject<Block> GILDED_OBSIDIAN_TRIM = BLOCKS.register("gilded_obsidian_trim", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.GILDED_BLACKSTONE)
                    .mapColor(MapColor.GOLD).strength(2.6f, 8.0f)));

    static final RegistryObject<Block> CRIMSON_MARBLE_TILE = BLOCKS.register("crimson_marble_tile", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_TILES)
                    .mapColor(MapColor.CRIMSON_HYPHAE).strength(2.2f, 7.0f)));

    static final RegistryObject<Block> OBSIDIAN_PILLAR = BLOCKS.register("obsidian_pillar", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.POLISHED_BLACKSTONE)
                    .mapColor(MapColor.COLOR_BLACK).strength(2.6f, 8.0f)));

    static final RegistryObject<Block> BLOOD_SLATE_ROOF = BLOCKS.register("blood_slate_roof", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.RED_NETHER_BRICKS)
                    .mapColor(MapColor.NETHER).strength(2.2f, 7.0f)));

    static final RegistryObject<Block> CRIMSON_VELVET_CARPET = BLOCKS.register("crimson_velvet_carpet", () ->
            new CarpetBlock(BlockBehaviour.Properties.copy(Blocks.RED_CARPET)
                    .mapColor(MapColor.COLOR_RED).strength(0.3f)));

    static final RegistryObject<Block> CRIMSON_CARPET_STAIRS = BLOCKS.register("crimson_carpet_stairs", () ->
            new StairBlock(() -> OBSIDIAN_ASHLAR.get().defaultBlockState(),
                    BlockBehaviour.Properties.copy(Blocks.POLISHED_BLACKSTONE_STAIRS)
                            .mapColor(MapColor.COLOR_RED).strength(2.0f, 7.0f)));

    static final RegistryObject<Block> OBSIDIAN_CASTLE_STAIRS = BLOCKS.register("obsidian_castle_stairs", () ->
            new StairBlock(() -> OBSIDIAN_ASHLAR.get().defaultBlockState(),
                    BlockBehaviour.Properties.copy(Blocks.POLISHED_BLACKSTONE_STAIRS)
                            .mapColor(MapColor.COLOR_BLACK).strength(2.2f, 8.0f)));

    static final RegistryObject<Block> BLOODFLAME_LANTERN = BLOCKS.register("bloodflame_lantern", () ->
            new BloodflameLanternBlock(BlockBehaviour.Properties.copy(Blocks.SOUL_LANTERN)
                    .mapColor(MapColor.COLOR_RED).noOcclusion().lightLevel(s -> 14)));

    static final RegistryObject<Block> BLOODFLAME_BRAZIER = BLOCKS.register("bloodflame_brazier", () ->
            new BloodflameBrazierBlock(BlockBehaviour.Properties.copy(Blocks.POLISHED_BLACKSTONE)
                    .mapColor(MapColor.COLOR_RED).noOcclusion().lightLevel(s -> 15)));

    static final RegistryObject<Block> GOTHIC_CHANDELIER = BLOCKS.register("gothic_chandelier", () ->
            new GothicChandelierBlock(BlockBehaviour.Properties.copy(Blocks.LANTERN)
                    .mapColor(MapColor.GOLD).noOcclusion().lightLevel(s -> 15)));

    static final RegistryObject<Block> ARCANE_BOOKSHELF = BLOCKS.register("arcane_bookshelf", () ->
            new ArcaneBookshelfBlock(BlockBehaviour.Properties.copy(Blocks.BOOKSHELF)
                    .mapColor(MapColor.COLOR_PURPLE).lightLevel(s -> 7)));

    static final RegistryObject<Block> BLOODMOON_STAINED_GLASS = BLOCKS.register("bloodmoon_stained_glass", () ->
            new GlassBlock(BlockBehaviour.Properties.copy(Blocks.RED_STAINED_GLASS)
                    .mapColor(MapColor.COLOR_RED).noOcclusion().lightLevel(s -> 5)));

    static final RegistryObject<Block> CASTLE_BALUSTRADE = BLOCKS.register("castle_balustrade", () ->
            new IronBarsBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BARS)
                    .mapColor(MapColor.COLOR_BLACK).noOcclusion()));

    static final RegistryObject<Block> VAMPIRE_BANNER = BLOCKS.register("vampire_banner", () ->
            new VampireBannerBlock(BlockBehaviour.Properties.copy(Blocks.RED_WOOL)
                    .mapColor(MapColor.COLOR_RED).noOcclusion().noCollission().strength(0.6f)));

    static final RegistryObject<Block> ROYAL_PEDESTAL = BLOCKS.register("royal_pedestal", () ->
            new RoyalPedestalBlock(BlockBehaviour.Properties.copy(Blocks.GILDED_BLACKSTONE)
                    .mapColor(MapColor.GOLD).noOcclusion().lightLevel(s -> 8)));

    static final RegistryObject<Block> CRIMSON_LUMINA = BLOCKS.register("crimson_lumina", () ->
            new CrimsonLuminaBlock(BlockBehaviour.Properties.copy(Blocks.SHROOMLIGHT)
                    .mapColor(MapColor.COLOR_RED).lightLevel(s -> 15)));

    static final RegistryObject<Block> BLOOD_VELVET_BLOCK = BLOCKS.register("blood_velvet_block", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.RED_WOOL)
                    .mapColor(MapColor.COLOR_RED).strength(0.9f)));

    static final RegistryObject<Block> ELISABETH_THRONE_CREST = BLOCKS.register("elisabeth_throne_crest", () ->
            new ThroneCrestBlock(BlockBehaviour.Properties.copy(Blocks.GILDED_BLACKSTONE)
                    .mapColor(MapColor.GOLD).noOcclusion().lightLevel(s -> 12)));

    static final RegistryObject<Block> GREAT_DOOR_BARRIER = BLOCKS.register("great_door_barrier", () ->
            new GreatDoorBarrierBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((s, l, p, t) -> false)
                    .isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false)));

    static void register(IEventBus bus) {
        for (var entry : List.of(
                OBSIDIAN_ASHLAR, GILDED_OBSIDIAN_TRIM, CRIMSON_MARBLE_TILE, OBSIDIAN_PILLAR,
                BLOOD_SLATE_ROOF, CRIMSON_VELVET_CARPET, CRIMSON_CARPET_STAIRS, OBSIDIAN_CASTLE_STAIRS,
                BLOODFLAME_LANTERN, BLOODFLAME_BRAZIER, GOTHIC_CHANDELIER, ARCANE_BOOKSHELF,
                BLOODMOON_STAINED_GLASS, CASTLE_BALUSTRADE, VAMPIRE_BANNER, ROYAL_PEDESTAL,
                CRIMSON_LUMINA, BLOOD_VELVET_BLOCK, ELISABETH_THRONE_CREST)) {
            ITEMS.register(entry.getId().getPath(), () -> new BlockItem(entry.get(), new Item.Properties()));
        }
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    static final class CrimsonLuminaBlock extends Block {
        CrimsonLuminaBlock(Properties properties) {
            super(properties);
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.12f) {
                level.addParticle(HereticForest.CRIMSON_GLYPH.get(),
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.1,
                        pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 1.1,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.1,
                        0, 0.015, 0);
            }
        }
    }

    static final class ThroneCrestBlock extends HorizontalDirectionalBlock {
        private static final VoxelShape SHAPE = Block.box(0, 0, 2, 16, 16, 14);

        ThroneCrestBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }
    }

    static final class BloodflameLanternBlock extends LanternBlock {
        BloodflameLanternBlock(Properties properties) {
            super(properties);
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.3f) {
                double y = state.getValue(HANGING) ? pos.getY() + 0.36 : pos.getY() + 0.28;
                level.addParticle(HereticForest.CRIMSON_GLYPH.get(),
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.16,
                        y,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.16,
                        0, 0.025, 0);
            }
            if (random.nextFloat() < 0.15) {
                level.addParticle(ParticleTypes.SMOKE,
                        pos.getX() + 0.5, pos.getY() + 0.58, pos.getZ() + 0.5, 0, 0.02, 0);
            }
        }
    }

    static final class BloodflameBrazierBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 15, 14);

        BloodflameBrazierBlock(Properties properties) {
            super(properties);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 0.92;
            double cz = pos.getZ() + 0.5;
            if (random.nextFloat() < 0.55f) {
                level.addParticle(HereticForest.CRIMSON_GLYPH.get(),
                        cx + (random.nextDouble() - 0.5) * 0.38,
                        cy + random.nextDouble() * 0.2,
                        cz + (random.nextDouble() - 0.5) * 0.38,
                        (random.nextDouble() - 0.5) * 0.01, 0.045, (random.nextDouble() - 0.5) * 0.01);
            }
            if (random.nextFloat() < 0.35f) {
                level.addParticle(ParticleTypes.LARGE_SMOKE,
                        cx + (random.nextDouble() - 0.5) * 0.22,
                        cy + 0.12,
                        cz + (random.nextDouble() - 0.5) * 0.22,
                        0, 0.03, 0);
            }
        }
    }

    static final class GothicChandelierBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

        GothicChandelierBlock(Properties properties) {
            super(properties);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.45f) {
                double a = random.nextDouble() * Math.PI * 2;
                double r = 0.85;
                level.addParticle(HereticForest.CRIMSON_GLYPH.get(),
                        pos.getX() + 0.5 + Math.cos(a) * r,
                        pos.getY() + 0.62,
                        pos.getZ() + 0.5 + Math.sin(a) * r,
                        0, 0.02, 0);
            }
        }
    }

    static final class ArcaneBookshelfBlock extends Block {
        ArcaneBookshelfBlock(Properties properties) {
            super(properties);
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.18f) {
                double dx = (random.nextDouble() - 0.5) * 1.1;
                double dy = random.nextDouble();
                double dz = (random.nextDouble() - 0.5) * 1.1;
                level.addParticle(random.nextBoolean() ? ParticleTypes.ENCHANT : HereticForest.CRIMSON_GLYPH.get(),
                        pos.getX() + 0.5 + dx, pos.getY() + dy, pos.getZ() + 0.5 + dz,
                        0, 0.02, 0);
            }
        }
    }

    static final class VampireBannerBlock extends HorizontalDirectionalBlock {
        private static final VoxelShape NORTH = Block.box(1, 0, 14, 15, 16, 16);
        private static final VoxelShape SOUTH = Block.box(1, 0, 0, 15, 16, 2);
        private static final VoxelShape WEST = Block.box(14, 0, 1, 16, 16, 15);
        private static final VoxelShape EAST = Block.box(0, 0, 1, 2, 16, 15);

        VampireBannerBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return switch (state.getValue(FACING)) {
                case NORTH -> NORTH;
                case WEST -> WEST;
                case EAST -> EAST;
                default -> SOUTH;
            };
        }
    }

    static final class RoyalPedestalBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

        RoyalPedestalBlock(Properties properties) {
            super(properties);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.22f) {
                level.addParticle(HereticForest.CRIMSON_GLYPH.get(),
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.45,
                        pos.getY() + 1.05,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.45,
                        0, 0.025, 0);
            }
        }
    }

    static final class GreatDoorBarrierBlock extends Block {
        GreatDoorBarrierBlock(Properties properties) {
            super(properties);
        }

        @Override public RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return Shapes.empty();
        }

        @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return Shapes.block();
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return Shapes.block();
        }

        @Override public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
            return false;
        }

        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                                 InteractionHand hand, BlockHitResult hit) {
            if (!level.isClientSide) {
                var doors = level.getEntitiesOfClass(CastleStage3.CastleGreatDoor.class, new AABB(pos).inflate(12.0));
                if (!doors.isEmpty()) {
                    doors.get(0).interactFromBlock(player);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
}
