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
import net.minecraftforge.event.entity.player.PlayerEvent;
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

    static final RegistryObject<Item> SIRIUS_LANCE = ITEMS.register("sirius_lance", SiriusLanceItem::new);
    static final RegistryObject<Item> VEGA_BREAKER = ITEMS.register("vega_breaker", VegaBreakerItem::new);
    static final RegistryObject<Item> ALTAIR_CLEAVER = ITEMS.register("altair_cleaver", AltairCleaverItem::new);
    static final RegistryObject<Item> ANTARES_CORE = ITEMS.register("antares_core", AntaresCoreItem::new);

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

    private static final Map<UUID, AntaresWardEntity> ANTARES_WARDS = new HashMap<>();
    private static final Map<UUID, Map<Integer, PocketStarEntity>> POCKET_STARS = new HashMap<>();
    private static final Map<UUID, Long> POCKET_STAR_DEBOUNCE = new HashMap<>();

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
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
        if (state.isAir() || state.hasBlockEntity()) return false;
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
            if (!spendMana(player, PlayerData.Affinity.SPACE, cfg.mana())) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            int length = (int) Math.min(cfg.maxLength(),
                    Math.round(cfg.baseLength() * AffinityScaling.range(data, PlayerData.Affinity.SPACE)));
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
                    float dmg = AffinityScaling.damage(player, e, PlayerData.Affinity.SPACE, cfg.damage());
                    e.hurt(player.damageSources().indirectMagic(player, player), dmg);
                    e.push(dir.x * 0.55, 0.22, dir.z * 0.55);
                }
            }
            server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 1.35f);
            server.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.55f, 1.75f);
            applyCooldown(player, this, PlayerData.Affinity.SPACE, cfg.cooldownTicks());
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.siriusLance();
            tip.add(Component.translatable("tooltip.solarion.sirius_lance", c.baseLength(), c.mana(), fmtSec(c.cooldownTicks())));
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
            if (!spendMana(player, PlayerData.Affinity.NATURE, cfg.mana())) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            double craterRadius = Math.min(cfg.maxRadius(),
                    cfg.baseRadius() * AffinityScaling.range(data, PlayerData.Affinity.NATURE));
            BlockPos impact = rayGroundTarget(player, cfg.castRange());
            Vec3 skyCenter = new Vec3(impact.getX() + 0.5, impact.getY() + cfg.skyHeight(), impact.getZ() + 0.5);

            VegaStarEntity star = VEGA_STAR.get().create(server);
            if (star != null) {
                star.setup(player.getUUID(), impact, (float) craterRadius, (float) cfg.damage(),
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
            applyCooldown(player, this, PlayerData.Affinity.NATURE, cfg.cooldownTicks());
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.vegaBreaker();
            tip.add(Component.translatable("tooltip.solarion.vega_breaker",
                    fmtSec(c.chargeTicks()), String.format("%.1f", c.baseRadius()), c.mana(), fmtSec(c.cooldownTicks())));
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
            if (!spendMana(player, PlayerData.Affinity.ORDER, cfg.mana())) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            var data = Solarion.get(player);
            int length = (int) Math.min(cfg.maxLength(),
                    Math.round(cfg.baseLength() * AffinityScaling.range(data, PlayerData.Affinity.ORDER)));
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
                    float dmg = AffinityScaling.damage(player, e, PlayerData.Affinity.ORDER, cfg.damage());
                    e.hurt(player.damageSources().indirectMagic(player, player), dmg);
                    e.push(hFwd.x * 0.65, 0.25, hFwd.z * 0.65);
                }
            }
            server.playSound(null, origin, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.3f, 1.25f);
            server.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.45f);
            applyCooldown(player, this, PlayerData.Affinity.ORDER, cfg.cooldownTicks());
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.altairCleaver();
            tip.add(Component.translatable("tooltip.solarion.altair_cleaver", c.baseLength(), c.mana(), fmtSec(c.cooldownTicks())));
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
            if (!spendMana(player, PlayerData.Affinity.CHAOS, cfg.mana())) return InteractionResultHolder.fail(stack);

            ServerLevel server = player.serverLevel();
            clearWardFor(player.getUUID());
            AntaresWardEntity ward = ANTARES_WARD.get().create(server);
            if (ward != null) {
                ward.setup(player.getId(), player.getUUID(),
                        (float) cfg.barrierHp(), cfg.durationTicks(),
                        (float) cfg.orbitDamage(), (float) cfg.orbitRadius(),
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

            applyCooldown(player, this, PlayerData.Affinity.CHAOS, cfg.cooldownTicks());
            return InteractionResultHolder.success(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
            var c = AstralWeaponsRules.DATA.antaresCore();
            int hearts = (int) Math.round(c.barrierHp() / 2.0);
            tip.add(Component.translatable("tooltip.solarion.antares_core",
                    fmtSec(c.durationTicks()), hearts, fmtSec(c.weaknessTicks()), c.mana(), fmtSec(c.cooldownTicks())));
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

        private UUID ownerUuid;
        private float orbitDamage = 12.0f;
        private int hitIntervalTicks = 12;
        private int weaknessTicks = 40;
        private int weaknessAmplifier = 1;
        private final Map<Integer, Integer> lastHitTick = new HashMap<>();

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

        private void clientTick() {
            Entity owner = level().getEntity(ownerEntityId());
            if (owner != null) {
                setPos(owner.getX(), owner.getY(), owner.getZ());
            }
            int age = ageTicks();
            float r = orbitRadius();
            double baseH = owner != null ? owner.getBbHeight() * 0.55 : 1.0;
            Vec3 center = new Vec3(getX(), getY() + baseH, getZ());

            // 4 orbiting blue Hymetius particle streams along the tilted ring
            for (int k = 0; k < 4; k++) {
                float a = age * RING_SPEED + k * Mth.HALF_PI;
                Vec3 p = ringPoint(center, r, a);
                level().addParticle(k % 2 == 0 ? SAPPHIRE_DUST : CYAN_DUST, p.x, p.y, p.z, 0, 0.01, 0);
                if (age % 2 == 0) {
                    level().addParticle(AstralCavern.ASTRAL_STAR.get(), p.x, p.y, p.z,
                            (random.nextDouble() - 0.5) * 0.03, 0.02, (random.nextDouble() - 0.5) * 0.03);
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
    }

    @SubscribeEvent public static void onDimChange(PlayerEvent.PlayerChangedDimensionEvent e) {
        clearWardFor(e.getEntity().getUUID());
        clearPocketStarsFor(e.getEntity().getUUID());
    }

    @SubscribeEvent public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            clearWardFor(p.getUUID());
            clearPocketStarsFor(p.getUUID());
        }
    }

    @SubscribeEvent public static void onServerStopped(ServerStoppedEvent e) {
        ANTARES_WARDS.clear();
        POCKET_STARS.clear();
        POCKET_STAR_DEBOUNCE.clear();
    }
}
