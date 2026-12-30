package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * Apex Volcano Core Weapons (no armor yet):
 *  - volcano_magma_blade (熔岩の刃): Multi-ability SpellWand (Arms Rain + Forge buff), normal melee left-click.
 *  - volcano_greathammer (熾火の大槌): 4x4 explosive knockback left-click + 16-sigil cardinal Eruption right-click.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID)
final class VolcanoCoreWeapons {
    static final Data DATA = FormDefinitions.read("/solarion-volcano-core-weapons.json", Data.class);

    record BladeData(double attackDamage, float attackSpeed,
                     int armsRainCount, int armsRainFireSeconds, int armsRainWindupTicks,
                     int armsRainStaggerTicks, double armsRainSpeed, double armsRainHitRadius,
                     int armsRainActiveTicks,
                     double forgeAttackBonus, double forgeDefenseBonus, int forgeDurationTicks) {
        BladeData {
            if (attackDamage <= 0 || armsRainCount < 1 || armsRainSpeed <= 0 || armsRainHitRadius <= 0
                    || armsRainActiveTicks < 1 || forgeDurationTicks < 1
                    || forgeAttackBonus < 0 || forgeDefenseBonus < 0)
                throw new IllegalArgumentException("Invalid volcano blade config");
        }
    }

    record HammerData(double attackDamage, float attackSpeed,
                      double blastRadius, double blastKnockback, double blastKnockbackY,
                      int blastFireSeconds, float blastMinCharge,
                      int eruptionMana, int eruptionCooldownTicks, float eruptionDamage,
                      double eruptionRadius, int eruptionStepsPerDir, double eruptionSpacing,
                      int eruptionWindupTicks, int eruptionDurationTicks,
                      int eruptionHitIntervalTicks, int eruptionFireSeconds) {
        HammerData {
            if (attackDamage <= 0 || blastRadius <= 0 || eruptionMana < 0 || eruptionCooldownTicks < 1
                    || eruptionDamage <= 0 || eruptionRadius <= 0 || eruptionStepsPerDir < 1
                    || eruptionSpacing <= 0 || eruptionDurationTicks < 1 || eruptionHitIntervalTicks < 1)
                throw new IllegalArgumentException("Invalid volcano hammer config");
        }
    }

    record Data(BladeData blade, HammerData hammer) {
        Data {
            Objects.requireNonNull(blade, "blade");
            Objects.requireNonNull(hammer, "hammer");
        }
    }

    record AimCandidate(int entityId, double aimDot, double distSqr) {}

    private static final Map<Player, Float> PENDING_CHARGE = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> IN_BLAST = ThreadLocal.withInitial(() -> false);

    private VolcanoCoreWeapons() {}

    /**
     * Pure target distribution for Arms Rain:
     * - When enemies >= count, spread across distinct enemies prioritized by aim alignment.
     * - When 0 < enemies < count, hit each distinct enemy once and send remaining weapons to the enemy closest to aim.
     * - When no enemies exist, return -1 entries so weapons converge on the player's aimed point.
     */
    static List<Integer> assignArmsRainTargets(int count, List<AimCandidate> enemies) {
        var result = new ArrayList<Integer>(count);
        if (enemies.isEmpty()) {
            for (int i = 0; i < count; i++) result.add(-1);
            return result;
        }
        var sorted = new ArrayList<>(enemies);
        sorted.sort(Comparator.comparingDouble(AimCandidate::aimDot).reversed()
                .thenComparingDouble(AimCandidate::distSqr));
        int unique = Math.min(count, sorted.size());
        for (int i = 0; i < unique; i++) result.add(sorted.get(i).entityId());
        int primary = sorted.get(0).entityId();
        for (int i = unique; i < count; i++) result.add(primary);
        return result;
    }

    /** Computes the 4 cardinal chains (forward, back, left, right) x stepsPerDir = 16 sigil centers. */
    static List<Vec3> eruptionPositions(Vec3 origin, float yawDeg, int stepsPerDir, double spacing) {
        double rad = Math.toRadians(yawDeg);
        Vec3 forward = new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
        Vec3 back = forward.scale(-1.0);
        Vec3 left = new Vec3(forward.z, 0.0, -forward.x);
        Vec3 right = left.scale(-1.0);
        var out = new ArrayList<Vec3>(4 * stepsPerDir);
        for (Vec3 dir : List.of(forward, back, left, right)) {
            for (int step = 1; step <= stepsPerDir; step++) {
                out.add(origin.add(dir.scale(step * spacing)));
            }
        }
        return out;
    }

