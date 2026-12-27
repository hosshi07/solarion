package dev.solarion;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class HereticForest {
    static final HereticForestRules.Settings SETTINGS = HereticForestRules.DATA;
    static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, id("heretic_forest"));

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Solarion.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Solarion.ID);
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, Solarion.ID);

    static final Map<String, RegistryObject<EntityType<HereticMob>>> MOBS = new LinkedHashMap<>();
    static final Map<String, RegistryObject<SoundEvent>> SOUND_MAP = new LinkedHashMap<>();
    private static final String[] MOB_SOUNDS = {
            "frankenstein_ambient", "frankenstein_attack",
            "werewolf_ambient", "werewolf_attack",
            "vampire_ambient", "vampire_cast",
            "ghoul_ambient", "ghoul_attack",
            "heretic_hurt", "heretic_death",
            "silver_spark", "silver_bullet_fire", "holy_ward",
            "elder_vampire_ambient", "elder_vampire_slash",
            "elder_vampire_lance", "elder_vampire_sigil",
            "elder_vampire_nova", "elder_vampire_death",
            "vampire_knife_cast", "vampire_summon", "noble_blood_refill"
    };

    static final RegistryObject<SimpleParticleType> CRIMSON_GLYPH =
            PARTICLES.register("crimson_glyph", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> SILVER_SPARK =
            PARTICLES.register("silver_spark", () -> new SimpleParticleType(false));

    static final RegistryObject<Item> VOLTAIC_BOLT = ITEMS.register("voltaic_bolt", () -> new Item(new Item.Properties()));
    static final RegistryObject<Item> SILVERED_FANG = ITEMS.register("silvered_fang", () -> new Item(new Item.Properties()));
    static final RegistryObject<Item> CRIMSON_VIAL = ITEMS.register("crimson_vial", () -> new Item(new Item.Properties()));
    static final RegistryObject<Item> GRAVE_ASH = ITEMS.register("grave_ash", () -> new Item(new Item.Properties()));
    static final RegistryObject<Item> SILVER_INGOT = ITEMS.register("silver_ingot", () -> new Item(new Item.Properties()));
    static final RegistryObject<Item> CRIMSON_GEM = ITEMS.register("crimson_gem", () -> new Item(new Item.Properties()));
    static final RegistryObject<Item> SILVER_KNIFE = ITEMS.register("silver_knife", HereticGear.SilverKnifeItem::new);
    static final RegistryObject<Item> SILVER_BULLET = ITEMS.register("silver_bullet", HereticGear.SilverBulletItem::new);
    static final RegistryObject<Item> HOLY_CROSS = ITEMS.register("holy_cross", HereticGear.HolyCrossItem::new);
    static final RegistryObject<Item> HERETIC_HELMET = ITEMS.register("heretic_helmet",
            () -> new HereticGear.HereticArmorItem(ArmorItem.Type.HELMET));
    static final RegistryObject<Item> HERETIC_CHESTPLATE = ITEMS.register("heretic_chestplate",
            () -> new HereticGear.HereticArmorItem(ArmorItem.Type.CHESTPLATE));
    static final RegistryObject<Item> HERETIC_LEGGINGS = ITEMS.register("heretic_leggings",
            () -> new HereticGear.HereticArmorItem(ArmorItem.Type.LEGGINGS));
    static final RegistryObject<Item> HERETIC_BOOTS = ITEMS.register("heretic_boots",
            () -> new HereticGear.HereticArmorItem(ArmorItem.Type.BOOTS));
    static final RegistryObject<Item> FANG_CLAWS = ITEMS.register("fang_claws", HereticGear.FangClawsItem::new);
    static final RegistryObject<Item> VOLTAIC_CENSER = ITEMS.register("voltaic_censer", HereticGear.VoltaicCenserItem::new);
    static final RegistryObject<Item> CRIMSON_ELIXIR = ITEMS.register("crimson_elixir", HereticGear.CrimsonElixirItem::new);
    static final RegistryObject<Item> NOBLE_BLOOD = ITEMS.register("noble_blood", NobleBloodForm.NobleBloodItem::new);
    static final RegistryObject<EntityType<NobleBloodForm.GhoulFamiliar>> GHOUL_FAMILIAR = TYPES.register("ghoul_familiar", () ->
            EntityType.Builder.of(NobleBloodForm.GhoulFamiliar::new, MobCategory.CREATURE)
                    .sized(0.74f, 1.62f)
                    .noSave()
                    .noSummon()
                    .build(id("ghoul_familiar").toString()));

    static final RegistryObject<EntityType<ElderVampire>> ELDER_VAMPIRE = TYPES.register("elder_vampire", () ->
            EntityType.Builder.of(ElderVampire::new, MobCategory.MONSTER)
                    .sized(SETTINGS.elderVampire().width(), SETTINGS.elderVampire().height())
                    .build(id("elder_vampire").toString()));
    static final RegistryObject<EntityType<HereticProjectile>> PROJECTILE = TYPES.register("heretic_projectile", () ->
            EntityType.Builder.<HereticProjectile>of(HereticProjectile::new, MobCategory.MISC)
                    .sized(0.42f, 0.42f)
                    .clientTrackingRange(64)
                    .updateInterval(2)
                    .build(id("heretic_projectile").toString()));
    static final RegistryObject<EntityType<HereticVfxEntity>> VFX = TYPES.register("heretic_vfx", () ->
            EntityType.Builder.<HereticVfxEntity>of(HereticVfxEntity::new, MobCategory.MISC)
                    .sized(0.1f, 0.1f)
                    .noSave()
                    .fireImmune()
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build(id("heretic_vfx").toString()));

    static final RegistryObject<SimpleParticleType> HERETIC_ASH =
            PARTICLES.register("heretic_ash", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> HERETIC_MIST =
            PARTICLES.register("heretic_mist", () -> new SimpleParticleType(false));

    static final RegistryObject<SoundEvent> AMBIENT_SOUND =
            SOUNDS.register("heretic_forest_ambient", () -> SoundEvent.createVariableRangeEvent(id("heretic_forest_ambient")));
    static final RegistryObject<SoundEvent> MOOD_SOUND =
            SOUNDS.register("heretic_forest_mood", () -> SoundEvent.createVariableRangeEvent(id("heretic_forest_mood")));

    static final RegistryObject<Block> ASHEN_TURF = BLOCKS.register("ashen_turf", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.GRASS_BLOCK).mapColor(MapColor.COLOR_GRAY).sound(SoundType.ROOTED_DIRT)));
    static final RegistryObject<Block> ASHEN_SOIL = BLOCKS.register("ashen_soil", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.DIRT).mapColor(MapColor.STONE).sound(SoundType.ROOTED_DIRT)));
    static final RegistryObject<Block> GOTHIC_COBBLE = BLOCKS.register("gothic_cobble", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICKS).mapColor(MapColor.DEEPSLATE)));
    static final RegistryObject<Block> ASHEN_LOG = BLOCKS.register("ashen_log", () ->
            new AshenWood.StrippableLogBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_LOG).mapColor(MapColor.COLOR_GRAY),
                    AshenWood.STRIPPED_ASHEN_LOG));
    static final RegistryObject<Block> ASHEN_PLANKS = BLOCKS.register("ashen_planks", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_PLANKS).mapColor(MapColor.COLOR_LIGHT_GRAY)));
    static final RegistryObject<Block> ASHEN_LEAVES = BLOCKS.register("ashen_leaves", () ->
            new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_LEAVES).mapColor(MapColor.COLOR_LIGHT_GRAY)) {
                @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
                    super.animateTick(state, level, pos, random);
                    if (random.nextDouble() < SETTINGS.ashParticleChance() && level.isEmptyBlock(pos.below())) {
                        double x = pos.getX() + random.nextDouble();
                        double y = pos.getY() - 0.05;
                        double z = pos.getZ() + random.nextDouble();
                        level.addParticle(HERETIC_ASH.get(), x, y, z, 0, -0.02, 0);
                    }
                }
            });
    static final RegistryObject<Block> WITHERED_GRASS = BLOCKS.register("withered_grass", () ->
            new AshenPlantBlock(BlockBehaviour.Properties.copy(Blocks.DEAD_BUSH).mapColor(MapColor.COLOR_GRAY).sound(SoundType.GRASS)));
    static final RegistryObject<Block> BLOOD_BRIAR = BLOCKS.register("blood_briar", () ->
            new AshenPlantBlock(BlockBehaviour.Properties.copy(Blocks.SWEET_BERRY_BUSH).mapColor(MapColor.COLOR_RED).sound(SoundType.SWEET_BERRY_BUSH)) {
                @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
                    if (entity instanceof LivingEntity living
                            && (living.getItemBySlot(EquipmentSlot.FEET).is(HERETIC_BOOTS.get())
                                || living.getItemBySlot(EquipmentSlot.FEET).is(CastleMobs.TOKOYAMI_BOOTS.get()))) return;
                    double slow = SETTINGS.briarSlowFactor();
                    entity.makeStuckInBlock(state, new Vec3(slow, slow, slow));
                }
            });
    static final RegistryObject<Block> PALE_NIGHTSHADE = BLOCKS.register("pale_nightshade", () ->
            new AshenPlantBlock(BlockBehaviour.Properties.copy(Blocks.WITHER_ROSE).mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .lightLevel(s -> SETTINGS.nightshadeLightLevel())) {
                @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
                    if (random.nextDouble() < SETTINGS.mistParticleChance()) {
                        level.addParticle(HERETIC_MIST.get(),
                                pos.getX() + 0.25 + random.nextDouble() * 0.5,
                                pos.getY() + 0.55 + random.nextDouble() * 0.25,
                                pos.getZ() + 0.25 + random.nextDouble() * 0.5,
                                0, 0.015, 0);
                    }
                }
            });
    static final RegistryObject<Block> GRAVESTONE = BLOCKS.register("gravestone", () ->
            new GothicMonumentBlock(BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).mapColor(MapColor.STONE).noOcclusion(),
                    Block.box(2, 0, 5, 14, 15, 11), Block.box(5, 0, 2, 11, 15, 14)));
    static final RegistryObject<Block> STONE_CROSS = BLOCKS.register("stone_cross", () ->
            new GothicMonumentBlock(BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).mapColor(MapColor.STONE).noOcclusion(),
                    Block.box(4, 0, 6, 12, 16, 10), Block.box(6, 0, 4, 10, 16, 12)));
    static final RegistryObject<Block> IRON_FENCE = BLOCKS.register("iron_fence", () ->
            new IronBarsBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BARS).mapColor(MapColor.COLOR_BLACK).noOcclusion()));
    static final RegistryObject<Block> GOTHIC_LANTERN = BLOCKS.register("gothic_lantern", () ->
            new LanternBlock(BlockBehaviour.Properties.copy(Blocks.SOUL_LANTERN).mapColor(MapColor.METAL)
                    .lightLevel(s -> SETTINGS.lanternLightLevel())));

    static final RegistryObject<Feature<NoneFeatureConfiguration>> ASHEN_GROUND_FEATURE =
            FEATURES.register("ashen_ground", HereticFeatures.AshenGroundFeature::new);
    static final RegistryObject<Feature<NoneFeatureConfiguration>> ASHEN_TREE_FEATURE =
            FEATURES.register("ashen_tree", HereticFeatures.AshenTreeFeature::new);
    static final RegistryObject<Feature<NoneFeatureConfiguration>> HERETIC_GRAVEYARD_FEATURE =
            FEATURES.register("heretic_graveyard", HereticFeatures.HereticGraveyardFeature::new);
    static final RegistryObject<Feature<NoneFeatureConfiguration>> HERETIC_PROPS_FEATURE =
            FEATURES.register("heretic_props", HereticFeatures.HereticPropsFeature::new);

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Solarion.ID, path);
    }

    static SoundEvent sound(String name) {
        return SOUND_MAP.get(name).get();
    }

    static void playSound(Entity source, String name) {
        source.level().playSound(null, source.getX(), source.getY(), source.getZ(), sound(name),
                source.getSoundSource(), MagicConfig.EFFECT_VOLUME.get().floatValue(), 1.0f);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ELDER_VAMPIRE.get(), ElderVampire.attributes());
        event.put(GHOUL_FAMILIAR.get(), NobleBloodForm.GhoulFamiliar.attributes());
        MOBS.forEach((name, type) -> event.put(type.get(), HereticMob.attributes(SETTINGS.foes().get(name))));
    }

    private static void spawns(SpawnPlacementRegisterEvent event) {
        MOBS.values().forEach(type -> event.register(type.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, HereticMob::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE));
    }

    static void register(IEventBus bus) {
        for (var entry : List.of(
                ASHEN_TURF, ASHEN_SOIL, GOTHIC_COBBLE, ASHEN_LOG, ASHEN_PLANKS, ASHEN_LEAVES,
                WITHERED_GRASS, BLOOD_BRIAR, PALE_NIGHTSHADE, GRAVESTONE, STONE_CROSS, IRON_FENCE, GOTHIC_LANTERN)) {
            ITEMS.register(entry.getId().getPath(), () -> new BlockItem(entry.get(), new Item.Properties()));
        }
        for (String name : MOB_SOUNDS) {
            SOUND_MAP.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name))));
        }
        SETTINGS.foes().forEach((name, spec) -> {
            var entityType = TYPES.register(name, () ->
                    EntityType.Builder.of(HereticMob::new, MobCategory.MONSTER)
                            .sized(spec.width(), spec.height())
                            .build(id(name).toString()));
            MOBS.put(name, entityType);
            int[] colors = switch (name) {
                case "frankenstein" -> new int[]{0x4C5C4B, 0x7BA3B0};
                case "werewolf" -> new int[]{0x3A3634, 0x8F2323};
                case "vampire" -> new int[]{0x1E1B24, 0x99182D};
                default -> new int[]{0x565D4F, 0x959C8C};
            };
            ITEMS.register(name + "_spawn_egg",
                    () -> new ForgeSpawnEggItem(entityType, colors[0], colors[1], new Item.Properties()));
        });
        ITEMS.register("elder_vampire_spawn_egg",
                () -> new ForgeSpawnEggItem(ELDER_VAMPIRE, 0xD8DCE4, 0x8F0B24, new Item.Properties()));
        PARTICLES.register(bus);
        SOUNDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        FEATURES.register(bus);
        CastleBlocks.register(bus);
        CastleMobs.register(bus);
        AshenWood.register(bus);
        QueensRoseForm.registerNetwork();
        bus.addListener(HereticForest::attributes);
        bus.addListener(HereticForest::spawns);
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            NobleBloodForm.registerDefinitions();
            QueensRoseForm.registerDefinitions();
        }));
        MinecraftForge.EVENT_BUS.addListener(HereticForest::install);
    }

    private static void install(ServerAboutToStartEvent event) {
        var access = event.getServer().registryAccess();
        var biomeRegistry = access.registryOrThrow(Registries.BIOME);
        var forest = biomeRegistry.getHolderOrThrow(BIOME);
        var preset = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        var values = new ArrayList<Pair<Climate.ParameterPoint, Holder<Biome>>>(preset.parameters().values());
        int changed = 0;
        for (int i = 0; i < values.size(); i++) {
            var entry = values.get(i);
            var key = entry.getSecond().unwrapKey().map(ResourceKey::location).orElse(null);
            if (!HereticForestRules.matchesSourceBiome(key, SETTINGS)) continue;
            var p = entry.getFirst();
            if (HereticForestRules.shouldReplaceClimate(p, SETTINGS)) {
                values.set(i, Pair.of(p, forest));
                changed++;
            }
        }
        if (changed > 0) ObfuscationReflectionHelper.setPrivateValue(MultiNoiseBiomeSourceParameterList.class,
                preset, new Climate.ParameterList<>(values), "f_273815_");
        Solarion.LOGGER.info("Heretic forest climate entries: {}", changed);
    }

    static class AshenPlantBlock extends BushBlock {
        private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 13, 14);

        AshenPlantBlock(Properties properties) {
            super(properties);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.is(ASHEN_TURF.get()) || state.is(ASHEN_SOIL.get()) || super.mayPlaceOn(state, level, pos);
        }
    }

    static final class GothicMonumentBlock extends HorizontalDirectionalBlock {
        private final VoxelShape northSouthShape;
        private final VoxelShape eastWestShape;

        GothicMonumentBlock(Properties properties, VoxelShape northSouthShape, VoxelShape eastWestShape) {
            super(properties);
            this.northSouthShape = northSouthShape;
            this.eastWestShape = eastWestShape;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(FACING).getAxis() == Direction.Axis.Z ? northSouthShape : eastWestShape;
        }
    }
}
