package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Light Meadow harvestable plants, Starlight Lantern, and consumable items (no MP recovery). */
final class MeadowPlants {
    static final BooleanProperty MATURE = BooleanProperty.create("mature");

    static RegistryObject<Block> HEALING_BELLFLOWER;
    static RegistryObject<Block> RAINBOW_BERRY_BUSH;
    static RegistryObject<Block> BUTTERFLY_GRASS;
    static RegistryObject<Block> STARLIGHT_LANTERN;

    static RegistryObject<Item> FLOWER_NECTAR;
    static RegistryObject<Item> NECTAR_VIAL;
    static RegistryObject<Item> STARLIGHT_POLLEN;
    static RegistryObject<Item> RAINBOW_BERRY;
    static RegistryObject<Item> RAINBOW_BERRY_JAM;

    private static final VoxelShape SHAPE_FLOWER = Block.box(3.0, 0.0, 3.0, 13.0, 14.0, 13.0);
    private static final VoxelShape SHAPE_BUSH = Block.box(1.5, 0.0, 1.5, 14.5, 15.0, 14.5);
    private static final VoxelShape SHAPE_GRASS = Block.box(2.5, 0.0, 2.5, 13.5, 16.0, 13.5);

    static void register(DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        HEALING_BELLFLOWER = blocks.register("healing_bellflower",
                () -> new MeadowPlantBlock("healing_bellflower", SHAPE_FLOWER));
        RAINBOW_BERRY_BUSH = blocks.register("rainbow_berry_bush",
                () -> new MeadowPlantBlock("rainbow_berry_bush", SHAPE_BUSH));
        BUTTERFLY_GRASS = blocks.register("butterfly_grass",
                () -> new MeadowPlantBlock("butterfly_grass", SHAPE_GRASS));
        STARLIGHT_LANTERN = blocks.register("starlight_lantern", StarlightLanternBlock::new);

        items.register("healing_bellflower", () -> new BlockItem(HEALING_BELLFLOWER.get(), new Item.Properties()));
        items.register("rainbow_berry_bush", () -> new BlockItem(RAINBOW_BERRY_BUSH.get(), new Item.Properties()));
        items.register("butterfly_grass", () -> new BlockItem(BUTTERFLY_GRASS.get(), new Item.Properties()));
        items.register("starlight_lantern", () -> new BlockItem(STARLIGHT_LANTERN.get(), new Item.Properties()));

        FLOWER_NECTAR = items.register("flower_nectar", () -> new SimpleTooltipItem("tooltip.solarion.flower_nectar"));
        STARLIGHT_POLLEN = items.register("starlight_pollen", () -> new SimpleTooltipItem("tooltip.solarion.starlight_pollen"));
        NECTAR_VIAL = items.register("nectar_vial", NectarVialItem::new);
        RAINBOW_BERRY = items.register("rainbow_berry", RainbowBerryItem::new);
        RAINBOW_BERRY_JAM = items.register("rainbow_berry_jam", RainbowBerryJamItem::new);
    }

    static final class MeadowPlantBlock extends BushBlock {
        private final String plantId;
        private final VoxelShape shape;

        MeadowPlantBlock(String plantId, VoxelShape shape) {
            super(BlockBehaviour.Properties.copy(Blocks.ALLIUM)
                    .randomTicks()
                    .lightLevel(state -> {
                        var spec = MeadowPlantsRules.plant(plantId);
                        return state.getValue(MATURE) ? spec.matureLight() : spec.immatureLight();
                    }));
            this.plantId = plantId;
            this.shape = shape;
            registerDefaultState(stateDefinition.any().setValue(MATURE, Boolean.TRUE));
        }

