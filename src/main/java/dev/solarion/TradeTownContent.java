package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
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
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Content-side registrations & one-time construction for the Emerald Trade Town.
 * Intentionally keeps Codex's TradeTown / TradeCatalog / TradeMenu / EmeraldCounts untouched.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID)
final class TradeTownContent {
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Solarion.ID, path);
    }

    // -----------------------------------------------------------------------
    // 16+ Custom 32x32 Architectural & Shop Blocks
    // -----------------------------------------------------------------------
    static final RegistryObject<Block> PLASTER_WALL = block("trade_plaster_wall", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(2.0f, 5.0f).sound(SoundType.STONE)));
    static final RegistryObject<Block> TIMBER_BEAM = block("trade_timber_beam", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.2f, 5.0f).sound(SoundType.WOOD)));
    static final RegistryObject<Block> STONE_PLINTH = block("trade_stone_plinth", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.6f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    static final RegistryObject<Block> COBBLE = block("trade_cobble", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.2f, 6.0f).sound(SoundType.STONE)));
    static final RegistryObject<Block> COBBLE_MOSAIC = block("trade_cobble_mosaic", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD).strength(2.4f, 6.0f).sound(SoundType.STONE)));
    static final RegistryObject<Block> ROOF_TILE = block("trade_roof_tile", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(2.2f, 5.5f).sound(SoundType.DEEPSLATE_TILES)));
    static final RegistryObject<Block> ROOF_STAIRS = block("trade_roof_stairs", () ->
            new StairBlock(() -> ROOF_TILE.get().defaultBlockState(), BlockBehaviour.Properties.copy(ROOF_TILE.get())));
    static final RegistryObject<Block> ROOF_SLAB = block("trade_roof_slab", () ->
            new SlabBlock(BlockBehaviour.Properties.copy(ROOF_TILE.get())));

    static final RegistryObject<Block> AWNING_EMERALD = block("trade_awning_emerald", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.8f, 1.5f).sound(SoundType.WOOL)));
    static final RegistryObject<Block> AWNING_COBALT = block("trade_awning_cobalt", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.8f, 1.5f).sound(SoundType.WOOL)));
    static final RegistryObject<Block> AWNING_PLUM = block("trade_awning_plum", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.8f, 1.5f).sound(SoundType.WOOL)));
    static final RegistryObject<Block> AWNING_OCHRE = block("trade_awning_ochre", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.8f, 1.5f).sound(SoundType.WOOL)));

    static final RegistryObject<Block> COUNTER = block("trade_counter", () ->
            new FacingBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.2f, 5.0f).noOcclusion().sound(SoundType.WOOD),
                    Block.box(0, 0, 0, 16, 16, 16)));
    static final RegistryObject<Block> SIGN_CONSUMABLES = block("trade_sign_consumables", () ->
            new ShopSignBlock());
    static final RegistryObject<Block> SIGN_MATERIALS = block("trade_sign_materials", () ->
            new ShopSignBlock());
    static final RegistryObject<Block> SIGN_BOOKS = block("trade_sign_books", () ->
            new ShopSignBlock());
    static final RegistryObject<Block> SIGN_UTILITIES = block("trade_sign_utilities", () ->
            new ShopSignBlock());

    static final RegistryObject<Block> STREETLAMP = block("trade_streetlamp", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 5.0f)
                    .noOcclusion().lightLevel(s -> 15).sound(SoundType.LANTERN)) {
                private final VoxelShape shape = Shapes.or(
                        Block.box(5, 0, 5, 11, 2, 11),
                        Block.box(4.5, 6, 4.5, 11.5, 14.5, 11.5));
                @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
                    return shape;
                }
            });

    static final RegistryObject<Block> SPIRIT_LIGHT = BLOCKS.register("trade_spirit_light", () ->
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(0.1f)
                    .noCollission().noOcclusion().instabreak().lightLevel(s -> 15).sound(SoundType.AMETHYST)) {
                private final VoxelShape shape = Block.box(5, 5, 5, 11, 11, 11);
                @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
                    return shape;
                }
            });

    // -----------------------------------------------------------------------
    // 5 Non-Craftable Utility Items (NO crafting recipes!)
    // -----------------------------------------------------------------------
    static final RegistryObject<Item> MERCHANT_SATCHEL = ITEMS.register("merchant_satchel",
            () -> new TradeUtilityItems.MerchantSatchelItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    static final RegistryObject<Item> WAYFARER_LANTERN = ITEMS.register("wayfarer_lantern",
            () -> new TradeUtilityItems.WayfarerLanternItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    static final RegistryObject<Item> TOWN_COMPASS = ITEMS.register("town_compass",
            () -> new TradeUtilityItems.TownCompassItem(new Item.Properties().stacksTo(1).rarity(Rarity.COMMON)));
    static final RegistryObject<Item> MINER_CHARM = ITEMS.register("miner_charm",
            () -> new TradeUtilityItems.MinerCharmItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    static final RegistryObject<Item> COLLECTOR_MAGNET = ITEMS.register("collector_magnet",
            () -> new TradeUtilityItems.CollectorMagnetItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    // -----------------------------------------------------------------------
    // Distinct Merchant NPC Entity
    // -----------------------------------------------------------------------
    static final RegistryObject<EntityType<TradeMerchantEntity>> MERCHANT = ENTITIES.register("trade_merchant", () ->
            EntityType.Builder.<TradeMerchantEntity>of(TradeMerchantEntity::new, MobCategory.MISC)
                    .sized(0.75f, 1.95f)
                    .clientTrackingRange(10)
                    .fireImmune()
                    .build(id("trade_merchant").toString()));

    private static <T extends Block> RegistryObject<T> block(String name, java.util.function.Supplier<T> factory) {
        var reg = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(reg.get(), new Item.Properties()));
        return reg;
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        TradeMenu.MENUS.register(modBus);
        for(var chart:TownChart.Chart.ALL) ITEMS.register(chart.key(),()->new TownChart(chart));
        modBus.addListener(TradeTownContent::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(MERCHANT.get(), TradeMerchantEntity.createAttributes().build());
    }

    // -----------------------------------------------------------------------
    // Content-side SavedData (NEVER modifies Codex's TradeTown SavedData!)
    // -----------------------------------------------------------------------
    static final class BuiltState extends SavedData {
        boolean built;
        int quarter;
        boolean oldTown;
        final java.util.BitSet pending=new java.util.BitSet();
        int retryCursor;
        long retryAt;
        CompoundTag victories=new CompoundTag();
        final Map<String,Long> missingSince=new HashMap<>();
        final Map<String, UUID> merchantIds = new HashMap<>();

        BuiltState() {}

        static BuiltState load(CompoundTag tag) {
            var s = new BuiltState();
            s.built = tag.getBoolean("built");
            s.quarter=tag.getInt("quarter");
            s.pending.or(java.util.BitSet.valueOf(tag.getLongArray("pendingQuarters")));
            s.oldTown=tag.getBoolean("oldTown") || s.built && !tag.contains("quarter");
            s.victories=tag.getCompound("victories");
            var ids = tag.getCompound("merchants");
            for (var k : ids.getAllKeys()) {
                if (ids.hasUUID(k)) s.merchantIds.put(k, ids.getUUID(k));
            }
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag out) {
            out.putBoolean("built", built);
            out.putInt("quarter",quarter);
            out.putLongArray("pendingQuarters",pending.toLongArray());
            out.putBoolean("oldTown",oldTown);
            out.put("victories",victories.copy());
            var ids = new CompoundTag();
            for (var e : merchantIds.entrySet()) {
                if (e.getValue() != null) ids.putUUID(e.getKey(), e.getValue());
            }
            out.put("merchants", ids);
            return out;
        }

        static BuiltState get(ServerLevel world) {
            return world.getServer().overworld().getDataStorage().computeIfAbsent(
                    BuiltState::load, BuiltState::new, "solarion_trade_town_built");
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel world)
                || world.dimension() != Level.OVERWORLD) return;


        var town = TradeTown.get(world);
        var center = town.center();
        if (center == null) return;

        var state = BuiltState.get(world);
        if(state.built && world.getGameTime()%TownQuarter.CFG.buildInterval()==0)
            TownQuarter.grow(world,center,state);
        if(world.getGameTime()%20L!=7L)return;
        Map<String, BlockPos> positions = new HashMap<>();
        for (var m : TradeCatalog.DATA.merchants()) {
            var pos = town.merchant(m.id());
            if (pos != null) positions.put(m.id(), pos);
        }
        if (positions.size() < 4) return;

        if (!state.built) {
            // Wait until the town footprint chunks are loaded naturally or near players
            int hw = TradeCatalog.DATA.width() / 2 + 2;
            int hd = TradeCatalog.DATA.depth() / 2 + 2;
            boolean loaded = world.isLoaded(center)
                    && world.isLoaded(center.offset(-hw, 0, -hd))
                    && world.isLoaded(center.offset(hw, 0, -hd))
                    && world.isLoaded(center.offset(-hw, 0, hd))
                    && world.isLoaded(center.offset(hw, 0, hd));
            if (!loaded) return;

            town.alignFloor();
            positions.replaceAll((role,pos)->town.merchant(role));
            TradeTownArchitecture.build(world, center, positions);
            state.built = true;
            state.setDirty();
            Solarion.LOGGER.info("Built Emerald Trade Town structures at {}", center);
        }

        // Ensure all 4 merchant NPCs exist at their exact TradeTown anchor positions when loaded
        boolean dirty = false;
        for (var entry : positions.entrySet()) {
            String role = entry.getKey();
            BlockPos pos = entry.getValue();
            if (!world.isLoaded(pos)){state.missingSince.remove(role);continue;}

            UUID savedId = state.merchantIds.get(role);
            TradeMerchantEntity found = null;
            if (savedId != null && world.getEntity(savedId) instanceof TradeMerchantEntity m && m.isAlive()) {
                found = m;
            } else {
                var nearby = world.getEntitiesOfClass(TradeMerchantEntity.class,
                        new AABB(pos).inflate(4.0), m -> role.equals(m.getRole()) && m.isAlive());
                if (!nearby.isEmpty()) found = nearby.get(0);
            }

            if (found != null) {
                state.missingSince.remove(role);
                if (savedId == null || !savedId.equals(found.getUUID())) {
                    state.merchantIds.put(role, found.getUUID());
                    dirty = true;
                }
                continue;
            }

            if(savedId!=null && world.getGameTime()-state.missingSince.computeIfAbsent(role,k->world.getGameTime())<100)continue;
            // Spawn missing merchant at its exact TradeTown stall anchor
            var npc = MERCHANT.get().create(world);
            if (npc != null) {
                if(savedId!=null)npc.setUUID(savedId);
                npc.setup(role, pos);
                float yaw = pos.getZ() < center.getZ() ? 0f : 180f;
                npc.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
                npc.setYHeadRot(yaw);
                npc.setYBodyRot(yaw);
                if(!world.addFreshEntity(npc))continue;
                state.missingSince.remove(role);
                state.merchantIds.put(role, npc.getUUID());
                dirty = true;
            }
        }
        if (dirty) state.setDirty();
    }

    // -----------------------------------------------------------------------
    // Helper Block Classes
    // -----------------------------------------------------------------------
    static class FacingBlock extends HorizontalDirectionalBlock {
        private final VoxelShape shape;

        FacingBlock(Properties props, VoxelShape shape) {
            super(props);
            this.shape = shape;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter getter, BlockPos pos, CollisionContext ctx) {
            return shape;
        }
    }

    static final class ShopSignBlock extends FacingBlock {
        private static final VoxelShape NS = Block.box(0, 1, 6.5, 16, 16, 9.5);
        private static final VoxelShape EW = Block.box(6.5, 1, 0, 9.5, 16, 16);

        ShopSignBlock() {
            super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.6f, 3.0f)
                    .noOcclusion().lightLevel(s -> 7).sound(SoundType.WOOD), NS);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter getter, BlockPos pos, CollisionContext ctx) {
            return state.getValue(FACING).getAxis() == Direction.Axis.X ? EW : NS;
        }
    }

    static DirectionProperty facingProp() {
        return HorizontalDirectionalBlock.FACING;
    }

    static List<String> allRoles() {
        return List.of("consumables", "materials", "books", "utilities");
    }
}
