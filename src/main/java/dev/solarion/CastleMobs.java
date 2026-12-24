package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Content-side registration and one-time world population for Elisabeth's Castle Step 2. */
final class CastleMobs {
    static final CastleMobsRules.Settings CFG = CastleMobsRules.DATA;

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Solarion.ID);

    static final Map<String, RegistryObject<SoundEvent>> SOUND_MAP = new LinkedHashMap<>();
    private static final String[] CASTLE_SOUNDS = {
            "dark_knight_slash", "eima_dagger", "arcane_tome_cast",
            "agra_cast", "satarat_slash", "satarat_mirage",
            "guapal_scythe", "guapal_curse", "demon_slam", "castle_lieutenant_death"
    };

    // Regular Castle Mobs
    static final RegistryObject<EntityType<CastleMobEntities.DarkKnight>> DARK_KNIGHT = TYPES.register("dark_knight", () ->
            EntityType.Builder.of(CastleMobEntities.DarkKnight::new, MobCategory.MONSTER)
                    .sized(CFG.regular().get("dark_knight").width(), CFG.regular().get("dark_knight").height())
                    .build(HereticForest.id("dark_knight").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.Eima>> EIMA = TYPES.register("eima", () ->
            EntityType.Builder.of(CastleMobEntities.Eima::new, MobCategory.MONSTER)
                    .sized(CFG.regular().get("eima").width(), CFG.regular().get("eima").height())
                    .build(HereticForest.id("eima").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.ArcaneTome>> ARCANE_TOME = TYPES.register("arcane_tome", () ->
            EntityType.Builder.of(CastleMobEntities.ArcaneTome::new, MobCategory.MONSTER)
                    .sized(CFG.regular().get("arcane_tome").width(), CFG.regular().get("arcane_tome").height())
                    .build(HereticForest.id("arcane_tome").toString()));

    // 4 Direct Lieutenants
    static final RegistryObject<EntityType<CastleMobEntities.Agra>> AGRA = TYPES.register("agra", () ->
            EntityType.Builder.of(CastleMobEntities.Agra::new, MobCategory.MONSTER)
                    .sized(CFG.agra().width(), CFG.agra().height())
                    .build(HereticForest.id("agra").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.Satarat>> SATARAT = TYPES.register("satarat", () ->
            EntityType.Builder.of(CastleMobEntities.Satarat::new, MobCategory.MONSTER)
                    .sized(CFG.satarat().width(), CFG.satarat().height())
                    .build(HereticForest.id("satarat").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.Guapal>> GUAPAL = TYPES.register("guapal", () ->
            EntityType.Builder.of(CastleMobEntities.Guapal::new, MobCategory.MONSTER)
                    .sized(CFG.guapal().width(), CFG.guapal().height())
                    .build(HereticForest.id("guapal").toString()));
    static final RegistryObject<EntityType<CastleMobEntities.AbyssalDemon>> ABYSSAL_DEMON = TYPES.register("abyssal_demon", () ->
            EntityType.Builder.of(CastleMobEntities.AbyssalDemon::new, MobCategory.MONSTER)
                    .sized(CFG.abyssalDemon().width(), CFG.abyssalDemon().height())
                    .build(HereticForest.id("abyssal_demon").toString()));

    // Castle Projectile
    static final RegistryObject<EntityType<CastleProjectile>> PROJECTILE = TYPES.register("castle_projectile", () ->
            EntityType.Builder.<CastleProjectile>of(CastleProjectile::new, MobCategory.MISC)
                    .sized(0.65f, 0.65f)
                    .clientTrackingRange(64)
                    .updateInterval(2)
                    .build(HereticForest.id("castle_projectile").toString()));

    // 4 Unbreakable Lieutenant Rewards
    static final RegistryObject<Item> AGRA_STAFF = ITEMS.register("agra_staff", CastleRewards.AgraStaffItem::new);
    static final RegistryObject<Item> SATARAT_BELL = ITEMS.register("satarat_bell", CastleRewards.SataratBellItem::new);
    static final RegistryObject<Item> GUAPAL_SCYTHE = ITEMS.register("guapal_scythe", CastleRewards.GuapalScytheItem::new);
    static final RegistryObject<Item> DEMON_HEART_GREATSWORD = ITEMS.register("demon_heart_greatsword",
            CastleRewards.DemonGreatswordItem::new);

    static SoundEvent sound(String name) {
        return SOUND_MAP.get(name).get();
    }

    static void playSound(Entity source, String name) {
        source.level().playSound(null, source.getX(), source.getY(), source.getZ(), sound(name),
                source.getSoundSource(), MagicConfig.EFFECT_VOLUME.get().floatValue(), 1.0f);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(DARK_KNIGHT.get(), CastleMobEntities.DarkKnight.attributes());
        event.put(EIMA.get(), CastleMobEntities.Eima.attributes());
        event.put(ARCANE_TOME.get(), CastleMobEntities.ArcaneTome.attributes());
        event.put(AGRA.get(), CastleMobEntities.Agra.attributes());
        event.put(SATARAT.get(), CastleMobEntities.Satarat.attributes());
        event.put(GUAPAL.get(), CastleMobEntities.Guapal.attributes());
        event.put(ABYSSAL_DEMON.get(), CastleMobEntities.AbyssalDemon.attributes());
    }

    static void register(IEventBus bus) {
        for (String name : CASTLE_SOUNDS) {
            SOUND_MAP.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(HereticForest.id(name))));
        }
        ITEMS.register("dark_knight_spawn_egg", () -> new ForgeSpawnEggItem(DARK_KNIGHT, 0x16121C, 0xB81D3A, new Item.Properties()));
        ITEMS.register("eima_spawn_egg", () -> new ForgeSpawnEggItem(EIMA, 0x1C1722, 0xE6DDE4, new Item.Properties()));
        ITEMS.register("arcane_tome_spawn_egg", () -> new ForgeSpawnEggItem(ARCANE_TOME, 0x3A163D, 0xE8B949, new Item.Properties()));
        ITEMS.register("agra_spawn_egg", () -> new ForgeSpawnEggItem(AGRA, 0x26122B, 0xD92149, new Item.Properties()));
        ITEMS.register("satarat_spawn_egg", () -> new ForgeSpawnEggItem(SATARAT, 0x0C0A12, 0xFFE347, new Item.Properties()));
        ITEMS.register("guapal_spawn_egg", () -> new ForgeSpawnEggItem(GUAPAL, 0x0D0A14, 0xB24BF3, new Item.Properties()));
        ITEMS.register("abyssal_demon_spawn_egg", () -> new ForgeSpawnEggItem(ABYSSAL_DEMON, 0x1A080E, 0xFF3636, new Item.Properties()));
        SOUNDS.register(bus);
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(CastleMobs::attributes);
    }

    /** One-time content-side population for Elisabeth's Castle. Never overwrites existing chests or spawns duplicates. */
    @Mod.EventBusSubscriber(modid = Solarion.ID)
    public static final class CastleContents extends SavedData {
        private static final ResourceLocation GALLERY_LOOT = HereticForest.id("chests/elisabeth_castle_gallery");
        private static final ResourceLocation SANCTUM_LOOT = HereticForest.id("chests/elisabeth_castle_sanctum");

        record Hall(String id, String role, int floor, int[] center, int[] bounds) {}
        record Marker(String id, int floor, String room, int[] pos) {}
        record Layout(List<Hall> lieutenantHalls, List<Marker> chests, List<Marker> mobZones) {}

        private boolean populated;

        CastleContents() {}
        CastleContents(CompoundTag tag) { populated = tag.getBoolean("populated"); }

        @Override public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("populated", populated);
            return tag;
        }

        @SubscribeEvent public static void onLevelTick(TickEvent.LevelTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
            if (level.dimension() != Castle.KEY || level.players().isEmpty()) return;
            // Wait until Castle.Built has placed the castle floor at arrival column (0, 64, 0)
            if (level.isEmptyBlock(new BlockPos(0, 64, 0))) return;
            var data = level.getDataStorage().computeIfAbsent(CastleContents::new, CastleContents::new, "solarion_castle_stage2");
            if (data.populated) return;
            populate(level);
            data.populated = true;
            data.setDirty();
        }

        private static void populate(ServerLevel level) {
            var layout = FormDefinitions.read("/solarion-castle-layout.json", Layout.class);

            // 1. Place 8 treasure chests on top of the 8 royal_pedestals (facing toward room center)
            for (var c : layout.chests()) {
                var chestPos = new BlockPos(c.pos()[0], c.pos()[1] + 1, c.pos()[2]);
                Direction facing = chestPos.getX() < -20 ? Direction.EAST
                        : chestPos.getX() > 20 ? Direction.WEST
                        : chestPos.getZ() < 45 ? Direction.SOUTH : Direction.NORTH;
                level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 3);
                if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity be) {
                    boolean sanctum = c.room().equals("staff_scriptorium") || c.room().equals("feline_menagerie")
                            || c.room().equals("reaper_ossuary") || c.room().equals("demon_crucible");
                    be.setLootTable(sanctum ? SANCTUM_LOOT : GALLERY_LOOT, level.random.nextLong());
                }
            }

            // 2. Spawn 4 Direct Lieutenants inside their halls
            for (var h : layout.lieutenantHalls()) {
                Mob boss = switch (h.role()) {
                    case "staff_mage" -> AGRA.get().create(level);
                    case "feline" -> SATARAT.get().create(level);
                    case "scythe_reaper" -> GUAPAL.get().create(level);
                    case "great_demon" -> ABYSSAL_DEMON.get().create(level);
                    default -> null;
                };
                if (boss != null) {
                    double y = h.center()[1] + (boss instanceof CastleMobEntities.Guapal ? 1.2 : 0.0);
                    boss.moveTo(h.center()[0] + 0.5, y, h.center()[2] + 0.5, 0f, 0f);
                    boss.setPersistenceRequired();
                    level.addFreshEntity(boss);
                }
            }

            // 3. Spawn regular castle patrols (existing Vampire + 3 new Gothic castle mobs) across all 8 mobZones
            for (var z : layout.mobZones()) {
                double bx = z.pos()[0] + 0.5;
                double by = z.pos()[1];
                double bz = z.pos()[2] + 0.5;
                switch (z.id()) {
                    case "nave_south" -> {
                        spawnPatrol(level, DARK_KNIGHT.get(), bx - 2.0, by, bz);
                        spawnPatrol(level, EIMA.get(), bx + 2.0, by, bz);
                    }
                    case "nave_north" -> {
                        spawnPatrol(level, DARK_KNIGHT.get(), bx + 2.0, by, bz);
                        spawnPatrol(level, ARCANE_TOME.get(), bx - 2.0, by + 1.3, bz);
                        spawnPatrol(level, HereticForest.MOBS.get("vampire").get(), bx, by, bz + 2.0);
                    }
                    case "west_cloister_1f" -> {
                        spawnPatrol(level, ARCANE_TOME.get(), bx, by + 1.3, bz - 1.5);
                        spawnPatrol(level, EIMA.get(), bx, by, bz + 1.5);
                    }
                    case "east_cloister_1f" -> {
                        spawnPatrol(level, EIMA.get(), bx - 1.0, by, bz);
                        spawnPatrol(level, HereticForest.MOBS.get("vampire").get(), bx + 1.0, by, bz + 1.2);
                    }
                    case "crypt_west" -> {
                        spawnPatrol(level, DARK_KNIGHT.get(), bx, by, bz);
                        spawnPatrol(level, HereticForest.MOBS.get("vampire").get(), bx + 2.0, by, bz + 1.5);
                    }
                    case "crypt_east" -> {
                        spawnPatrol(level, DARK_KNIGHT.get(), bx, by, bz);
                        spawnPatrol(level, ARCANE_TOME.get(), bx - 2.0, by + 1.3, bz + 1.5);
                    }
                    case "gallery_west" -> {
                        spawnPatrol(level, EIMA.get(), bx, by, bz - 2.0);
                        spawnPatrol(level, ARCANE_TOME.get(), bx, by + 1.3, bz + 2.0);
                    }
                    case "gallery_east" -> {
                        spawnPatrol(level, DARK_KNIGHT.get(), bx, by, bz - 2.0);
                        spawnPatrol(level, HereticForest.MOBS.get("vampire").get(), bx, by, bz + 2.0);
                    }
                    default -> spawnPatrol(level, DARK_KNIGHT.get(), bx, by, bz);
                }
            }
            Solarion.LOGGER.info("Populated Elisabeth's Castle Stage 2: 8 chests, 4 lieutenants, and 8 patrol zones.");
        }

        private static void spawnPatrol(ServerLevel level, EntityType<? extends Mob> type, double x, double y, double z) {
            var mob = type.create(level);
            if (mob == null) return;
            mob.moveTo(x, y, z, level.random.nextFloat() * 360f, 0f);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
        }
    }
}
