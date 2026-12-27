package dev.solarion;

import com.google.gson.Gson;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.*;

import java.io.InputStreamReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Meadow {
    record Foe(double hp, double damage, double speed, double follow, float width, float height) {}
    record Settings(double plainsShare, int light, double butterflyChance, int butterflyLife,
                    int shootInterval, float shootRange, Map<String, Foe> foes) {}
    static final Settings SETTINGS = settings();
    static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, id("light_meadow"));
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Solarion.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Solarion.ID);
    static final RegistryObject<SimpleParticleType> BUTTERFLY =
            PARTICLES.register("meadow_butterfly", () -> new SimpleParticleType(false));
    static final RegistryObject<Block> STAND=BLOCKS.register(WeaponStand.ID, WeaponStand::new);
    static final RegistryObject<Block> BENCH = BLOCKS.register(MagicBench.ID,MagicBench::new);
    static final RegistryObject<Block> TRAVEL = BLOCKS.register("travel_crystal",TravelCrystal::new);
    static final RegistryObject<Block> WARP = BLOCKS.register("warp_crystal", Waystone::new);
    static final RegistryObject<Block> BLOOM = BLOCKS.register("light_bloom", () -> new BushBlock(
            BlockBehaviour.Properties.copy(Blocks.ALLIUM).lightLevel(state -> SETTINGS.light())) {
        @Override public void animateTick(net.minecraft.world.level.block.state.BlockState state,
                net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
            if (random.nextDouble() < SETTINGS.butterflyChance() && level.canSeeSky(pos))
                level.addParticle(BUTTERFLY.get(), pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 0, 0, 0);
        }
    });
    static final RegistryObject<EntityType<FlowerGuardian>> GUARDIAN = TYPES.register("flower_guardian", () ->
            EntityType.Builder.of(FlowerGuardian::new, MobCategory.MONSTER)
                    .sized(FlowerGuardian.RULES.width(), FlowerGuardian.RULES.height()).build("solarion:flower_guardian"));
    static final RegistryObject<Item> CORE = ITEMS.register("guardian_core", ()->new Item(new Item.Properties()));
    static final RegistryObject<Item> PETAL = ITEMS.register("guiding_petal", GuidingPetal::new);
    static final RegistryObject<Item> BLADE = ITEMS.register("red_flower_blade", FlowerBlade::new);
    static final RegistryObject<Item> BOX = ITEMS.register("flower_box", FlowerBox::new);
    static final RegistryObject<EntityType<StorageBloom>> STORAGE = TYPES.register("storage_bloom", ()->
            EntityType.Builder.<StorageBloom>of(StorageBloom::new,MobCategory.MISC).sized(.96f,.82f)
                    .noSave().noSummon().fireImmune().build("solarion:storage_bloom"));
    static final RegistryObject<Item> LARGE = ITEMS.register("large_skill_crystal", SkillCrystal::new);
    static final RegistryObject<Item> SEED = ITEMS.register("guardian_seed", FlowerGuardian.Seed::new);
    static final RegistryObject<Item> CRYSTAL = ITEMS.register("small_skill_crystal", SkillCrystal::new);
    static final Map<String, RegistryObject<EntityType<MeadowMob>>> MOBS = new LinkedHashMap<>();

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Solarion.ID, path);
    }

    private static Settings settings() {
        try (var in = new InputStreamReader(Meadow.class.getResourceAsStream("/solarion-field.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Settings.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void register(IEventBus bus) {
        FlowerMenu.register(bus);
        MagicBench.register(bus);
        ITEMS.register(MagicBench.ID,()->new BlockItem(BENCH.get(),new Item.Properties()));
        WeaponStand.TYPES.register(bus);
        ITEMS.register(WeaponStand.ID,()->new BlockItem(STAND.get(),new Item.Properties()));
        TravelCrystal.register(bus);
        ITEMS.register("travel_crystal",()->new BlockItem(TRAVEL.get(),new Item.Properties()));
        ITEMS.register("light_bloom", () -> new BlockItem(BLOOM.get(), new Item.Properties()));
        SETTINGS.foes().forEach((name, spec) -> MOBS.put(name, TYPES.register(name, () ->
                EntityType.Builder.of(MeadowMob::new, MobCategory.MONSTER).sized(spec.width(), spec.height())
                        .build(id(name).toString()))));
        PARTICLES.register(bus);
        LawTemple.register(BLOCKS,ITEMS);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(Meadow::attributes);
        bus.addListener(Meadow::spawns);
        MinecraftForge.EVENT_BUS.addListener(Meadow::install);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GUARDIAN.get(), FlowerGuardian.attributes());
        MOBS.forEach((name, type) -> event.put(type.get(), MeadowMob.attributes(SETTINGS.foes().get(name))));
    }

    private static void spawns(SpawnPlacementRegisterEvent event) {
        MOBS.values().forEach(type -> event.register(type.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, MeadowMob::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE));
    }

    // Forge 47's biome modifiers affect decoration/spawns, not the preset climate index.
    // Replace a deterministic subset of plains regions before level creation, retaining the preset codec.
    private static void install(ServerAboutToStartEvent event) {
        var access = event.getServer().registryAccess();
        var meadow = access.registryOrThrow(Registries.BIOME).getHolderOrThrow(BIOME);
        var preset = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        var values = new ArrayList<Pair<Climate.ParameterPoint, Holder<Biome>>>(preset.parameters().values());
        int changed = 0;
        for (int i = 0; i < values.size(); i++) {
            var entry = values.get(i);
            if (!entry.getSecond().is(Biomes.PLAINS)) continue;
            var p = entry.getFirst();
            // Pair identical surface and underground climate entries by omitting depth.
            int hash = Objects.hash(p.temperature(), p.humidity(), p.continentalness(), p.erosion(), p.weirdness());
            if (new Random(hash).nextDouble() < SETTINGS.plainsShare()) {
                values.set(i, Pair.of(p, meadow));
                changed++;
            }
        }
        if (changed > 0) ObfuscationReflectionHelper.setPrivateValue(MultiNoiseBiomeSourceParameterList.class,
                preset, new Climate.ParameterList<>(values), "f_273815_");
        Solarion.LOGGER.info("Light meadow climate entries: {}", changed);
    }
}