        MeadowPlantBlock(String plantId) {
            this(plantId, SHAPE_FLOWER);
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(MATURE);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return shape;
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                     Player player, InteractionHand hand, BlockHitResult hit) {
            if (!MeadowPlantsRules.canHarvest(state.getValue(MATURE))) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (!(level instanceof ServerLevel server)) {
                return InteractionResult.PASS;
            }
            // Server-authoritative re-read prevents simultaneous 2-client double-harvest
            BlockState current = server.getBlockState(pos);
            if (!current.is(this) || !MeadowPlantsRules.canHarvest(current.getValue(MATURE))) {
                return InteractionResult.FAIL;
            }
            var spec = MeadowPlantsRules.plant(plantId);
            server.setBlock(pos, current.setValue(MATURE, Boolean.FALSE), Block.UPDATE_ALL);
            server.scheduleTick(pos, this, spec.regrowTicks());

            Item drop = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(spec.dropItem()));
            if (drop != null && drop != Items.AIR) {
                int count = MeadowPlantsRules.harvestYield(spec, server.getRandom().nextInt(1024));
                Block.popResource(server, pos, new ItemStack(drop, count));
            }
            server.playSound(null, pos,
                    "light_bloom".equals(plantId) ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES,
                    SoundSource.BLOCKS, 0.85f, 0.95f + server.getRandom().nextFloat() * 0.25f);
            server.sendParticles(
                    "light_bloom".equals(plantId) ? ParticleTypes.END_ROD : ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                    6, 0.28, 0.22, 0.28, 0.02);
            return InteractionResult.CONSUME;
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!state.getValue(MATURE)) {
                level.setBlock(pos, state.setValue(MATURE, Boolean.TRUE), Block.UPDATE_ALL);
            }
        }

        @Override
        public boolean isRandomlyTicking(BlockState state) {
            return !state.getValue(MATURE);
        }

        @Override
        public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            // Safety net in case an immature plant lost its scheduled tick (e.g., via /setblock)
            if (!state.getValue(MATURE) && !level.getBlockTicks().hasScheduledTick(pos, this)) {
                level.scheduleTick(pos, this, MeadowPlantsRules.plant(plantId).regrowTicks());
            }
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            var spec = MeadowPlantsRules.plant(plantId);
            boolean mature = state.getValue(MATURE);
            double chance = mature ? spec.butterflyChance() : spec.butterflyChance() * 0.25;
            if (random.nextDouble() < chance && level.canSeeSky(pos)) {
                double spread = "butterfly_grass".equals(plantId) ? 0.95 : 0.35;
                double bx = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * spread;
                double by = pos.getY() + ("butterfly_grass".equals(plantId) ? 1.25 : 1.0);
                double bz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * spread;
                level.addParticle(Meadow.BUTTERFLY.get(), bx, by, bz, 0, 0, 0);
            }
            if (mature && "light_bloom".equals(plantId) && random.nextFloat() < 0.14f) {
                level.addParticle(ParticleTypes.END_ROD,
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.32,
                        pos.getY() + 0.78 + random.nextDouble() * 0.25,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.32,
                        0.0, 0.012, 0.0);
            }
        }
    }

    static final class StarlightLanternBlock extends LanternBlock {
        StarlightLanternBlock() {
            super(BlockBehaviour.Properties.copy(Blocks.LANTERN)
                    .lightLevel(state -> MeadowPlantsRules.DATA.starlightLantern().lightLevel())
                    .noOcclusion());
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextDouble() < MeadowPlantsRules.DATA.starlightLantern().particleChance()) {
                level.addParticle(ParticleTypes.END_ROD,
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.38,
                        pos.getY() + 0.48 + (random.nextDouble() - 0.5) * 0.3,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.38,
                        0.0, 0.008, 0.0);
            }
        }
    }

    private static final class SimpleTooltipItem extends Item {
        private final String tooltipKey;

        SimpleTooltipItem(String tooltipKey) {
            super(new Item.Properties());
            this.tooltipKey = tooltipKey;
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable(tooltipKey));
        }
    }

    /** Drinkable healing vial — restores HP ONLY, strictly zero MP recovery. */
    static final class NectarVialItem extends Item {
        NectarVialItem() {
            super(new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
        }

        @Override public int getUseDuration(ItemStack stack) {
            return MeadowPlantsRules.DATA.nectarVial().useDurationTicks();
        }

        @Override public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return net.minecraft.world.item.ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            var cfg = MeadowPlantsRules.DATA.nectarVial();
            if (!level.isClientSide) {
                entity.heal((float) cfg.healAmount());
                level.playSound(null, entity.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.PLAYERS, 0.7f, 1.35f);
            }
            if (entity instanceof Player player) {
                player.getCooldowns().addCooldown(this, cfg.cooldownTicks());
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                    if (stack.isEmpty()) return bottle;
                    player.getInventory().add(bottle);
                }
            } else {
                stack.shrink(1);
            }
            return stack;
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
            int hp = (int) Math.round(MeadowPlantsRules.DATA.nectarVial().healAmount());
            tooltip.add(Component.translatable("tooltip.solarion.nectar_vial", hp));
        }
    }

    /** Light early-game food harvested from rainbow_berry_bush. */
    static final class RainbowBerryItem extends Item {
        RainbowBerryItem() {
            super(new Item.Properties().food(buildFood()));
        }

        private static FoodProperties buildFood() {
            var b = MeadowPlantsRules.DATA.rainbowBerry();
            var builder = new FoodProperties.Builder()
                    .nutrition(b.nutrition())
                    .saturationMod(b.saturation());
            if (b.fastFood()) builder.fast();
            return builder.build();
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.solarion.rainbow_berry"));
        }
    }

    /** Slightly better food crafted from rainbow_berry + sugar + glass bottle. */
    static final class RainbowBerryJamItem extends Item {
        RainbowBerryJamItem() {
            super(new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE).food(buildFood()));
        }

        private static FoodProperties buildFood() {
            var j = MeadowPlantsRules.DATA.rainbowBerryJam();
            return new FoodProperties.Builder()
                    .nutrition(j.nutrition())
                    .saturationMod(j.saturation())
                    .build();
        }

        @Override public int getUseDuration(ItemStack stack) {
            return MeadowPlantsRules.DATA.rainbowBerryJam().useDurationTicks();
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            ItemStack result = super.finishUsingItem(stack, level, entity);
            if (!level.isClientSide && MeadowPlantsRules.DATA.rainbowBerryJam().healBonus() > 0.0) {
                entity.heal((float) MeadowPlantsRules.DATA.rainbowBerryJam().healBonus());
            }
            if (entity instanceof Player player && !player.getAbilities().instabuild) {
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (result.isEmpty()) return bottle;
                player.getInventory().add(bottle);
            }
            return result;
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
            int hp = (int) Math.round(MeadowPlantsRules.DATA.rainbowBerryJam().healBonus());
            tooltip.add(Component.translatable("tooltip.solarion.rainbow_berry_jam", hp));
        }
    }
}
