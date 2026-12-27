package dev.solarion;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Complete Ashen Wood building & utility block set for the Heretic Forest. */
final class AshenWood {
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Solarion.ID);

    static final RegistryObject<Block> STRIPPED_ASHEN_LOG = BLOCKS.register("stripped_ashen_log", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.STRIPPED_DARK_OAK_LOG)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)));

    static final RegistryObject<Block> STRIPPED_ASHEN_WOOD = BLOCKS.register("stripped_ashen_wood", () ->
            new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.STRIPPED_DARK_OAK_WOOD)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)));

    static final RegistryObject<Block> ASHEN_WOOD = BLOCKS.register("ashen_wood", () ->
            new StrippableLogBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_WOOD)
                    .mapColor(MapColor.COLOR_GRAY), STRIPPED_ASHEN_WOOD));

    static final RegistryObject<Block> ASHEN_STAIRS = BLOCKS.register("ashen_stairs", () ->
            new StairBlock(() -> HereticForest.ASHEN_PLANKS.get().defaultBlockState(),
                    BlockBehaviour.Properties.copy(Blocks.DARK_OAK_STAIRS).mapColor(MapColor.COLOR_LIGHT_GRAY)));

    static final RegistryObject<Block> ASHEN_SLAB = BLOCKS.register("ashen_slab", () ->
            new SlabBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_SLAB)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)));

    static final RegistryObject<Block> ASHEN_FENCE = BLOCKS.register("ashen_fence", () ->
            new FenceBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_FENCE)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).noOcclusion()));

    static final RegistryObject<Block> ASHEN_FENCE_GATE = BLOCKS.register("ashen_fence_gate", () ->
            new FenceGateBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_FENCE_GATE)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).noOcclusion(), WoodType.DARK_OAK));

    static final RegistryObject<Block> ASHEN_DOOR = BLOCKS.register("ashen_door", () ->
            new DoorBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_DOOR)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).noOcclusion(), BlockSetType.DARK_OAK));

    static final RegistryObject<Block> ASHEN_TRAPDOOR = BLOCKS.register("ashen_trapdoor", () ->
            new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_TRAPDOOR)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).noOcclusion(), BlockSetType.DARK_OAK));

    static final RegistryObject<Block> ASHEN_PRESSURE_PLATE = BLOCKS.register("ashen_pressure_plate", () ->
            new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING,
                    BlockBehaviour.Properties.copy(Blocks.DARK_OAK_PRESSURE_PLATE)
                            .mapColor(MapColor.COLOR_LIGHT_GRAY), BlockSetType.DARK_OAK));

    static final RegistryObject<Block> ASHEN_BUTTON = BLOCKS.register("ashen_button", () ->
            new ButtonBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_BUTTON)
                    .mapColor(MapColor.COLOR_LIGHT_GRAY), BlockSetType.DARK_OAK, 30, true));

    static final RegistryObject<Block> ASHEN_CHEST = BLOCKS.register("ashen_chest", () ->
            new AshenChestBlock(BlockBehaviour.Properties.copy(Blocks.CHEST)
                    .mapColor(MapColor.COLOR_GRAY)));

    static final RegistryObject<BlockEntityType<AshenChestBlockEntity>> ASHEN_CHEST_BE =
            BLOCK_ENTITIES.register("ashen_chest", () ->
                    BlockEntityType.Builder.of(AshenChestBlockEntity::new, ASHEN_CHEST.get()).build(null));

    static final RegistryObject<RecipeSerializer<VanillaChestFallbackRecipe>> VANILLA_CHEST_FALLBACK =
            RECIPES.register("vanilla_chest_fallback", VanillaChestFallbackSerializer::new);

    static void register(IEventBus bus) {
        for (var entry : List.of(
                ASHEN_WOOD, STRIPPED_ASHEN_LOG, STRIPPED_ASHEN_WOOD,
                ASHEN_STAIRS, ASHEN_SLAB, ASHEN_FENCE, ASHEN_FENCE_GATE,
                ASHEN_DOOR, ASHEN_TRAPDOOR, ASHEN_PRESSURE_PLATE, ASHEN_BUTTON)) {
            ITEMS.register(entry.getId().getPath(), () -> new BlockItem(entry.get(), new Item.Properties()));
        }
        ITEMS.register("ashen_chest", () -> new AshenChestBlockItem(ASHEN_CHEST.get(), new Item.Properties()));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        RECIPES.register(bus);
    }

    static boolean isAllAshenPlanks(List<ItemStack> items, Predicate<ItemStack> isAshen) {
        return HereticForestRules.isAllAshen(items, ItemStack::isEmpty, isAshen);
    }

    static final class StrippableLogBlock extends RotatedPillarBlock {
        private final Supplier<Block> stripped;

        StrippableLogBlock(Properties properties, Supplier<Block> stripped) {
            super(properties);
            this.stripped = stripped;
        }

        @Override
        public BlockState getToolModifiedState(BlockState state, UseOnContext context, ToolAction toolAction, boolean simulate) {
            if (toolAction == ToolActions.AXE_STRIP) {
                return stripped.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS));
            }
            return super.getToolModifiedState(state, context, toolAction, simulate);
        }
    }

    static final class AshenChestBlock extends ChestBlock {
        AshenChestBlock(Properties properties) {
            super(properties, ASHEN_CHEST_BE::get);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new AshenChestBlockEntity(pos, state);
        }
    }

    static final class AshenChestBlockEntity extends ChestBlockEntity {
        AshenChestBlockEntity(BlockPos pos, BlockState state) {
            super(ASHEN_CHEST_BE.get(), pos, state);
        }

        @Override
        protected Component getDefaultName() {
            return Component.translatable("container.solarion.ashen_chest");
        }
    }

    static final class AshenChestBlockItem extends BlockItem {
        AshenChestBlockItem(Block block, Properties properties) {
            super(block, properties);
        }

        @Override
        public int getBurnTime(ItemStack itemStack, RecipeType<?> recipeType) {
            return 300;
        }

        @Override
        public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> consumer.accept((IClientItemExtensions) AshenWoodClient.createChestItemExtension()));
        }
    }

    /** Vanilla chest recipe wrapper that yields to solarion:ashen_chest when all 8 planks are ashen planks. */
    private static final class VanillaChestFallbackRecipe extends ShapedRecipe {
        VanillaChestFallbackRecipe(ShapedRecipe base) {
            super(base.getId(), base.getGroup(), base.category(), base.getWidth(), base.getHeight(),
                    base.getIngredients(), base.getResultItem(net.minecraft.core.RegistryAccess.EMPTY),
                    base.showNotification());
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return VANILLA_CHEST_FALLBACK.get();
        }

        @Override
        public boolean matches(CraftingContainer grid, Level level) {
            if (!super.matches(grid, level)) return false;
            var stacks = new ArrayList<ItemStack>(grid.getContainerSize());
            for (int i = 0; i < grid.getContainerSize(); i++) {
                stacks.add(grid.getItem(i));
            }
            Item ashenPlank = HereticForest.ASHEN_PLANKS.get().asItem();
            return !isAllAshenPlanks(stacks, s -> s.is(ashenPlank));
        }
    }

    private static final class VanillaChestFallbackSerializer implements RecipeSerializer<VanillaChestFallbackRecipe> {
        private static final ShapedRecipe.Serializer BASE = new ShapedRecipe.Serializer();

        @Override
        public VanillaChestFallbackRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new VanillaChestFallbackRecipe(BASE.fromJson(id, json));
        }

        @Override
        public VanillaChestFallbackRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new VanillaChestFallbackRecipe(BASE.fromNetwork(id, buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, VanillaChestFallbackRecipe recipe) {
            BASE.toNetwork(buf, recipe);
        }
    }
}
