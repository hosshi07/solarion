package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Star-named Astral weapons crafted from Astral Cavern & Magic Stone Cave materials. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
final class AstralWeapons {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Solarion.ID);

    private static RegistryObject<net.minecraft.sounds.SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(AstralCavern.id(name)));
    }

    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_NOVA_ALTAIR_ORBIT = sound("nova_altair_orbit");
    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_NOVA_ALTAIR_BURST = sound("nova_altair_burst");
    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_NOVA_VEGA_SIGIL = sound("nova_vega_sigil");
    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_NOVA_VEGA_CHARGE = sound("nova_vega_charge");
    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_NOVA_VEGA_DESCENT = sound("nova_vega_descent");
    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_NOVA_VEGA_IMPACT = sound("nova_vega_impact");
    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_GALAXIA_CHARGE = sound("galaxia_nebula_charge");
    static final RegistryObject<net.minecraft.sounds.SoundEvent> SFX_GALAXIA_HYPERNOVA = sound("galaxia_hypernova");

    static final RegistryObject<Item> SIRIUS_LANCE = ITEMS.register("sirius_lance", SiriusLanceItem::new);
    static final RegistryObject<Item> VEGA_BREAKER = ITEMS.register("vega_breaker", VegaBreakerItem::new);
    static final RegistryObject<Item> ALTAIR_CLEAVER = ITEMS.register("altair_cleaver", AltairCleaverItem::new);
    static final RegistryObject<Item> ANTARES_CORE = ITEMS.register("antares_core", AntaresCoreItem::new);
    static final RegistryObject<Item> NEBULA_SWORD = ITEMS.register("nebula_sword", NebulaSwordItem::new);
    static final RegistryObject<Item> NOVA_SIRIUS_LANCE = ITEMS.register("nova_sirius_lance", NovaSiriusLanceItem::new);
    static final RegistryObject<Item> NOVA_ALTAIR_CLEAVER = ITEMS.register("nova_altair_cleaver", NovaAltairCleaverItem::new);
    static final RegistryObject<Item> NOVA_VEGA_BREAKER = ITEMS.register("nova_vega_breaker", NovaVegaBreakerItem::new);
    static final RegistryObject<Item> NOVA_ANTARES_CORE = ITEMS.register("nova_antares_core", NovaAntaresCoreItem::new);
    static final RegistryObject<Item> GALAXIA = ITEMS.register("galaxia", GalaxiaItem::new);

    static final RegistryObject<EntityType<DarkNebulaEntity>> DARK_NEBULA = ENTITIES.register("dark_nebula",
            () -> EntityType.Builder.<DarkNebulaEntity>of(DarkNebulaEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build("solarion:dark_nebula"));

    static final RegistryObject<EntityType<NovaSiriusStarEntity>> NOVA_SIRIUS_STAR = ENTITIES.register("nova_sirius_star",
            () -> EntityType.Builder.<NovaSiriusStarEntity>of(NovaSiriusStarEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build("solarion:nova_sirius_star"));

    static final RegistryObject<EntityType<NovaAltairStarEntity>> NOVA_ALTAIR_STAR = ENTITIES.register("nova_altair_star",
            () -> EntityType.Builder.<NovaAltairStarEntity>of(NovaAltairStarEntity::new, MobCategory.MISC)
                    .sized(1.4f, 1.4f)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build("solarion:nova_altair_star"));

    static final RegistryObject<EntityType<NovaVegaStarEntity>> NOVA_VEGA_STAR = ENTITIES.register("nova_vega_star",
            () -> EntityType.Builder.<NovaVegaStarEntity>of(NovaVegaStarEntity::new, MobCategory.MISC)
                    .sized(2.0f, 2.0f)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .fireImmune()
                    .noSave()
                    .build("solarion:nova_vega_star"));

    static final RegistryObject<EntityType<VegaStarEntity>> VEGA_STAR = ENTITIES.register("vega_star",
            () -> EntityType.Builder.<VegaStarEntity>of(VegaStarEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .fireImmune()
                    .build("solarion:vega_star"));

    static final RegistryObject<EntityType<AntaresWardEntity>> ANTARES_WARD = ENTITIES.register("antares_ward",
            () -> EntityType.Builder.<AntaresWardEntity>of(AntaresWardEntity::new, MobCategory.MISC)
                    .sized(0.8f, 0.8f)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build("solarion:antares_ward"));

    static final RegistryObject<EntityType<PocketStarEntity>> POCKET_STAR = ENTITIES.register("pocket_star",
            () -> EntityType.Builder.<PocketStarEntity>of(PocketStarEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(12)
                    .updateInterval(10)
                    .fireImmune()
                    .noSave()
                    .build("solarion:pocket_star"));

    private record CritMark(int targetId, int tick) {}

    private static final Map<UUID, AntaresWardEntity> ANTARES_WARDS = new HashMap<>();
    private static final Map<UUID, Map<Integer, PocketStarEntity>> POCKET_STARS = new HashMap<>();
    private static final Map<UUID, Long> POCKET_STAR_DEBOUNCE = new HashMap<>();
    private static final Map<UUID, CritMark> GALAXIA_PENDING_CRIT = new HashMap<>();
    private static final ThreadLocal<Boolean> GALAXIA_SPLASH_GUARD = ThreadLocal.withInitial(() -> Boolean.FALSE);

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
    }

    private static final UUID DMG_UUID = UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF");
    private static final UUID SPD_UUID = UUID.fromString("FA233E1C-4180-4865-B01B-BCCE9785ACA3");

    private static boolean isProtectedTerrainDim(Level level) {
        var dim = level.dimension();
        return dim.equals(Castle.KEY) || dim.equals(PocketSpace.KEY);
    }

    /** Server-authoritative safe terrain break guard respecting protected dimensions, BEs, bedrock & BreakEvent. */
    static boolean safeBreakBlock(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (isProtectedTerrainDim(level)) return false;
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        if (!player.mayInteract(level, pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || Wards.protect(level,pos)) return false;
        if (state.getDestroySpeed(level, pos) < 0f) return false;
        if (!state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()) return false;
        if (MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player))) return false;
        return level.destroyBlock(pos, !player.getAbilities().instabuild, player);
    }

    private static boolean spendMana(ServerPlayer player, PlayerData.Affinity affinity, int baseMana) {
        if (DebugItems.unlimited(player)) return true;
        var price = AffinityScaling.price(player, affinity, baseMana);
        var state = MagicState.get(player);
        if (state.mana() < price.cost()) {
            player.displayClientMessage(Component.translatable("message.solarion.mana"), true);
            return false;
        }
        price.apply(player);
        if (price.cost() > 0) state.spendForm(price.cost()).commit(player);
        return true;
    }

    private static void applyCooldown(ServerPlayer player, Item item, PlayerData.Affinity affinity, int baseTicks) {
        if (DebugItems.unlimited(player)) return;
        int cd = AffinityScaling.cooldownWithPassives(Solarion.get(player), affinity, baseTicks);
        if (cd > 0) player.getCooldowns().addCooldown(item, cd);
    }

    /** Snaps an open-air aim coordinate down onto solid ground so Vega always has a dramatic landing point. */
    private static BlockPos rayGroundTarget(ServerPlayer player, double maxRange) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(maxRange));
        BlockHitResult hit = player.level().clip(new ClipContext(
                start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) return hit.getBlockPos();
        BlockPos air = BlockPos.containing(end);
        Level level = player.level();
        int minY = level.getMinBuildHeight();
        for (int dy = 0; dy <= 36 && air.getY() - dy > minY; dy++) {
            BlockPos cand = air.below(dy);
            if (!level.getBlockState(cand).isAir()) return cand;
        }
        return air;
    }

    private static boolean isTargetable(ServerPlayer caster, LivingEntity entity) {
        if (entity == caster || !entity.isAlive() || entity.isSpectator()) return false;
        if (entity instanceof Player p && (p.isCreative() || !caster.canHarmPlayer(p))) return false;
        return !(entity instanceof OwnableEntity pet && caster.getUUID().equals(pet.getOwnerUUID()));
    }

    private static Multimap<Attribute, AttributeModifier> meleeAttrs(double damage, double speed) {
        var builder = ImmutableMultimap.<Attribute, AttributeModifier>builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                DMG_UUID, "Weapon modifier", damage - 1.0, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                SPD_UUID, "Weapon modifier", speed, AttributeModifier.Operation.ADDITION));
        return builder.build();
    }

    private static String fmtSec(int ticks) {
        double sec = ticks / 20.0;
        return sec == Math.rint(sec) ? Integer.toString((int) sec) : String.format("%.1f", sec);
    }

    /** Client lookup used by Combat HUD to render the orange Antares barrier bar. */
    static AntaresWardEntity clientWardFor(Player player) {
        if (player == null || player.level() == null) return null;
        int id = player.getId();
        for (AntaresWardEntity ward : player.level().getEntitiesOfClass(
                AntaresWardEntity.class, player.getBoundingBox().inflate(4.0))) {
            if (ward.isAlive() && ward.ownerEntityId() == id && ward.hp() > 0f) {
                return ward;
            }
        }
        return null;
    }

    private static void clearWardFor(UUID playerId) {
        AntaresWardEntity prev = ANTARES_WARDS.remove(playerId);
        if (prev != null && !prev.isRemoved()) prev.discard();
    }

    private static void clearPocketStarsFor(UUID playerId) {
        POCKET_STAR_DEBOUNCE.remove(playerId);
        Map<Integer, PocketStarEntity> stars = POCKET_STARS.remove(playerId);
        if (stars == null) return;
        for (PocketStarEntity star : stars.values()) {
            if (star != null && !star.isRemoved()) star.discard();
        }
    }

    /** Spawns a serene, unreachable background star in Pocket Space matching the used star item. */
    private static void spawnPocketStar(ServerPlayer player, int starKind) {
        ServerLevel server = player.serverLevel();
        if (!server.dimension().equals(PocketSpace.KEY)) return;
        long now = server.getGameTime();
        Long last = POCKET_STAR_DEBOUNCE.get(player.getUUID());
        if (last != null && Math.abs(now - last) < 6L) return;
        POCKET_STAR_DEBOUNCE.put(player.getUUID(), now);

        var rooms = PocketSpace.Rooms.of(server);
        var room = new PocketSpace.Room(rooms.center(player.getUUID()), rooms.side(player.getUUID()));
        Vec3 roomCenter = Vec3.atCenterOf(room.anchor()).add(0, room.side() * 0.5, 0);

        Vec3 rawLook = player.getLookAngle();
        double dy = Math.max(0.18, rawLook.y);
        Vec3 dir = new Vec3(rawLook.x, dy, rawLook.z).normalize();
        double minOutside = room.side() * 0.72 + 16.0;
        double dist = Mth.clamp(minOutside, 22.0, 52.0);
        Vec3 pos = roomCenter.add(dir.scale(dist));
        if (pos.y < room.anchor().getY() + 2.5) {
            pos = new Vec3(pos.x, room.anchor().getY() + 2.5, pos.z);
        }
        if (room.contains(BlockPos.containing(pos))) {
            pos = roomCenter.add(dir.scale(room.side() * 0.55 + 10.0));
        }

        Map<Integer, PocketStarEntity> stars = POCKET_STARS.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
        PocketStarEntity prev = stars.remove(starKind);
        if (prev != null && !prev.isRemoved()) prev.discard();

        PocketStarEntity star = POCKET_STAR.get().create(server);
        if (star != null) {
            star.setup(player.getUUID(), starKind, server.random.nextInt(10000));
            star.moveTo(pos.x, pos.y, pos.z, 0f, 0f);
            server.addFreshEntity(star);
            stars.put(starKind, star);
        }

        float pitch = switch (starKind) {
            case PocketStarEntity.STAR_SIRIUS -> 1.55f;
            case PocketStarEntity.STAR_VEGA -> 1.35f;
            case PocketStarEntity.STAR_ALTAIR -> 1.18f;
            default -> 0.78f;
        };
        server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.38f, pitch);
    }

    // -----------------------------------------------------------------------
    // 1. SIRIUS LANCE (SPACE) — Straight 3x3 starlight piercing tunnel
    // -----------------------------------------------------------------------
    static final class SiriusLanceItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> attrs;

        SiriusLanceItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
            var c = AstralWeaponsRules.DATA.siriusLance();
            this.attrs = meleeAttrs(c.meleeDamage(), c.attackSpeed());
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? attrs : super.getDefaultAttributeModifiers(slot);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_SIRIUS);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.siriusLance();
            if (!spendMana(player, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            int length = (int) Math.min(cfg.maxLength(),
                    Math.round(cfg.baseLength() * AffinityScaling.range(data, PlayerData.Affinity.SPACE) * ForgeGear.reach(stack)));
            Vec3 eye = player.getEyePosition();
            Vec3 dir = player.getLookAngle().normalize();

            for (BlockPos bp : AstralWeaponsRules.collectTunnel(eye, dir, length, cfg.tunnelRadius())) {
                safeBreakBlock(server, player, bp);
            }
            for (double d = 1.0; d <= length; d += 0.65) {
                Vec3 pt = eye.add(dir.scale(d));
                server.sendParticles(AstralCavern.ASTRAL_STAR.get(), pt.x, pt.y, pt.z, 3, 0.35, 0.35, 0.35, 0.04);
                server.sendParticles(ParticleTypes.END_ROD, pt.x, pt.y, pt.z, 1, 0.15, 0.15, 0.15, 0.01);
            }
            AABB hitBox = new AABB(eye, eye.add(dir.scale(length))).inflate(cfg.tunnelRadius() + 0.8);
            for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, hitBox, ent -> isTargetable(player, ent))) {
                Vec3 rel = e.getBoundingBox().getCenter().subtract(eye);
                double along = rel.dot(dir);
                if (along >= 0.0 && along <= length + 0.8 && rel.subtract(dir.scale(along)).length() <= cfg.tunnelRadius() + 0.95) {
                    float dmg = AffinityScaling.damage(player, e, PlayerData.Affinity.SPACE, cfg.damage() * ForgeGear.power(stack));
                    e.hurt(player.damageSources().indirectMagic(player, player), dmg);
                    e.push(dir.x * 0.55, 0.22, dir.z * 0.55);
                }
            }
            server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 1.35f);
            server.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.55f, 1.75f);
            applyCooldown(player, this, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.siriusLance();
            tip.add(Component.translatable("tooltip.solarion.sirius_lance", Math.min(c.maxLength(),Math.round(c.baseLength()*ForgeGear.reach(stack))), WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"damage",
                    WeaponTooltip.power(stack,c.damage()));
        }
    }

    // -----------------------------------------------------------------------
    // 2. VEGA BREAKER (NATURE) — 10s Grand Sky Ritual & Descending Blue Star
    // -----------------------------------------------------------------------
    static final class VegaBreakerItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> attrs;

        VegaBreakerItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
            var c = AstralWeaponsRules.DATA.vegaBreaker();
            this.attrs = meleeAttrs(c.meleeDamage(), c.attackSpeed());
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? attrs : super.getDefaultAttributeModifiers(slot);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_VEGA);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.vegaBreaker();
            if (!spendMana(player, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            double craterRadius = Math.min(cfg.maxRadius(),
                    cfg.baseRadius() * AffinityScaling.range(data, PlayerData.Affinity.NATURE) * ForgeGear.reach(stack));
            BlockPos impact = rayGroundTarget(player, cfg.castRange()*ForgeGear.reach(stack));
            Vec3 skyCenter = new Vec3(impact.getX() + 0.5, impact.getY() + cfg.skyHeight(), impact.getZ() + 0.5);

            VegaStarEntity star = VEGA_STAR.get().create(server);
            if (star != null) {
                star.setup(player.getUUID(), impact, (float) craterRadius, (float) (cfg.damage() * ForgeGear.power(stack)),
                        cfg.chargeTicks(), cfg.descentTicks(), (float) cfg.starMaxRadius(),
                        skyCenter.y, impact.getY() + 0.5);
                star.moveTo(skyCenter.x, skyCenter.y, skyCenter.z, 0f, 0f);
                server.addFreshEntity(star);
                PlayerSync.startCircle(player, new SigilStart(
                        "vega_grand_sigil", server.getGameTime(), star.getId(),
                        skyCenter, 0f, -90f, server.random.nextLong()));
            }
            server.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4f, 0.72f);
            server.playSound(null, impact, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.6f, 0.64f);
            player.displayClientMessage(Component.translatable("message.solarion.vega_ritual_start"), true);
            applyCooldown(player, this, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.vegaBreaker();
            tip.add(Component.translatable("tooltip.solarion.vega_breaker",
                    fmtSec(c.chargeTicks()), ForgeGear.number(Math.min(c.maxRadius(),c.baseRadius()*ForgeGear.reach(stack))), WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"damage_range",
                    WeaponTooltip.power(stack,c.damage()), WeaponTooltip.reach(stack,c.castRange()));
        }
    }

    // -----------------------------------------------------------------------
    // 2B. VEGA STAR ENTITY — Synced 3-Phase Sky Ritual, Descent & Supernova
    // -----------------------------------------------------------------------
    static final class VegaStarEntity extends Entity {
        static final int PHASE_CHARGE = 0;
        static final int PHASE_DESCENT = 1;
        static final int PHASE_BLAST = 2;
        static final int BLAST_DURATION = 24;

        private static final EntityDataAccessor<Integer> PHASE =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> CHARGE_TICKS =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DESCENT_TICKS =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> MAX_STAR_RADIUS =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> BLAST_RADIUS =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> START_Y =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> TARGET_Y =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Integer> IMPACT_AGE =
                SynchedEntityData.defineId(VegaStarEntity.class, EntityDataSerializers.INT);

        private static final DustParticleOptions PALE_BLUE_DUST =
                new DustParticleOptions(new Vector3f(0.46f, 0.80f, 1.0f), 1.55f);
        private static final DustParticleOptions WHITE_BLUE_DUST =
                new DustParticleOptions(new Vector3f(0.90f, 0.97f, 1.0f), 1.25f);

        private UUID ownerId;
        private BlockPos impactPos = BlockPos.ZERO;
        private float baseDamage = 95.0f;
        private boolean blastShakeTriggered;

        VegaStarEntity(EntityType<? extends VegaStarEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(UUID ownerId, BlockPos impactPos, float blastRadius, float baseDamage,
                   int chargeTicks, int descentTicks, float maxStarRadius,
                   double startY, double targetY) {
            this.ownerId = ownerId;
            this.impactPos = impactPos.immutable();
            this.baseDamage = baseDamage;
            entityData.set(PHASE, PHASE_CHARGE);
            entityData.set(AGE, 0);
            entityData.set(CHARGE_TICKS, Math.max(20, chargeTicks));
            entityData.set(DESCENT_TICKS, Math.max(10, descentTicks));
            entityData.set(MAX_STAR_RADIUS, Math.max(1.0f, maxStarRadius));
            entityData.set(BLAST_RADIUS, Math.max(2.0f, blastRadius));
            entityData.set(START_Y, (float) startY);
            entityData.set(TARGET_Y, (float) targetY);
            entityData.set(IMPACT_AGE, 0);
        }

        int phase() { return entityData.get(PHASE); }
        int ageTicks() { return entityData.get(AGE); }
        int chargeTicks() { return Math.max(1, entityData.get(CHARGE_TICKS)); }
        int descentTicks() { return Math.max(1, entityData.get(DESCENT_TICKS)); }
        float maxStarRadius() { return entityData.get(MAX_STAR_RADIUS); }
        float blastRadius() { return entityData.get(BLAST_RADIUS); }
        float startY() { return entityData.get(START_Y); }
        float targetY() { return entityData.get(TARGET_Y); }
        int impactAge() { return entityData.get(IMPACT_AGE); }

        @Override protected void defineSynchedData() {
            entityData.define(PHASE, PHASE_CHARGE);
            entityData.define(AGE, 0);
            entityData.define(CHARGE_TICKS, 200);
            entityData.define(DESCENT_TICKS, 64);
            entityData.define(MAX_STAR_RADIUS, 3.6f);
            entityData.define(BLAST_RADIUS, 7.5f);
            entityData.define(START_Y, 84.0f);
            entityData.define(TARGET_Y, 64.0f);
            entityData.define(IMPACT_AGE, 0);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return super.getBoundingBoxForCulling().inflate(28.0);
        }

        @Override public boolean isPickable() { return false; }

        @Override public boolean shouldRenderAtSqrDistance(double distSqr) {
            return distSqr < 160.0 * 160.0;
        }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                clientParticles();
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            int age = ageTicks() + 1;
            entityData.set(AGE, age);
            int ph = phase();
            int charge = chargeTicks();
            int descent = descentTicks();

            if (ph == PHASE_CHARGE) {
                setPos(getX(), startY(), getZ());
                if (age % 20 == 0) {
                    float p = Mth.clamp((float) age / charge, 0f, 1f);
                    float pitch = 0.65f + p * 0.95f;
                    server.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                            SoundSource.PLAYERS, 1.3f, pitch);
                    if (age % 40 == 0) {
                        server.playSound(null, blockPosition(), SoundEvents.BEACON_AMBIENT,
                                SoundSource.PLAYERS, 1.15f, 0.72f + p * 0.55f);
                    }
                }
                if (age == (int) (charge * 0.80f) || age == (int) (charge * 0.92f)) {
                    server.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE,
                            SoundSource.PLAYERS, 1.25f, age > charge * 0.85f ? 0.92f : 0.72f);
                }
                if (age >= charge) {
                    entityData.set(PHASE, PHASE_DESCENT);
                    server.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE,
                            SoundSource.PLAYERS, 1.6f, 0.60f);
                    server.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER,
                            SoundSource.PLAYERS, 1.1f, 0.58f);
                }
            } else if (ph == PHASE_DESCENT) {
                int d = age - charge;
                double u = Mth.clamp((double) d / descent, 0.0, 1.0);
                double eased = 0.25 * u + 0.75 * u * u;
                double curY = Mth.lerp(eased, startY(), targetY());
                setPos(getX(), curY, getZ());
                if (d % 16 == 0) {
                    server.playSound(null, blockPosition(), SoundEvents.ELYTRA_FLYING,
                            SoundSource.PLAYERS, 0.9f, 0.55f);
                }
                boolean hitGround = d >= 8 && curY < startY() - 4.0
                        && !server.getBlockState(blockPosition().below()).isAir();
                if (d >= descent || hitGround) {
                    detonate(server, age);
                }
            } else {
                if (age - impactAge() >= BLAST_DURATION) {
                    discard();
                }
            }
        }

        private void detonate(ServerLevel server, int age) {
            entityData.set(PHASE, PHASE_BLAST);
            entityData.set(IMPACT_AGE, age);
            double iy = getY();
            if (Math.abs(iy - targetY()) < 2.5) iy = targetY();
            setPos(getX(), iy, getZ());
            BlockPos centerPos = BlockPos.containing(getX(), iy, getZ());
            Vec3 center = new Vec3(getX(), iy, getZ());
            float radius = blastRadius();

            ServerPlayer owner = ownerId != null ? server.getServer().getPlayerList().getPlayer(ownerId) : null;
            if (owner != null && owner.serverLevel() == server) {
                for (BlockPos bp : AstralWeaponsRules.collectCrater(centerPos, radius)) {
                    safeBreakBlock(server, owner, bp);
                }
                AABB area = new AABB(center, center).inflate(radius + 3.5);
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, area, ent -> isTargetable(owner, ent))) {
                    Vec3 diff = e.position().subtract(center);
                    double dist = diff.length();
                    if (dist <= radius + 3.5) {
                        float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.NATURE, baseDamage);
                        e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                        Vec3 n = dist > 1e-4 ? diff.normalize() : new Vec3(0, 1, 0);
                        double kb = 1.45 + Math.max(0.0, 1.0 - dist / (radius + 3.5)) * 1.15;
                        e.push(n.x * kb, 0.72, n.z * kb);
                    }
                }
            }

            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, 5, 2.2, 1.2, 2.2, 0.0);
            server.sendParticles(AstralCavern.ASTRAL_STAR.get(), center.x, center.y + 1.0, center.z, 84, radius * 0.72, radius * 0.55, radius * 0.72, 0.22);
            server.sendParticles(ParticleTypes.END_ROD, center.x, center.y + 1.0, center.z, 56, radius * 0.65, radius * 0.52, radius * 0.65, 0.16);
            server.sendParticles(PALE_BLUE_DUST, center.x, center.y + 1.0, center.z, 64, radius * 0.75, radius * 0.50, radius * 0.75, 0.12);
            server.sendParticles(WHITE_BLUE_DUST, center.x, center.y + 1.4, center.z, 40, radius * 0.55, radius * 0.45, radius * 0.55, 0.10);

            server.playSound(null, centerPos, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0f, 0.58f);
            server.playSound(null, centerPos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.6f, 0.68f);
            server.playSound(null, centerPos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.4f, 0.62f);
            server.playSound(null, centerPos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2.4f, 0.55f);
        }

        private void clientParticles() {
            int ph = phase();
            int age = ageTicks();
            if (ph == PHASE_CHARGE) {
                float p = Mth.clamp((float) age / chargeTicks(), 0f, 1f);
                int count = 4 + (int) (p * 5);
                for (int i = 0; i < count; i++) {
                    double angle = random.nextDouble() * Math.PI * 2.0;
                    double rad = 12.0 + random.nextDouble() * 10.0;
                    double dy = (random.nextDouble() - 0.5) * 9.0;
                    double px = getX() + Math.cos(angle) * rad;
                    double py = getY() + dy;
                    double pz = getZ() + Math.sin(angle) * rad;
                    double pull = 0.065 + p * 0.055;
                    double swirl = 0.075 + p * 0.045;
                    double vx = -Math.cos(angle) * pull - Math.sin(angle) * swirl;
                    double vy = -dy * 0.042;
                    double vz = -Math.sin(angle) * pull + Math.cos(angle) * swirl;
                    var pt = (i % 3 == 0) ? ParticleTypes.END_ROD
                            : (i % 2 == 0) ? PALE_BLUE_DUST : AstralCavern.ASTRAL_STAR.get();
                    level().addParticle(pt, px, py, pz, vx, vy, vz);
                }
            } else if (ph == PHASE_DESCENT) {
                float r = maxStarRadius();
                for (int i = 0; i < 6; i++) {
                    double a = random.nextDouble() * Math.PI * 2.0;
                    double dist = random.nextDouble() * r * 0.85;
                    double px = getX() + Math.cos(a) * dist;
                    double pz = getZ() + Math.sin(a) * dist;
                    level().addParticle(i % 2 == 0 ? WHITE_BLUE_DUST : AstralCavern.ASTRAL_STAR.get(),
                            px, getY() + r * 0.45, pz,
                            (random.nextDouble() - 0.5) * 0.08, 0.24 + random.nextDouble() * 0.14, (random.nextDouble() - 0.5) * 0.08);
                }
                for (int i = 0; i < 4; i++) {
                    double a = random.nextDouble() * Math.PI * 2.0;
                    double dr = r * (0.9 + random.nextDouble() * 0.8);
                    level().addParticle(ParticleTypes.END_ROD,
                            getX() + Math.cos(a) * dr, targetY() + 0.25, getZ() + Math.sin(a) * dr,
                            0, 0.05, 0);
                }
            } else if (ph == PHASE_BLAST && !blastShakeTriggered) {
                blastShakeTriggered = true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleStage3Client.triggerCameraShake(position(), 2.4f));
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {
            if (tag.hasUUID("owner")) ownerId = tag.getUUID("owner");
            impactPos = new BlockPos(tag.getInt("ix"), tag.getInt("iy"), tag.getInt("iz"));
            baseDamage = tag.getFloat("dmg");
            entityData.set(PHASE, tag.getInt("phase"));
            entityData.set(AGE, tag.getInt("age"));
            entityData.set(CHARGE_TICKS, Math.max(20, tag.getInt("charge")));
            entityData.set(DESCENT_TICKS, Math.max(10, tag.getInt("descent")));
            entityData.set(MAX_STAR_RADIUS, Math.max(1.0f, tag.getFloat("starR")));
            entityData.set(BLAST_RADIUS, Math.max(2.0f, tag.getFloat("blastR")));
            entityData.set(START_Y, tag.getFloat("startY"));
            entityData.set(TARGET_Y, tag.getFloat("targetY"));
            entityData.set(IMPACT_AGE, tag.getInt("impactAge"));
        }

        @Override protected void addAdditionalSaveData(CompoundTag tag) {
            if (ownerId != null) tag.putUUID("owner", ownerId);
            tag.putInt("ix", impactPos.getX());
            tag.putInt("iy", impactPos.getY());
            tag.putInt("iz", impactPos.getZ());
            tag.putFloat("dmg", baseDamage);
            tag.putInt("phase", phase());
            tag.putInt("age", ageTicks());
            tag.putInt("charge", chargeTicks());
            tag.putInt("descent", descentTicks());
            tag.putFloat("starR", maxStarRadius());
            tag.putFloat("blastR", blastRadius());
            tag.putFloat("startY", startY());
            tag.putFloat("targetY", targetY());
            tag.putInt("impactAge", impactAge());
        }

        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }
    }

    // -----------------------------------------------------------------------
    // 3. ALTAIR CLEAVER (ORDER) — Horizontal fan leveling slice
    // -----------------------------------------------------------------------
    static final class AltairCleaverItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> attrs;

        AltairCleaverItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
            var c = AstralWeaponsRules.DATA.altairCleaver();
            this.attrs = meleeAttrs(c.meleeDamage(), c.attackSpeed());
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? attrs : super.getDefaultAttributeModifiers(slot);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_ALTAIR);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.altairCleaver();
            if (!spendMana(player, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            int length = (int) Math.min(cfg.maxLength(),
                    Math.round(cfg.baseLength() * AffinityScaling.range(data, PlayerData.Affinity.ORDER) * ForgeGear.reach(stack)));
            BlockPos origin = player.blockPosition();
            Vec3 look = player.getLookAngle();
            var slice = AstralWeaponsRules.collectFlatSlice(origin, look, length, cfg.halfWidth(), cfg.sliceHeight());
            for (BlockPos bp : slice) {
                safeBreakBlock(server, player, bp);
            }
            Vec3 hFwd = new Vec3(look.x, 0, look.z);
            if (hFwd.lengthSqr() < 1e-6) hFwd = new Vec3(0, 0, 1);
            hFwd = hFwd.normalize();
            Vec3 mid = Vec3.atBottomCenterOf(origin).add(hFwd.scale(length * 0.55)).add(0, 1.0, 0);
            server.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 26, cfg.halfWidth() * 0.75, 0.45, cfg.halfWidth() * 0.75, 0.10);
            server.sendParticles(AstralCavern.ASTRAL_STAR.get(), mid.x, mid.y, mid.z, 20, cfg.halfWidth() * 0.7, 0.35, cfg.halfWidth() * 0.7, 0.08);
            AABB area = new AABB(origin).expandTowards(hFwd.scale(length)).inflate(cfg.halfWidth(), cfg.sliceHeight(), cfg.halfWidth());
            for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, area, ent -> isTargetable(player, ent))) {
                if (slice.contains(e.blockPosition()) || slice.contains(e.blockPosition().above())) {
                    float dmg = AffinityScaling.damage(player, e, PlayerData.Affinity.ORDER, cfg.damage() * ForgeGear.power(stack));
                    e.hurt(player.damageSources().indirectMagic(player, player), dmg);
                    e.push(hFwd.x * 0.65, 0.25, hFwd.z * 0.65);
                }
            }
            server.playSound(null, origin, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.3f, 1.25f);
            server.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.45f);
            applyCooldown(player, this, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.altairCleaver();
            tip.add(Component.translatable("tooltip.solarion.altair_cleaver", Math.min(c.maxLength(),Math.round(c.baseLength()*ForgeGear.reach(stack))), WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"damage",
                    WeaponTooltip.power(stack,c.damage()));
        }
    }

    // -----------------------------------------------------------------------
    // 4. ANTARES CORE (CHAOS) — Orange Stellar Barrier + Orbiting Blue Ring
    //    (Zero terrain destruction!)
    // -----------------------------------------------------------------------
    static final class AntaresCoreItem extends Item implements DebugItems.AbilityItem {
        AntaresCoreItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_ANTARES);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.antaresCore();
            if (!spendMana(player, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            clearWardFor(player.getUUID());
            AntaresWardEntity ward = ANTARES_WARD.get().create(server);
            if (ward != null) {
                ward.setup(player.getId(), player.getUUID(),
                        (float) cfg.barrierHp(), cfg.durationTicks(),
                        (float) (cfg.orbitDamage() * ForgeGear.power(stack)), (float) (cfg.orbitRadius()*ForgeGear.reach(stack)),
                        cfg.hitIntervalTicks(), cfg.weaknessTicks(), cfg.weaknessAmplifier());
                ward.moveTo(player.getX(), player.getY(), player.getZ(), 0f, 0f);
                server.addFreshEntity(ward);
                ANTARES_WARDS.put(player.getUUID(), ward);
            }

            // Activation burst (warm orange core + blue Hymetius sparks)
            double cx = player.getX(), cy = player.getY() + player.getBbHeight() * 0.55, cz = player.getZ();
            server.sendParticles(AntaresWardEntity.ORANGE_DUST, cx, cy, cz, 28, 0.9, 0.9, 0.9, 0.08);
            server.sendParticles(AntaresWardEntity.SAPPHIRE_DUST, cx, cy, cz, 24, 1.8, 0.4, 1.8, 0.10);
            server.sendParticles(AstralCavern.ASTRAL_STAR.get(), cx, cy, cz, 18, 1.6, 0.6, 1.6, 0.10);
            server.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.15f, 0.85f);
            server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1f, 0.72f);
            server.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8f, 0.75f);

            applyCooldown(player, this, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.antaresCore();
            int hearts = (int) Math.round(c.barrierHp() / 2.0);
            tip.add(Component.translatable("tooltip.solarion.antares_core",
                    fmtSec(c.durationTicks()), hearts, fmtSec(c.weaknessTicks()), WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"orbit",
                    WeaponTooltip.power(stack,c.orbitDamage()), WeaponTooltip.reach(stack,c.orbitRadius()));
        }
    }

    // -----------------------------------------------------------------------
    // 4B. ANTARES WARD ENTITY — Synced Orange Barrier & Orbiting Blue Particles
    // -----------------------------------------------------------------------
    static final class AntaresWardEntity extends Entity {
        static final float RING_TILT_RAD = (float) Math.toRadians(22.0);
        static final float RING_SPEED = 0.14f;

        static final DustParticleOptions ORANGE_DUST =
                new DustParticleOptions(new Vector3f(1.0f, 0.48f, 0.16f), 1.25f);
        static final DustParticleOptions SAPPHIRE_DUST =
                new DustParticleOptions(new Vector3f(0.22f, 0.54f, 1.0f), 1.35f);
        static final DustParticleOptions CYAN_DUST =
                new DustParticleOptions(new Vector3f(0.56f, 0.86f, 1.0f), 1.05f);

        private static final EntityDataAccessor<Integer> OWNER_ENTITY_ID =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> HP =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> CAPACITY =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> MAX_DURATION =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> ORBIT_RADIUS =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Boolean> NOVA_MODE =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.BOOLEAN);
        private static final EntityDataAccessor<Integer> ACTIVE_PLANET =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AOE_PULSE =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> BUFF_TICKS =
                SynchedEntityData.defineId(AntaresWardEntity.class, EntityDataSerializers.INT);

        private UUID ownerUuid;
        private float orbitDamage = 12.0f;
        private int hitIntervalTicks = 12;
        private int weaknessTicks = 40;
        private int weaknessAmplifier = 1;
        private final Map<Integer, Integer> lastHitTick = new HashMap<>();

        // Nova Antares 4-planet autonomous Tzitzimitl state
        private int planetCooldown = 20;
        private int planetWindup = 0;
        private double planetScanRange = 18.0;
        private int planetCooldownBase = 42;
        private int planetWindupBase = 14;
        private double aoeRadius = 6.5;
        private float aoeDamage = 26.0f;
        private float barrierHealAmount = 14.0f;
        private int buffDuration = 120;
        private float buffDamageMult = 1.35f;
        private float volleyDamage = 18.0f;

        AntaresWardEntity(EntityType<? extends AntaresWardEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(int ownerEntityId, UUID ownerUuid, float barrierHp, int durationTicks,
                   float orbitDamage, float orbitRadius, int hitIntervalTicks,
                   int weaknessTicks, int weaknessAmplifier) {
            this.ownerUuid = ownerUuid;
            this.orbitDamage = orbitDamage;
            this.hitIntervalTicks = hitIntervalTicks;
            this.weaknessTicks = weaknessTicks;
            this.weaknessAmplifier = weaknessAmplifier;
            entityData.set(OWNER_ENTITY_ID, ownerEntityId);
            entityData.set(HP, barrierHp);
            entityData.set(CAPACITY, barrierHp);
            entityData.set(AGE, 0);
            entityData.set(MAX_DURATION, Math.max(20, durationTicks));
            entityData.set(ORBIT_RADIUS, Math.max(1.2f, orbitRadius));
        }

        int ownerEntityId() { return entityData.get(OWNER_ENTITY_ID); }
        float hp() { return entityData.get(HP); }
        float capacity() { return Math.max(1f, entityData.get(CAPACITY)); }
        int ageTicks() { return entityData.get(AGE); }
        int maxDuration() { return Math.max(1, entityData.get(MAX_DURATION)); }
        float orbitRadius() { return entityData.get(ORBIT_RADIUS); }
        boolean isNovaMode() { return entityData.get(NOVA_MODE); }
        int activePlanet() { return entityData.get(ACTIVE_PLANET); }
        int aoePulse() { return entityData.get(AOE_PULSE); }
        int buffTicks() { return entityData.get(BUFF_TICKS); }

        void setupNova(int ownerEntityId, UUID ownerUuid, AstralWeaponsRules.NovaAntaresSpec spec, ItemStack stack) {
            setup(ownerEntityId, ownerUuid, (float) spec.barrierHp(), spec.durationTicks(),
                    (float) (spec.orbitDamage()*ForgeGear.power(stack)), (float) (spec.orbitRadius()*ForgeGear.reach(stack)),
                    spec.hitIntervalTicks(), spec.weaknessTicks(), spec.weaknessAmplifier());
            this.planetScanRange = spec.planetScanRange()*ForgeGear.reach(stack);
            this.planetCooldownBase = ForgeGear.reduce(stack,"cooldown",spec.planetCooldownTicks());
            this.planetWindupBase = spec.planetWindupTicks();
            this.aoeRadius = (spec.aoeRadius()*ForgeGear.reach(stack));
            this.aoeDamage = (float) (spec.aoeDamage()*ForgeGear.power(stack));
            this.barrierHealAmount = (float) spec.barrierHealAmount();
            this.buffDuration = spec.buffTicks();
            this.buffDamageMult = (float) spec.buffDamageMult();
            this.volleyDamage = (float) (spec.volleyDamage()*ForgeGear.power(stack));
            this.planetCooldown = 16;
            this.planetWindup = 0;
            entityData.set(NOVA_MODE, true);
            entityData.set(ACTIVE_PLANET, -1);
            entityData.set(AOE_PULSE, 0);
            entityData.set(BUFF_TICKS, 0);
        }

        void restoreBarrier(float amount) {
            if (amount <= 0f || hp() <= 0f) return;
            float next = Math.min(capacity(), hp() + amount);
            entityData.set(HP, next);
            if (level() instanceof ServerLevel server) {
                double cx = getX(), cy = getY() + 1.1, cz = getZ();
                server.sendParticles(CYAN_DUST, cx, cy, cz, 24, 1.0, 1.0, 1.0, 0.08);
                server.sendParticles(AstralCavern.ASTRAL_STAR.get(), cx, cy, cz, 14, 0.9, 0.9, 0.9, 0.06);
                server.playSound(null, blockPosition(), AstralEntities.SFX_PLANET_BARRIER.get(),
                        SoundSource.PLAYERS, 1.25f, 1.12f);
            }
        }

        void absorbDamage(float amount) {
            float next = Math.max(0f, hp() - amount);
            entityData.set(HP, next);
            if (!(level() instanceof ServerLevel server)) return;
            double cx = getX(), cy = getY() + 1.0, cz = getZ();
            if (next <= 0f) {
                server.sendParticles(ORANGE_DUST, cx, cy, cz, 32, 1.0, 1.1, 1.0, 0.14);
                server.sendParticles(SAPPHIRE_DUST, cx, cy, cz, 22, 1.5, 0.5, 1.5, 0.14);
                server.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.05f, 0.85f);
                server.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.1f, 0.72f);
                if (ownerUuid != null && ANTARES_WARDS.get(ownerUuid) == this) {
                    ANTARES_WARDS.remove(ownerUuid);
                }
                discard();
            } else {
                server.sendParticles(ORANGE_DUST, cx, cy, cz, 8, 0.75, 0.85, 0.75, 0.05);
                server.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.75f, 0.78f);
            }
        }

        @Override protected void defineSynchedData() {
            entityData.define(OWNER_ENTITY_ID, -1);
            entityData.define(HP, 34.0f);
            entityData.define(CAPACITY, 34.0f);
            entityData.define(AGE, 0);
            entityData.define(MAX_DURATION, 800);
            entityData.define(ORBIT_RADIUS, 2.6f);
            entityData.define(NOVA_MODE, false);
            entityData.define(ACTIVE_PLANET, -1);
            entityData.define(AOE_PULSE, 0);
            entityData.define(BUFF_TICKS, 0);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return super.getBoundingBoxForCulling().inflate(5.0);
        }

        @Override public boolean isPickable() { return false; }

        @Override public boolean shouldRenderAtSqrDistance(double distSqr) {
            return distSqr < 96.0 * 96.0;
        }

        /** Computes a world-space point on the obliquely tilted orbiting Hymetius ring. */
        static Vec3 ringPoint(Vec3 center, float radius, float angle) {
            float x = Mth.cos(angle) * radius;
            float zLocal = Mth.sin(angle) * radius;
            float ct = Mth.cos(RING_TILT_RAD);
            float st = Mth.sin(RING_TILT_RAD);
            float y = -zLocal * st;
            float z = zLocal * ct;
            return new Vec3(center.x + x, center.y + y, center.z + z);
        }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                clientTick();
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            ServerPlayer owner = ownerUuid != null ? server.getServer().getPlayerList().getPlayer(ownerUuid) : null;
            int age = ageTicks() + 1;
            if (owner == null || !owner.isAlive() || owner.isSpectator()
                    || owner.serverLevel() != server || hp() <= 0f || age > maxDuration()) {
                if (ownerUuid != null && ANTARES_WARDS.get(ownerUuid) == this) {
                    ANTARES_WARDS.remove(ownerUuid);
                }
                discard();
                return;
            }
            entityData.set(AGE, age);
            setPos(owner.getX(), owner.getY(), owner.getZ());

            if (isNovaMode()) {
                tickNovaPlanets(server, owner);
            } else {
                // Check enemies touching the tilted blue orbiting ring / 4 orbiting blue orbs
                float r = orbitRadius();
                Vec3 center = new Vec3(owner.getX(), owner.getY() + owner.getBbHeight() * 0.55, owner.getZ());
                Vec3[] nodes = new Vec3[4];
                for (int k = 0; k < 4; k++) {
                    nodes[k] = ringPoint(center, r, age * RING_SPEED + k * Mth.HALF_PI);
                }
                AABB scanBox = new AABB(center, center).inflate(r + 1.15, 2.0, r + 1.15);
                List<LivingEntity> targets = server.getEntitiesOfClass(
                        LivingEntity.class, scanBox, ent -> isTargetable(owner, ent));
                for (LivingEntity e : targets) {
                    if (age - lastHitTick.getOrDefault(e.getId(), -999) < hitIntervalTicks) continue;
                    Vec3 eCenter = e.getBoundingBox().getCenter();
                    double dx = eCenter.x - center.x;
                    double dz = eCenter.z - center.z;
                    double horizDist = Math.hypot(dx, dz);
                    double ang = Math.atan2(dz, dx);
                    Vec3 ringAtAng = ringPoint(center, r, (float) ang);
                    boolean hitBand = Math.abs(horizDist - r) <= 1.15 && Math.abs(eCenter.y - ringAtAng.y) <= 1.25;
                    boolean hitNode = false;
                    if (!hitBand) {
                        for (Vec3 node : nodes) {
                            if (eCenter.distanceToSqr(node) <= 1.15 * 1.15) {
                                hitNode = true;
                                break;
                            }
                        }
                    }
                    if (hitBand || hitNode) {
                        lastHitTick.put(e.getId(), age);
                        float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.CHAOS, orbitDamage);
                        e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, weaknessTicks, weaknessAmplifier));
                        server.sendParticles(SAPPHIRE_DUST, eCenter.x, eCenter.y, eCenter.z, 8, 0.35, 0.4, 0.35, 0.06);
                        server.sendParticles(AstralCavern.ASTRAL_STAR.get(), eCenter.x, eCenter.y, eCenter.z, 5, 0.3, 0.3, 0.3, 0.08);
                        server.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT,
                                SoundSource.PLAYERS, 0.7f, 1.35f);
                    }
                }
            }
        }

        private static boolean isAutoPlanetHostile(ServerPlayer owner, LivingEntity e) {
            if (!isTargetable(owner, e)) return false;
            if (e instanceof net.minecraft.world.entity.monster.Monster) return true;
            if (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == owner) return true;
            return DebugItems.hostile(owner, e);
        }

        private void tickNovaPlanets(ServerLevel server, ServerPlayer owner) {
            if (aoePulse() > 0) entityData.set(AOE_PULSE, aoePulse() - 1);
            if (buffTicks() > 0) entityData.set(BUFF_TICKS, buffTicks() - 1);
            if (planetCooldown > 0) planetCooldown--;

            int ap = activePlanet();
            if (ap >= 0) {
                planetWindup--;
                if (planetWindup <= 0) {
                    executeNovaPlanet(server, owner, ap);
                    entityData.set(ACTIVE_PLANET, -1);
                    planetCooldown = planetCooldownBase;
                }
                return;
            }
            if (planetCooldown > 0) return;

            AABB scan = owner.getBoundingBox().inflate(planetScanRange);
            List<LivingEntity> hostiles = server.getEntitiesOfClass(
                    LivingEntity.class, scan, e -> isAutoPlanetHostile(owner, e));
            boolean needsHeal = hp() < capacity() * 0.95f;
            int chosen = -1;
            if (!hostiles.isEmpty()) {
                int[] pool = needsHeal ? new int[]{0, 1, 2, 3} : new int[]{0, 2, 3};
                chosen = pool[server.random.nextInt(pool.length)];
            } else if (hp() < capacity() * 0.90f) {
                chosen = 1; // Blue barrier heal
            }
            if (chosen < 0) return;

            entityData.set(ACTIVE_PLANET, chosen);
            planetWindup = planetWindupBase;
            float pitch = switch (chosen) {
                case 0 -> 0.88f;
                case 1 -> 1.15f;
                case 2 -> 1.28f;
                default -> 1.00f;
            };
            server.playSound(null, owner.blockPosition(), AstralEntities.SFX_PLANET_FLARE.get(),
                    SoundSource.PLAYERS, 1.05f, pitch);
        }

        private void executeNovaPlanet(ServerLevel server, ServerPlayer owner, int planet) {
            float mult = buffTicks() > 0 ? buffDamageMult : 1.0f;
            switch (planet) {
                case 0 -> { // Crimson-Orange: AoE shockwave
                    entityData.set(AOE_PULSE, 16);
                    server.playSound(null, owner.blockPosition(), AstralEntities.SFX_PLANET_AOE.get(),
                            SoundSource.PLAYERS, 1.45f, 1.0f);
                    Vec3 c = owner.position().add(0, 1.1, 0);
                    server.sendParticles(ORANGE_DUST, c.x, c.y, c.z, 36, aoeRadius * 0.45, 0.6, aoeRadius * 0.45, 0.14);
                    server.sendParticles(AstralCavern.ASTRAL_STAR.get(), c.x, c.y, c.z, 24, aoeRadius * 0.4, 0.6, aoeRadius * 0.4, 0.16);
                    AABB area = owner.getBoundingBox().inflate(aoeRadius, 3.0, aoeRadius);
                    for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, area, ent -> isAutoPlanetHostile(owner, ent))) {
                        Vec3 diff = e.position().subtract(owner.position());
                        if (diff.horizontalDistance() <= aoeRadius) {
                            float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.CHAOS, aoeDamage * mult);
                            e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                            Vec3 n = new Vec3(diff.x, 0, diff.z);
                            if (n.lengthSqr() > 1e-4) {
                                n = n.normalize();
                                e.push(n.x * 1.1, 0.38, n.z * 1.1);
                            }
                        }
                    }
                }
                case 1 -> restoreBarrier(barrierHealAmount); // Blue: restore barrier durability!
                case 2 -> { // Gold: Speed + Strength + planet skill damage boost
                    entityData.set(BUFF_TICKS, buffDuration);
                    owner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, buffDuration, 0, true, false));
                    owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, buffDuration, 0, true, false));
                    server.playSound(null, owner.blockPosition(), AstralEntities.SFX_PLANET_FLARE.get(),
                            SoundSource.PLAYERS, 1.25f, 1.28f);
                    server.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.88f, 0.40f), 1.45f),
                            owner.getX(), owner.getY() + 1.4, owner.getZ(), 26, 1.0, 1.1, 1.0, 0.08);
                }
                default -> { // Violet: 3-shot slowing Chaos star volley at nearby hostiles
                    AABB scan = owner.getBoundingBox().inflate(planetScanRange);
                    List<LivingEntity> hostiles = server.getEntitiesOfClass(
                            LivingEntity.class, scan, e -> isAutoPlanetHostile(owner, e));
                    if (hostiles.isEmpty()) return;
                    server.playSound(null, owner.blockPosition(), AstralEntities.SFX_PLANET_FLARE.get(),
                            SoundSource.PLAYERS, 1.2f, 0.92f);
                    Vec3 from = owner.getEyePosition().add(0, 0.35, 0);
                    for (int k = 0; k < 3; k++) {
                        LivingEntity t = hostiles.get(server.random.nextInt(hostiles.size()));
                        Vec3 to = t.getBoundingBox().getCenter();
                        for (int s = 1; s <= 10; s++) {
                            Vec3 p = from.lerp(to, s / 10.0);
                            server.sendParticles(new DustParticleOptions(new Vector3f(0.65f, 0.50f, 1.0f), 1.1f),
                                    p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.0);
                        }
                        float dmg = AffinityScaling.damage(owner, t, PlayerData.Affinity.CHAOS, volleyDamage * mult);
                        t.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                    }
                }
            }
        }

        private void clientTick() {
            Entity owner = level().getEntity(ownerEntityId());
            if (owner != null) {
                setPos(owner.getX(), owner.getY(), owner.getZ());
            }
            int age = ageTicks();
            float r = orbitRadius();
            double baseH = owner != null ? owner.getBbHeight() * 0.55 : 1.0;
            Vec3 center = new Vec3(getX(), getY() + baseH, getZ());

            // 4 orbiting blue Hymetius particle streams along the tilted ring (base Antares only;
            // Nova Antares displays exclusively the 4 colored Tzitzimitl orbiting planets)
            if (!isNovaMode()) {
                for (int k = 0; k < 4; k++) {
                    float a = age * RING_SPEED + k * Mth.HALF_PI;
                    Vec3 p = ringPoint(center, r, a);
                    level().addParticle(k % 2 == 0 ? SAPPHIRE_DUST : CYAN_DUST, p.x, p.y, p.z, 0, 0.01, 0);
                    if (age % 2 == 0) {
                        level().addParticle(AstralCavern.ASTRAL_STAR.get(), p.x, p.y, p.z,
                                (random.nextDouble() - 0.5) * 0.03, 0.02, (random.nextDouble() - 0.5) * 0.03);
                    }
                }
            }
            // Subtle warm orange embers rising near the barrier surface (skip front-of-face in 1P)
            boolean skipDense = owner != null && net.minecraft.client.Minecraft.getInstance().player == owner
                    && net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson();
            if (!skipDense && age % 3 == 0) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double dy = (random.nextDouble() - 0.5) * 1.9;
                level().addParticle(ORANGE_DUST,
                        center.x + Math.cos(a) * 1.15, center.y + dy, center.z + Math.sin(a) * 1.15,
                        0, 0.03, 0);
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}

        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAntaresBarrierDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getAmount() <= 0f) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        AntaresWardEntity ward = ANTARES_WARDS.get(p.getUUID());
        if (ward == null || !ward.isAlive() || ward.hp() <= 0f) return;
        float incoming = event.getAmount();
        float absorbed = Math.min(ward.hp(), incoming);
        event.setAmount(Math.max(0f, incoming - absorbed));
        ward.absorbDamage(absorbed);
    }

    // -----------------------------------------------------------------------
    // 5. POCKET STAR ENTITY — Astronomical Easter Egg Star in Pocket Space
    // -----------------------------------------------------------------------
    static final class PocketStarEntity extends Entity {
        static final int STAR_SIRIUS = 0;
        static final int STAR_VEGA = 1;
        static final int STAR_ALTAIR = 2;
        static final int STAR_ANTARES = 3;

        private static final EntityDataAccessor<Integer> STAR_KIND =
                SynchedEntityData.defineId(PocketStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> SEED =
                SynchedEntityData.defineId(PocketStarEntity.class, EntityDataSerializers.INT);

        private UUID ownerUuid;

        PocketStarEntity(EntityType<? extends PocketStarEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(UUID ownerUuid, int starKind, int seed) {
            this.ownerUuid = ownerUuid;
            entityData.set(STAR_KIND, Mth.clamp(starKind, 0, 3));
            entityData.set(SEED, seed);
        }

        int starKind() { return entityData.get(STAR_KIND); }
        int seed() { return entityData.get(SEED); }

        @Override protected void defineSynchedData() {
            entityData.define(STAR_KIND, STAR_SIRIUS);
            entityData.define(SEED, 0);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return super.getBoundingBoxForCulling().inflate(12.0);
        }

        @Override public boolean isPickable() { return false; }

        @Override public boolean shouldRenderAtSqrDistance(double distSqr) {
            return distSqr < 180.0 * 180.0;
        }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide || tickCount % 10 != 0) return;
            if (!(level() instanceof ServerLevel server)) return;
            ServerPlayer owner = ownerUuid != null ? server.getServer().getPlayerList().getPlayer(ownerUuid) : null;
            if (owner == null || !owner.isAlive() || owner.serverLevel() != server
                    || !server.dimension().equals(PocketSpace.KEY)) {
                if (ownerUuid != null) {
                    Map<Integer, PocketStarEntity> stars = POCKET_STARS.get(ownerUuid);
                    if (stars != null && stars.get(starKind()) == this) {
                        stars.remove(starKind());
                        if (stars.isEmpty()) POCKET_STARS.remove(ownerUuid);
                    }
                }
                discard();
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}

        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        clearWardFor(e.getEntity().getUUID());
        clearPocketStarsFor(e.getEntity().getUUID());
        GALAXIA_PENDING_CRIT.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent public static void onDimChange(PlayerEvent.PlayerChangedDimensionEvent e) {
        clearWardFor(e.getEntity().getUUID());
        clearPocketStarsFor(e.getEntity().getUUID());
        GALAXIA_PENDING_CRIT.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            clearWardFor(p.getUUID());
            clearPocketStarsFor(p.getUUID());
            GALAXIA_PENDING_CRIT.remove(p.getUUID());
        }
    }

    // -----------------------------------------------------------------------
    // Nebula Sword (星雲の剣) — Gitogremitok's Space-affinity greatsword (5% drop)
    // -----------------------------------------------------------------------
    static final class NebulaSwordItem extends net.minecraft.world.item.SwordItem {
        private static final net.minecraft.world.item.Tier TIER = new net.minecraft.world.item.Tier() {
            @Override public int getUses() { return AstralWeaponsRules.DATA.nebulaSword().durability(); }
            @Override public float getSpeed() { return 8.0f; }
            @Override public float getAttackDamageBonus() { return 0.0f; }
            @Override public int getLevel() { return 3; }
            @Override public int getEnchantmentValue() { return 16; }
            @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
                return net.minecraft.world.item.crafting.Ingredient.EMPTY;
            }
        };

        NebulaSwordItem() {
            super(TIER,
                    (int) Math.round(AstralWeaponsRules.DATA.nebulaSword().meleeDamage()) - 1,
                    (float) AstralWeaponsRules.DATA.nebulaSword().attackSpeed(),
                    new Item.Properties().rarity(Rarity.RARE));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.nebula_sword"));
        }
    }

    @SubscribeEvent
    public static void onNebulaSwordHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0f) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;
        if (event.getSource().getDirectEntity() != attacker) return;
        if (!attacker.getMainHandItem().is(NEBULA_SWORD.get())) return;
        LivingEntity victim = event.getEntity();
        double factor = Encounters.factor(victim, PlayerData.Affinity.SPACE)
                * AffinityScaling.power(Solarion.get(attacker), PlayerData.Affinity.SPACE)
                * Passives.power(attacker);
        event.setAmount((float) (event.getAmount() * factor));
        if (victim.level() instanceof ServerLevel server) {
            server.sendParticles(new DustParticleOptions(new Vector3f(0.45f, 0.72f, 1.0f), 1.05f),
                    victim.getX(), victim.getY() + victim.getBbHeight() * 0.55, victim.getZ(),
                    8, 0.35, 0.35, 0.35, 0.03);
            server.sendParticles(ParticleTypes.END_ROD,
                    victim.getX(), victim.getY() + victim.getBbHeight() * 0.55, victim.getZ(),
                    3, 0.25, 0.25, 0.25, 0.02);
        }
    }

    // -----------------------------------------------------------------------
    // 5. NOVA SIRIUS LANCE (SPACE) — 2s White X-Sigil -> 1B Star -> Piercing Blast
    // -----------------------------------------------------------------------
    static final class NovaSiriusLanceItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> attrs;

        NovaSiriusLanceItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
            var c = AstralWeaponsRules.DATA.novaSiriusLance();
            this.attrs = meleeAttrs(c.meleeDamage(), c.attackSpeed());
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? attrs : super.getDefaultAttributeModifiers(slot);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_SIRIUS);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.novaSiriusLance();
            if (!spendMana(player, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            double rangeMult = AffinityScaling.range(data, PlayerData.Affinity.SPACE) * ForgeGear.reach(stack);
            double carveR = Math.min(cfg.maxCarveRadius(), cfg.carveRadius() * Math.max(1.0, rangeMult * 0.85));
            double travelRange = Math.min(cfg.maxRange(), cfg.baseRange() * rangeMult);

            Vec3 eye = player.getEyePosition();
            Vec3 dir = player.getLookAngle().normalize();
            Vec3 sigilPos = eye.add(dir.scale(2.1));
            Vec3 starPos = eye.add(dir.scale(3.15));

            NovaSiriusStarEntity star = NOVA_SIRIUS_STAR.get().create(server);
            if (star != null) {
                star.setup(player.getUUID(), dir, cfg.chargeTicks(), (float) cfg.starRadius(),
                        (float) carveR, (float) travelRange, (float) cfg.speed(),
                        (float) cfg.explosionRadius(), (float) (cfg.damage() * ForgeGear.power(stack)), (float) (cfg.explosionDamage() * ForgeGear.power(stack)));
                star.moveTo(starPos.x, starPos.y, starPos.z, player.getYRot(), player.getXRot());
                server.addFreshEntity(star);
                PlayerSync.startCircle(player, new SigilStart(
                        "nova_sirius_sigil", server.getGameTime(), star.getId(),
                        sigilPos, player.getYRot(), player.getXRot(), server.random.nextLong()));
            }
            server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.PLAYERS, 1.15f, 1.35f);
            server.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE,
                    SoundSource.PLAYERS, 0.75f, 1.55f);
            applyCooldown(player, this, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.novaSiriusLance();
            tip.add(Component.translatable("tooltip.solarion.nova_sirius_lance",
                    fmtSec(c.chargeTicks()), ForgeGear.number(Math.min(c.maxRange(),c.baseRange()*ForgeGear.reach(stack))), WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"explosion",
                    WeaponTooltip.power(stack,c.damage()), WeaponTooltip.power(stack,c.explosionDamage()));
        }
    }

    static final class NovaSiriusStarEntity extends Entity {
        static final int PHASE_CHARGE = 0;
        static final int PHASE_FLIGHT = 1;
        static final int PHASE_BLAST = 2;
        static final int BLAST_DURATION = 14;

        private static final EntityDataAccessor<Integer> PHASE =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> CHARGE_TICKS =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> STAR_RADIUS =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> BLAST_RADIUS =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Integer> IMPACT_AGE =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> DIR_X =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> DIR_Y =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> DIR_Z =
                SynchedEntityData.defineId(NovaSiriusStarEntity.class, EntityDataSerializers.FLOAT);

        private UUID ownerId;
        private Vec3 dir = new Vec3(0, 0, 1);
        private float carveRadius = 2.2f;
        private float maxRange = 28.0f;
        private float speed = 1.35f;
        private float flightDamage = 38.0f;
        private float blastDamage = 52.0f;
        private float traveled;
        private final java.util.Set<UUID> hitEntities = new java.util.HashSet<>();

        NovaSiriusStarEntity(EntityType<? extends NovaSiriusStarEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(UUID ownerId, Vec3 direction, int chargeTicks, float starRadius,
                   float carveRadius, float maxRange, float speed, float explosionRadius,
                   float flightDamage, float blastDamage) {
            this.ownerId = ownerId;
            this.dir = direction.normalize();
            this.carveRadius = carveRadius;
            this.maxRange = maxRange;
            this.speed = speed;
            this.flightDamage = flightDamage;
            this.blastDamage = blastDamage;
            entityData.set(PHASE, PHASE_CHARGE);
            entityData.set(AGE, 0);
            entityData.set(CHARGE_TICKS, Math.max(10, chargeTicks));
            entityData.set(STAR_RADIUS, starRadius);
            entityData.set(BLAST_RADIUS, explosionRadius);
            entityData.set(IMPACT_AGE, 0);
            entityData.set(DIR_X, (float) dir.x);
            entityData.set(DIR_Y, (float) dir.y);
            entityData.set(DIR_Z, (float) dir.z);
        }

        int phase() { return entityData.get(PHASE); }
        int ageTicks() { return entityData.get(AGE); }
        int chargeTicks() { return Math.max(1, entityData.get(CHARGE_TICKS)); }
        float starRadius() { return entityData.get(STAR_RADIUS); }
        float blastRadius() { return entityData.get(BLAST_RADIUS); }
        int impactAge() { return entityData.get(IMPACT_AGE); }
        Vec3 direction() { return new Vec3(entityData.get(DIR_X), entityData.get(DIR_Y), entityData.get(DIR_Z)); }

        @Override protected void defineSynchedData() {
            entityData.define(PHASE, PHASE_CHARGE);
            entityData.define(AGE, 0);
            entityData.define(CHARGE_TICKS, 40);
            entityData.define(STAR_RADIUS, 0.5f);
            entityData.define(BLAST_RADIUS, 3.6f);
            entityData.define(IMPACT_AGE, 0);
            entityData.define(DIR_X, 0f);
            entityData.define(DIR_Y, 0f);
            entityData.define(DIR_Z, 1f);
        }

        @Override public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(10.0); }
        @Override public boolean isPickable() { return false; }
        @Override public boolean shouldRenderAtSqrDistance(double distSqr) { return distSqr < 140.0 * 140.0; }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                if (phase() == PHASE_CHARGE && tickCount % 2 == 0) {
                    double ang = level().random.nextDouble() * Math.PI * 2.0;
                    double rad = 1.2 + level().random.nextDouble() * 0.6;
                    level().addParticle(ParticleTypes.END_ROD,
                            getX() + Math.cos(ang) * rad, getY() + (level().random.nextDouble() - 0.5) * 1.1,
                            getZ() + Math.sin(ang) * rad, -Math.cos(ang) * 0.08, 0.0, -Math.sin(ang) * 0.08);
                } else if (phase() == PHASE_FLIGHT) {
                    level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(), getX(), getY(), getZ(),
                            (level().random.nextDouble() - 0.5) * 0.14, (level().random.nextDouble() - 0.5) * 0.14,
                            (level().random.nextDouble() - 0.5) * 0.14);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            int age = ageTicks() + 1;
            entityData.set(AGE, age);
            int ph = phase();
            if (ph == PHASE_CHARGE) {
                if (age == chargeTicks() / 2) {
                    server.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                            SoundSource.PLAYERS, 1.0f, 1.65f);
                }
                if (age >= chargeTicks()) {
                    entityData.set(PHASE, PHASE_FLIGHT);
                    server.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER,
                            SoundSource.PLAYERS, 0.9f, 1.85f);
                    server.playSound(null, blockPosition(), SoundEvents.END_PORTAL_FRAME_FILL,
                            SoundSource.PLAYERS, 1.1f, 1.4f);
                }
                return;
            }
            if (ph == PHASE_BLAST) {
                if (age - impactAge() >= BLAST_DURATION) discard();
                return;
            }
            ServerPlayer owner = ownerId != null ? server.getServer().getPlayerList().getPlayer(ownerId) : null;
            int subSteps = 2;
            double stepDist = speed / subSteps;
            for (int s = 0; s < subSteps; s++) {
                Vec3 next = position().add(dir.scale(stepDist));
                BlockPos corePos = BlockPos.containing(next);
                if (!server.hasChunkAt(corePos) || !server.getWorldBorder().isWithinBounds(corePos)) {
                    detonate(server, owner, age);
                    return;
                }
                BlockState coreState = server.getBlockState(corePos);
                if (!coreState.isAir() && (coreState.getDestroySpeed(server, corePos) < 0f
                        || coreState.hasBlockEntity()
                        || (coreState.blocksMotion() && (isProtectedTerrainDim(server) || Wards.protect(server,corePos))))) {
                    detonate(server, owner, age);
                    return;
                }
                setPos(next.x, next.y, next.z);
                traveled += (float) stepDist;
                // Carve sphere WIDER than the 1-block star sphere!
                if (owner != null && owner.serverLevel() == server) {
                    for (BlockPos bp : AstralWeaponsRules.collectCrater(corePos, carveRadius)) {
                        BlockState bs = server.getBlockState(bp);
                        if (!bs.isAir() && bs.getDestroySpeed(server, bp) >= 0f && !bs.hasBlockEntity()) {
                            safeBreakBlock(server, owner, bp);
                        }
                    }
                    AABB hitBox = new AABB(next, next).inflate(carveRadius + 0.55);
                    for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, hitBox, ent -> isTargetable(owner, ent))) {
                        if (hitEntities.add(e.getUUID())) {
                            float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.SPACE, flightDamage);
                            e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                            e.push(dir.x * 0.65, 0.25, dir.z * 0.65);
                        }
                    }
                }
                if (traveled >= maxRange) {
                    detonate(server, owner, age);
                    return;
                }
            }
        }

        private void detonate(ServerLevel server, ServerPlayer owner, int age) {
            entityData.set(PHASE, PHASE_BLAST);
            entityData.set(IMPACT_AGE, age);
            BlockPos centerPos = blockPosition();
            double r = blastRadius();
            if (owner != null && owner.serverLevel() == server) {
                for (BlockPos bp : AstralWeaponsRules.collectCrater(centerPos, r)) {
                    safeBreakBlock(server, owner, bp);
                }
                AABB hitBox = new AABB(position(), position()).inflate(r + 1.0);
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, hitBox, ent -> isTargetable(owner, ent))) {
                    float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.SPACE, blastDamage);
                    e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                    Vec3 push = e.position().subtract(position());
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize().scale(0.85);
                        e.push(push.x, 0.42, push.z);
                    }
                }
            }
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 2, 0.4, 0.4, 0.4, 0.0);
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 32, 0.8, 0.8, 0.8, 0.22);
            server.sendParticles(AstralCavern.ASTRAL_STAR.get(), getX(), getY(), getZ(), 28, 0.9, 0.9, 0.9, 0.16);
            server.playSound(null, centerPos, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0f, 1.35f);
            server.playSound(null, centerPos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.25f, 1.2f);
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    }

    // -----------------------------------------------------------------------
    // 6. NOVA ALTAIR CLEAVER (ORDER) — 2s Orbiting Medium Star + Micro Blast
    // -----------------------------------------------------------------------
    static final class NovaAltairCleaverItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> attrs;

        NovaAltairCleaverItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
            var c = AstralWeaponsRules.DATA.novaAltairCleaver();
            this.attrs = meleeAttrs(c.meleeDamage(), c.attackSpeed());
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? attrs : super.getDefaultAttributeModifiers(slot);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_ALTAIR);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.novaAltairCleaver();
            if (!spendMana(player, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            double orbitR = Math.min(cfg.maxOrbitRadius(),
                    cfg.baseOrbitRadius() * AffinityScaling.range(data, PlayerData.Affinity.ORDER) * ForgeGear.reach(stack));
            float startAngle = (float) Math.toRadians(player.getYRot() + 90.0f);
            Vec3 spawnPos = player.position().add(Math.cos(startAngle) * orbitR, 1.35, Math.sin(startAngle) * orbitR);

            NovaAltairStarEntity star = NOVA_ALTAIR_STAR.get().create(server);
            if (star != null) {
                star.setup(player.getUUID(), startAngle, cfg.durationTicks(), (float) cfg.starRadius(),
                        (float) orbitR, (float) cfg.carveRadius(), (float) cfg.explosionRadius(),
                        (float) (cfg.damage() * ForgeGear.power(stack)), (float) (cfg.explosionDamage() * ForgeGear.power(stack)));
                star.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, 0f, 0f);
                server.addFreshEntity(star);
            }
            server.playSound(null, player.blockPosition(), SFX_NOVA_ALTAIR_ORBIT.get(),
                    SoundSource.PLAYERS, 1.15f, 1.0f);
            applyCooldown(player, this, PlayerData.Affinity.ORDER, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.novaAltairCleaver();
            tip.add(Component.translatable("tooltip.solarion.nova_altair_cleaver",
                    fmtSec(c.durationTicks()), WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"orbit_explosion",
                    WeaponTooltip.power(stack,c.damage()), ForgeGear.number(Math.min(c.maxOrbitRadius(),c.baseOrbitRadius()*ForgeGear.reach(stack))), WeaponTooltip.power(stack,c.explosionDamage()));
        }
    }

    static final class NovaAltairStarEntity extends Entity {
        static final int PHASE_ORBIT = 0;
        static final int PHASE_BLAST = 1;
        static final int BLAST_DURATION = 12;

        private static final EntityDataAccessor<Integer> PHASE =
                SynchedEntityData.defineId(NovaAltairStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(NovaAltairStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> STAR_RADIUS =
                SynchedEntityData.defineId(NovaAltairStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> BLAST_RADIUS =
                SynchedEntityData.defineId(NovaAltairStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Integer> IMPACT_AGE =
                SynchedEntityData.defineId(NovaAltairStarEntity.class, EntityDataSerializers.INT);

        private UUID ownerId;
        private float startAngle;
        private int durationTicks = 40;
        private float orbitRadius = 4.5f;
        private float carveRadius = 2.1f;
        private float slashDamage = 34.0f;
        private float blastDamage = 40.0f;
        private final Map<UUID, Integer> lastHitTick = new HashMap<>();

        NovaAltairStarEntity(EntityType<? extends NovaAltairStarEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(UUID ownerId, float startAngle, int durationTicks, float starRadius,
                   float orbitRadius, float carveRadius, float explosionRadius,
                   float slashDamage, float blastDamage) {
            this.ownerId = ownerId;
            this.startAngle = startAngle;
            this.durationTicks = Math.max(10, durationTicks);
            this.orbitRadius = orbitRadius;
            this.carveRadius = carveRadius;
            this.slashDamage = slashDamage;
            this.blastDamage = blastDamage;
            entityData.set(PHASE, PHASE_ORBIT);
            entityData.set(AGE, 0);
            entityData.set(STAR_RADIUS, starRadius);
            entityData.set(BLAST_RADIUS, explosionRadius);
            entityData.set(IMPACT_AGE, 0);
        }

        int phase() { return entityData.get(PHASE); }
        int ageTicks() { return entityData.get(AGE); }
        float starRadius() { return entityData.get(STAR_RADIUS); }
        float blastRadius() { return entityData.get(BLAST_RADIUS); }
        int impactAge() { return entityData.get(IMPACT_AGE); }

        @Override protected void defineSynchedData() {
            entityData.define(PHASE, PHASE_ORBIT);
            entityData.define(AGE, 0);
            entityData.define(STAR_RADIUS, 0.85f);
            entityData.define(BLAST_RADIUS, 2.1f);
            entityData.define(IMPACT_AGE, 0);
        }

        @Override public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(10.0); }
        @Override public boolean isPickable() { return false; }
        @Override public boolean shouldRenderAtSqrDistance(double distSqr) { return distSqr < 140.0 * 140.0; }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                if (phase() == PHASE_ORBIT) {
                    level().addParticle(ParticleTypes.WAX_ON, getX(), getY(), getZ(),
                            (level().random.nextDouble() - 0.5) * 0.14, (level().random.nextDouble() - 0.5) * 0.08,
                            (level().random.nextDouble() - 0.5) * 0.14);
                    level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0.01, 0);
                }
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            int age = ageTicks() + 1;
            entityData.set(AGE, age);
            if (phase() == PHASE_BLAST) {
                if (age - impactAge() >= BLAST_DURATION) discard();
                return;
            }
            ServerPlayer owner = ownerId != null ? server.getServer().getPlayerList().getPlayer(ownerId) : null;
            if (owner == null || !owner.isAlive() || owner.serverLevel() != server) {
                discard();
                return;
            }
            // 2.25 brisk revolutions around player in 2.0s (40 ticks)
            double angle = startAngle + age * (Math.PI * 4.5 / durationTicks);
            Vec3 center = owner.position().add(0, 1.35, 0);
            Vec3 starPos = center.add(Math.cos(angle) * orbitRadius, Math.sin(age * 0.35) * 0.25, Math.sin(angle) * orbitRadius);
            setPos(starPos.x, starPos.y, starPos.z);

            BlockPos bpCenter = BlockPos.containing(starPos);
            int floorY = owner.getBlockY();
            for (BlockPos bp : AstralWeaponsRules.collectCrater(bpCenter, carveRadius)) {
                if (bp.getY() >= floorY) safeBreakBlock(server, owner, bp);
            }
            if (age % 18 == 0) {
                server.playSound(null, bpCenter, SFX_NOVA_ALTAIR_ORBIT.get(), SoundSource.PLAYERS, 0.85f, 1.08f);
            }
            Vec3 tangent = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
            AABB hitBox = new AABB(starPos, starPos).inflate(carveRadius + 0.75);
            for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, hitBox, ent -> isTargetable(owner, ent))) {
                int last = lastHitTick.getOrDefault(e.getUUID(), -99);
                if (age - last >= 8) {
                    lastHitTick.put(e.getUUID(), age);
                    float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.ORDER, slashDamage);
                    e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                    e.push(tangent.x * 0.55, 0.22, tangent.z * 0.55);
                }
            }
            if (age >= durationTicks) {
                detonate(server, owner, age);
            }
        }

        private void detonate(ServerLevel server, ServerPlayer owner, int age) {
            entityData.set(PHASE, PHASE_BLAST);
            entityData.set(IMPACT_AGE, age);
            BlockPos cp = blockPosition();
            double r = blastRadius();
            int floorY = owner != null ? owner.getBlockY() : cp.getY() - 1;
            if (owner != null && owner.serverLevel() == server) {
                for (BlockPos bp : AstralWeaponsRules.collectCrater(cp, r)) {
                    if (bp.getY() >= floorY) safeBreakBlock(server, owner, bp);
                }
                AABB hitBox = new AABB(position(), position()).inflate(r + 0.9);
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, hitBox, ent -> isTargetable(owner, ent))) {
                    float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.ORDER, blastDamage);
                    e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                }
            }
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 20, 0.5, 0.5, 0.5, 0.16);
            server.sendParticles(ParticleTypes.WAX_ON, getX(), getY(), getZ(), 18, 0.6, 0.6, 0.6, 0.12);
            server.playSound(null, cp, SFX_NOVA_ALTAIR_BURST.get(), SoundSource.PLAYERS, 1.3f, 1.0f);
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    }

    // -----------------------------------------------------------------------
    // 7. NOVA VEGA BREAKER (NATURE) — Supreme 3x Vega Sky Ritual & Supernova
    // -----------------------------------------------------------------------
    static final class NovaVegaBreakerItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> attrs;

        NovaVegaBreakerItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
            var c = AstralWeaponsRules.DATA.novaVegaBreaker();
            this.attrs = meleeAttrs(c.meleeDamage(), c.attackSpeed());
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? attrs : super.getDefaultAttributeModifiers(slot);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_VEGA);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.novaVegaBreaker();
            if (!spendMana(player, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            double blastR = Math.min(cfg.maxRadius(),
                    cfg.baseRadius() * Math.max(1.0, AffinityScaling.range(data, PlayerData.Affinity.NATURE) * 0.90) * ForgeGear.reach(stack));
            BlockPos impact = rayGroundTarget(player, cfg.castRange()*ForgeGear.reach(stack));
            Vec3 skyCenter = new Vec3(impact.getX() + 0.5, impact.getY() + cfg.skyHeight(), impact.getZ() + 0.5);

            NovaVegaStarEntity star = NOVA_VEGA_STAR.get().create(server);
            if (star != null) {
                star.setup(player.getUUID(), impact, (float) blastR, (float) (cfg.damage() * ForgeGear.power(stack)),
                        cfg.chargeTicks(), cfg.descentTicks(), (float) cfg.starMaxRadius(),
                        skyCenter.y, impact.getY() + 0.5);
                star.moveTo(skyCenter.x, skyCenter.y, skyCenter.z, 0f, 0f);
                server.addFreshEntity(star);
                PlayerSync.startCircle(player, new SigilStart(
                        "nova_vega_grand_sigil", server.getGameTime(), star.getId(),
                        skyCenter, 0f, -90f, server.random.nextLong()));
            }
            server.playSound(null, player.blockPosition(), SFX_NOVA_VEGA_SIGIL.get(), SoundSource.PLAYERS, 2.2f, 1.0f);
            server.playSound(null, impact, SFX_NOVA_VEGA_SIGIL.get(), SoundSource.PLAYERS, 2.8f, 0.92f);
            applyCooldown(player, this, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.novaVegaBreaker();
            tip.add(Component.translatable("tooltip.solarion.nova_vega_breaker", WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"meteor",
                    WeaponTooltip.power(stack,c.damage()), WeaponTooltip.reach(stack,c.castRange()), ForgeGear.number(Math.min(c.maxRadius(),c.baseRadius()*ForgeGear.reach(stack))));
        }
    }

    static final class NovaVegaStarEntity extends Entity {
        static final int PHASE_CHARGE = 0;
        static final int PHASE_DESCENT = 1;
        static final int PHASE_BLAST = 2;
        static final int BLAST_DURATION = 34;
        private static final int CARVE_SHELL_TICKS = 16;

        private static final EntityDataAccessor<Integer> PHASE =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> CHARGE_TICKS =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DESCENT_TICKS =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> MAX_STAR_RADIUS =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> BLAST_RADIUS =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> START_Y =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> TARGET_Y =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Integer> IMPACT_AGE =
                SynchedEntityData.defineId(NovaVegaStarEntity.class, EntityDataSerializers.INT);

        private static final DustParticleOptions PALE_BLUE_DUST =
                new DustParticleOptions(new Vector3f(0.42f, 0.80f, 1.0f), 1.95f);
        private static final DustParticleOptions WHITE_BLUE_DUST =
                new DustParticleOptions(new Vector3f(0.92f, 0.98f, 1.0f), 1.65f);

        private UUID ownerId;
        private BlockPos blastCenter = BlockPos.ZERO;
        private float baseDamage = 280.0f;
        private boolean blastShakeTriggered;

        NovaVegaStarEntity(EntityType<? extends NovaVegaStarEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(UUID ownerId, BlockPos impactPos, float blastRadius, float baseDamage,
                   int chargeTicks, int descentTicks, float maxStarRadius,
                   double startY, double targetY) {
            this.ownerId = ownerId;
            this.blastCenter = impactPos.immutable();
            this.baseDamage = baseDamage;
            entityData.set(PHASE, PHASE_CHARGE);
            entityData.set(AGE, 0);
            entityData.set(CHARGE_TICKS, Math.max(40, chargeTicks));
            entityData.set(DESCENT_TICKS, Math.max(20, descentTicks));
            entityData.set(MAX_STAR_RADIUS, Math.max(5.0f, maxStarRadius));
            entityData.set(BLAST_RADIUS, Math.max(10.0f, blastRadius));
            entityData.set(START_Y, (float) startY);
            entityData.set(TARGET_Y, (float) targetY);
            entityData.set(IMPACT_AGE, 0);
        }

        int phase() { return entityData.get(PHASE); }
        int ageTicks() { return entityData.get(AGE); }
        int chargeTicks() { return Math.max(1, entityData.get(CHARGE_TICKS)); }
        int descentTicks() { return Math.max(1, entityData.get(DESCENT_TICKS)); }
        float maxStarRadius() { return entityData.get(MAX_STAR_RADIUS); }
        float blastRadius() { return entityData.get(BLAST_RADIUS); }
        float startY() { return entityData.get(START_Y); }
        float targetY() { return entityData.get(TARGET_Y); }
        int impactAge() { return entityData.get(IMPACT_AGE); }

        @Override protected void defineSynchedData() {
            entityData.define(PHASE, PHASE_CHARGE);
            entityData.define(AGE, 0);
            entityData.define(CHARGE_TICKS, 220);
            entityData.define(DESCENT_TICKS, 90);
            entityData.define(MAX_STAR_RADIUS, 10.8f);
            entityData.define(BLAST_RADIUS, 21.0f);
            entityData.define(START_Y, 100.0f);
            entityData.define(TARGET_Y, 64.0f);
            entityData.define(IMPACT_AGE, 0);
        }

        @Override public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(64.0); }
        @Override public boolean isPickable() { return false; }
        @Override public boolean shouldRenderAtSqrDistance(double distSqr) { return distSqr < 240.0 * 240.0; }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                clientTick();
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            int age = ageTicks() + 1;
            entityData.set(AGE, age);
            int ph = phase();
            int charge = chargeTicks();
            int descent = descentTicks();

            if (ph == PHASE_CHARGE) {
                setPos(getX(), startY(), getZ());
                if (age == 26 || age == 118) {
                    server.playSound(null, blockPosition(), SFX_NOVA_VEGA_CHARGE.get(),
                            SoundSource.PLAYERS, 3.2f, age == 26 ? 0.94f : 1.08f);
                }
                if (age >= charge) {
                    entityData.set(PHASE, PHASE_DESCENT);
                    // Silent, hushed eerie descent — single haunting ambient SFX!
                    server.playSound(null, blockPosition(), SFX_NOVA_VEGA_DESCENT.get(),
                            SoundSource.PLAYERS, 2.8f, 1.0f);
                }
            } else if (ph == PHASE_DESCENT) {
                int d = age - charge;
                double u = Mth.clamp((double) d / descent, 0.0, 1.0);
                double eased = 0.22 * u + 0.78 * u * u;
                double curY = Mth.lerp(eased, startY(), targetY());
                setPos(getX(), curY, getZ());
                boolean hitGround = d >= 14 && curY < startY() - 8.0
                        && !server.getBlockState(blockPosition().below()).isAir();
                if (d >= descent || hitGround) {
                    detonate(server, age);
                }
            } else {
                int bAge = age - impactAge();
                if (bAge >= 1 && bAge <= CARVE_SHELL_TICKS) {
                    carveExpandingShell(server, bAge);
                }
                if (bAge >= BLAST_DURATION) {
                    discard();
                }
            }
        }

        private void detonate(ServerLevel server, int age) {
            entityData.set(PHASE, PHASE_BLAST);
            entityData.set(IMPACT_AGE, age);
            double iy = Math.abs(getY() - targetY()) < 3.5 ? targetY() : getY();
            setPos(getX(), iy, getZ());
            blastCenter = BlockPos.containing(getX(), iy, getZ());
            Vec3 center = new Vec3(getX(), iy, getZ());
            float radius = blastRadius();

            ServerPlayer owner = ownerId != null ? server.getServer().getPlayerList().getPlayer(ownerId) : null;
            if (owner != null && owner.serverLevel() == server) {
                AABB area = new AABB(center, center).inflate(radius + 6.0);
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, area, ent -> isTargetable(owner, ent))) {
                    Vec3 diff = e.position().subtract(center);
                    double dist = diff.length();
                    if (dist <= radius + 6.0) {
                        float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.NATURE, baseDamage);
                        e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                        Vec3 n = dist > 1e-4 ? diff.normalize() : new Vec3(0, 1, 0);
                        double kb = 2.1 + Math.max(0.0, 1.0 - dist / (radius + 6.0)) * 2.2;
                        e.push(n.x * kb, 1.05, n.z * kb);
                    }
                }
            }

            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1.0, center.z, 10, 5.0, 2.5, 5.0, 0.0);
            server.sendParticles(AstralCavern.ASTRAL_STAR.get(), center.x, center.y + 2.0, center.z, 140, radius * 0.65, radius * 0.45, radius * 0.65, 0.32);
            server.sendParticles(ParticleTypes.END_ROD, center.x, center.y + 2.0, center.z, 110, radius * 0.58, radius * 0.45, radius * 0.58, 0.28);
            server.sendParticles(PALE_BLUE_DUST, center.x, center.y + 2.0, center.z, 120, radius * 0.72, radius * 0.42, radius * 0.72, 0.18);
            server.sendParticles(WHITE_BLUE_DUST, center.x, center.y + 3.0, center.z, 80, radius * 0.50, radius * 0.40, radius * 0.50, 0.14);

            server.playSound(null, blastCenter, SFX_NOVA_VEGA_IMPACT.get(), SoundSource.PLAYERS, 4.0f, 1.0f);
            server.playSound(null, blastCenter, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0f, 0.48f);
        }

        /** Progressive shell-by-shell carving avoids server tick freeze on massive 3x craters. */
        private void carveExpandingShell(ServerLevel server, int bAge) {
            ServerPlayer owner = ownerId != null ? server.getServer().getPlayerList().getPlayer(ownerId) : null;
            if (owner == null || owner.serverLevel() != server) return;
            double radius = blastRadius();
            double rMin = radius * (bAge - 1) / (double) CARVE_SHELL_TICKS;
            double rMax = radius * bAge / (double) CARVE_SHELL_TICKS;
            double rMinSq = rMin * rMin;
            double rMaxSq = rMax * rMax;
            int ri = (int) Math.ceil(rMax);
            for (int dx = -ri; dx <= ri; dx++) {
                int x2 = dx * dx;
                if (x2 > rMaxSq) continue;
                for (int dz = -ri; dz <= ri; dz++) {
                    int xz2 = x2 + dz * dz;
                    if (xz2 > rMaxSq) continue;
                    for (int dy = -ri; dy <= ri; dy++) {
                        int d2 = xz2 + dy * dy;
                        if (d2 >= rMinSq && d2 <= rMaxSq) {
                            safeBreakBlock(server, owner, blastCenter.offset(dx, dy, dz));
                        }
                    }
                }
            }
        }

        private void clientTick() {
            int ph = phase();
            int age = ageTicks();
            if (ph == PHASE_CHARGE) {
                float p = Mth.clamp((float) age / chargeTicks(), 0f, 1f);
                // Fierce wide-area light & particle suction inward into the forming 3x Vega!
                int count = 10 + (int) (p * 14);
                for (int i = 0; i < count; i++) {
                    double angle = random.nextDouble() * Math.PI * 2.0;
                    double rad = 18.0 + random.nextDouble() * 24.0;
                    double dy = (random.nextDouble() - 0.5) * 18.0;
                    double px = getX() + Math.cos(angle) * rad;
                    double py = getY() + dy;
                    double pz = getZ() + Math.sin(angle) * rad;
                    double pull = 0.08 + p * 0.11;
                    double vx = (getX() - px) * pull;
                    double vy = (getY() - py) * pull;
                    double vz = (getZ() - pz) * pull;
                    int r = random.nextInt(4);
                    if (r == 0) level().addParticle(AstralCavern.ASTRAL_STAR.get(), px, py, pz, vx, vy, vz);
                    else if (r == 1) level().addParticle(ParticleTypes.END_ROD, px, py, pz, vx, vy, vz);
                    else if (r == 2) level().addParticle(PALE_BLUE_DUST, px, py, pz, vx, vy, vz);
                    else level().addParticle(WHITE_BLUE_DUST, px, py, pz, vx, vy, vz);
                }
            } else if (ph == PHASE_BLAST && !blastShakeTriggered) {
                blastShakeTriggered = true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleStage3Client.triggerCameraShake(position(), 4.2f));
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    }

    // -----------------------------------------------------------------------
    // 8. NOVA ANTARES CORE (CHAOS) — ♥43 Barrier + 4 Auto-Orbiting Planets
    //    (Zero terrain destruction!)
    // -----------------------------------------------------------------------
    static final class NovaAntaresCoreItem extends Item implements DebugItems.AbilityItem {
        NovaAntaresCoreItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.dimension().equals(PocketSpace.KEY)) {
                if (user instanceof ServerPlayer player) spawnPocketStar(player, PocketStarEntity.STAR_ANTARES);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.novaAntaresCore();
            if (!spendMana(player, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            clearWardFor(player.getUUID());
            AntaresWardEntity ward = ANTARES_WARD.get().create(server);
            if (ward != null) {
                ward.setupNova(player.getId(), player.getUUID(), cfg, stack);
                ward.moveTo(player.getX(), player.getY(), player.getZ(), 0f, 0f);
                server.addFreshEntity(ward);
                ANTARES_WARDS.put(player.getUUID(), ward);
            }

            double cx = player.getX(), cy = player.getY() + player.getBbHeight() * 0.55, cz = player.getZ();
            server.sendParticles(AntaresWardEntity.ORANGE_DUST, cx, cy, cz, 36, 1.0, 1.0, 1.0, 0.10);
            server.sendParticles(AntaresWardEntity.SAPPHIRE_DUST, cx, cy, cz, 28, 2.0, 0.5, 2.0, 0.12);
            server.sendParticles(AstralCavern.ASTRAL_STAR.get(), cx, cy, cz, 24, 1.8, 0.8, 1.8, 0.12);
            server.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.25f, 0.80f);
            server.playSound(null, player.blockPosition(), AstralEntities.SFX_PLANET_FLARE.get(), SoundSource.PLAYERS, 1.15f, 1.05f);
            applyCooldown(player, this, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.novaAntaresCore();
            int hearts = (int) Math.round(c.barrierHp() / 2.0);
            int healHearts = (int) Math.round(c.barrierHealAmount() / 2.0);
            tip.add(Component.translatable("tooltip.solarion.nova_antares_core",
                    fmtSec(c.durationTicks()), hearts, healHearts, WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"planets",WeaponTooltip.power(stack,c.aoeDamage()),
                    WeaponTooltip.power(stack,c.volleyDamage()),WeaponTooltip.reach(stack,c.planetScanRange()));
            WeaponTooltip.extra(tip,stack,"radius_ct",WeaponTooltip.reach(stack,c.aoeRadius()),
                    WeaponTooltip.cooldown(stack,c.planetCooldownTicks()));
        }
    }

    // -----------------------------------------------------------------------
    // 9. GALAXIA (SPACE) — Crystal-cradled Nebula Blade + Dark Nebula Hypernova
    //    (Zero terrain destruction!)
    // -----------------------------------------------------------------------
    static final class GalaxiaItem extends net.minecraft.world.item.SwordItem implements DebugItems.AbilityItem {
        private static final net.minecraft.world.item.Tier TIER = new net.minecraft.world.item.Tier() {
            @Override public int getUses() { return AstralWeaponsRules.DATA.galaxia().durability(); }
            @Override public float getSpeed() { return 9.0f; }
            @Override public float getAttackDamageBonus() { return 0.0f; }
            @Override public int getLevel() { return 4; }
            @Override public int getEnchantmentValue() { return 20; }
            @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
                return net.minecraft.world.item.crafting.Ingredient.EMPTY;
            }
        };

        GalaxiaItem() {
            super(TIER,
                    (int) Math.round(AstralWeaponsRules.DATA.galaxia().meleeDamage()) - 1,
                    (float) AstralWeaponsRules.DATA.galaxia().attackSpeed(),
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(stack);
            if (!DebugItems.unlimited(player) && player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.pass(stack);
            }
            var cfg = AstralWeaponsRules.DATA.galaxia();
            if (!spendMana(player, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"mana_cost",cfg.mana()))) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            double radius = Mth.clamp(
                    cfg.baseHypernovaRadius() * AffinityScaling.range(Solarion.get(player), PlayerData.Affinity.SPACE) * ForgeGear.reach(stack),
                    cfg.baseHypernovaRadius(), cfg.maxHypernovaRadius());
            DarkNebulaEntity entity = DARK_NEBULA.get().create(server);
            if (entity != null) {
                entity.setup(player.getId(), player.getUUID(), cfg.absorbTicks(),
                        (float) radius, (float) (cfg.skillDamage() * ForgeGear.power(stack)), cfg.skillSlowTicks());
                entity.moveTo(player.getX(), player.getY(), player.getZ(), 0f, 0f);
                server.addFreshEntity(entity);
            }
            server.playSound(null, player.blockPosition(), SFX_GALAXIA_CHARGE.get(),
                    SoundSource.PLAYERS, 2.2f, 1.0f);
            applyCooldown(player, this, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks()));
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.galaxia();
            tip.add(Component.translatable("tooltip.solarion.galaxia",
                    WeaponTooltip.power(stack,c.skillDamage()), WeaponTooltip.mana(stack,c.mana()), WeaponTooltip.cooldown(stack,c.cooldownTicks())));
            WeaponTooltip.extra(tip,stack,"radius",
                    ForgeGear.number(Math.min(c.maxHypernovaRadius(),c.baseHypernovaRadius()*ForgeGear.reach(stack))));
        }
    }

    @SubscribeEvent
    public static void onGalaxiaCrit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker)) return;
        if (!(event.getTarget() instanceof LivingEntity target)) return;
        if (!attacker.getMainHandItem().is(GALAXIA.get())) return;
        boolean isCrit = event.getResult() == Event.Result.ALLOW
                || (event.getResult() == Event.Result.DEFAULT && event.isVanillaCritical());
        if (isCrit) {
            GALAXIA_PENDING_CRIT.put(attacker.getUUID(), new CritMark(target.getId(), attacker.tickCount));
        } else {
            GALAXIA_PENDING_CRIT.remove(attacker.getUUID());
        }
    }

    @SubscribeEvent
    public static void onGalaxiaHurt(LivingHurtEvent event) {
        if (GALAXIA_SPLASH_GUARD.get()) return;
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0f) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;
        if (event.getSource().getDirectEntity() != attacker) return;
        if (!attacker.getMainHandItem().is(GALAXIA.get())) return;

        LivingEntity victim = event.getEntity();
        var cfg = AstralWeaponsRules.DATA.galaxia();
        CritMark mark = GALAXIA_PENDING_CRIT.remove(attacker.getUUID());
        boolean isCrit = mark != null && mark.targetId() == victim.getId()
                && Math.abs(attacker.tickCount - mark.tick()) <= 1;

        double mainFactor = Encounters.factor(victim, PlayerData.Affinity.SPACE)
                * AffinityScaling.power(Solarion.get(attacker), PlayerData.Affinity.SPACE)
                * Passives.power(attacker);
        event.setAmount((float) (event.getAmount() * mainFactor));

        if (!(victim.level() instanceof ServerLevel server)) return;
        double rad = (isCrit ? cfg.critSplashRadius() : cfg.hitSplashRadius()) * ForgeGear.reach(attacker.getMainHandItem());
        float splashBase = (float) ((isCrit ? cfg.critSplashDamage() : cfg.hitSplashDamage()) * ForgeGear.attack(attacker.getMainHandItem()));
        int weakTicks = isCrit ? cfg.critWeaknessTicks() : cfg.hitWeaknessTicks();

        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.55, 0);
        if (isCrit) {
            server.sendParticles(DarkNebulaEntity.VIVID_BLUE_DUST, c.x, c.y, c.z, 28, rad * 0.38, 0.55, rad * 0.38, 0.14);
            server.sendParticles(DarkNebulaEntity.CYAN_AURORA_DUST, c.x, c.y, c.z, 18, rad * 0.34, 0.45, rad * 0.34, 0.12);
            server.sendParticles(DarkNebulaEntity.NAVY_DUST, c.x, c.y, c.z, 16, rad * 0.30, 0.45, rad * 0.30, 0.10);
            server.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 12, rad * 0.32, 0.5, rad * 0.32, 0.14);
            server.playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.1f, 0.85f);
            server.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.1f, 1.15f);
        } else {
            server.sendParticles(DarkNebulaEntity.NAVY_DUST, c.x, c.y, c.z, 22, rad * 0.36, 0.45, rad * 0.36, 0.10);
            server.sendParticles(DarkNebulaEntity.ROYAL_BLUE_DUST, c.x, c.y, c.z, 12, rad * 0.28, 0.35, rad * 0.28, 0.08);
            server.sendParticles(AstralCavern.ASTRAL_STAR.get(), c.x, c.y, c.z, 8, rad * 0.28, 0.35, rad * 0.28, 0.09);
            server.playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 0.72f);
        }

        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, weakTicks, 0));
        if (isCrit) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, cfg.critSlowTicks(), 1));
        }

        AABB box = new AABB(c, c).inflate(rad, 2.2, rad);
        GALAXIA_SPLASH_GUARD.set(Boolean.TRUE);
        try {
            for (LivingEntity other : server.getEntitiesOfClass(LivingEntity.class, box,
                    ent -> ent != victim && isTargetable(attacker, ent))) {
                if (other.getBoundingBox().getCenter().distanceTo(c) <= rad) {
                    float dmg = AffinityScaling.damage(attacker, other, PlayerData.Affinity.SPACE, splashBase);
                    other.hurt(attacker.damageSources().indirectMagic(attacker, attacker), dmg);
                    other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, weakTicks, 0));
                    if (isCrit) {
                        other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, cfg.critSlowTicks(), 1));
                    }
                }
            }
        } finally {
            GALAXIA_SPLASH_GUARD.set(Boolean.FALSE);
        }
    }

    // -----------------------------------------------------------------------
    // 9B. DARK NEBULA ENTITY — Spiral Absorb -> Multi-Color Hypernova (No Terrain Break)
    // -----------------------------------------------------------------------
    static final class DarkNebulaEntity extends Entity {
        static final int PHASE_ABSORB = 0;
        static final int PHASE_HYPERNOVA = 1;
        static final int NOVA_DURATION = 36;

        static final DustParticleOptions NAVY_DUST =
                new DustParticleOptions(new Vector3f(0.08f, 0.16f, 0.48f), 1.45f);
        static final DustParticleOptions ROYAL_BLUE_DUST =
                new DustParticleOptions(new Vector3f(0.16f, 0.42f, 0.92f), 1.35f);
        static final DustParticleOptions VIVID_BLUE_DUST =
                new DustParticleOptions(new Vector3f(0.28f, 0.64f, 1.0f), 1.50f);
        static final DustParticleOptions CYAN_AURORA_DUST =
                new DustParticleOptions(new Vector3f(0.32f, 0.90f, 1.0f), 1.40f);
        static final DustParticleOptions EMERALD_AURORA_DUST =
                new DustParticleOptions(new Vector3f(0.16f, 0.88f, 0.64f), 1.40f);
        static final DustParticleOptions NEBULA_INDIGO_DUST =
                new DustParticleOptions(new Vector3f(0.46f, 0.56f, 0.96f), 1.45f);
        static final DustParticleOptions DARK_VOID_DUST =
                new DustParticleOptions(new Vector3f(0.04f, 0.05f, 0.16f), 1.55f);

        private static final EntityDataAccessor<Integer> OWNER_ID =
                SynchedEntityData.defineId(DarkNebulaEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> PHASE =
                SynchedEntityData.defineId(DarkNebulaEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(DarkNebulaEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ABSORB_TICKS =
                SynchedEntityData.defineId(DarkNebulaEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> RADIUS =
                SynchedEntityData.defineId(DarkNebulaEntity.class, EntityDataSerializers.FLOAT);

        private UUID ownerUuid;
        private float skillDamage = 20.0f;
        private int slowTicks = 100;
        private boolean shakeTriggered = false;

        DarkNebulaEntity(EntityType<? extends DarkNebulaEntity> type, Level level) {
            super(type, level);
            this.noPhysics = true;
            this.noCulling = true;
        }

        void setup(int ownerEntityId, UUID ownerUuid, int absorbTicks,
                   float radius, float skillDamage, int slowTicks) {
            this.ownerUuid = ownerUuid;
            this.skillDamage = skillDamage;
            this.slowTicks = slowTicks;
            entityData.set(OWNER_ID, ownerEntityId);
            entityData.set(PHASE, PHASE_ABSORB);
            entityData.set(AGE, 0);
            entityData.set(ABSORB_TICKS, Math.max(8, absorbTicks));
            entityData.set(RADIUS, Math.max(3.5f, radius));
        }

        int ownerEntityId() { return entityData.get(OWNER_ID); }
        int phase() { return entityData.get(PHASE); }
        int ageTicks() { return entityData.get(AGE); }
        int absorbTicks() { return Math.max(1, entityData.get(ABSORB_TICKS)); }
        float novaRadius() { return entityData.get(RADIUS); }

        @Override protected void defineSynchedData() {
            entityData.define(OWNER_ID, -1);
            entityData.define(PHASE, PHASE_ABSORB);
            entityData.define(AGE, 0);
            entityData.define(ABSORB_TICKS, 28);
            entityData.define(RADIUS, 9.5f);
        }

        @Override public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(18.0); }
        @Override public boolean isPickable() { return false; }
        @Override public boolean shouldRenderAtSqrDistance(double distSqr) { return distSqr < 128.0 * 128.0; }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) {
                clientTick();
                return;
            }
            if (!(level() instanceof ServerLevel server)) return;
            ServerPlayer owner = ownerUuid != null ? server.getServer().getPlayerList().getPlayer(ownerUuid) : null;
            int age = ageTicks() + 1;
            entityData.set(AGE, age);

            if (phase() == PHASE_ABSORB) {
                if (owner == null || !owner.isAlive() || owner.serverLevel() != server) {
                    discard();
                    return;
                }
                setPos(owner.getX(), owner.getY() + owner.getBbHeight() * 0.52, owner.getZ());
                if (age >= absorbTicks()) {
                    detonateHypernova(server, owner);
                }
            } else {
                if (age >= absorbTicks() + NOVA_DURATION) {
                    discard();
                }
            }
        }

        private void detonateHypernova(ServerLevel server, ServerPlayer owner) {
            entityData.set(PHASE, PHASE_HYPERNOVA);
            Vec3 center = position();
            float rad = novaRadius();

            AABB box = new AABB(center, center).inflate(rad, rad * 0.72, rad);
            for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, box, ent -> isTargetable(owner, ent))) {
                Vec3 diff = e.getBoundingBox().getCenter().subtract(center);
                double dist = diff.length();
                if (dist <= rad) {
                    float dmg = AffinityScaling.damage(owner, e, PlayerData.Affinity.SPACE, skillDamage);
                    e.hurt(owner.damageSources().indirectMagic(owner, owner), dmg);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 1));
                    Vec3 n = dist > 1e-4 ? diff.normalize() : new Vec3(0, 1, 0);
                    e.push(n.x * 1.15, 0.35, n.z * 1.15);
                }
            }

            // Swirling cosmic nebula burst matching Galaxia (6 spiral arms + void puffs + aurora + starlight)
            int arms = 6;
            for (int arm = 0; arm < arms; arm++) {
                double baseA = arm * (Math.PI * 2.0 / arms);
                boolean emerald = (arm % 2 == 1);
                for (int step = 0; step < 10; step++) {
                    double u = step / 9.0;
                    double r = 0.6 + u * rad * 0.92;
                    double ang = baseA + u * 2.2;
                    double dy = Math.sin(u * Math.PI * 1.5 + arm) * (rad * 0.18);
                    double px = center.x + Math.cos(ang) * r;
                    double py = center.y + dy;
                    double pz = center.z + Math.sin(ang) * r;
                    var dust = u < 0.30 ? CYAN_AURORA_DUST
                            : u < 0.62 ? (emerald ? EMERALD_AURORA_DUST : ROYAL_BLUE_DUST)
                            : (step % 2 == 0 ? NAVY_DUST : DARK_VOID_DUST);
                    server.sendParticles(dust, px, py, pz, 2, 0.35, 0.25, 0.35, 0.08);
                    if (step % 2 == 0) {
                        server.sendParticles(AstralCavern.ASTRAL_STAR.get(), px, py, pz, 1, 0.28, 0.22, 0.28, 0.06);
                    }
                }
            }
            server.sendParticles(DARK_VOID_DUST, center.x, center.y, center.z, 34, rad * 0.56, rad * 0.34, rad * 0.56, 0.14);
            server.sendParticles(NEBULA_INDIGO_DUST, center.x, center.y, center.z, 36, rad * 0.48, rad * 0.30, rad * 0.48, 0.18);
            server.sendParticles(EMERALD_AURORA_DUST, center.x, center.y, center.z, 32, rad * 0.44, rad * 0.28, rad * 0.44, 0.20);
            server.sendParticles(CYAN_AURORA_DUST, center.x, center.y, center.z, 28, rad * 0.38, rad * 0.26, rad * 0.38, 0.22);
            server.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 28, rad * 0.40, rad * 0.30, rad * 0.40, 0.18);

            server.playSound(null, blockPosition(), SFX_GALAXIA_HYPERNOVA.get(), SoundSource.PLAYERS, 3.0f, 1.0f);
            server.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.8f, 1.15f);
        }

        private void clientTick() {
            int ph = phase();
            int age = ageTicks();
            if (ph == PHASE_ABSORB) {
                Entity owner = level().getEntity(ownerEntityId());
                if (owner != null) {
                    setPos(owner.getX(), owner.getY() + owner.getBbHeight() * 0.52, owner.getZ());
                }
                float p = Mth.clamp((float) age / absorbTicks(), 0f, 1f);
                // Dark stars & smoke spiraling violently inward into the player!
                int streams = 8;
                for (int i = 0; i < streams; i++) {
                    double angle = i * (Math.PI * 2.0 / streams) + age * (0.28 + p * 0.26);
                    double dist = (1.0 - p * 0.68) * (4.6 + random.nextDouble() * 1.4);
                    double dy = Math.sin(angle * 1.5 + age * 0.14) * (1.5 * (1.0 - p * 0.5));
                    double px = getX() + Math.cos(angle) * dist;
                    double py = getY() + dy;
                    double pz = getZ() + Math.sin(angle) * dist;
                    double pull = 0.16 + p * 0.14;
                    double vx = (getX() - px) * pull - Math.sin(angle) * 0.10;
                    double vy = (getY() - py) * pull;
                    double vz = (getZ() - pz) * pull + Math.cos(angle) * 0.10;
                    int r = i % 4;
                    if (r == 0) level().addParticle(DARK_VOID_DUST, px, py, pz, vx, vy, vz);
                    else if (r == 1) level().addParticle(ParticleTypes.SMOKE, px, py, pz, vx, vy, vz);
                    else if (r == 2) level().addParticle(NAVY_DUST, px, py, pz, vx, vy, vz);
                    else level().addParticle(ParticleTypes.SQUID_INK, px, py, pz, vx * 0.85, vy * 0.85, vz * 0.85);
                }
                if (age % 2 == 0) {
                    double a = random.nextDouble() * Math.PI * 2.0;
                    double rad = 3.2 + random.nextDouble() * 2.4;
                    double px = getX() + Math.cos(a) * rad;
                    double py = getY() + (random.nextDouble() - 0.5) * 2.6;
                    double pz = getZ() + Math.sin(a) * rad;
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(), px, py, pz,
                            (getX() - px) * 0.12, (getY() - py) * 0.12, (getZ() - pz) * 0.12);
                }
            } else {
                if (!shakeTriggered) {
                    shakeTriggered = true;
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                            CastleStage3Client.triggerCameraShake(position(), 2.2f));
                }
                // Lingering cosmic nebula drift along 4 rotating spiral arms for 18 ticks after detonation
                int novaAge = age - absorbTicks();
                if (novaAge >= 0 && novaAge <= 18) {
                    float rad = novaRadius();
                    float u = novaAge / 18.0f;
                    for (int i = 0; i < 4; i++) {
                        double a = i * (Math.PI * 0.5) + novaAge * 0.22;
                        double r = (0.35 + u * 0.85) * rad * (0.75 + random.nextDouble() * 0.35);
                        double dy = (random.nextDouble() - 0.5) * rad * 0.42;
                        double px = getX() + Math.cos(a) * r;
                        double py = getY() + dy;
                        double pz = getZ() + Math.sin(a) * r;
                        double vx = -Math.sin(a) * 0.08 + Math.cos(a) * 0.05;
                        double vy = (random.nextDouble() - 0.45) * 0.04;
                        double vz = Math.cos(a) * 0.08 + Math.sin(a) * 0.05;
                        var p = switch (i) {
                            case 0 -> DARK_VOID_DUST;
                            case 1 -> NAVY_DUST;
                            case 2 -> EMERALD_AURORA_DUST;
                            default -> CYAN_AURORA_DUST;
                        };
                        level().addParticle(p, px, py, pz, vx, vy, vz);
                        if (novaAge % 2 == 0) {
                            level().addParticle(AstralCavern.ASTRAL_STAR.get(), px, py, pz, vx * 0.6, vy + 0.02, vz * 0.6);
                        }
                    }
                }
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    }

    @SubscribeEvent public static void onServerStopped(ServerStoppedEvent e) {
        ANTARES_WARDS.clear();
        POCKET_STARS.clear();
        POCKET_STAR_DEBOUNCE.clear();
        GALAXIA_PENDING_CRIT.clear();
    }
}
