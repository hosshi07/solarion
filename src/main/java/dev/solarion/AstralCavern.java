package dev.solarion;

import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class AstralCavern {
    static final AstralCavernRules.Settings SETTINGS = AstralCavernRules.DATA;
    static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, id("astral_cavern"));
    private static final Pattern LOCATE_SOLARION_BIOME =
            Pattern.compile("^locate\\s+biome\\s+(solarion:(magic_stone_cave|astral_cavern))$");

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Solarion.ID);
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, Solarion.ID);

    static final RegistryObject<SimpleParticleType> ASTRAL_STAR =
            PARTICLES.register("astral_star", () -> new SimpleParticleType(false));

    static final RegistryObject<Block> ASTRAL_VOIDSTONE = BLOCKS.register("astral_voidstone", () ->
            new StarRockBlock(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE)
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(2.4f, 6.0f)
                    .lightLevel(s -> SETTINGS.lights().voidstone()),
                    SETTINGS.particles().voidstoneChance(), 0.008));

    static final RegistryObject<Block> STARFLOW_STONE = BLOCKS.register("starflow_stone", () ->
            new StarRockBlock(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE)
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(2.6f, 6.5f)
                    .lightLevel(s -> SETTINGS.lights().starflow())
                    .emissiveRendering((s, l, p) -> true),
                    SETTINGS.particles().starflowChance(), 0.015));

    static final RegistryObject<Block> NEBULA_CRYSTAL_BLOCK = BLOCKS.register("nebula_crystal_block", () ->
            new HalfTransparentBlock(BlockBehaviour.Properties.copy(Blocks.AMETHYST_BLOCK)
                    .mapColor(MapColor.COLOR_CYAN)
                    .sound(SoundType.AMETHYST)
                    .strength(1.8f, 4.0f)
                    .noOcclusion()
                    .lightLevel(s -> SETTINGS.lights().nebulaCrystal())
                    .emissiveRendering((s, l, p) -> true)) {
                @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
                    if (random.nextDouble() < 0.04) spawnAdjacentStar(level, pos, random, 0.012);
                }
            });

    static final RegistryObject<Block> STARDUST_MOSS = BLOCKS.register("stardust_moss", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.MOSS_BLOCK)
                    .mapColor(MapColor.COLOR_BLUE)
                    .sound(SoundType.MOSS)
                    .strength(0.6f, 2.0f)
                    .lightLevel(s -> SETTINGS.lights().stardustMoss())) {
                @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
                    if (random.nextDouble() < SETTINGS.particles().mossChance() && level.isEmptyBlock(pos.above())) {
                        double x = pos.getX() + 0.1 + random.nextDouble() * 0.8;
                        double y = pos.getY() + 1.05;
                        double z = pos.getZ() + 0.1 + random.nextDouble() * 0.8;
                        level.addParticle(ASTRAL_STAR.get(), x, y, z,
                                (random.nextDouble() - 0.5) * 0.012,
                                0.014 + random.nextDouble() * 0.014,
                                (random.nextDouble() - 0.5) * 0.012);
                    }
                }
            });

    static final RegistryObject<Block> STAR_RIFT_BLOCK = BLOCKS.register("star_rift_block", () ->
            new StarRiftBlock(BlockBehaviour.Properties.copy(Blocks.OBSIDIAN)
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(4.5f, 18.0f)
                    .noOcclusion()
                    .lightLevel(s -> SETTINGS.lights().starRift())
                    .emissiveRendering((s, l, p) -> true)));

    static final RegistryObject<BlockEntityType<StarRiftBlockEntity>> STAR_RIFT_BE =
            BLOCK_ENTITIES.register("star_rift", () ->
                    BlockEntityType.Builder.of(StarRiftBlockEntity::new, STAR_RIFT_BLOCK.get()).build(null));

    static final RegistryObject<Block> STARLIGHT_CLUSTER = BLOCKS.register("starlight_cluster", () ->
            new StarlightClusterBlock(BlockBehaviour.Properties.copy(Blocks.AMETHYST_CLUSTER)
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .sound(SoundType.AMETHYST_CLUSTER)
                    .strength(1.2f, 2.5f)
                    .noOcclusion()
                    .lightLevel(s -> SETTINGS.lights().starlightCluster())
                    .emissiveRendering((s, l, p) -> true)));

    static final RegistryObject<Block> CELESTIAL_ORB_BLOCK = BLOCKS.register("celestial_orb_block", () ->
            new CelestialOrbBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .sound(SoundType.AMETHYST)
                    .strength(1.1f, 4.0f)
                    .noOcclusion()
                    .lightLevel(s -> SETTINGS.lights().celestialOrb())
                    .emissiveRendering((s, l, p) -> true)));

    static final RegistryObject<Block> STARDUST_VINE = BLOCKS.register("stardust_vine", () ->
            new StardustVineBlock(BlockBehaviour.Properties.copy(Blocks.CAVE_VINES)
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .sound(SoundType.CAVE_VINES)
                    .noCollission()
                    .noOcclusion()
                    .instabreak()
                    .lightLevel(s -> SETTINGS.lights().stardustVine())
                    .emissiveRendering((s, l, p) -> true)));

    static final RegistryObject<Feature<NoneFeatureConfiguration>> ASTRA_FEATURE =
            FEATURES.register("astral_cavern_scenery", AstralCavernFeatures.AstralCavernFeature::new);

    static final RegistryObject<Item> HYMETIUS = ITEMS.register("hymetius", () ->
            new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)) {
                @Override public void appendHoverText(net.minecraft.world.item.ItemStack stack, Level level,
                                                      List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                    lines.add(Component.translatable("tooltip.solarion.hymetius"));
                }
            });

    static final RegistryObject<Item> PSEUDO_NEUTRON_STAR = ITEMS.register("pseudo_neutron_star", () ->
            new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)) {
                @Override public void appendHoverText(net.minecraft.world.item.ItemStack stack, Level level,
                                                      List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                    lines.add(Component.translatable("tooltip.solarion.pseudo_neutron_star"));
                }
            });

    static final RegistryObject<Item> PSEUDO_BLACK_HOLE = ITEMS.register("pseudo_black_hole", () ->
            new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)) {
                @Override public void appendHoverText(net.minecraft.world.item.ItemStack stack, Level level,
                                                      List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                    lines.add(Component.translatable("tooltip.solarion.pseudo_black_hole"));
                }
            });

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Solarion.ID, path);
    }

    static void register(IEventBus bus) {
        for (var entry : List.of(
                ASTRAL_VOIDSTONE, STARFLOW_STONE, NEBULA_CRYSTAL_BLOCK, STARDUST_MOSS,
                STAR_RIFT_BLOCK, STARLIGHT_CLUSTER, CELESTIAL_ORB_BLOCK, STARDUST_VINE)) {
            ITEMS.register(entry.getId().getPath(), () -> new BlockItem(entry.get(), new Item.Properties()));
        }
        for (String id : List.of("stardust", "comet_shard", "nebula_pearl"))
            ITEMS.register(id, () -> new Item(new Item.Properties()));
        AstralPortal.TYPES.register(bus);
        AstralEntities.register(bus);
        AstralWeapons.register(bus);
        PARTICLES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        FEATURES.register(bus);
        MinecraftForge.EVENT_BUS.addListener(AstralCavern::install);
        MinecraftForge.EVENT_BUS.addListener(AstralCavern::onCommand);
    }

    static BlockPos nearestMagicStoneCave(ServerLevel level, BlockPos from) {
        int spacing = CaveSite.spacing(level);
        return AstralCavernRules.nearestCave(spacing, Cavern.CFG.landing(), from,
                (gx, gz) -> Cavern.center(level.getSeed(), spacing, gx, gz));
    }

    static boolean isInsideMagicStoneCave(ServerLevel level, int x, int z) {
        int spacing = CaveSite.spacing(level);
        return AstralCavernRules.insideCave(spacing, Cavern.CFG.radius(), x, z,
                (gx, gz) -> Cavern.center(level.getSeed(), spacing, gx, gz));
    }

    private static void onCommand(CommandEvent event) {
        String raw = event.getParseResults().getReader().getString().trim();
        if (raw.startsWith("/")) raw = raw.substring(1).trim();
        var matcher = LOCATE_SOLARION_BIOME.matcher(raw);
        if (!matcher.matches()) return;

        CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (!source.hasPermission(2)) return;

        String targetId = matcher.group(1);
        event.setCanceled(true);
        ServerLevel level = source.getLevel();
        if (level.dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.translatable("commands.locate.biome.not_found", targetId));
            return;
        }
        BlockPos origin = BlockPos.containing(source.getPosition());
        if ("solarion:magic_stone_cave".equals(targetId)) {
            BlockPos found = nearestMagicStoneCave(level, origin);
            sendLocateSuccess(source, targetId, origin, found);
            return;
        }
        BlockPos found = findNearestAstralCavern(level, origin);
        if (found == null) {
            source.sendFailure(Component.translatable("commands.locate.biome.not_found", targetId));
            return;
        }
        sendLocateSuccess(source, targetId, origin, found);
    }

    // Sample noise directly so adjacent chunks agree without requesting unfinished neighbors.
    static AstralCavernRules.ChamberNode room(ServerLevel level, int gx, int gz) {
        var cfg = SETTINGS.scenery();
        var n = AstralCavernRules.chamberAt(level.getSeed(), gx, gz, cfg.minY(), cfg.maxY(), SETTINGS.layout());
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        int run = 0, longest = 0, cy = 0;
        for (int q = cfg.minY() >> 2; q <= cfg.maxY() >> 2; q++) {
            if (!source.getNoiseBiome(n.cx() >> 2, q, n.cz() >> 2, sampler).is(BIOME)) {
                run = 0;
            } else if (++run > longest) {
                longest = run;
                cy = (q + 1) * 4 - run * 2;
            }
        }
        if (longest == 0 || isInsideMagicStoneCave(level, n.cx(), n.cz())) return null;
        cy = Mth.clamp(cy, cfg.minY() + 4, cfg.maxY() - (int)Math.ceil(n.ry()) - 1);
        return new AstralCavernRules.ChamberNode(n.cx(), cy, n.cz(), n.rx(), n.ry(), n.rz());
    }

    private static BlockPos findNearestAstralCavern(ServerLevel level, BlockPos origin) {
        int cell = SETTINGS.layout().cellSize();
        int gx = Math.floorDiv(origin.getX(), cell), gz = Math.floorDiv(origin.getZ(), cell);
        for (int ring = 0; ring <= 6400 / cell; ring++) {
            for (int rx = -ring; rx <= ring; rx++) {
                for (int rz = -ring; rz <= ring; rz++) {
                    if (Math.max(Math.abs(rx), Math.abs(rz)) != ring) continue;
                    var n = room(level, gx + rx, gz + rz);
                    if (n != null) return new BlockPos(n.cx(), n.cy() - 2, n.cz());
                }
            }
        }
        return null;
    }

    private static void sendLocateSuccess(CommandSourceStack source, String biomeId, BlockPos origin, BlockPos found) {
        int dist = Mth.floor(Math.hypot(found.getX() - origin.getX(), found.getZ() - origin.getZ()));
        Component coords = ComponentUtils.wrapInSquareBrackets(
                Component.translatable("chat.coordinates", found.getX(), found.getY(), found.getZ())
        ).withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        "/tp @s " + found.getX() + " " + found.getY() + " " + found.getZ()))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.translatable("chat.coordinates.tooltip"))));
        source.sendSuccess(() -> Component.translatable("commands.locate.biome.success", biomeId, coords, dist), false);
    }

    private static void install(ServerAboutToStartEvent event) {
        var access = event.getServer().registryAccess();
        var biomeRegistry = access.registryOrThrow(Registries.BIOME);
        if (!biomeRegistry.containsKey(BIOME)) return;
        Holder<Biome> cavern = biomeRegistry.getHolderOrThrow(BIOME);
        var preset = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        var values = new ArrayList<Pair<Climate.ParameterPoint, Holder<Biome>>>(preset.parameters().values());
        boolean alreadyPresent = values.stream()
                .anyMatch(e -> e.getSecond().unwrapKey().map(BIOME::equals).orElse(false));
        if (!alreadyPresent) {
            values.add(Pair.of(AstralCavernRules.toParameterPoint(SETTINGS.climate()), cavern));
            ObfuscationReflectionHelper.setPrivateValue(MultiNoiseBiomeSourceParameterList.class,
                    preset, new Climate.ParameterList<>(values), "f_273815_");
            Solarion.LOGGER.info("Astral cavern underground climate entry added (total={})", values.size());
        }
    }

    private static void spawnAdjacentStar(Level level, BlockPos pos, RandomSource random, double speed) {
        Direction dir = Direction.getRandom(random);
        BlockPos adj = pos.relative(dir);
        if (!level.isEmptyBlock(adj)) return;
        double x = pos.getX() + 0.5 + dir.getStepX() * 0.58 + (dir.getStepX() == 0 ? (random.nextDouble() - 0.5) * 0.75 : 0);
        double y = pos.getY() + 0.5 + dir.getStepY() * 0.58 + (dir.getStepY() == 0 ? (random.nextDouble() - 0.5) * 0.75 : 0);
        double z = pos.getZ() + 0.5 + dir.getStepZ() * 0.58 + (dir.getStepZ() == 0 ? (random.nextDouble() - 0.5) * 0.75 : 0);
        double vx = (random.nextDouble() - 0.5) * speed + dir.getStepX() * speed * 0.45;
        double vy = (random.nextDouble() - 0.5) * speed + 0.004;
        double vz = (random.nextDouble() - 0.5) * speed + dir.getStepZ() * speed * 0.45;
        level.addParticle(ASTRAL_STAR.get(), x, y, z, vx, vy, vz);
    }

    private static final class StarRockBlock extends Block {
        private final double particleChance;
        private final double particleSpeed;

        StarRockBlock(Properties properties, double particleChance, double particleSpeed) {
            super(properties);
            this.particleChance = particleChance;
            this.particleSpeed = particleSpeed;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextDouble() < particleChance) {
                spawnAdjacentStar(level, pos, random, particleSpeed);
            }
        }
    }

    static final class StarRiftBlockEntity extends BlockEntity {
        StarRiftBlockEntity(BlockPos pos, BlockState state) {
            super(STAR_RIFT_BE.get(), pos, state);
        }
    }

    static final class StarRiftBlock extends Block implements EntityBlock {
        StarRiftBlock(Properties properties) {
            super(properties);
        }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new StarRiftBlockEntity(pos, state);
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextDouble() < SETTINGS.particles().riftChance()) {
                spawnAdjacentStar(level, pos, random, 0.02);
            }
        }
    }

    static final class StarlightClusterBlock extends DirectionalBlock {
        private static final VoxelShape UP_SHAPE = Block.box(3, 0, 3, 13, 12, 13);
        private static final VoxelShape DOWN_SHAPE = Block.box(3, 4, 3, 13, 16, 13);
        private static final VoxelShape NORTH_SHAPE = Block.box(3, 3, 4, 13, 13, 16);
        private static final VoxelShape SOUTH_SHAPE = Block.box(3, 3, 0, 13, 13, 12);
        private static final VoxelShape EAST_SHAPE = Block.box(0, 3, 3, 12, 13, 13);
        private static final VoxelShape WEST_SHAPE = Block.box(4, 3, 3, 16, 13, 13);

        StarlightClusterBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getClickedFace());
        }

        @Override public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override public BlockState mirror(BlockState state, Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(FACING)));
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return switch (state.getValue(FACING)) {
                case DOWN -> DOWN_SHAPE;
                case NORTH -> NORTH_SHAPE;
                case SOUTH -> SOUTH_SHAPE;
                case EAST -> EAST_SHAPE;
                case WEST -> WEST_SHAPE;
                default -> UP_SHAPE;
            };
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextDouble() < SETTINGS.particles().clusterChance()) {
                level.addParticle(ASTRAL_STAR.get(),
                        pos.getX() + 0.2 + random.nextDouble() * 0.6,
                        pos.getY() + 0.2 + random.nextDouble() * 0.6,
                        pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                        (random.nextDouble() - 0.5) * 0.014,
                        0.006 + random.nextDouble() * 0.012,
                        (random.nextDouble() - 0.5) * 0.014);
            }
        }
    }

    static final class CelestialOrbBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(3, 3, 3, 13, 13, 13);

        CelestialOrbBlock(Properties properties) {
            super(properties);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextDouble() < SETTINGS.particles().orbChance()) {
                double a = random.nextDouble() * Math.PI * 2;
                double r = 0.45 + random.nextDouble() * 0.35;
                double x = pos.getX() + 0.5 + Math.cos(a) * r;
                double y = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 0.55;
                double z = pos.getZ() + 0.5 + Math.sin(a) * r;
                level.addParticle(ASTRAL_STAR.get(), x, y, z,
                        -Math.sin(a) * 0.016, 0.005, Math.cos(a) * 0.016);
            }
        }
    }

    static final class StardustVineBlock extends Block {
        static final BooleanProperty TIP = BooleanProperty.create("tip");
        private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

        StardustVineBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(TIP, true));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(TIP);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(TIP, !context.getLevel().getBlockState(context.getClickedPos().below()).is(this));
        }

        @Override public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor,
                                                LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
            if (dir == Direction.DOWN) {
                return state.setValue(TIP, !neighbor.is(this));
            }
            return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextDouble() < SETTINGS.particles().vineChance()) {
                level.addParticle(ASTRAL_STAR.get(),
                        pos.getX() + 0.25 + random.nextDouble() * 0.5,
                        pos.getY() + 0.1 + random.nextDouble() * 0.8,
                        pos.getZ() + 0.25 + random.nextDouble() * 0.5,
                        (random.nextDouble() - 0.5) * 0.008,
                        -0.012 - random.nextDouble() * 0.01,
                        (random.nextDouble() - 0.5) * 0.008);
            }
        }
    }
}
