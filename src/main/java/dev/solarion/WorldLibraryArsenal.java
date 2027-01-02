package dev.solarion;

import java.util.*;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * The 7 World Library Arsenal items:
 *  1. star_chart_grimoire  (星図の魔導書) — Closed/Open Space SpellWand
 *  2. chain_grimoire       (鎖の魔導書)   — Closed/Open Order/Chaos SpellWand
 *  3. codex_grimoire       (写本の魔導書) — Closed/Open Order Support/Echo SpellWand
 *  4. quill_rapier         (羽根ペンの細剣) — Fast fencing rapier w/ 3-stack Ink Mark & lunge
 *  5. astrolabe_staff      (天球の杖)     — Star Ring + held-charge Celestial Beam
 *  6. forbidden_bookmark   (禁書のしおり) — Save anchor & snap back
 *  7. wisdom_ink_bottle    (叡智のインク瓶) — Instant MP + 60s regen & CDR buff
 */
@Mod.EventBusSubscriber(modid = Solarion.ID)
final class WorldLibraryArsenal {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Solarion.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);

    static final RegistryObject<Item> STAR_CHART_GRIMOIRE = ITEMS.register("star_chart_grimoire", StarChartGrimoireItem::new);
    static final RegistryObject<Item> CHAIN_GRIMOIRE = ITEMS.register("chain_grimoire", ChainGrimoireItem::new);
    static final RegistryObject<Item> CODEX_GRIMOIRE = ITEMS.register("codex_grimoire", CodexGrimoireItem::new);
    static final RegistryObject<Item> QUILL_RAPIER = ITEMS.register("quill_rapier", QuillRapierItem::new);
    static final RegistryObject<Item> ASTROLABE_STAFF = ITEMS.register("astrolabe_staff", AstrolabeStaffItem::new);
    static final RegistryObject<Item> FORBIDDEN_BOOKMARK = ITEMS.register("forbidden_bookmark", ForbiddenBookmarkItem::new);
    static final RegistryObject<Item> WISDOM_INK_BOTTLE = ITEMS.register("wisdom_ink_bottle", WisdomInkBottleItem::new);

    static final RegistryObject<EntityType<ArsenalEffectEntity>> EFFECT_ENTITY = ENTITIES.register("arsenal_effect",
            () -> EntityType.Builder.<ArsenalEffectEntity>of(ArsenalEffectEntity::new, MobCategory.MISC)
                    .sized(0.6f, 0.6f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("solarion:arsenal_effect"));

    private static final Map<UUID, Long> STAFF_RING_CD = new HashMap<>();
    private static final Map<UUID, Long> STAFF_BEAM_CD = new HashMap<>();
    private static final Map<UUID, Long> RAPIER_LUNGE_CD = new HashMap<>();
    private static final Map<UUID, Long> BOOKMARK_CD = new HashMap<>();
    private static final Map<UUID, PlayerData.Affinity> LAST_AFFINITY = new HashMap<>();
    private static final Map<UUID, InkMark> INK_MARKS = new HashMap<>();
    private record InkMark(int count, long expiresTick) {}

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    // -----------------------------------------------------------------------
    // Shared Hooks (Wisdom Ink Buff & Codex Echo Affinity Memory)
    // -----------------------------------------------------------------------
    static int scaleManaRegen(ServerPlayer player, int baseGain) {
        if (!player.hasEffect(BranchRuntime.WISDOM_INK.get())) return baseGain;
        double bonus = WorldLibraryArsenalRules.DATA.wisdomInk().regenBonus();
        return Math.max(baseGain, (int) Math.round(baseGain * (1.0 + bonus)));
    }

    static int scaleCooldown(ServerPlayer player, int ticks) {
        if (ticks <= 1 || !player.hasEffect(BranchRuntime.WISDOM_INK.get())) return ticks;
        double cdr = WorldLibraryArsenalRules.DATA.wisdomInk().cooldownReduction();
        return Math.max(1, (int) Math.round(ticks * (1.0 - cdr)));
    }

    static void recordLastAffinity(ServerPlayer player, PlayerData.Affinity affinity) {
        if (affinity != null) LAST_AFFINITY.put(player.getUUID(), affinity);
    }

    private static float scaledDamage(ServerPlayer p, double base, PlayerData.Affinity affinity, ItemStack stack) {
        var data = Solarion.get(p);
        return (float) (base * AffinityScaling.power(data, affinity) * ForgeGear.power(stack));
    }

    private static double scaledRange(ServerPlayer p, double base, PlayerData.Affinity affinity, ItemStack stack) {
        var data = Solarion.get(p);
        return base * AffinityScaling.range(data, affinity) * ForgeGear.reach(stack);
    }

    private static Vec3 aimPoint(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getViewVector(1.0f).normalize().scale(range));
        HitResult hit = p.serverLevel().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    private static boolean validEnemy(Entity owner, LivingEntity cand) {
        if (cand == owner || !cand.isAlive()) return false;
        if (cand instanceof Player pl && (pl.isCreative() || pl.isSpectator())) return false;
        if (owner instanceof Player pl && cand.isAlliedTo(pl)) return false;
        return cand instanceof Enemy || !(cand instanceof Player);
    }

    private static int affinityColor(PlayerData.Affinity aff) {
        return switch (aff) {
            case NATURE -> 0x5CE87D;
            case SPACE -> 0x74ECFF;
            case ORDER -> 0xFFE084;
            case CHAOS -> 0xD67BFF;
        };
    }

    // -----------------------------------------------------------------------
    // Base Openable Grimoire (closed in inventory/idle, opens on right-click)
    // -----------------------------------------------------------------------
    abstract static class OpenableGrimoireItem extends SpellWand {
        static final String TAG_OPEN_UNTIL = "solarion_open_until";

        OpenableGrimoireItem(String profile) {
            super(new Item.Properties().stacksTo(1).setNoRepair().rarity(Rarity.EPIC), profile);
        }

        @Override public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
            return false;
        }

        @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
            return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
        }

        protected void markOpen(ServerPlayer p, int ticks) {
            long until = p.level().getGameTime() + Math.max(1, ticks);
            ItemStack main = p.getMainHandItem();
            ItemStack held = main.is(this) ? main : p.getOffhandItem();
            if (held.is(this)) held.getOrCreateTag().putLong(TAG_OPEN_UNTIL, until);
        }
    }

    // -----------------------------------------------------------------------
    // 1. Star Chart Grimoire (星図の魔導書)
    // -----------------------------------------------------------------------
    static final class StarChartGrimoireItem extends OpenableGrimoireItem {
        StarChartGrimoireItem() { super("star_chart_grimoire"); }

        @Override protected boolean execute(ServerPlayer p, SpellBook.Spell s) {
            var sl = p.serverLevel();
            var cfg = WorldLibraryArsenalRules.DATA.starChart();
            var stack = ForgeGear.wand(p);
            return switch (s.id()) {
                case "star_chart_bolt" -> {
                    Vec3 look = p.getViewVector(1.0f).normalize();
                    Vec3 pos = p.getEyePosition().add(look.scale(1.3)).add(0, -0.15, 0);
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    ArsenalEffectEntity.spawnBolt(sl, p, pos, look, (float) cfg.boltSpeed(), dmg,
                            (float) scaledRange(p, s.range(), s.affinity(), stack), 0x74ECFF, 0xB6A6FF, false);
                    WorldLibraryEntities.broadcastSigil(sl, "star_chart_cast_sigil", p.getId(), pos, p.getYRot(), p.getXRot());
                    sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.55f);
                    yield true;
                }
                case "star_constellation" -> {
                    Vec3 center = aimPoint(p, scaledRange(p, s.range(), s.affinity(), stack));
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    var e = EFFECT_ENTITY.get().create(sl);
                    if (e == null) yield false;
                    e.initConstellation(p, center, cfg.constellationDelayTicks(), s.radius(),
                            cfg.constellationMaxTargets(), dmg, (float) cfg.constellationPull(),
                            (float) cfg.constellationBonusPerLink());
                    sl.addFreshEntity(e);
                    markOpen(p, cfg.constellationDelayTicks() + 18);
                    WorldLibraryEntities.broadcastSigil(sl, "star_constellation_sigil", p.getId(), center.add(0, 0.12, 0), 0f, 0f);
                    sl.playSound(null, BlockPos.containing(center), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
                    yield true;
                }
                case "star_turret" -> {
                    Vec3 pos = p.getEyePosition().add(p.getViewVector(1.0f).normalize().scale(2.2)).add(0, 0.6, 0);
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    var e = EFFECT_ENTITY.get().create(sl);
                    if (e == null) yield false;
                    e.initTurret(p, pos, cfg.turretDurationTicks(), cfg.turretFireIntervalTicks(),
                            (float) cfg.turretRange(), dmg);
                    sl.addFreshEntity(e);
                    markOpen(p, cfg.turretDurationTicks());
                    WorldLibraryEntities.broadcastSigil(sl, "star_turret_sigil", p.getId(), p.position().add(0, 0.12, 0), 0f, 0f);
                    sl.playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9f, 1.45f);
                    yield true;
                }
                case "star_blink" -> {
                    Vec3 origin = p.position();
                    Vec3 dest = aimPoint(p, scaledRange(p, cfg.blinkDistance(), s.affinity(), stack));
                    Vec3 safe = dest.lerp(origin, 0.18);
                    p.teleportTo(sl, safe.x, Math.max(sl.getMinBuildHeight() + 1, safe.y), safe.z, p.getYRot(), p.getXRot());
                    p.fallDistance = 0f;
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    var e = EFFECT_ENTITY.get().create(sl);
                    if (e != null) {
                        e.initAfterimage(p, origin.add(0, 1.0, 0), cfg.afterimageDelayTicks(),
                                (float) cfg.afterimageRadius(), dmg);
                        sl.addFreshEntity(e);
                    }
                    markOpen(p, cfg.afterimageDelayTicks() + 14);
                    WorldLibraryEntities.broadcastSigil(sl, "star_blink_sigil", p.getId(), origin.add(0, 0.12, 0), 0f, 0f);
                    WorldLibraryEntities.broadcastSigil(sl, "star_blink_sigil", p.getId(), safe.add(0, 0.12, 0), 0f, 0f);
                    sl.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85f, 1.4f);
                    yield true;
                }
                default -> false;
            };
        }
    }

    // -----------------------------------------------------------------------
    // 2. Chain Grimoire (鎖の魔導書)
    // -----------------------------------------------------------------------
    static final class ChainGrimoireItem extends OpenableGrimoireItem {
        ChainGrimoireItem() { super("chain_grimoire"); }

        @Override protected boolean execute(ServerPlayer p, SpellBook.Spell s) {
            var sl = p.serverLevel();
            var cfg = WorldLibraryArsenalRules.DATA.chain();
            var stack = ForgeGear.wand(p);
            return switch (s.id()) {
                case "chain_lash" -> {
                    Vec3 look = p.getViewVector(1.0f).normalize();
                    Vec3 pos = p.getEyePosition().add(look.scale(1.3)).add(0, -0.15, 0);
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    ArsenalEffectEntity.spawnBolt(sl, p, pos, look, (float) cfg.lashSpeed(), dmg,
                            (float) scaledRange(p, s.range(), s.affinity(), stack), 0xD8E2F0, 0xC68AFF, false);
                    WorldLibraryEntities.broadcastSigil(sl, "chain_cast_sigil", p.getId(), pos, p.getYRot(), p.getXRot());
                    sl.playSound(null, p.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.9f, 1.3f);
                    yield true;
                }
                case "chain_bind" -> {
                    Vec3 center = aimPoint(p, scaledRange(p, s.range(), s.affinity(), stack));
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    var e = EFFECT_ENTITY.get().create(sl);
                    if (e == null) yield false;
                    e.initChainBind(p, center, cfg.bindDurationTicks(), (float) cfg.bindRadius(),
                            cfg.bindMaxTargets(), dmg, (float) cfg.bindPullStrength());
                    sl.addFreshEntity(e);
                    markOpen(p, cfg.bindDurationTicks());
                    WorldLibraryEntities.broadcastSigil(sl, "chain_bind_sigil", p.getId(), center.add(0, 0.12, 0), 0f, 0f);
                    sl.playSound(null, BlockPos.containing(center), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0f, 0.85f);
                    yield true;
                }
                case "chain_page_press" -> {
                    Vec3 center = aimPoint(p, scaledRange(p, s.range(), s.affinity(), stack));
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    var e = EFFECT_ENTITY.get().create(sl);
                    if (e == null) yield false;
                    e.initPagePress(p, center, cfg.pressWindupTicks(), (float) cfg.pressRadius(),
                            dmg, (float) cfg.pressKnockback());
                    sl.addFreshEntity(e);
                    markOpen(p, cfg.pressWindupTicks() + 18);
                    WorldLibraryEntities.broadcastSigil(sl, "chain_press_sigil", p.getId(), center.add(0, 0.14, 0), 0f, 0f);
                    sl.playSound(null, BlockPos.containing(center), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.85f, 0.72f);
                    yield true;
                }
                case "chain_sweep" -> {
                    Vec3 center = p.position().add(0, 1.0, 0);
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    var e = EFFECT_ENTITY.get().create(sl);
                    if (e != null) {
                        e.initChainSweep(p, center, 14, (float) cfg.sweepRadius(), dmg, (float) cfg.sweepKnockback());
                        sl.addFreshEntity(e);
                    }
                    markOpen(p, 20);
                    WorldLibraryEntities.broadcastSigil(sl, "chain_bind_sigil", p.getId(), p.position().add(0, 0.12, 0), 0f, 0f);
                    sl.playSound(null, p.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.1f, 0.8f);
                    yield true;
                }
                default -> false;
            };
        }
    }

    // -----------------------------------------------------------------------
    // 3. Codex Grimoire (写本の魔導書)
    // -----------------------------------------------------------------------
    static final class CodexGrimoireItem extends OpenableGrimoireItem {
        CodexGrimoireItem() { super("codex_grimoire"); }

        @Override protected boolean execute(ServerPlayer p, SpellBook.Spell s) {
            var sl = p.serverLevel();
            var cfg = WorldLibraryArsenalRules.DATA.codex();
            var stack = ForgeGear.wand(p);
            return switch (s.id()) {
                case "codex_quill_bolt" -> {
                    Vec3 look = p.getViewVector(1.0f).normalize();
                    Vec3 pos = p.getEyePosition().add(look.scale(1.3)).add(0, -0.15, 0);
                    float dmg = scaledDamage(p, s.damage(), s.affinity(), stack);
                    ArsenalEffectEntity.spawnBolt(sl, p, pos, look, (float) cfg.boltSpeed(), dmg,
                            (float) scaledRange(p, s.range(), s.affinity(), stack), 0x76F0DE, 0xFFE084, false);
                    WorldLibraryEntities.broadcastSigil(sl, "codex_cast_sigil", p.getId(), pos, p.getYRot(), p.getXRot());
                    sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65f, 1.75f);
                    yield true;
                }
                case "codex_mana_circle" -> {
                    Vec3 pos = p.position().add(0, 0.12, 0);
                    var e = EFFECT_ENTITY.get().create(sl);
                    if (e == null) yield false;
                    e.initManaCircle(p, pos, cfg.manaCircleDurationTicks(), (float) cfg.manaCircleRadius(),
                            cfg.manaCircleIntervalTicks(), cfg.manaCircleGain());
                    sl.addFreshEntity(e);
                    markOpen(p, cfg.manaCircleDurationTicks());
                    WorldLibraryEntities.broadcastSigil(sl, "codex_regen_sigil", p.getId(), pos, 0f, 0f);
                    sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.85f, 1.55f);
                    yield true;
                }
                case "codex_echo" -> {
                    PlayerData.Affinity last = LAST_AFFINITY.getOrDefault(p.getUUID(), PlayerData.Affinity.ORDER);
                    int primaryCol = affinityColor(last);
                    float bonus = (last == s.affinity()) ? 1.0f : (float) (1.0 + cfg.echoResonanceBonus());
                    float dmg = scaledDamage(p, s.damage() * bonus, last, stack);
                    Vec3 look = p.getViewVector(1.0f).normalize();
                    Vec3 right = look.cross(new Vec3(0, 1, 0));
                    right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
                    Vec3 eye = p.getEyePosition();
                    for (int i = 0; i < cfg.echoCount(); i++) {
                        double off = (i - (cfg.echoCount() - 1) * 0.5) * 0.65;
                        Vec3 spawn = eye.add(look.scale(1.5)).add(right.scale(off)).add(0, 0.15 + Math.abs(off) * 0.1, 0);
                        Vec3 dir = look.add(right.scale(-off * 0.04)).normalize();
                        ArsenalEffectEntity.spawnBolt(sl, p, spawn, dir, (float) cfg.echoSpeed(), dmg,
                                (float) scaledRange(p, s.range(), last, stack), primaryCol, 0xFFE084, true);
                    }
                    markOpen(p, 20);
                    WorldLibraryEntities.broadcastSigil(sl, "codex_cast_sigil", p.getId(),
                            eye.add(look.scale(1.5)), p.getYRot(), p.getXRot());
                    sl.playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9f, 1.65f);
                    yield true;
                }
                case "codex_cleanse_ward" -> {
                    if (!SpellCasting.begin(p, s)) yield false;
                    double r = cfg.cleanseRadius();
                    for (LivingEntity ally : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r))) {
                        if (ally == p || ally instanceof Player || ally.isAlliedTo(p)) {
                            List<MobEffect> toRemove = new ArrayList<>();
                            for (MobEffectInstance inst : ally.getActiveEffects()) {
                                if (inst.getEffect().getCategory() == MobEffectCategory.HARMFUL)
                                    toRemove.add(inst.getEffect());
                            }
                            toRemove.forEach(ally::removeEffect);
                        }
                    }
                    markOpen(p, 28);
                    WorldLibraryEntities.broadcastSigil(sl, "codex_ward_sigil", p.getId(), p.position().add(0, 0.15, 0), 0f, 0f);
                    sl.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.35f);
                    sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.PLAYERS, 0.8f, 1.7f);
                    yield true;
                }
                default -> false;
            };
        }
    }

    // -----------------------------------------------------------------------
    // 4. Quill Rapier (羽根ペンの細剣) — Fast fencing + 3-stack Ink Mark burst
    // -----------------------------------------------------------------------
    static final class QuillRapierItem extends SwordItem {
        QuillRapierItem() {
            super(Tiers.IRON,
                    (int) Math.round(WorldLibraryArsenalRules.DATA.quillRapier().attackDamage() - 3.0),
                    (float) WorldLibraryArsenalRules.DATA.quillRapier().attackSpeed(),
                    new Item.Properties().stacksTo(1).setNoRepair().rarity(Rarity.EPIC));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("ability_info.solarion.hint.quill_rapier").withStyle(ChatFormatting.AQUA));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide || !(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            if (Form.active(p)) return InteractionResultHolder.fail(stack);
            var cfg = WorldLibraryArsenalRules.DATA.quillRapier();
            var magic = MagicState.get(p);
            var data = Solarion.get(p);
            long now = p.level().getGameTime();
            var price = AbilityNumbers.price(data, MagicState.credit(p), stack, PlayerData.Affinity.ORDER, cfg.lungeMana());
            if (!magic.guided() || now < RAPIER_LUNGE_CD.getOrDefault(p.getUUID(), 0L) || magic.mana() < price.cost()) {
                p.displayClientMessage(Component.translatable("message.solarion." + (!magic.guided() ? "guide" : magic.mana() < price.cost() ? "mana" : "cooldown")), true);
                return InteractionResultHolder.fail(stack);
            }
            price.apply(p);
            magic.spendForm(price.cost()).commit(p);
            RAPIER_LUNGE_CD.put(p.getUUID(), DebugItems.unlimited(p) ? 0L : now + scaleCooldown(p, cfg.lungeCooldownTicks()));

            ServerLevel sl = p.serverLevel();
            Vec3 start = p.getEyePosition();
            Vec3 look = p.getViewVector(1.0f).normalize();
            Vec3 end = aimPoint(p, cfg.lungeDistance()).lerp(start, 0.15);
            Vec3 vel = end.subtract(start);
            p.setDeltaMovement(look.scale(1.65).add(0, 0.14, 0));
            p.hurtMarked = true;

            float dmg = scaledDamage(p, cfg.lungeDamage(), PlayerData.Affinity.ORDER, stack);
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(1.25))) {
                if (!validEnemy(p, cand)) continue;
                cand.hurt(p.damageSources().playerAttack(p), dmg);
                applyInkMark(sl, p, cand, stack);
            }
            ArsenalEffectEntity.spawnBeam(sl, p, start.add(0, -0.2, 0), end, 10, 0.35f, 0x76F0DE, 0x529BFF);
            sl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 1.55f);
            return InteractionResultHolder.consume(stack);
        }
    }

    @SubscribeEvent
    public static void onRapierHit(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        ItemStack held = p.getMainHandItem();
        if (!held.is(QUILL_RAPIER.get())) return;
        if (!(p.level() instanceof ServerLevel sl)) return;
        applyInkMark(sl, p, event.getEntity(), held);
    }

    private static void applyInkMark(ServerLevel sl, ServerPlayer owner, LivingEntity target, ItemStack stack) {
        var cfg = WorldLibraryArsenalRules.DATA.quillRapier();
        long now = sl.getGameTime();
        InkMark prev = INK_MARKS.get(target.getUUID());
        int next = (prev != null && now < prev.expiresTick) ? prev.count + 1 : 1;
        if (next >= cfg.markThreshold()) {
            INK_MARKS.remove(target.getUUID());
            float burst = scaledDamage(owner, cfg.markBurstDamage(), PlayerData.Affinity.ORDER, stack);
            target.invulnerableTime = 0;
            target.hurt(sl.damageSources().indirectMagic(owner, owner), burst);
            Vec3 pos = target.position().add(0, target.getBbHeight() * 0.55, 0);
            WorldLibraryEntities.broadcastSigil(sl, "quill_ink_burst_sigil", owner.getId(), pos, owner.getYRot(), owner.getXRot());
            ArsenalEffectEntity.spawnBurst(sl, pos, 12, 1.85f, 0x76F0DE, 0xFFE084);
            sl.playSound(null, BlockPos.containing(pos), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.95f, 1.55f);
        } else {
            INK_MARKS.put(target.getUUID(), new InkMark(next, now + cfg.markDurationTicks()));
            sl.playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45f, 1.35f + next * 0.25f);
        }
    }

    // -----------------------------------------------------------------------
    // 5. Astrolabe Staff (天球の杖) — Star Ring + Charged Celestial Beam
    // -----------------------------------------------------------------------
    static void swingAstrolabeStaff(ServerPlayer p) {
        if (p == null || !p.isAlive() || p.isSpectator() || Form.active(p)) return;
        ItemStack stack = p.getMainHandItem();
        if (!stack.is(ASTROLABE_STAFF.get())) return;
        var cfg = WorldLibraryArsenalRules.DATA.astrolabeStaff();
        long now = p.level().getGameTime();
        if (now < STAFF_RING_CD.getOrDefault(p.getUUID(), 0L)) return;
        STAFF_RING_CD.put(p.getUUID(), DebugItems.unlimited(p) ? 0L : now + scaleCooldown(p, cfg.ringCooldownTicks()));

        ServerLevel sl = p.serverLevel();
        Vec3 start = p.getEyePosition();
        double range = scaledRange(p, cfg.ringRange(), PlayerData.Affinity.SPACE, stack);
        Vec3 end = start.add(p.getViewVector(1.0f).normalize().scale(range));
        LivingEntity best = null;
        double bestDistSq = range * range;
        for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(1.2))) {
            if (!validEnemy(p, cand)) continue;
            var hit = cand.getBoundingBox().inflate(0.85).clip(start, end);
            if (hit.isEmpty()) continue;
            double dSq = start.distanceToSqr(hit.get());
            if (dSq < bestDistSq) { bestDistSq = dSq; best = cand; }
        }
        float dmg = scaledDamage(p, cfg.ringDamage(), PlayerData.Affinity.SPACE, stack);
        float snapDmg = scaledDamage(p, cfg.ringSnapDamage(), PlayerData.Affinity.SPACE, stack);
        if (best != null) {
            best.hurt(sl.damageSources().indirectMagic(p, p), dmg);
            var e = EFFECT_ENTITY.get().create(sl);
            if (e != null) {
                e.initStarRing(p, best.getUUID(), best.position().add(0, best.getBbHeight() * 0.55, 0),
                        cfg.ringDurationTicks(), snapDmg);
                sl.addFreshEntity(e);
            }
            sl.playSound(null, best.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 1.4f);
        } else {
            Vec3 fallback = aimPoint(p, range);
            ArsenalEffectEntity.spawnBurst(sl, fallback, 10, 1.2f, 0x74ECFF, 0xB6A6FF);
        }
    }

    static final class AstrolabeStaffItem extends Item {
        AstrolabeStaffItem() {
            super(new Item.Properties().stacksTo(1).setNoRepair().rarity(Rarity.EPIC));
        }

        @Override public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) { return false; }
        @Override public int getUseDuration(ItemStack stack) { return 72000; }
        @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("ability_info.solarion.hint.astrolabe_staff").withStyle(ChatFormatting.AQUA));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (Form.active(player)) return InteractionResultHolder.pass(stack);
            if (!level.isClientSide && player instanceof ServerPlayer p) {
                Vec3 pos = p.getEyePosition().add(p.getViewVector(1.0f).normalize().scale(1.6));
                WorldLibraryEntities.broadcastSigil(p.serverLevel(), "astrolabe_charge_sigil", p.getId(), pos, p.getYRot(), p.getXRot());
            }
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
            if (level.isClientSide || !(user instanceof ServerPlayer p)) return;
            var cfg = WorldLibraryArsenalRules.DATA.astrolabeStaff();
            int used = getUseDuration(stack) - timeLeft;
            if (used < cfg.beamMinChargeTicks()) return;
            var magic = MagicState.get(p);
            var data = Solarion.get(p);
            long now = p.level().getGameTime();
            var price = AbilityNumbers.price(data, MagicState.credit(p), stack, PlayerData.Affinity.SPACE, cfg.beamMana());
            if (!magic.guided() || now < STAFF_BEAM_CD.getOrDefault(p.getUUID(), 0L) || magic.mana() < price.cost()) {
                p.displayClientMessage(Component.translatable("message.solarion." + (!magic.guided() ? "guide" : magic.mana() < price.cost() ? "mana" : "cooldown")), true);
                return;
            }
            price.apply(p);
            magic.spendForm(price.cost()).commit(p);
            STAFF_BEAM_CD.put(p.getUUID(), DebugItems.unlimited(p) ? 0L : now + scaleCooldown(p, cfg.beamCooldownTicks()));

            float charge = Mth.clamp(used / (float) cfg.beamFullChargeTicks(), 0.65f, 1.35f);
            double range = scaledRange(p, cfg.beamRange(), PlayerData.Affinity.SPACE, stack);
            float dmg = scaledDamage(p, cfg.beamDamage() * charge, PlayerData.Affinity.SPACE, stack);
            ServerLevel sl = p.serverLevel();
            Vec3 eye = p.getEyePosition();
            Vec3 look = p.getViewVector(1.0f).normalize();
            Vec3 start = eye.add(look.scale(1.1)).add(0, -0.15, 0);
            Vec3 end = eye.add(look.scale(range));
            AABB box = new AABB(start, end).inflate(cfg.beamWidth() + 0.6);
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!validEnemy(p, cand)) continue;
                if (cand.getBoundingBox().inflate(cfg.beamWidth()).clip(start, end).isPresent()) {
                    cand.hurt(sl.damageSources().indirectMagic(p, p), dmg);
                }
            }
            ArsenalEffectEntity.spawnBeam(sl, p, start, end, 14, (float) cfg.beamWidth() * 0.65f, 0x74ECFF, 0xFFE084);
            WorldLibraryEntities.broadcastSigil(sl, "astrolabe_charge_sigil", p.getId(), start, p.getYRot(), p.getXRot());
            sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.6f);
            sl.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.55f, 1.75f);
        }
    }

    // -----------------------------------------------------------------------
    // 6. Forbidden Bookmark (禁書のしおり) — Save Anchor & Snap Back
    // -----------------------------------------------------------------------
    static final class ForbiddenBookmarkItem extends Item {
        ForbiddenBookmarkItem() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.forbidden_bookmark.hint").withStyle(ChatFormatting.AQUA));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide || !(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            CompoundTag tag = stack.getOrCreateTag();
            if (p.isShiftKeyDown()) {
                tag.putString("dim", level.dimension().location().toString());
                tag.putDouble("bx", p.getX());
                tag.putDouble("by", p.getY());
                tag.putDouble("bz", p.getZ());
                tag.putBoolean("saved", true);
                WorldLibraryEntities.broadcastSigil(p.serverLevel(), "bookmark_anchor_sigil", p.getId(), p.position().add(0, 0.12, 0), 0f, 0f);
                p.displayClientMessage(Component.translatable("message.solarion.bookmark_saved"), true);
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.15f);
                return InteractionResultHolder.success(stack);
            }
            if (!tag.getBoolean("saved")) {
                p.displayClientMessage(Component.translatable("message.solarion.bookmark_empty"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (!level.dimension().location().toString().equals(tag.getString("dim"))) {
                p.displayClientMessage(Component.translatable("message.solarion.bookmark_dim"), true);
                return InteractionResultHolder.fail(stack);
            }
            var cfg = WorldLibraryArsenalRules.DATA.bookmark();
            Vec3 dest = new Vec3(tag.getDouble("bx"), tag.getDouble("by"), tag.getDouble("bz"));
            if (dest.distanceToSqr(p.position()) > cfg.maxRange() * cfg.maxRange()) {
                p.displayClientMessage(Component.translatable("message.solarion.bookmark_far", (int) cfg.maxRange()), true);
                return InteractionResultHolder.fail(stack);
            }
            var magic = MagicState.get(p);
            long now = level.getGameTime();
            if (now < BOOKMARK_CD.getOrDefault(p.getUUID(), 0L) || magic.mana() < cfg.mana()) {
                p.displayClientMessage(Component.translatable("message.solarion." + (magic.mana() < cfg.mana() ? "mana" : "cooldown")), true);
                return InteractionResultHolder.fail(stack);
            }
            magic.spendForm(cfg.mana()).commit(p);
            BOOKMARK_CD.put(p.getUUID(), DebugItems.unlimited(p) ? 0L : now + scaleCooldown(p, cfg.cooldownTicks()));
            ServerLevel sl = p.serverLevel();
            WorldLibraryEntities.broadcastSigil(sl, "bookmark_anchor_sigil", p.getId(), p.position().add(0, 0.12, 0), 0f, 0f);
            p.teleportTo(sl, dest.x, dest.y, dest.z, p.getYRot(), p.getXRot());
            p.fallDistance = 0f;
            if (cfg.buffTicks() > 0) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, cfg.buffTicks(), 1, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, cfg.buffTicks(), 0, false, true));
            }
            WorldLibraryEntities.broadcastSigil(sl, "bookmark_anchor_sigil", p.getId(), dest.add(0, 0.12, 0), 0f, 0f);
            p.displayClientMessage(Component.translatable("message.solarion.bookmark_return"), true);
            sl.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.5f);
            return InteractionResultHolder.success(stack);
        }
    }

    // -----------------------------------------------------------------------
    // 7. Wisdom Ink Bottle (叡智のインク瓶) — Instant MP + Regen & CDR Buff
    // -----------------------------------------------------------------------
    static final class WisdomInkBottleItem extends Item {
        WisdomInkBottleItem() {
            super(new Item.Properties().stacksTo(WorldLibraryArsenalRules.DATA.wisdomInk().maxStack()).rarity(Rarity.RARE));
        }

        @Override public int getUseDuration(ItemStack stack) { return 24; }
        @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.wisdom_ink.hint").withStyle(ChatFormatting.AQUA));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!level.isClientSide && user instanceof ServerPlayer p) {
                var cfg = WorldLibraryArsenalRules.DATA.wisdomInk();
                p.addEffect(new MobEffectInstance(BranchRuntime.WISDOM_INK.get(), cfg.durationTicks(), 0, false, true, true));
                if (cfg.instantMana() > 0) {
                    var magic = MagicState.get(p);
                    magic.recharge(cfg.instantMana(), MagicState.capacity(p)).commit(p);
                }
                level.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.45f);
                if (!p.getAbilities().instabuild) {
                    stack.shrink(1);
                    ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                    if (stack.isEmpty()) return bottle;
                    if (!p.getInventory().add(bottle)) p.drop(bottle, false);
                }
            }
            return stack;
        }
    }

    // -----------------------------------------------------------------------
    // Unified Data-Synced Arsenal Effect & VFX Entity
    // -----------------------------------------------------------------------
    static final class ArsenalEffectEntity extends Entity {
        static final int KIND_BOLT = 1;
        static final int KIND_CONSTELLATION = 2;
        static final int KIND_TURRET = 3;
        static final int KIND_AFTERIMAGE = 4;
        static final int KIND_CHAIN_BIND = 5;
        static final int KIND_PAGE_PRESS = 6;
        static final int KIND_CHAIN_SWEEP = 7;
        static final int KIND_MANA_CIRCLE = 8;
        static final int KIND_STAR_RING = 9;
        static final int KIND_BEAM = 10;
        static final int KIND_BURST = 11;

        private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> COL_A = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> COL_B = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> EX = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> EY = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> EZ = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Integer> FLAG = SynchedEntityData.defineId(ArsenalEffectEntity.class, EntityDataSerializers.INT);

        private UUID ownerId;
        private UUID targetId;
        private float damage;
        private float extraDmg;
        private float pull;
        private float speed;
        private float maxRange;
        private float traveled;
        private int interval;
        private int maxTargets;
        private int delayTicks;
        private boolean triggered;
        private boolean piercing;
        private Vec3 dir = new Vec3(0, 0, 1);
        private final List<UUID> linkedIds = new ArrayList<>();
        private final Set<UUID> struck = new HashSet<>();

        ArsenalEffectEntity(EntityType<?> type, Level level) {
            super(type, level);
            this.noPhysics = true;
        }

        static void spawnBolt(ServerLevel sl, ServerPlayer owner, Vec3 pos, Vec3 dir, float speed,
                              float dmg, float range, int colA, int colB, boolean pierce) {
            var e = EFFECT_ENTITY.get().create(sl);
            if (e == null) return;
            e.ownerId = owner.getUUID();
            e.dir = dir.normalize();
            e.speed = speed;
            e.damage = dmg;
            e.maxRange = range;
            e.piercing = pierce;
            e.setPos(pos.x, pos.y, pos.z);
            e.entityData.set(KIND, KIND_BOLT);
            e.entityData.set(DURATION, 40);
            e.entityData.set(COL_A, colA);
            e.entityData.set(COL_B, colB);
            e.entityData.set(RADIUS, 0.48f);
            e.entityData.set(EX, (float) e.dir.x);
            e.entityData.set(EY, (float) e.dir.y);
            e.entityData.set(EZ, (float) e.dir.z);
            sl.addFreshEntity(e);
        }

        static void spawnBeam(ServerLevel sl, Entity owner, Vec3 start, Vec3 end, int dur, float width, int colA, int colB) {
            var e = EFFECT_ENTITY.get().create(sl);
            if (e == null) return;
            e.ownerId = owner != null ? owner.getUUID() : null;
            e.setPos(start.x, start.y, start.z);
            e.entityData.set(KIND, KIND_BEAM);
            e.entityData.set(DURATION, dur);
            e.entityData.set(RADIUS, width);
            e.entityData.set(COL_A, colA);
            e.entityData.set(COL_B, colB);
            e.entityData.set(EX, (float) end.x);
            e.entityData.set(EY, (float) end.y);
            e.entityData.set(EZ, (float) end.z);
            sl.addFreshEntity(e);
        }

        static void spawnBurst(ServerLevel sl, Vec3 pos, int dur, float radius, int colA, int colB) {
            var e = EFFECT_ENTITY.get().create(sl);
            if (e == null) return;
            e.setPos(pos.x, pos.y, pos.z);
            e.entityData.set(KIND, KIND_BURST);
            e.entityData.set(DURATION, dur);
            e.entityData.set(RADIUS, radius);
            e.entityData.set(COL_A, colA);
            e.entityData.set(COL_B, colB);
            sl.addFreshEntity(e);
        }

        void initConstellation(ServerPlayer owner, Vec3 center, int delay, double radius, int maxTargets,
                               float dmg, float pull, float bonusPerLink) {
            this.ownerId = owner.getUUID();
            this.delayTicks = delay;
            this.maxTargets = maxTargets;
            this.damage = dmg;
            this.pull = pull;
            this.extraDmg = bonusPerLink;
            setPos(center.x, center.y, center.z);
            entityData.set(KIND, KIND_CONSTELLATION);
            entityData.set(DURATION, delay + 14);
            entityData.set(RADIUS, (float) radius);
            entityData.set(COL_A, 0x74ECFF);
            entityData.set(COL_B, 0xFFE084);
            entityData.set(FLAG, delay);
            for (LivingEntity cand : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius))) {
                if (validEnemy(owner, cand) && linkedIds.size() < maxTargets) linkedIds.add(cand.getUUID());
            }
        }

        void initTurret(ServerPlayer owner, Vec3 pos, int dur, int interval, float range, float dmg) {
            this.ownerId = owner.getUUID();
            this.interval = interval;
            this.maxRange = range;
            this.damage = dmg;
            setPos(pos.x, pos.y, pos.z);
            entityData.set(KIND, KIND_TURRET);
            entityData.set(DURATION, dur);
            entityData.set(RADIUS, 0.9f);
            entityData.set(COL_A, 0xFFE084);
            entityData.set(COL_B, 0x74ECFF);
        }

        void initAfterimage(ServerPlayer owner, Vec3 pos, int delay, float radius, float dmg) {
            this.ownerId = owner.getUUID();
            this.delayTicks = delay;
            this.damage = dmg;
            setPos(pos.x, pos.y, pos.z);
            entityData.set(KIND, KIND_AFTERIMAGE);
            entityData.set(DURATION, delay + 12);
            entityData.set(RADIUS, radius);
            entityData.set(COL_A, 0x9BEBFF);
            entityData.set(COL_B, 0xC4B0FF);
            entityData.set(FLAG, delay);
        }

        void initChainBind(ServerPlayer owner, Vec3 center, int dur, float radius, int maxTargets, float dmg, float pull) {
            this.ownerId = owner.getUUID();
            this.damage = dmg;
            this.pull = pull;
            this.maxTargets = maxTargets;
            setPos(center.x, center.y, center.z);
            entityData.set(KIND, KIND_CHAIN_BIND);
            entityData.set(DURATION, dur);
            entityData.set(RADIUS, radius);
            entityData.set(COL_A, 0xD8E2F0);
            entityData.set(COL_B, 0xC68AFF);
            for (LivingEntity cand : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius))) {
                if (validEnemy(owner, cand) && linkedIds.size() < maxTargets) {
                    linkedIds.add(cand.getUUID());
                    cand.hurt(owner.serverLevel().damageSources().indirectMagic(this, owner), dmg);
                    cand.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dur, 1, false, true));
                }
            }
        }

        void initPagePress(ServerPlayer owner, Vec3 center, int windup, float radius, float dmg, float kb) {
            this.ownerId = owner.getUUID();
            this.delayTicks = windup;
            this.damage = dmg;
            this.pull = kb;
            setPos(center.x, center.y, center.z);
            entityData.set(KIND, KIND_PAGE_PRESS);
            entityData.set(DURATION, windup + 16);
            entityData.set(RADIUS, radius);
            entityData.set(COL_A, 0xFFD478);
            entityData.set(COL_B, 0xA44DE0);
            entityData.set(FLAG, windup);
        }

        void initChainSweep(ServerPlayer owner, Vec3 center, int dur, float radius, float dmg, float kb) {
            this.ownerId = owner.getUUID();
            this.damage = dmg;
            this.pull = kb;
            setPos(center.x, center.y, center.z);
            entityData.set(KIND, KIND_CHAIN_SWEEP);
            entityData.set(DURATION, dur);
            entityData.set(RADIUS, radius);
            entityData.set(COL_A, 0xD8E2F0);
            entityData.set(COL_B, 0xFFD478);
            for (LivingEntity cand : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius))) {
                if (!validEnemy(owner, cand)) continue;
                cand.hurt(owner.serverLevel().damageSources().indirectMagic(this, owner), dmg);
                Vec3 push = cand.position().subtract(center).normalize().scale(kb);
                cand.push(push.x, 0.35, push.z);
            }
        }

        void initManaCircle(ServerPlayer owner, Vec3 pos, int dur, float radius, int interval, int gain) {
            this.ownerId = owner.getUUID();
            this.interval = interval;
            this.maxTargets = gain;
            setPos(pos.x, pos.y, pos.z);
            entityData.set(KIND, KIND_MANA_CIRCLE);
            entityData.set(DURATION, dur);
            entityData.set(RADIUS, radius);
            entityData.set(COL_A, 0x76F0DE);
            entityData.set(COL_B, 0xFFE8A0);
        }

        void initStarRing(ServerPlayer owner, UUID targetId, Vec3 pos, int dur, float snapDmg) {
            this.ownerId = owner.getUUID();
            this.targetId = targetId;
            this.damage = snapDmg;
            setPos(pos.x, pos.y, pos.z);
            entityData.set(KIND, KIND_STAR_RING);
            entityData.set(DURATION, dur);
            entityData.set(RADIUS, 1.3f);
            entityData.set(COL_A, 0x74ECFF);
            entityData.set(COL_B, 0xFFE084);
        }

        int kind() { return entityData.get(KIND); }
        int ageTicks() { return entityData.get(AGE); }
        int durationTicks() { return Math.max(1, entityData.get(DURATION)); }
        int colA() { return entityData.get(COL_A); }
        int colB() { return entityData.get(COL_B); }
        float radius() { return entityData.get(RADIUS); }
        Vec3 extraVec() { return new Vec3(entityData.get(EX), entityData.get(EY), entityData.get(EZ)); }
        int flag() { return entityData.get(FLAG); }

        @Override protected void defineSynchedData() {
            entityData.define(KIND, KIND_BURST);
            entityData.define(AGE, 0);
            entityData.define(DURATION, 20);
            entityData.define(COL_A, 0x74ECFF);
            entityData.define(COL_B, 0xFFE084);
            entityData.define(RADIUS, 1.0f);
            entityData.define(EX, 0f);
            entityData.define(EY, 0f);
            entityData.define(EZ, 0f);
            entityData.define(FLAG, 0);
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
        @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(24.0); }

        @Override public void tick() {
            super.tick();
            if (level().isClientSide || !(level() instanceof ServerLevel sl)) return;
            int age = ageTicks() + 1;
            entityData.set(AGE, age);
            Entity owner = ownerId != null ? sl.getEntity(ownerId) : null;
            if (age >= durationTicks()) { discard(); return; }

            switch (kind()) {
                case KIND_BOLT -> tickBolt(sl, owner);
                case KIND_CONSTELLATION -> tickConstellation(sl, owner, age);
                case KIND_TURRET -> tickTurret(sl, owner, age);
                case KIND_AFTERIMAGE -> tickAfterimage(sl, owner, age);
                case KIND_CHAIN_BIND -> tickChainBind(sl);
                case KIND_PAGE_PRESS -> tickPagePress(sl, owner, age);
                case KIND_MANA_CIRCLE -> tickManaCircle(sl, age);
                case KIND_STAR_RING -> tickStarRing(sl, owner, age);
            }
        }

        private void tickBolt(ServerLevel sl, Entity owner) {
            Vec3 next = position().add(dir.scale(speed));
            HitResult hit = sl.clip(new ClipContext(position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner != null ? owner : this));
            Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, new AABB(position(), end).inflate(0.8))) {
                if (!validEnemy(owner, cand) || struck.contains(cand.getUUID())) continue;
                if (cand.getBoundingBox().inflate(0.55).clip(position(), end).isPresent()) {
                    struck.add(cand.getUUID());
                    if (piercing) cand.invulnerableTime = 0;
                    cand.hurt(sl.damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                    spawnBurst(sl, cand.position().add(0, cand.getBbHeight() * 0.55, 0), 8, 0.9f, colA(), colB());
                    if (!piercing) { discard(); return; }
                }
            }
            if (hit.getType() != HitResult.Type.MISS) {
                spawnBurst(sl, end, 6, 0.65f, colA(), colB());
                discard();
                return;
            }
            setPos(next.x, next.y, next.z);
            traveled += speed;
            if (traveled >= maxRange) discard();
        }

        private void tickConstellation(ServerLevel sl, Entity owner, int age) {
            Vec3 c = position();
            if (age < delayTicks) {
                for (UUID id : linkedIds) {
                    if (sl.getEntity(id) instanceof LivingEntity le && le.isAlive()) {
                        Vec3 pullVec = c.subtract(le.position()).normalize().scale(pull * 0.25);
                        le.push(pullVec.x, 0.04, pullVec.z);
                    }
                }
            } else if (!triggered) {
                triggered = true;
                float mult = 1.0f + linkedIds.size() * extraDmg;
                for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius()))) {
                    if (!validEnemy(owner, cand)) continue;
                    cand.hurt(sl.damageSources().indirectMagic(this, owner != null ? owner : this), damage * mult);
                }
                spawnBurst(sl, c.add(0, 0.8, 0), 14, radius() * 0.72f, colA(), colB());
                sl.playSound(null, BlockPos.containing(c), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.1f, 0.9f);
            }
        }

        private void tickTurret(ServerLevel sl, Entity owner, int age) {
            if (owner != null) {
                double ang = age * 0.06;
                Vec3 want = owner.position().add(Math.cos(ang) * 2.2, 2.35 + Math.sin(age * 0.1) * 0.22, Math.sin(ang) * 2.2);
                setPos(position().lerp(want, 0.22));
            }
            if (age % Math.max(2, interval) != 0) return;
            LivingEntity best = null;
            double bestD = maxRange * maxRange;
            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(maxRange))) {
                if (!validEnemy(owner, cand)) continue;
                double d = cand.distanceToSqr(this);
                if (d < bestD) { bestD = d; best = cand; }
            }
            if (best != null) {
                Vec3 hitPos = best.position().add(0, best.getBbHeight() * 0.55, 0);
                best.hurt(sl.damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                spawnBeam(sl, owner, position(), hitPos, 8, 0.18f, 0x74ECFF, 0xFFE084);
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45f, 1.8f);
            }
        }

        private void tickAfterimage(ServerLevel sl, Entity owner, int age) {
            if (age >= delayTicks && !triggered) {
                triggered = true;
                Vec3 c = position();
                for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius()))) {
                    if (!validEnemy(owner, cand)) continue;
                    cand.hurt(sl.damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                }
                spawnBurst(sl, c, 12, radius() * 0.8f, colA(), colB());
                sl.playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.65f, 1.6f);
            }
        }

        private void tickChainBind(ServerLevel sl) {
            Vec3 c = position();
            for (UUID id : linkedIds) {
                if (sl.getEntity(id) instanceof LivingEntity le && le.isAlive()) {
                    Vec3 diff = c.subtract(le.position());
                    if (diff.lengthSqr() > 1.2) {
                        Vec3 pv = diff.normalize().scale(pull * 0.35);
                        le.push(pv.x, 0.0, pv.z);
                    }
                }
            }
        }

        private void tickPagePress(ServerLevel sl, Entity owner, int age) {
            if (age >= delayTicks && !triggered) {
                triggered = true;
                Vec3 c = position();
                for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius()))) {
                    if (!validEnemy(owner, cand)) continue;
                    cand.hurt(sl.damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                    cand.push(0, pull * 0.62, 0);
                }
                spawnBurst(sl, c.add(0, 0.4, 0), 14, radius() * 0.85f, colA(), colB());
                sl.playSound(null, BlockPos.containing(c), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0f, 0.65f);
            }
        }

        private void tickManaCircle(ServerLevel sl, int age) {
            if (age % Math.max(1, interval) != 0) return;
            for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(radius()))) {
                if (!sp.isAlive() || sp.isSpectator()) continue;
                var m = MagicState.get(sp);
                int cap = MagicState.capacity(sp);
                if (m.mana() < cap) m.recharge(maxTargets, cap).commit(sp);
            }
        }

        private void tickStarRing(ServerLevel sl, Entity owner, int age) {
            if (targetId != null && sl.getEntity(targetId) instanceof LivingEntity le && le.isAlive()) {
                Vec3 p = le.position().add(0, le.getBbHeight() * 0.55, 0);
                setPos(p.x, p.y, p.z);
                if (age >= durationTicks() - 2 && !triggered) {
                    triggered = true;
                    le.hurt(sl.damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                    spawnBurst(sl, p, 9, 1.25f, colA(), colB());
                    sl.playSound(null, le.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.55f, 1.6f);
                }
            }
        }
    }
}
