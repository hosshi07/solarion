package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Content registrations for the Abandoned Shrine (荒れた神社) sub-dungeon. */
final class ShrineDungeon {
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Solarion.ID);

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Solarion.ID, path);
    }

    // -----------------------------------------------------------------------
    // 19 Weathered Japanese Horror Shrine Blocks (32x32 textures & sculpted 3D)
    // -----------------------------------------------------------------------
    static final RegistryObject<Block> VERMILION_PILLAR = block("shrine_vermilion_pillar", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(2.6f, 6.0f).sound(SoundType.WOOD)));

    static final RegistryObject<Block> WEATHERED_PLANKS = block("shrine_weathered_planks", () ->
            new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PODZOL).strength(2.2f, 4.5f).sound(SoundType.WOOD)));

    static final RegistryObject<Block> MOSSY_STONE = block("shrine_mossy_stone", () ->
            new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(2.4f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.STONE)));

    static final RegistryObject<Block> ROOF_TILE = block("shrine_roof_tile", () ->
            new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE).strength(2.5f, 6.5f).sound(SoundType.DEEPSLATE_TILES)));

    static final RegistryObject<Block> STONE_LANTERN = block("shrine_stone_lantern", () ->
            new ShrineStoneLanternBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(2.0f, 5.0f).noOcclusion().sound(SoundType.STONE)
                    .lightLevel(s -> switch (s.getValue(ShrineStoneLanternBlock.STATE)) {
                        case 1 -> 12;
                        case 2 -> 15;
                        default -> 7;
                    })));

    static final RegistryObject<Block> SHIMENAWA = block("shrine_shimenawa", () ->
            new ShrineShimenawaBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(0.6f, 1.0f).noCollission().noOcclusion().sound(SoundType.GRASS)));

    static final RegistryObject<Block> SEAL_BARRIER = block("shrine_seal_barrier", () ->
            new ShrineSealBarrierBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE).strength(-1.0f, 3600000.0f).noLootTable()
                    .noOcclusion().lightLevel(s -> 10).sound(SoundType.AMETHYST)));

    static final RegistryObject<Block> FOXFIRE_BRAZIER = block("shrine_foxfire_brazier", () ->
            new ShrineFoxfireBrazierBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.8f, 4.0f).noOcclusion()
                    .lightLevel(s -> 13).sound(SoundType.STONE)));

    static final RegistryObject<Block> TREASURE_CHEST = block("shrine_treasure_chest", () ->
            new ShrineTreasureChestBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(-1.0f, 3600000.0f).noLootTable()
                    .noOcclusion().lightLevel(s -> 6).sound(SoundType.WOOD)));

    static final RegistryObject<Block> MOSSY_STAIRS = block("shrine_mossy_stairs", () ->
            new StairBlock(() -> MOSSY_STONE.get().defaultBlockState(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(2.4f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.STONE)));

    static final RegistryObject<Block> MOSSY_SLAB = block("shrine_mossy_slab", () ->
            new SlabBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(2.4f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.STONE)));

    static final RegistryObject<Block> ROOF_STAIRS = block("shrine_roof_stairs", () ->
            new StairBlock(() -> ROOF_TILE.get().defaultBlockState(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE).strength(2.5f, 6.5f).sound(SoundType.DEEPSLATE_TILES)));

    static final RegistryObject<Block> ROOF_SLAB = block("shrine_roof_slab", () ->
            new SlabBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE).strength(2.5f, 6.5f).sound(SoundType.DEEPSLATE_TILES)));

    static final RegistryObject<Block> TORII_BEAM = block("shrine_torii_beam", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(2.8f, 6.5f).sound(SoundType.WOOD)));

    static final RegistryObject<Block> OFUDA_PILLAR = block("shrine_ofuda_pillar", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(2.6f, 6.0f).lightLevel(s -> 4).sound(SoundType.WOOD)));

    static final RegistryObject<Block> CEDAR_LATTICE = block("shrine_cedar_lattice", () ->
            new ShrineCedarLatticeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PODZOL).strength(1.5f, 3.0f).noOcclusion().sound(SoundType.WOOD)));

    static final RegistryObject<Block> KOMAINU = block("shrine_komainu", () ->
            new ShrineKomainuBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(3.0f, 8.0f).noOcclusion().lightLevel(s -> 4).sound(SoundType.STONE)));

    static final RegistryObject<Block> OFFERING_BOX = block("shrine_offering_box", () ->
            new ShrineOfferingBoxBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PODZOL).strength(2.2f, 5.0f).noOcclusion().sound(SoundType.WOOD)));

    static final RegistryObject<Block> EMA_RACK = block("shrine_ema_rack", () ->
            new ShrineEmaRackBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PODZOL).strength(1.8f, 3.5f).noOcclusion().sound(SoundType.WOOD)));

    static final RegistryObject<Block> GRAVEL = block("shrine_gravel", () ->
            new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(0.9f, 1.5f).sound(SoundType.GRAVEL)));

    private static <T extends Block> RegistryObject<T> block(String name, java.util.function.Supplier<T> sup) {
        RegistryObject<T> reg = BLOCKS.register(name, sup);
        ITEMS.register(name, () -> new BlockItem(reg.get(), new Item.Properties()));
        return reg;
    }

    // -----------------------------------------------------------------------
    // Rewards
    // -----------------------------------------------------------------------
    static final RegistryObject<Item> SHRINE_FOX_FORM = ITEMS.register("shrine_fox_form", ShrineFoxFormItem::new);
    static final RegistryObject<Item> SHRINE_MATERIAL = ITEMS.register("shrine_material",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // -----------------------------------------------------------------------
    // 10 Entity Types (7 brief IDs + 3 helpers)
    // -----------------------------------------------------------------------
    static final RegistryObject<EntityType<ShrineEntities.ShrineOniEntity>> ONI = ENTITIES.register("shrine_oni", () ->
            EntityType.Builder.of(ShrineEntities.ShrineOniEntity::new, MobCategory.MONSTER)
                    .sized(ShrineMobsRules.DATA.oni().width(), ShrineMobsRules.DATA.oni().height())
                    .clientTrackingRange(10).build(id("shrine_oni").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineTenguEntity>> TENGU = ENTITIES.register("shrine_tengu", () ->
            EntityType.Builder.of(ShrineEntities.ShrineTenguEntity::new, MobCategory.MONSTER)
                    .sized(ShrineMobsRules.DATA.tengu().width(), ShrineMobsRules.DATA.tengu().height())
                    .clientTrackingRange(10).build(id("shrine_tengu").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineKappaEntity>> KAPPA = ENTITIES.register("shrine_kappa", () ->
            EntityType.Builder.of(ShrineEntities.ShrineKappaEntity::new, MobCategory.MONSTER)
                    .sized(ShrineMobsRules.DATA.kappa().width(), ShrineMobsRules.DATA.kappa().height())
                    .clientTrackingRange(10).build(id("shrine_kappa").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineLanternEntity>> LANTERN = ENTITIES.register("shrine_lantern", () ->
            EntityType.Builder.of(ShrineEntities.ShrineLanternEntity::new, MobCategory.MONSTER)
                    .sized(ShrineMobsRules.DATA.lantern().width(), ShrineMobsRules.DATA.lantern().height())
                    .clientTrackingRange(10).build(id("shrine_lantern").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineUmbrellaEntity>> UMBRELLA = ENTITIES.register("shrine_umbrella", () ->
            EntityType.Builder.of(ShrineEntities.ShrineUmbrellaEntity::new, MobCategory.MONSTER)
                    .sized(ShrineMobsRules.DATA.umbrella().width(), ShrineMobsRules.DATA.umbrella().height())
                    .clientTrackingRange(10).build(id("shrine_umbrella").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineOneEyeEntity>> ONE_EYE = ENTITIES.register("shrine_one_eye", () ->
            EntityType.Builder.of(ShrineEntities.ShrineOneEyeEntity::new, MobCategory.MONSTER)
                    .sized(ShrineMobsRules.DATA.oneEye().width(), ShrineMobsRules.DATA.oneEye().height())
                    .clientTrackingRange(10).build(id("shrine_one_eye").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineNineTailsEntity>> NINE_TAILS = ENTITIES.register("shrine_nine_tails", () ->
            EntityType.Builder.of(ShrineEntities.ShrineNineTailsEntity::new, MobCategory.MONSTER)
                    .sized(ShrineMobsRules.DATA.nineTails().width(), ShrineMobsRules.DATA.nineTails().height())
                    .fireImmune().clientTrackingRange(12).build(id("shrine_nine_tails").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineFoxCloneEntity>> FOX_CLONE = ENTITIES.register("shrine_fox_clone", () ->
            EntityType.Builder.of(ShrineEntities.ShrineFoxCloneEntity::new, MobCategory.MONSTER)
                    .sized(1.15f, 1.85f).noSave().noSummon().clientTrackingRange(10)
                    .build(id("shrine_fox_clone").toString()));

    static final RegistryObject<EntityType<ShrineFoxForm.ShrineFoxAllyEntity>> FOX_ALLY = ENTITIES.register("shrine_fox_ally", () ->
            EntityType.Builder.of(ShrineFoxForm.ShrineFoxAllyEntity::new, MobCategory.CREATURE)
                    .sized(1.10f, 1.75f).noSave().noSummon().clientTrackingRange(10)
                    .build(id("shrine_fox_ally").toString()));

    static final RegistryObject<EntityType<ShrineEntities.ShrineFoxfireOrb>> FOXFIRE_ORB = ENTITIES.register("shrine_foxfire_orb", () ->
            EntityType.Builder.<ShrineEntities.ShrineFoxfireOrb>of(ShrineEntities.ShrineFoxfireOrb::new, MobCategory.MISC)
                    .sized(0.45f, 0.45f).clientTrackingRange(8).updateInterval(1).noSave()
                    .build(id("shrine_foxfire_orb").toString()));

    // -----------------------------------------------------------------------
    // 4 Bespoke Stable Audio SFX
    // -----------------------------------------------------------------------
    static final RegistryObject<SoundEvent> SFX_SEAL_BREAK = sound("shrine_seal_break");
    static final RegistryObject<SoundEvent> SFX_FOX_ROAR = sound("shrine_fox_roar");
    static final RegistryObject<SoundEvent> SFX_FOXFIRE = sound("shrine_foxfire");
    static final RegistryObject<SoundEvent> SFX_TAIL_SWEEP = sound("shrine_tail_sweep");

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }

    static void register(IEventBus bus) {
        ITEMS.register("shrine_oni_spawn_egg", () -> new ForgeSpawnEggItem(ONI, 0x8E1E1E, 0xE6B836, new Item.Properties()));
        ITEMS.register("shrine_tengu_spawn_egg", () -> new ForgeSpawnEggItem(TENGU, 0xA81E1C, 0x1A1E36, new Item.Properties()));
        ITEMS.register("shrine_kappa_spawn_egg", () -> new ForgeSpawnEggItem(KAPPA, 0x3E6C36, 0x52D6F5, new Item.Properties()));
        ITEMS.register("shrine_lantern_spawn_egg", () -> new ForgeSpawnEggItem(LANTERN, 0xB89468, 0xFFD24A, new Item.Properties()));
        ITEMS.register("shrine_umbrella_spawn_egg", () -> new ForgeSpawnEggItem(UMBRELLA, 0x941C22, 0xE8DCC8, new Item.Properties()));
        ITEMS.register("shrine_one_eye_spawn_egg", () -> new ForgeSpawnEggItem(ONE_EYE, 0x30384E, 0xF5D258, new Item.Properties()));
        ITEMS.register("shrine_nine_tails_spawn_egg", () -> new ForgeSpawnEggItem(NINE_TAILS, 0xF2F0F6, 0xDC2C3E, new Item.Properties()));

        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        bus.addListener(ShrineDungeon::attributes);
        bus.addListener(ShrineDungeon::setup);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ONI.get(), ShrineEntities.ShrineOniEntity.attributes());
        event.put(TENGU.get(), ShrineEntities.ShrineTenguEntity.attributes());
        event.put(KAPPA.get(), ShrineEntities.ShrineKappaEntity.attributes());
        event.put(LANTERN.get(), ShrineEntities.ShrineLanternEntity.attributes());
        event.put(UMBRELLA.get(), ShrineEntities.ShrineUmbrellaEntity.attributes());
        event.put(ONE_EYE.get(), ShrineEntities.ShrineOneEyeEntity.attributes());
        event.put(NINE_TAILS.get(), ShrineEntities.ShrineNineTailsEntity.attributes());
        event.put(FOX_CLONE.get(), ShrineEntities.ShrineFoxCloneEntity.attributes());
        event.put(FOX_ALLY.get(), ShrineFoxForm.ShrineFoxAllyEntity.attributes());
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> ShrineContent.install(new ShrineArchitecture()));
    }

    // -----------------------------------------------------------------------
    // Custom Block Classes
    // -----------------------------------------------------------------------
    static final class ShrineStoneLanternBlock extends Block {
        static final IntegerProperty STATE = IntegerProperty.create("state", 0, 2);
        private static final VoxelShape SHAPE = Shapes.or(
                Block.box(2.5, 0, 2.5, 13.5, 3, 13.5),
                Block.box(4.8, 3, 4.8, 11.2, 12, 11.2),
                Block.box(1, 12, 1, 15, 16, 15));

        ShrineStoneLanternBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(STATE, 1));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(STATE);
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }
    }

    static final class ShrineShimenawaBlock extends HorizontalDirectionalBlock {
        static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape NS = Block.box(0, 1, 5.5, 16, 15, 10.5);
        private static final VoxelShape EW = Block.box(5.5, 1, 0, 10.5, 15, 16);

        ShrineShimenawaBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return s.getValue(FACING).getAxis() == Direction.Axis.X ? EW : NS;
        }
    }

    static final class ShrineSealBarrierBlock extends Block {
        ShrineSealBarrierBlock(Properties props) { super(props); }

        @Override public boolean skipRendering(BlockState s, BlockState adj, Direction dir) {
            return adj.is(this) || super.skipRendering(s, adj, dir);
        }
    }

    static final class ShrineFoxfireBrazierBlock extends Block {
        private static final VoxelShape SHAPE = Shapes.or(
                Block.box(3.5, 0, 3.5, 12.5, 5, 12.5),
                Block.box(2.2, 5, 2.2, 13.8, 8.2, 13.8));

        ShrineFoxfireBrazierBlock(Properties props) { super(props); }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }
    }

    static final class ShrineTreasureChestBlock extends HorizontalDirectionalBlock {
        static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape SHAPE = Block.box(0.5, 0, 0.5, 15.5, 14, 15.5);

        ShrineTreasureChestBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }
    }

    static final class ShrineCedarLatticeBlock extends HorizontalDirectionalBlock {
        static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape NS = Block.box(0, 0, 6.5, 16, 16, 9.5);
        private static final VoxelShape EW = Block.box(6.5, 0, 0, 9.5, 16, 16);

        ShrineCedarLatticeBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return s.getValue(FACING).getAxis() == Direction.Axis.X ? EW : NS;
        }
    }

    static final class ShrineKomainuBlock extends HorizontalDirectionalBlock {
        static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape SHAPE = Shapes.or(
                Block.box(2, 0, 2, 14, 3, 14),
                Block.box(4, 3, 2, 12, 16, 14));

        ShrineKomainuBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }
    }

    static final class ShrineOfferingBoxBlock extends HorizontalDirectionalBlock {
        static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape NS = Block.box(1, 0, 2.5, 15, 12.5, 13.5);
        private static final VoxelShape EW = Block.box(2.5, 0, 1, 13.5, 12.5, 15);

        ShrineOfferingBoxBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return s.getValue(FACING).getAxis() == Direction.Axis.X ? EW : NS;
        }
    }

    static final class ShrineEmaRackBlock extends HorizontalDirectionalBlock {
        static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape NS = Block.box(0, 0, 4.5, 16, 16, 11.5);
        private static final VoxelShape EW = Block.box(4.5, 0, 0, 11.5, 16, 16);

        ShrineEmaRackBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return s.getValue(FACING).getAxis() == Direction.Axis.X ? EW : NS;
        }
    }

    static final class ShrineFoxFormItem extends FormItem {
        ShrineFoxFormItem() { super(ShrineFoxForm.ID); }

        @Override public Rarity getRarity(ItemStack stack) { return Rarity.EPIC; }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.solarion.shrine_fox_form.desc"));
            super.appendHoverText(stack, level, lines, flag);
        }
    }

    private ShrineDungeon() {}
}