    private static Vec3 snapToGround(ServerLevel level, Vec3 pos) {
        var base = BlockPos.containing(pos.x, pos.y + 0.2, pos.z);
        for (int dy = 3; dy >= -3; dy--) {
            var p = base.offset(0, dy, 0);
            var below = p.below();
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                double topY = below.getY() + level.getBlockState(below).getCollisionShape(level, below).max(net.minecraft.core.Direction.Axis.Y);
                return new Vec3(pos.x, topY, pos.z);
            }
        }
        return pos;
    }

    @SubscribeEvent
    public static void captureCharge(AttackEntityEvent e) {
        if (!e.getEntity().level().isClientSide && e.getEntity().getMainHandItem().getItem() instanceof GreathammerItem) {
            PENDING_CHARGE.put(e.getEntity(), e.getEntity().getAttackStrengthScale(0.5f));
        }
    }

    @SubscribeEvent
    public static void empowerAbilityDamage(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide) return;
        // Vanilla melee already receives +20% ATTACK_DAMAGE via FORGE_EMPOWER attribute modifier.
        if (e.getSource().getEntity() instanceof ServerPlayer attacker
                && !e.getSource().is(DamageTypes.PLAYER_ATTACK)
                && attacker.hasEffect(BranchRuntime.FORGE_EMPOWER.get())) {
            e.setAmount((float) (e.getAmount() * (1.0 + DATA.blade().forgeAttackBonus())));
        }
    }

    // -----------------------------------------------------------------------
    // 1. 熔岩の刃 (volcano_magma_blade) — Multi-ability SpellWand
    // -----------------------------------------------------------------------
    static final class MagmaBladeItem extends SpellWand {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        @Override public net.minecraft.network.chat.Component getName(ItemStack s){
            return FurnaceCore.name(s,super.getName(s));
        }

        MagmaBladeItem() {
            super(new Item.Properties().durability(Tiers.NETHERITE.getUses()).fireResistant(), "volcano_magma_blade");
            var cfg = DATA.blade();
            var builder = ImmutableMultimap.<Attribute, AttributeModifier>builder();
            // Player base ATTACK_DAMAGE is 1.0, so add (target - 1.0) for exact tooltip & hit damage.
            builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                    BASE_ATTACK_DAMAGE_UUID, "Weapon modifier",
                    cfg.attackDamage() - 1.0, AttributeModifier.Operation.ADDITION));
            builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                    BASE_ATTACK_SPEED_UUID, "Weapon modifier",
                    cfg.attackSpeed(), AttributeModifier.Operation.ADDITION));
            this.modifiers = builder.build();
        }

        @Override
        public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override
        public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
            return !player.isCreative();
        }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            stack.hurtAndBreak(1, attacker, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
            if (attacker instanceof ServerPlayer sp) {
                if(ForgeGear.core(stack))FurnaceCore.flash(sp,target.position().add(0,.12,0),"core_guard");
            }
            return true;
        }

        @Override
        protected boolean execute(ServerPlayer p, SpellBook.Spell s) {
            var level = p.serverLevel();
            var data = Solarion.get(p);
            var gear = ForgeGear.wand(p);
            var cfg = DATA.blade();
            return switch (s.id()) {
                case "arms_rain" -> {
                    double range = s.range() * AbilityNumbers.spellReach(data, gear, s);
                    Vec3 eye = p.getEyePosition();
                    Vec3 look = p.getLookAngle().normalize();
                    var clip = level.clip(new ClipContext(
                            eye, eye.add(look.scale(range)),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                    Vec3 aimPoint = clip.getLocation();

                    var nearby = level.getEntitiesOfClass(LivingEntity.class,
                            new AABB(eye, eye).inflate(range),
                            e -> e.distanceToSqr(eye) <= range * range && BranchRuntime.enemy(p, e));
                    var candidates = new ArrayList<AimCandidate>(nearby.size());
                    for (var e : nearby) {
                        Vec3 to = e.position().add(0, e.getBbHeight() * 0.55, 0).subtract(eye);
                        double distSqr = Math.max(1e-4, to.lengthSqr());
                        double dot = to.normalize().dot(look);
                        candidates.add(new AimCandidate(e.getId(), dot, distSqr));
                    }
                    int count = FurnaceCore.blades(gear);
                    var assigned = assignArmsRainTargets(count, candidates);

                    Vec3 right = new Vec3(-look.z, 0.0, look.x);
                    if (right.lengthSqr() < 1e-4) right = new Vec3(1.0, 0.0, 0.0);
                    else right = right.normalize();
                    Vec3 sigilAt = eye.add(look.scale(1.6)).add(0.0, 0.65, 0.0);
                    var sigilPkt = new SigilStart(ForgeGear.core(gear)?"core_rain":"volcano_arms_rain_sigil", level.getGameTime(),
                            p.getId(), sigilAt, p.getYRot(), p.getXRot(), level.random.nextLong());
                    PlayerSync.startCircle(p, sigilPkt);

                    double power = ForgeGear.power(gear); // Affinity is applied on impact.
                    float dmg = (float) (s.damage() * power);
                    for (int i = 0; i < count; i++) {
                        double side = (i - (count - 1) * 0.5) * 1.15;
                        double lift = (i == 1 || i == 2 ? 1.55 : 0.95);
                        Vec3 start = p.position().add(0, 1.35 + lift, 0).add(right.scale(side)).add(look.scale(-0.45));
                        int targetId = assigned.get(i);
                        Vec3 tgtPos = aimPoint;
                        if (targetId >= 0 && level.getEntity(targetId) instanceof LivingEntity t) {
                            tgtPos = t.position().add(0, t.getBbHeight() * 0.55, 0);
                        }
                        var weapon = VolcanoForge.VOLCANO_WEAPON.get().create(level);
                        if (weapon == null) continue;
                        weapon.setPos(start.x, start.y, start.z);
                        weapon.setupPlayerArmsRain(p, i, targetId, start, tgtPos, dmg,
                                (float) cfg.armsRainHitRadius(),
                                cfg.armsRainWindupTicks() + i * cfg.armsRainStaggerTicks(),
                                cfg.armsRainActiveTicks(),
                                cfg.armsRainSpeed(),
                                cfg.armsRainFireSeconds());
                        level.addFreshEntity(weapon);
                    }
                    level.playSound(null, p.getX(), p.getY() + 1.2, p.getZ(),
                            VolcanoForge.SFX_WEAPON_LAUNCH.get(), SoundSource.PLAYERS, 0.9f, 1.18f);
                    yield true;
                }
                case "forge_buff" -> {
                    int duration = AbilityNumbers.duration(p, data, s);
                    p.addEffect(new MobEffectInstance(BranchRuntime.FORGE_EMPOWER.get(), duration, 0, false, true, true));
                    Vec3 pos = p.position().add(0, 0.12, 0);
                    var sigilPkt = new SigilStart(ForgeGear.core(gear)?"core_buff":"volcano_forge_buff_sigil", level.getGameTime(),
                            p.getId(), pos, p.getYRot(), -90f, level.random.nextLong());
                    PlayerSync.startCircle(p, sigilPkt);
                    level.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                            SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.7f, 1.35f);
                    level.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                            SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.65f, 1.1f);
                    yield true;
                }
                default -> super.execute(p, s);
            };
        }
    }

    // -----------------------------------------------------------------------
    // 2. 熾火の大槌 (volcano_greathammer) — Explosive Melee + 16-Sigil Eruption
    // -----------------------------------------------------------------------
    static final class GreathammerItem extends SwordItem {
        @Override public net.minecraft.network.chat.Component getName(ItemStack s){
            return FurnaceCore.name(s,super.getName(s));
        }

        GreathammerItem() {
            super(Tiers.NETHERITE, ForgingRules.DATA.hammerBonus(), ForgingRules.DATA.hammerSpeed(),
                    new Item.Properties().fireResistant());
        }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            boolean ok = super.hurtEnemy(stack, target, attacker);
            if (!(attacker instanceof ServerPlayer p) || IN_BLAST.get()) return ok;
            var cfg = DATA.hammer();
            float charge = PENDING_CHARGE.getOrDefault(p, 1.0f);
            PENDING_CHARGE.remove(p);
            if (charge < cfg.blastMinCharge()) return ok;

            var level = p.serverLevel();
            Vec3 center = target.position().add(0, target.getBbHeight() * 0.4, 0);
            double r = cfg.blastRadius()*ForgeGear.reach(stack);
            IN_BLAST.set(true);
            try {
                var hit = level.getEntitiesOfClass(LivingEntity.class,
                        new AABB(center, center).inflate(r, r, r),
                        e -> e == target || (e.distanceToSqr(center) <= r * r && BranchRuntime.enemy(p, e)));
                float splashDmg = AffinityScaling.damage(p, target, PlayerData.Affinity.NATURE,
                        cfg.attackDamage() * ForgeGear.attack(stack));
                for (var e : hit) {
                    if (e != target) {
                        e.hurt(p.damageSources().indirectMagic(p, p), splashDmg);
                    }
                    e.setSecondsOnFire(cfg.blastFireSeconds());
                    Vec3 push = e.position().subtract(p.position()).multiply(1.0, 0.0, 1.0);
                    if (push.lengthSqr() < 1e-4) push = p.getLookAngle().multiply(1.0, 0.0, 1.0);
                    if (push.lengthSqr() < 1e-4) push = new Vec3(0, 0, 1);
                    push = push.normalize();
                    e.push(push.x * cfg.blastKnockback(), cfg.blastKnockbackY(), push.z * cfg.blastKnockback());
                    e.hurtMarked = true;
                }
            } finally {
                IN_BLAST.set(false);
            }
            if(ForgeGear.core(stack))FurnaceCore.flash(p,target.position().add(0,.12,0),"core_nova");
            level.sendParticles(ParticleTypes.LAVA, center.x, center.y, center.z, 12, 0.6, 0.3, 0.6, 0.14);
            level.playSound(null, center.x, center.y, center.z,
                    VolcanoForge.SFX_HAMMER_SMASH.get(), SoundSource.PLAYERS, 1.0f, 0.92f);
            return ok;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            if (!(player instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || Form.active(p))
                return InteractionResultHolder.fail(stack);
            var cfg = DATA.hammer();
            var magic = MagicState.get(p);
            var data = Solarion.get(p);
            var price = AbilityNumbers.price(data, MagicState.credit(p), stack, PlayerData.Affinity.NATURE, cfg.eruptionMana());
            String error = !magic.guided() ? "guide"
                    : p.getCooldowns().isOnCooldown(this) ? "cooldown"
                    : magic.mana() < price.cost() ? "mana" : null;
            if (error != null) {
                p.displayClientMessage(Component.translatable("message.solarion." + error), true);
                return InteractionResultHolder.fail(stack);
            }

            var server = p.serverLevel();
            long now = server.getGameTime();
            double spacing=cfg.eruptionSpacing()*ForgeGear.reach(stack);
            var spots = eruptionPositions(p.position(), p.getYRot(), cfg.eruptionStepsPerDir(), spacing);
            if(FurnaceCore.form(stack).diagonal()){
                spots.addAll(eruptionPositions(p.position(),p.getYRot()+45f,cfg.eruptionStepsPerDir(),spacing));
                FurnaceCore.flash(p,p.position().add(0,.14,0),"core_nova");
            }
            for (Vec3 raw : spots) {
                Vec3 ground = snapToGround(server, raw);
                var sigilPkt = new SigilStart(ForgeGear.core(stack)?"core_eruption":"volcano_eruption_sigil", now,
                        -1, ground.add(0, 0.08, 0), 0f, -90f, server.random.nextLong());
                PlayerSync.startCircle(p, sigilPkt);
                var hz = VolcanoForge.VOLCANO_HAZARD.get().create(server);
                if (hz != null) {
                    hz.setPos(ground.x, ground.y, ground.z);
                    hz.setupPlayerEruption(p.getUUID(),
                            (float) (cfg.eruptionDamage() * ForgeGear.power(stack)),
                            (float) cfg.eruptionRadius(),
                            cfg.eruptionWindupTicks(),
                            cfg.eruptionDurationTicks(),
                            cfg.eruptionHitIntervalTicks(),
                            cfg.eruptionFireSeconds());
                    server.addFreshEntity(hz);
                }
            }
            price.apply(p);
            magic.spendForm(price.cost()).commit(p);
            int cd = DebugItems.unlimited(p) ? 0
                    : AbilityNumbers.cooldown(data, stack, PlayerData.Affinity.NATURE, cfg.eruptionCooldownTicks());
            p.getCooldowns().addCooldown(this, cd);
            server.playSound(null, p.getX(), p.getY() + 0.5, p.getZ(),
                    VolcanoForge.SFX_ARSENAL_UNLEASH.get(), SoundSource.PLAYERS, 1.0f, 1.05f);
            return InteractionResultHolder.consume(stack);
        }
    }
}
