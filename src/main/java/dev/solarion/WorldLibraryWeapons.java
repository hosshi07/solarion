package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * World Library material & Order gun-type magic weapon:
 *  - solarion:optimus_core (オプティマスコア) — 2D clockwork core material
 *  - solarion:zapinator    (ザピネーター)     — 3D arcane rail-pistol with right-click zoom
 */
final class WorldLibraryWeapons {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);

    private static final Map<ServerPlayer, Long> COOLDOWNS = new WeakHashMap<>();

    static final RegistryObject<Item> OPTIMUS_CORE = ITEMS.register("optimus_core",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    static final RegistryObject<Item> ZAPINATOR = ITEMS.register("zapinator", ZapinatorItem::new);

    static final RegistryObject<Item> SWORD_GRIMOIRE = ITEMS.register("sword_grimoire", SwordGrimoireItem::new);

    static final RegistryObject<EntityType<ZapinatorBoltEntity>> ZAPINATOR_BOLT = ENTITIES.register("zapinator_bolt",
            () -> EntityType.Builder.<ZapinatorBoltEntity>of(ZapinatorBoltEntity::new, MobCategory.MISC)
                    .sized(0.4f, 0.4f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("solarion:zapinator_bolt"));

    static final RegistryObject<EntityType<ZapinatorVfxEntity>> ZAPINATOR_VFX = ENTITIES.register("zapinator_vfx",
            () -> EntityType.Builder.<ZapinatorVfxEntity>of(ZapinatorVfxEntity::new, MobCategory.MISC)
                    .sized(0.8f, 0.8f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("solarion:zapinator_vfx"));

    static final RegistryObject<EntityType<GrimoireSwordEntity>> GRIMOIRE_SWORD = ENTITIES.register("grimoire_sword",
            () -> EntityType.Builder.<GrimoireSwordEntity>of(GrimoireSwordEntity::new, MobCategory.MISC)
                    .sized(0.6f, 0.6f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("solarion:grimoire_sword"));

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    // -----------------------------------------------------------------------
    // Server-Authoritative Zapinator Firing (MP 16, CD 0.6s, Range 60, Order)
    // -----------------------------------------------------------------------
    static void fireZapinator(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator() || Form.active(player)) return;
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ZAPINATOR.get())) return;

        var cfg = WorldLibraryRules.DATA.weapons().zapinator();
        var magic = MagicState.get(player);
        var data = Solarion.get(player);
        long now = player.level().getGameTime();
        var price = AbilityNumbers.price(data, MagicState.credit(player), stack, PlayerData.Affinity.ORDER, cfg.mana());
        String err = !magic.guided() ? "guide"
                : now < COOLDOWNS.getOrDefault(player, 0L) ? "cooldown"
                : magic.mana() < price.cost() ? "mana"
                : null;
        if (err != null) {
            player.displayClientMessage(Component.translatable("message.solarion." + err), true);
            return;
        }

        price.apply(player);
        magic.spendForm(price.cost()).commit(player);
        int cd = DebugItems.unlimited(player) ? 0
                : AbilityNumbers.cooldown(data, stack, PlayerData.Affinity.ORDER, cfg.cooldownTicks());
        COOLDOWNS.put(player, now + cd);

        double dmg = cfg.damage() * AffinityScaling.power(data, PlayerData.Affinity.ORDER) * ForgeGear.power(stack);
        double range = cfg.range() * AffinityScaling.range(data, PlayerData.Affinity.ORDER) * ForgeGear.reach(stack);
        boolean aiming = player.isUsingItem() && player.getUseItem().is(ZAPINATOR.get());
        double spread = aiming ? cfg.aimedSpread() : cfg.hipSpread();

        Vec3 look = player.getViewVector(1.0f).normalize();
        if (spread > 0.0) {
            var r = player.getRandom();
            look = look.add(
                    (r.nextDouble() - 0.5) * spread,
                    (r.nextDouble() - 0.5) * spread,
                    (r.nextDouble() - 0.5) * spread).normalize();
        }
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(look).normalize();
        Vec3 eye = player.getEyePosition();
        Vec3 muzzle = eye.add(look.scale(1.15))
                .add(right.scale(aiming ? 0.04 : 0.22))
                .subtract(up.scale(0.10));

        ServerLevel sl = player.serverLevel();
        ZapinatorBoltEntity bolt = ZAPINATOR_BOLT.get().create(sl);
        if (bolt != null) {
            bolt.init(player, eye, muzzle, look, (float) dmg, (float) cfg.boltSpeed(),
                    (float) cfg.hitRadius(), (float) range);
            sl.addFreshEntity(bolt);
        }

        // Upright fine-line clockwork muzzle sigil + brief bright star muzzle flash
        WorldLibraryEntities.broadcastSigil(sl, "zapinator_muzzle_sigil", player.getId(),
                muzzle, player.getYRot(), player.getXRot());
        ZapinatorVfxEntity.spawn(sl, ZapinatorVfxEntity.TYPE_MUZZLE, muzzle, 6, 0.72f);

        // Crisp provisional layered Order-gun SFX
        sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.15f, 1.55f);
        sl.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.85f, 1.75f);
        sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.55f, 1.85f);
    }

    // -----------------------------------------------------------------------
    // 1. Zapinator Item (Left-click fires, Right-click holds aim/zoom)
    // -----------------------------------------------------------------------
    static final class ZapinatorItem extends Item {
        ZapinatorItem() {
            super(new Item.Properties().stacksTo(1).setNoRepair().rarity(Rarity.EPIC));
        }

        @Override public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
            return false;
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (Form.active(player)) return InteractionResultHolder.pass(stack);
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override public int getUseDuration(ItemStack stack) {
            return 72000;
        }

        @Override public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.BOW;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.zapinator.aim").withStyle(ChatFormatting.AQUA));
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept(new IClientItemExtensions() {
                @Override public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player,
                                                                 HumanoidArm arm, ItemStack itemInHand,
                                                                 float partialTick, float equipProcess, float swingProcess) {
                    return WorldLibraryWeaponsClient.applyHandTransform(poseStack, player, arm, partialTick);
                }
            });
        }
    }

    // -----------------------------------------------------------------------
    // 2. High-Velocity Order Energy Bolt (ray-swept server-authoritative hit)
    // -----------------------------------------------------------------------
    static final class ZapinatorBoltEntity extends Entity {
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(ZapinatorBoltEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> START_X =
                SynchedEntityData.defineId(ZapinatorBoltEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> START_Y =
                SynchedEntityData.defineId(ZapinatorBoltEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> START_Z =
                SynchedEntityData.defineId(ZapinatorBoltEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> DIR_X =
                SynchedEntityData.defineId(ZapinatorBoltEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> DIR_Y =
                SynchedEntityData.defineId(ZapinatorBoltEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> DIR_Z =
                SynchedEntityData.defineId(ZapinatorBoltEntity.class, EntityDataSerializers.FLOAT);

        private UUID ownerId;
        private float damage;
        private float speed;
        private float hitRadius;
        private float maxRange;
        private float traveled;
        private Vec3 rayPos = Vec3.ZERO;

        ZapinatorBoltEntity(EntityType<?> type, Level level) {
            super(type, level);
            this.noPhysics = true;
        }

        void init(ServerPlayer owner, Vec3 eyeOrigin, Vec3 muzzlePos, Vec3 dir,
                  float damage, float speed, float hitRadius, float maxRange) {
            this.ownerId = owner.getUUID();
            this.damage = damage;
            this.speed = speed;
            this.hitRadius = hitRadius;
            this.maxRange = maxRange;
            this.rayPos = eyeOrigin;
            setPos(muzzlePos.x, muzzlePos.y, muzzlePos.z);
            setDeltaMovement(dir.scale(speed));
            entityData.set(AGE, 0);
            entityData.set(START_X, (float) muzzlePos.x);
            entityData.set(START_Y, (float) muzzlePos.y);
            entityData.set(START_Z, (float) muzzlePos.z);
            entityData.set(DIR_X, (float) dir.x);
            entityData.set(DIR_Y, (float) dir.y);
            entityData.set(DIR_Z, (float) dir.z);
        }

        int ageTicks() { return entityData.get(AGE); }
        Vec3 startPos() { return new Vec3(entityData.get(START_X), entityData.get(START_Y), entityData.get(START_Z)); }
        Vec3 boltDir() { return new Vec3(entityData.get(DIR_X), entityData.get(DIR_Y), entityData.get(DIR_Z)); }

        @Override protected void defineSynchedData() {
            entityData.define(AGE, 0);
            entityData.define(START_X, 0f);
            entityData.define(START_Y, 0f);
            entityData.define(START_Z, 0f);
            entityData.define(DIR_X, 0f);
            entityData.define(DIR_Y, 0f);
            entityData.define(DIR_Z, 1f);
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return getBoundingBox().inflate(12.0, 12.0, 12.0);
        }

        @Override public void tick() {
            super.tick();
            Vec3 dir = boltDir();
            if (level().isClientSide) {
                setPos(position().add(getDeltaMovement()));
                return;
            }
            if (!(level() instanceof ServerLevel sl)) return;
            Entity owner = ownerId != null ? sl.getEntity(ownerId) : null;
            Vec3 step = dir.scale(speed);
            Vec3 nextRay = rayPos.add(step);

            HitResult blockHit = sl.clip(new ClipContext(rayPos, nextRay,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner != null ? owner : this));
            Vec3 endPt = blockHit.getType() == HitResult.Type.MISS ? nextRay : blockHit.getLocation();

            LivingEntity hitTarget = null;
            Vec3 hitPos = endPt;
            double bestDistSq = rayPos.distanceToSqr(endPt);

            AABB sweepBox = new AABB(rayPos, endPt).inflate(hitRadius + 0.5);
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, sweepBox)) {
                if (cand == owner || !cand.isAlive()) continue;
                if (cand instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
                var clip = cand.getBoundingBox().inflate(hitRadius).clip(rayPos, endPt);
                if (clip.isEmpty()) continue;
                double dSq = rayPos.distanceToSqr(clip.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    hitTarget = cand;
                    hitPos = clip.get();
                }
            }

            if (hitTarget != null) {
                hitTarget.hurt(damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                Vec3 kb = dir.scale(0.32);
                hitTarget.push(kb.x, 0.08, kb.z);
                ZapinatorVfxEntity.spawn(sl, ZapinatorVfxEntity.TYPE_IMPACT, hitPos, 12, 1.45f);
                sl.playSound(null, BlockPos.containing(hitPos), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.0f, 1.65f);
                sl.playSound(null, BlockPos.containing(hitPos), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.55f, 1.9f);
                discard();
                return;
            }

            if (blockHit.getType() != HitResult.Type.MISS) {
                ZapinatorVfxEntity.spawn(sl, ZapinatorVfxEntity.TYPE_IMPACT, endPt, 10, 1.15f);
                sl.playSound(null, BlockPos.containing(endPt), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.PLAYERS, 0.85f, 1.5f);
                discard();
                return;
            }

            rayPos = nextRay;
            traveled += speed;
            setPos(position().add(step));
            entityData.set(AGE, ageTicks() + 1);
            if (traveled >= maxRange || ageTicks() > 40) {
                discard();
            }
        }
    }

    // -----------------------------------------------------------------------
    // 3. Transient Muzzle Flash & Impact Clockwork Burst Entity
    // -----------------------------------------------------------------------
    static final class ZapinatorVfxEntity extends Entity {
        static final int TYPE_MUZZLE = 1;
        static final int TYPE_IMPACT = 2;

        private static final EntityDataAccessor<Integer> VFX_TYPE =
                SynchedEntityData.defineId(ZapinatorVfxEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(ZapinatorVfxEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DURATION =
                SynchedEntityData.defineId(ZapinatorVfxEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> RADIUS =
                SynchedEntityData.defineId(ZapinatorVfxEntity.class, EntityDataSerializers.FLOAT);

        ZapinatorVfxEntity(EntityType<?> type, Level level) {
            super(type, level);
            this.noPhysics = true;
        }

        static void spawn(ServerLevel sl, int type, Vec3 pos, int duration, float radius) {
            ZapinatorVfxEntity e = ZAPINATOR_VFX.get().create(sl);
            if (e == null) return;
            e.setPos(pos.x, pos.y, pos.z);
            e.entityData.set(VFX_TYPE, type);
            e.entityData.set(AGE, 0);
            e.entityData.set(DURATION, Math.max(1, duration));
            e.entityData.set(RADIUS, radius);
            sl.addFreshEntity(e);
        }

        int vfxType() { return entityData.get(VFX_TYPE); }
        int ageTicks() { return entityData.get(AGE); }
        int durationTicks() { return Math.max(1, entityData.get(DURATION)); }
        float radius() { return entityData.get(RADIUS); }

        @Override protected void defineSynchedData() {
            entityData.define(VFX_TYPE, TYPE_IMPACT);
            entityData.define(AGE, 0);
            entityData.define(DURATION, 10);
            entityData.define(RADIUS, 1.0f);
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return getBoundingBox().inflate(4.0, 4.0, 4.0);
        }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) return;
            int next = ageTicks() + 1;
            if (next >= durationTicks()) discard();
            else entityData.set(AGE, next);
        }
    }

    // -----------------------------------------------------------------------
    // 4. Sword Grimoire (剣の魔導書) — Multi-Ability Order SpellWand
    // -----------------------------------------------------------------------
    static final class SwordGrimoireItem extends SpellWand {
        static final String TAG_OPEN_UNTIL = "solarion_open_until";

        SwordGrimoireItem() {
            super(new Item.Properties().stacksTo(1).setNoRepair().rarity(Rarity.EPIC), "sword_grimoire");
        }

        @Override public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
            return false;
        }

        @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
            return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
        }

        private static void markOpen(ServerPlayer p, int ticks) {
            long until = p.level().getGameTime() + Math.max(1, ticks);
            ItemStack main = p.getMainHandItem();
            ItemStack held = main.is(SWORD_GRIMOIRE.get()) ? main : p.getOffhandItem();
            if (held.is(SWORD_GRIMOIRE.get())) {
                held.getOrCreateTag().putLong(TAG_OPEN_UNTIL, until);
            }
        }

        @Override protected boolean execute(ServerPlayer p, SpellBook.Spell s) {
            return switch (s.id()) {
                case "sword_grimoire_cast" -> castNormalBolt(p, s);
                case "sword_grimoire_iron" -> castIronCross(p, s);
                case "sword_grimoire_gold" -> castGoldVolley(p, s);
                case "sword_grimoire_diamond" -> castDiamondOrbit(p, s);
                default -> false;
            };
        }

        private static float scaledDamage(ServerPlayer p, SpellBook.Spell s) {
            var data = Solarion.get(p);
            var stack = ForgeGear.wand(p);
            return (float) (s.damage() * AffinityScaling.power(data, s.affinity()) * ForgeGear.power(stack));
        }

        private static double scaledRange(ServerPlayer p, SpellBook.Spell s) {
            var data = Solarion.get(p);
            var stack = ForgeGear.wand(p);
            return s.range() * AffinityScaling.range(data, s.affinity()) * ForgeGear.reach(stack);
        }

        private static boolean castNormalBolt(ServerPlayer p, SpellBook.Spell s) {
            ServerLevel sl = p.serverLevel();
            var cfg = WorldLibraryRules.DATA.weapons().swordGrimoire();
            Vec3 eye = p.getEyePosition();
            Vec3 look = p.getViewVector(1.0f).normalize();
            Vec3 spawnPos = eye.add(look.scale(1.45)).add(0, -0.15, 0);
            int swordKind = p.getRandom().nextInt(3);

            GrimoireSwordEntity e = GRIMOIRE_SWORD.get().create(sl);
            if (e == null) return false;
            e.initNormal(p, spawnPos, look, swordKind, scaledDamage(p, s),
                    (float) cfg.normalSpeed(), (float) cfg.normalHitRadius(), (float) scaledRange(p, s));
            sl.addFreshEntity(e);

            WorldLibraryEntities.broadcastSigil(sl, "sword_grimoire_cast_sigil", p.getId(),
                    spawnPos, p.getYRot(), p.getXRot());
            sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75f, 1.35f + swordKind * 0.18f);
            sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.55f, 1.45f);
            return true;
        }

        private static boolean castIronCross(ServerPlayer p, SpellBook.Spell s) {
            ServerLevel sl = p.serverLevel();
            var cfg = WorldLibraryRules.DATA.weapons().swordGrimoire();
            int count = cfg.ironSwordCount();
            double arcR = cfg.ironArcRadius();
            float dmg = scaledDamage(p, s);
            Vec3 center = p.position().add(0, p.getBbHeight() * 0.65, 0);
            Vec3 look = p.getViewVector(1.0f).normalize();
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
            Vec3 up = right.cross(look).normalize();

            // Aim anchor slightly forward along look vector
            double aimDist = Math.min(8.5, Math.max(4.5, scaledRange(p, s) * 0.25));
            HitResult hit = sl.clip(new ClipContext(p.getEyePosition(),
                    p.getEyePosition().add(look.scale(aimDist)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 targetPt = hit.getType() == HitResult.Type.MISS
                    ? p.getEyePosition().add(look.scale(aimDist))
                    : hit.getLocation().lerp(p.getEyePosition(), 0.25);

            // Place 4 Iron swords along a forward arc centered on the player, alternating left/right crossing slashes
            for (int i = 0; i < count; i++) {
                boolean fromLeft = (i % 2 == 0);
                int pair = i / 2;
                double lateralSign = fromLeft ? -1.0 : 1.0;
                double arcAng = (0.30 + pair * 0.34) * Math.PI * 0.5 * lateralSign;
                Vec3 startPos = center
                        .add(look.scale(Math.cos(arcAng) * arcR * 0.72))
                        .add(right.scale(Math.sin(arcAng) * arcR))
                        .add(up.scale(1.65 + pair * 0.55));
                Vec3 endPos = targetPt
                        .add(right.scale(-lateralSign * (1.85 + pair * 0.45)))
                        .add(up.scale(-0.85 - pair * 0.20));

                GrimoireSwordEntity e = GRIMOIRE_SWORD.get().create(sl);
                if (e == null) continue;
                int delay = i * cfg.ironStaggerTicks();
                e.initIronSlash(p, startPos, targetPt, endPos, lateralSign, delay, cfg.ironSlashTicks(), dmg);
                sl.addFreshEntity(e);

                WorldLibraryEntities.broadcastSigil(sl, "sword_grimoire_iron_sigil", p.getId(),
                        startPos, p.getYRot(), p.getXRot() - 25f);
            }

            markOpen(p, cfg.ironStaggerTicks() * Math.max(1, count - 1) + cfg.ironSlashTicks() + 10);
            sl.playSound(null, p.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.55f, 1.45f);
            sl.playSound(null, p.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 0.75f, 1.25f);
            sl.playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.70f, 1.2f);
            return true;
        }

        private static boolean castGoldVolley(ServerPlayer p, SpellBook.Spell s) {
            ServerLevel sl = p.serverLevel();
            var cfg = WorldLibraryRules.DATA.weapons().swordGrimoire();
            double range = Math.max(cfg.goldSearchRange(), scaledRange(p, s));
            float dmg = scaledDamage(p, s);
            int total = cfg.goldSwordCount();

            Vec3 eye = p.getEyePosition();
            Vec3 look = p.getViewVector(1.0f).normalize();
            AABB box = p.getBoundingBox().inflate(range);
            List<LivingEntity> targets = new ArrayList<>();
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (cand == p || !cand.isAlive() || !(cand instanceof Enemy)) continue;
                if (cand.distanceToSqr(p) <= range * range) targets.add(cand);
            }
            targets.sort(Comparator.comparingDouble(t -> t.distanceToSqr(p)));
            if (targets.size() > total) targets = new ArrayList<>(targets.subList(0, total));

            Vec3 fallbackPt = eye.add(look.scale(10.0));
            var rng = p.getRandom();
            double rMin = cfg.goldRingMinRadius();
            double rMax = cfg.goldRingMaxRadius();
            int sigilDelay = cfg.goldSigilDelayTicks();
            int summonTicks = cfg.goldSummonTicks();

            for (int i = 0; i < total; i++) {
                LivingEntity target = targets.isEmpty() ? null : targets.get(i % targets.size());
                Vec3 anchor = target != null ? target.position().add(0, target.getBbHeight() * 0.55, 0) : fallbackPt;
                double ang = (i * 2.3999632) + rng.nextDouble() * 0.65;
                double rad = Mth.lerp(rng.nextDouble(), rMin, rMax);
                double elev = 0.75 + rng.nextDouble() * 2.35;
                Vec3 sigilPos = anchor.add(Math.cos(ang) * rad, elev, Math.sin(ang) * rad);
                Vec3 toAnchor = anchor.subtract(sigilPos).normalize();
                float sigilYaw = (float) (Math.atan2(-toAnchor.x, toAnchor.z) * Mth.RAD_TO_DEG);
                float sigilPitch = (float) (-Math.asin(Mth.clamp(toAnchor.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);

                // 1) Open the tiny golden magic circle FIRST at sigilPos
                WorldLibraryEntities.broadcastSigil(sl, "sword_grimoire_gold_sigil", p.getId(),
                        sigilPos, sigilYaw, sigilPitch);

                // 2) Spawn the golden sword IN FRONT of the sigil (1-to-1 with sigils), emerging after sigilDelay
                GrimoireSwordEntity e = GRIMOIRE_SWORD.get().create(sl);
                if (e == null) continue;
                int launchTick = sigilDelay + summonTicks + i * cfg.goldLaunchStaggerTicks();
                e.initGoldPierce(p, sigilPos, anchor, target != null ? target.getUUID() : null,
                        sigilDelay, summonTicks, launchTick, dmg, (float) cfg.goldSpeed(), (float) cfg.goldHitRadius());
                sl.addFreshEntity(e);
            }

            markOpen(p, sigilDelay + summonTicks + total * cfg.goldLaunchStaggerTicks() + 10);
            sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 1.0f, 1.5f);
            sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.70f, 1.75f);
            return true;
        }

        private static boolean castDiamondOrbit(ServerPlayer p, SpellBook.Spell s) {
            ServerLevel sl = p.serverLevel();
            var cfg = WorldLibraryRules.DATA.weapons().swordGrimoire();
            int count = cfg.diamondSwordCount();
            int duration = cfg.diamondDurationTicks();
            double baseRadius = cfg.diamondOrbitRadius() * Math.min(1.35, Math.max(0.85,
                    AffinityScaling.range(Solarion.get(p), s.affinity())));
            float dmg = scaledDamage(p, s);

            for (int i = 0; i < count; i++) {
                int ring = i % 2;
                double phase = (i / 2) * (Math.PI * 2.0 / Math.max(1, count / 2.0)) + ring * (Math.PI / 3.0);
                double radius = ring == 0 ? baseRadius * 0.86 : baseRadius * 1.08;
                GrimoireSwordEntity e = GRIMOIRE_SWORD.get().create(sl);
                if (e == null) continue;
                e.initDiamondOrbit(p, ring, phase, (float) radius, duration, cfg.diamondHitIntervalTicks(), dmg);
                sl.addFreshEntity(e);
            }

            markOpen(p, duration);
            WorldLibraryEntities.broadcastSigil(sl, "sword_grimoire_diamond_sigil", p.getId(),
                    p.position().add(0, 0.12, 0), 0f, 0f);
            sl.playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.65f, 1.65f);
            sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.90f, 1.45f);
            sl.playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.85f, 1.55f);
            return true;
        }
    }

    // -----------------------------------------------------------------------
    // 5. Summoned 3D Grimoire Sword Entity (Normal / Iron / Gold / Diamond)
    // -----------------------------------------------------------------------
    static final class GrimoireSwordEntity extends Entity {
        static final int KIND_IRON = 0;
        static final int KIND_GOLD = 1;
        static final int KIND_DIAMOND = 2;

        static final int MODE_NORMAL_BOLT = 0;
        static final int MODE_IRON_SLASH = 1;
        static final int MODE_GOLD_PIERCE = 2;
        static final int MODE_DIAMOND_ORBIT = 3;

        private static final EntityDataAccessor<Integer> KIND =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> MODE =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DURATION =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DELAY =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> SUMMON_TICKS =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> SIGIL_DELAY =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> DIR_X =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> DIR_Y =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> DIR_Z =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> EXTRA =
                SynchedEntityData.defineId(GrimoireSwordEntity.class, EntityDataSerializers.FLOAT);

        private UUID ownerId;
        private UUID targetId;
        private float damage;
        private float speed;
        private float hitRadius;
        private float maxRange;
        private float traveled;
        private int hitInterval;
        private int ringIndex;
        private double phaseAngle;
        private Vec3 startPos = Vec3.ZERO;
        private Vec3 midPos = Vec3.ZERO;
        private Vec3 endPos = Vec3.ZERO;
        private Vec3 prevPos = Vec3.ZERO;
        private Vec3 goldTargetPos = Vec3.ZERO;
        private boolean launched;
        private final Set<UUID> struck = new HashSet<>();

        GrimoireSwordEntity(EntityType<?> type, Level level) {
            super(type, level);
            this.noPhysics = true;
        }

        private void setupDir(Vec3 d) {
            Vec3 n = d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
            entityData.set(DIR_X, (float) n.x);
            entityData.set(DIR_Y, (float) n.y);
            entityData.set(DIR_Z, (float) n.z);
        }

        void initNormal(ServerPlayer owner, Vec3 pos, Vec3 dir, int kind,
                        float damage, float speed, float hitRadius, float maxRange) {
            this.ownerId = owner.getUUID();
            this.damage = damage;
            this.speed = speed;
            this.hitRadius = hitRadius;
            this.maxRange = maxRange;
            this.startPos = pos;
            this.prevPos = pos;
            setPos(pos.x, pos.y, pos.z);
            setupDir(dir);
            entityData.set(KIND, kind);
            entityData.set(MODE, MODE_NORMAL_BOLT);
            entityData.set(AGE, 0);
            entityData.set(DURATION, 45);
            entityData.set(DELAY, 0);
            entityData.set(SUMMON_TICKS, 3);
            entityData.set(EXTRA, 1.0f);
        }

        void initIronSlash(ServerPlayer owner, Vec3 start, Vec3 mid, Vec3 end,
                           double lateralSign, int delay, int slashTicks, float damage) {
            this.ownerId = owner.getUUID();
            this.damage = damage;
            this.startPos = start;
            this.midPos = mid;
            this.endPos = end;
            this.prevPos = start;
            setPos(start.x, start.y, start.z);
            setupDir(mid.subtract(start));
            entityData.set(KIND, KIND_IRON);
            entityData.set(MODE, MODE_IRON_SLASH);
            entityData.set(AGE, 0);
            entityData.set(DURATION, delay + slashTicks + 10);
            entityData.set(DELAY, delay);
            entityData.set(SUMMON_TICKS, Math.max(4, slashTicks));
            entityData.set(EXTRA, (float) lateralSign);
        }

        void initGoldPierce(ServerPlayer owner, Vec3 sigilPos, Vec3 fallbackTarget, UUID targetId,
                            int sigilDelayTicks, int summonTicks, int launchTick, float damage, float speed, float hitRadius) {
            this.ownerId = owner.getUUID();
            this.targetId = targetId;
            this.goldTargetPos = fallbackTarget;
            this.damage = damage;
            this.speed = speed;
            this.hitRadius = hitRadius;
            this.startPos = sigilPos;
            Vec3 toTarget = fallbackTarget.subtract(sigilPos);
            Vec3 dir = toTarget.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : toTarget.normalize();
            Vec3 frontPos = sigilPos.add(dir.scale(0.85));
            this.prevPos = frontPos;
            setPos(frontPos.x, frontPos.y, frontPos.z);
            setupDir(dir);
            entityData.set(KIND, KIND_GOLD);
            entityData.set(MODE, MODE_GOLD_PIERCE);
            entityData.set(AGE, 0);
            entityData.set(DURATION, launchTick + 42);
            entityData.set(DELAY, launchTick);
            entityData.set(SIGIL_DELAY, Math.max(0, sigilDelayTicks));
            entityData.set(SUMMON_TICKS, Math.max(1, summonTicks));
            entityData.set(EXTRA, 0.0f);
        }

        void initDiamondOrbit(ServerPlayer owner, int ring, double phase, float radius,
                              int duration, int hitInterval, float damage) {
            this.ownerId = owner.getUUID();
            this.ringIndex = ring;
            this.phaseAngle = phase;
            this.hitInterval = Math.max(1, hitInterval);
            this.damage = damage;
            Vec3 pos = owner.position().add(Math.cos(phase) * radius, 1.15 + ring * 0.55, Math.sin(phase) * radius);
            this.prevPos = pos;
            setPos(pos.x, pos.y, pos.z);
            setupDir(new Vec3(-Math.sin(phase), 0, Math.cos(phase)));
            entityData.set(KIND, KIND_DIAMOND);
            entityData.set(MODE, MODE_DIAMOND_ORBIT);
            entityData.set(AGE, 0);
            entityData.set(DURATION, duration);
            entityData.set(DELAY, ring);
            entityData.set(SUMMON_TICKS, 8);
            entityData.set(EXTRA, radius);
        }

        int swordKind() { return entityData.get(KIND); }
        int mode() { return entityData.get(MODE); }
        int ageTicks() { return entityData.get(AGE); }
        int durationTicks() { return Math.max(1, entityData.get(DURATION)); }
        int delayTicks() { return entityData.get(DELAY); }
        int sigilDelayTicks() { return entityData.get(SIGIL_DELAY); }
        int summonTicks() { return Math.max(1, entityData.get(SUMMON_TICKS)); }
        float extra() { return entityData.get(EXTRA); }
        Vec3 swordDir() { return new Vec3(entityData.get(DIR_X), entityData.get(DIR_Y), entityData.get(DIR_Z)); }

        @Override protected void defineSynchedData() {
            entityData.define(KIND, KIND_IRON);
            entityData.define(MODE, MODE_NORMAL_BOLT);
            entityData.define(AGE, 0);
            entityData.define(DURATION, 40);
            entityData.define(DELAY, 0);
            entityData.define(SIGIL_DELAY, 0);
            entityData.define(SUMMON_TICKS, 8);
            entityData.define(DIR_X, 0f);
            entityData.define(DIR_Y, 0f);
            entityData.define(DIR_Z, 1f);
            entityData.define(EXTRA, 0f);
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
            return NetworkHooks.getEntitySpawningPacket(this);
        }

        @Override public AABB getBoundingBoxForCulling() {
            return getBoundingBox().inflate(8.0, 8.0, 8.0);
        }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide) return;
            if (!(level() instanceof ServerLevel sl)) return;
            int age = ageTicks();
            int nextAge = age + 1;
            entityData.set(AGE, nextAge);
            Entity owner = ownerId != null ? sl.getEntity(ownerId) : null;
            if (owner == null || !owner.isAlive()) {
                if (mode() == MODE_DIAMOND_ORBIT) {
                    discard();
                    return;
                }
            }
            if (nextAge >= durationTicks()) {
                discard();
                return;
            }
            switch (mode()) {
                case MODE_NORMAL_BOLT -> tickNormal(sl, owner);
                case MODE_IRON_SLASH -> tickIronSlash(sl, owner, nextAge);
                case MODE_GOLD_PIERCE -> tickGoldPierce(sl, owner, nextAge);
                case MODE_DIAMOND_ORBIT -> tickDiamondOrbit(sl, owner, nextAge);
            }
        }

        private void hurtTarget(ServerLevel sl, Entity owner, LivingEntity target, boolean ignoreIframes, Vec3 hitPos, int vfxColorKind) {
            if (ignoreIframes) target.invulnerableTime = 0;
            target.hurt(damageSources().indirectMagic(this, owner != null ? owner : this), damage);
            if (vfxColorKind == KIND_GOLD) {
                sl.playSound(null, BlockPos.containing(hitPos), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.7f, 1.55f);
                ZapinatorVfxEntity.spawn(sl, ZapinatorVfxEntity.TYPE_MUZZLE, hitPos, 6, 0.78f);
            } else if (vfxColorKind == KIND_DIAMOND) {
                sl.playSound(null, BlockPos.containing(hitPos), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 0.55f, 1.75f);
            } else {
                sl.playSound(null, BlockPos.containing(hitPos), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.85f, 1.15f);
                ZapinatorVfxEntity.spawn(sl, ZapinatorVfxEntity.TYPE_IMPACT, hitPos, 7, 0.95f);
            }
        }

        private void tickNormal(ServerLevel sl, Entity owner) {
            Vec3 dir = swordDir();
            Vec3 next = position().add(dir.scale(speed));
            HitResult blockHit = sl.clip(new ClipContext(position(), next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner != null ? owner : this));
            Vec3 end = blockHit.getType() == HitResult.Type.MISS ? next : blockHit.getLocation();
            AABB box = new AABB(position(), end).inflate(hitRadius + 0.4);
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (cand == owner || !cand.isAlive()) continue;
                if (cand instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                if (cand.getBoundingBox().inflate(hitRadius).clip(position(), end).isPresent()) {
                    hurtTarget(sl, owner, cand, false, cand.position().add(0, cand.getBbHeight() * 0.5, 0), swordKind());
                    discard();
                    return;
                }
            }
            if (blockHit.getType() != HitResult.Type.MISS) {
                ZapinatorVfxEntity.spawn(sl, ZapinatorVfxEntity.TYPE_MUZZLE, end, 6, 0.65f);
                discard();
                return;
            }
            prevPos = position();
            setPos(next.x, next.y, next.z);
            traveled += speed;
            if (traveled >= maxRange) discard();
        }

        private void tickIronSlash(ServerLevel sl, Entity owner, int age) {
            int delay = delayTicks();
            int slashLen = summonTicks();
            if (age < delay) {
                setupDir(midPos.subtract(startPos));
                return;
            }
            float u = Mth.clamp((age - delay) / (float) slashLen, 0f, 1f);
            // Smooth quadratic Bezier arc crossing through aim point
            float omt = 1f - u;
            Vec3 next = startPos.scale(omt * omt).add(midPos.scale(2f * omt * u)).add(endPos.scale(u * u));
            Vec3 vel = next.subtract(position());
            if (vel.lengthSqr() > 1e-5) setupDir(vel);
            if (age == delay + 1) {
                sl.playSound(null, BlockPos.containing(position()), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.92f + (extra() > 0 ? 0.14f : 0f));
            }
            // Sweep blade damage cleanly across the crossing arc
            AABB box = new AABB(position(), next).inflate(1.65);
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (cand == owner || !cand.isAlive() || struck.contains(cand.getUUID())) continue;
                if (cand instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                struck.add(cand.getUUID());
                hurtTarget(sl, owner, cand, true, cand.position().add(0, cand.getBbHeight() * 0.55, 0), KIND_IRON);
                Vec3 push = vel.lengthSqr() > 1e-5 ? vel.normalize().scale(0.35) : Vec3.ZERO;
                cand.push(push.x, 0.14, push.z);
            }
            prevPos = position();
            setPos(next.x, next.y, next.z);
        }

        private void tickGoldPierce(ServerLevel sl, Entity owner, int age) {
            int launchTick = delayTicks();
            if (targetId != null) {
                Entity t = sl.getEntity(targetId);
                if (t instanceof LivingEntity le && le.isAlive()) {
                    goldTargetPos = le.position().add(0, le.getBbHeight() * 0.55, 0);
                }
            }
            if (!launched) {
                Vec3 aim = goldTargetPos.subtract(startPos);
                if (aim.lengthSqr() > 1e-5) {
                    Vec3 dir = aim.normalize();
                    setupDir(dir);
                    Vec3 frontPos = startPos.add(dir.scale(0.85));
                    setPos(frontPos.x, frontPos.y, frontPos.z);
                }
                if (age == sigilDelayTicks()) {
                    sl.playSound(null, BlockPos.containing(position()), SoundEvents.AMETHYST_BLOCK_CHIME,
                            SoundSource.PLAYERS, 0.25f, 1.85f);
                }
                if (age >= launchTick) {
                    launched = true;
                    entityData.set(EXTRA, 1.0f);
                    sl.playSound(null, BlockPos.containing(position()), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.65f, 1.78f);
                }
                return;
            }
            Vec3 dir = swordDir();
            Vec3 next = position().add(dir.scale(speed));
            AABB box = new AABB(position(), next).inflate(hitRadius + 0.45);
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (cand == owner || !cand.isAlive() || struck.contains(cand.getUUID())) continue;
                if (cand instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                if (cand.getBoundingBox().inflate(hitRadius).clip(position(), next).isPresent()
                        || cand.getUUID().equals(targetId) && cand.position().distanceToSqr(next) < 2.2) {
                    struck.add(cand.getUUID());
                    hurtTarget(sl, owner, cand, true, cand.position().add(0, cand.getBbHeight() * 0.55, 0), KIND_GOLD);
                    discard();
                    return;
                }
            }
            HitResult blockHit = sl.clip(new ClipContext(position(), next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner != null ? owner : this));
            if (blockHit.getType() != HitResult.Type.MISS) {
                ZapinatorVfxEntity.spawn(sl, ZapinatorVfxEntity.TYPE_MUZZLE, blockHit.getLocation(), 5, 0.55f);
                discard();
                return;
            }
            prevPos = position();
            setPos(next.x, next.y, next.z);
        }

        private void tickDiamondOrbit(ServerLevel sl, Entity owner, int age) {
            if (owner == null) return;
            float radius = extra();
            double omega = (ringIndex == 0 ? 0.24 : -0.19);
            double ang = phaseAngle + age * omega;
            double tilt = ringIndex == 0 ? 0.28 : -0.34;
            double ox = Math.cos(ang) * radius;
            double oz = Math.sin(ang) * radius;
            double oy = 1.25 + ringIndex * 0.40 + Math.sin(ang) * radius * tilt * 0.65;
            Vec3 next = owner.position().add(ox, oy, oz);
            Vec3 tangent = next.subtract(position());
            if (tangent.lengthSqr() > 1e-5) setupDir(tangent);
            prevPos = position();
            setPos(next.x, next.y, next.z);

            if (age % hitInterval == 0) {
                AABB box = getBoundingBox().inflate(1.35);
                for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (cand == owner || !cand.isAlive()) continue;
                    if (cand instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                    hurtTarget(sl, owner, cand, true, cand.position().add(0, cand.getBbHeight() * 0.55, 0), KIND_DIAMOND);
                }
            }
        }
    }
}
