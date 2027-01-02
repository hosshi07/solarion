package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/** Signature weapons and artifacts for Elisabeth's Castle. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class CastleRewards {
    private static final WeakHashMap<ServerPlayer, Long> SWINGS = new WeakHashMap<>();
    private static final UUID RED_CRYSTAL_ARMOR_UUID = UUID.fromString("c7e4a8d2-5b1f-4e92-9c3a-7b8d2f4e6a19");
    private static final UUID SPEAR_ARMOR_SHRED_UUID = UUID.fromString("d8f2a9c4-6c3e-4b71-8d4a-9e2f1a6b8c33");
    private record SpearDebuffEntry(ServerLevel level, double dmgMult, long expiresTick) {}
    private static final Map<UUID, SpearDebuffEntry> SPEAR_DEBUFFED_TARGETS = new HashMap<>();

    private record PendingHit(ServerLevel level, UUID attackerId, UUID targetId, float damage, long dueTick) {}
    private record PendingDomain(ServerLevel level, UUID casterId, Vec3 center, double radius,
                                 float damage, int freezeTicks, double armorCut, double dmgMult, long dueTick) {}
    private record PendingPillar(ServerLevel level, UUID casterId, Vec3 groundPos, double skyHeight,
                                 double radius, float damage, long dueTick) {}
    enum RetainerKind {
        SATARAT("satarat_summon_circle", SATARAT_ALLY_KEY),
        ABYSSAL_DEMON("abyssal_demon_summon_circle", "solarion_ally_abyssal_demon"),
        GUAPAL("guapal_summon_circle", "solarion_ally_guapal"),
        AGRA("agra_summon_circle", "solarion_ally_agra"),
        ELISABETH("queens_coffin_summon_circle", "solarion_ally_elisabeth");

        static final List<RetainerKind> WALPURGIS = List.of(SATARAT, ABYSSAL_DEMON, GUAPAL, AGRA);

        final String sigilId;
        final String persistKey;

        RetainerKind(String sigilId, String persistKey) {
            this.sigilId = sigilId;
            this.persistKey = persistKey;
        }
    }

    private record PendingSummon(ServerLevel level, UUID casterId, RetainerKind kind, Vec3 pos, long startTick, long dueTick, double skyY, boolean group) {
        PendingSummon(ServerLevel level, UUID casterId, RetainerKind kind, Vec3 pos, long startTick, long dueTick) {
            this(level, casterId, kind, pos, startTick, dueTick, pos.y, false);
        }
    }
    private record FrozenEntry(ServerLevel level, double anchorX, double anchorY, double anchorZ,
                               double dmgMult, long expiresTick) {}

    private static final String SATARAT_ALLY_KEY = "solarion_satarat_ally";
    private static final UUID TOKOYAMI_COAT_HP_UUID = UUID.fromString("e3a1f7b4-82c6-49a1-b52e-6d8f0c3a7e11");
    private static final UUID TOKOYAMI_GREAVES_KB_UUID = UUID.fromString("e3a1f7b4-82c6-49a1-b52e-6d8f0c3a7e12");
    private static final UUID TOKOYAMI_BOOTS_SPD_UUID = UUID.fromString("e3a1f7b4-82c6-49a1-b52e-6d8f0c3a7e13");
    private static final UUID NOCTURNE_COAT_HP_UUID = UUID.fromString("f7b2c8d5-93d7-4ab2-a63f-7e9a1d4b8f01");
    private static final UUID NOCTURNE_SLACKS_KB_UUID = UUID.fromString("f7b2c8d5-93d7-4ab2-a63f-7e9a1d4b8f02");
    private static final UUID NOCTURNE_BOOTS_SPD_UUID = UUID.fromString("f7b2c8d5-93d7-4ab2-a63f-7e9a1d4b8f03");
    private static final int[] TOKOYAMI_BASE_DURABILITY = {13, 15, 16, 11};
    private record ShockEntry(ServerLevel level, UUID casterId, float tickDamage, int intervalTicks, long nextTick, long expiresTick) {}
    private static final List<PendingHit> PENDING_SECOND_HITS = new ArrayList<>();
    private static final List<PendingDomain> PENDING_DOMAINS = new ArrayList<>();
    private static final List<PendingPillar> PENDING_PILLARS = new ArrayList<>();
    private static final List<PendingSummon> PENDING_SUMMONS = new ArrayList<>();
    private static final Map<UUID, UUID> ACTIVE_SATARAT_ALLIES = new HashMap<>();
    private static final Map<RetainerKind, Map<UUID, UUID>> ACTIVE_RETAINER_ALLIES = new java.util.EnumMap<>(RetainerKind.class);
    private static final Map<UUID, FrozenEntry> FROZEN_TARGETS = new HashMap<>();
    private static final Map<UUID, ShockEntry> SHOCKED_TARGETS = new HashMap<>();
    private static final WeakHashMap<ServerPlayer, Long> COAT_COUNTER_COOLDOWN = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Long> CHALICE_DRAIN_COOLDOWN = new WeakHashMap<>();
    private static final Map<UUID, Long> GLIDE_UNTIL = new HashMap<>();
    private record BleedEntry(ServerLevel level, UUID casterId, float tickDamage, int intervalTicks, long nextTick, long expiresTick) {}
    private static final Map<UUID, BleedEntry> BLEEDING_TARGETS = new HashMap<>();

    static float[] computeFeatherSpreadAngles(int count, float totalDeg) {
        if (count <= 1) return new float[]{0f};
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            out[i] = -totalDeg * 0.5f + (totalDeg * i) / (count - 1);
        }
        return out;
    }

    static double clampGlideVelocityY(double vy, boolean sneaking) {
        if (sneaking) return vy;
        return Math.max(vy, -0.09);
    }

    static void applyCrimsonBleed(LivingEntity target, ServerPlayer caster, float tickDamage, int durationTicks, int intervalTicks) {
        if (target == null || !target.isAlive() || durationTicks <= 0 || tickDamage <= 0f) return;
        long now = target.level().getGameTime();
        int step = Math.max(5, intervalTicks);
        BLEEDING_TARGETS.put(target.getUUID(), new BleedEntry((ServerLevel) target.level(), caster.getUUID(),
                (float)(tickDamage*BranchEffects.curse(Solarion.get(caster))), step, now + step, now + BranchEffects.duration(Solarion.get(caster),PlayerData.Affinity.CHAOS,durationTicks)));
    }

    static boolean isCustomSwing(ItemStack stack) {
        return stack.is(CastleMobs.GUAPAL_SCYTHE.get())
                || stack.is(CastleMobs.DEMON_HEART_GREATSWORD.get())
                || stack.is(CastleMobs.CRIMSON_WING_FAN.get())
                || stack.is(StoneCave.CRYSTAL_GOLEM_GAUNTLET.get());
    }

    @SubscribeEvent public static void onAttackEntity(AttackEntityEvent event) {
        var stack = event.getEntity().getMainHandItem();
        if (stack.is(WorldLibraryWeapons.ZAPINATOR.get())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) WorldLibraryWeapons.fireZapinator(player);
            return;
        }
        if (isCustomSwing(stack)) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) swing(player);
            return;
        }
        if (stack.is(CastleMobs.KURENAI.get()) && event.getTarget() instanceof LivingEntity target) {
            if (event.getEntity().level().isClientSide) {
                if (event.getEntity().getOffhandItem().isEmpty()) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CastleMobsClient.triggerKurenaiOffhandSwing());
                }
            } else if (event.getEntity() instanceof ServerPlayer player && !Form.active(player)) {
                var cfg = CastleMobs.CFG.rewards();
                float s = player.getAttackStrengthScale(0.5f);
                float dmg = (float) (cfg.kurenaiMeleeDamage() * (0.2f + 0.8f * s * s));
                PENDING_SECOND_HITS.add(new PendingHit(player.serverLevel(), player.getUUID(),
                        target.getUUID(), dmg, player.level().getGameTime() + 3));
            }
        }
    }

    @SubscribeEvent public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var server = event.getServer();

        if (!BLEEDING_TARGETS.isEmpty()) {
            var bit = BLEEDING_TARGETS.entrySet().iterator();
            var toHit = new ArrayList<Map.Entry<UUID, BleedEntry>>();
            while (bit.hasNext()) {
                var e = bit.next();
                var b = e.getValue();
                long now = b.level.getGameTime();
                if (now >= b.expiresTick) {
                    bit.remove();
                    continue;
                }
                if (now >= b.nextTick) {
                    toHit.add(e);
                    e.setValue(new BleedEntry(b.level, b.casterId, b.tickDamage, b.intervalTicks, now + b.intervalTicks, b.expiresTick));
                }
            }
            for (var e : toHit) {
                var b = e.getValue();
                var ent = b.level.getEntity(e.getKey());
                if (!(ent instanceof LivingEntity target) || !target.isAlive()) {
                    BLEEDING_TARGETS.remove(e.getKey());
                    continue;
                }
                var caster = server.getPlayerList().getPlayer(b.casterId);
                DamageSource src = caster != null ? caster.damageSources().indirectMagic(caster, caster) : b.level.damageSources().magic();
                float dmg = caster != null
                        ? AffinityScaling.damage(caster, target, PlayerData.Affinity.CHAOS, b.tickDamage)
                        : b.tickDamage;
                if (dmg > 0f) BranchEffects.chaos(caster,target,src,dmg);
                b.level.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        5, 0.22, 0.3, 0.22, 0.03);
            }
        }

        if (!GLIDE_UNTIL.isEmpty()) {
            var git = GLIDE_UNTIL.entrySet().iterator();
            while (git.hasNext()) {
                var e = git.next();
                var sp = server.getPlayerList().getPlayer(e.getKey());
                if (sp == null || !sp.isAlive() || sp.isSpectator()
                        || sp.onGround() || sp.isInWater() || sp.isInLava()
                        || sp.level().getGameTime() >= e.getValue()) {
                    git.remove();
                    continue;
                }
                var vel = sp.getDeltaMovement();
                double ny = clampGlideVelocityY(vel.y, sp.isShiftKeyDown());
                if (ny > vel.y) {
                    sp.setDeltaMovement(vel.x, ny, vel.z);
                    sp.hurtMarked = true;
                }
                sp.fallDistance = 0f;
                if (sp.tickCount % 3 == 0) {
                    sp.serverLevel().sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                            sp.getX(), sp.getY() + 0.85, sp.getZ(), 2, 0.45, 0.2, 0.45, 0.02);
                }
            }
        }

        if (!PENDING_SECOND_HITS.isEmpty()) {
            var ready = new ArrayList<PendingHit>();
            var it = PENDING_SECOND_HITS.iterator();
            while (it.hasNext()) {
                var hit = it.next();
                if (hit.level.getGameTime() < hit.dueTick) continue;
                it.remove();
                ready.add(hit);
            }
            for (var hit : ready) {
                var attacker = server.getPlayerList().getPlayer(hit.attackerId);
                var entity = hit.level.getEntity(hit.targetId);
                if (attacker == null || !attacker.isAlive() || attacker.level() != hit.level
                        || !(entity instanceof LivingEntity target) || !target.isAlive()
                        || attacker.distanceToSqr(target) > 36.0) continue;
                var base = attacker.damageSources().playerAttack(attacker);
                var bypass = new net.minecraft.world.damagesource.DamageSource(base.typeHolder(), attacker, attacker) {
                    @Override public boolean is(net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> tag) {
                        return tag == net.minecraft.tags.DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
                    }
                };
                target.hurt(bypass, hit.damage);
            }
        }

        if (!PENDING_DOMAINS.isEmpty()) {
            var ready = new ArrayList<PendingDomain>();
            var it = PENDING_DOMAINS.iterator();
            while (it.hasNext()) {
                var dom = it.next();
                if (dom.level.getGameTime() < dom.dueTick) continue;
                it.remove();
                ready.add(dom);
            }
            for (var dom : ready) detonateRedCrystalDomain(server, dom);
        }

        if (!PENDING_PILLARS.isEmpty()) {
            var ready = new ArrayList<PendingPillar>();
            var it = PENDING_PILLARS.iterator();
            while (it.hasNext()) {
                var pillar = it.next();
                if (pillar.level.getGameTime() < pillar.dueTick) continue;
                it.remove();
                ready.add(pillar);
            }
            for (var pillar : ready) detonateDemonPillar(server, pillar);
        }

        if (!PENDING_SUMMONS.isEmpty()) {
            var ready = new ArrayList<PendingSummon>();
            var it = PENDING_SUMMONS.iterator();
            while (it.hasNext()) {
                var sum = it.next();
                long now = sum.level.getGameTime();
                var caster = server.getPlayerList().getPlayer(sum.casterId);
                if (caster == null || !caster.isAlive() || caster.level() != sum.level) {
                    it.remove();
                    continue;
                }
                long elapsed = now - sum.startTick;
                if (elapsed % 2 == 0) {
                    double frac = Math.min(1.0, elapsed / (double) Math.max(1, sum.dueTick - sum.startTick));
                    if (sum.kind == RetainerKind.ELISABETH) {
                        spawnElisabethRiftSwirl(sum.level, sum.pos, sum.skyY, now, frac);
                    } else {
                        spawnRetainerSwirl(sum.level, sum.kind, sum.pos, now, frac);
                    }
                }
                if (sum.kind == RetainerKind.ELISABETH && elapsed == 14) {
                    Vec3 riftPos = new Vec3(sum.pos.x, sum.skyY - 0.35, sum.pos.z);
                    HereticVfxEntity.spawnSpaceRift(sum.level, riftPos, 2.5f, 68);
                    sum.level.playSound(null, riftPos.x, riftPos.y, riftPos.z,
                            Content.sound("rift_open"), net.minecraft.sounds.SoundSource.PLAYERS,
                            Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f), 0.92f);
                }
                if (elapsed == (sum.dueTick - sum.startTick) / 2) {
                    String sfx = switch (sum.kind) {
                        case ABYSSAL_DEMON -> "demon_slam";
                        case GUAPAL -> "guapal_scythe";
                        case AGRA -> "agra_cast";
                        case ELISABETH -> "queens_rose_transform";
                        default -> "satarat_mirage";
                    };
                    sum.level.playSound(null, sum.pos.x, sum.pos.y, sum.pos.z,
                            CastleMobs.sound(sfx), net.minecraft.sounds.SoundSource.PLAYERS,
                            MagicConfig.EFFECT_VOLUME.get().floatValue() * 0.85f, 1.05f);
                }
                if (now >= sum.dueTick) {
                    it.remove();
                    ready.add(sum);
                }
            }
            for (var sum : ready) {
                var caster = server.getPlayerList().getPlayer(sum.casterId);
                if (caster != null && caster.isAlive() && caster.level() == sum.level) {
                    if (sum.kind == RetainerKind.SATARAT) finishSataratSummon(caster, sum);
                    else finishRetainerSummon(caster, sum);
                }
            }
        }

        if (!FROZEN_TARGETS.isEmpty()) {
            for (var id : new ArrayList<>(FROZEN_TARGETS.keySet())) {
                var info = FROZEN_TARGETS.get(id);
                if (info == null) continue;
                var entity = info.level.getEntity(id);
                long now = info.level.getGameTime();
                if (!(entity instanceof LivingEntity target) || !target.isAlive() || now >= info.expiresTick) {
                    if (entity instanceof LivingEntity living) removeArmorShred(living);
                    FROZEN_TARGETS.remove(id);
                    continue;
                }
                var vel = target.getDeltaMovement();
                target.setDeltaMovement(0.0, Math.min(0.0, vel.y), 0.0);
                if (vel.horizontalDistanceSqr() > 1e-4 || Math.abs(target.getX() - info.anchorX) > 0.05 || Math.abs(target.getZ() - info.anchorZ) > 0.05) {
                    target.setPos(info.anchorX, target.getY(), info.anchorZ);
                    target.hurtMarked = true;
                }
                if (target instanceof net.minecraft.world.entity.Mob mob) {
                    mob.getNavigation().stop();
                    mob.setJumping(false);
                }
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 6, false, false, false));
            }
        }

        if (!SHOCKED_TARGETS.isEmpty()) {
            for (var id : new ArrayList<>(SHOCKED_TARGETS.keySet())) {
                var info = SHOCKED_TARGETS.get(id);
                if (info == null) continue;
                long now = info.level.getGameTime();
                var entity = info.level.getEntity(id);
                if (!(entity instanceof LivingEntity target) || !target.isAlive() || now >= info.expiresTick) {
                    SHOCKED_TARGETS.remove(id);
                    continue;
                }
                if (now < info.nextTick) continue;
                // Advance nextTick BEFORE hurt() so re-entrant LivingDeathEvent removal cannot throw CME.
                SHOCKED_TARGETS.put(id, new ShockEntry(info.level, info.casterId, info.tickDamage,
                        info.intervalTicks, now + info.intervalTicks, info.expiresTick));
                var caster = server.getPlayerList().getPlayer(info.casterId);
                var src = caster != null ? caster.damageSources().indirectMagic(caster, caster) : info.level.damageSources().magic();
                float dmg = info.tickDamage;
                if (caster != null) dmg *= (float) (Encounters.factor(target, PlayerData.Affinity.NATURE) * Passives.power(caster));
                if (dmg > 0f) {
                    target.hurt(src, dmg);
                    info.level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                            6, 0.25, 0.3, 0.25, 0.08);
                    info.level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(
                                    new org.joml.Vector3f(0.72f, 0.28f, 1.0f), 0.95f),
                            target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                            4, 0.25, 0.3, 0.25, 0.03);
                    if (!target.isAlive()) SHOCKED_TARGETS.remove(id);
                }
            }
        }

        if (!SPEAR_DEBUFFED_TARGETS.isEmpty()) {
            for (var id : new ArrayList<>(SPEAR_DEBUFFED_TARGETS.keySet())) {
                var entry = SPEAR_DEBUFFED_TARGETS.get(id);
                if (entry == null) continue;
                var entity = entry.level.getEntity(id);
                if (!(entity instanceof LivingEntity target) || !target.isAlive()
                        || entry.level.getGameTime() >= entry.expiresTick) {
                    if (entity instanceof LivingEntity living) removeSpearArmorShred(living);
                    SPEAR_DEBUFFED_TARGETS.remove(id);
                }
            }
        }
    }

    private static void detonateRedCrystalDomain(net.minecraft.server.MinecraftServer server, PendingDomain dom) {
        var caster = server.getPlayerList().getPlayer(dom.casterId);
        if (caster == null || caster.level() != dom.level) return;
        double r = dom.radius;
        double rSq = r * r;
        var box = new net.minecraft.world.phys.AABB(
                dom.center.x - r, dom.center.y - 4.0, dom.center.z - r,
                dom.center.x + r, dom.center.y + 8.0, dom.center.z + r);
        dom.level.playSound(null, dom.center.x, dom.center.y, dom.center.z,
                HereticForest.sound("elder_vampire_nova"), net.minecraft.sounds.SoundSource.PLAYERS,
                MagicConfig.EFFECT_VOLUME.get().floatValue(), 1.15f);
        var base = caster.damageSources().indirectMagic(caster, caster);
        var trueDmg = new net.minecraft.world.damagesource.DamageSource(base.typeHolder(), caster, caster) {
            @Override public boolean is(net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> tag) {
                return tag == net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR
                        || tag == net.minecraft.tags.DamageTypeTags.BYPASSES_ENCHANTMENTS
                        || tag == net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD
                        || super.is(tag);
            }
        };
        long expires = dom.level.getGameTime() + dom.freezeTicks;
        for (LivingEntity target : dom.level.getEntitiesOfClass(LivingEntity.class, box,
                e -> FormBehaviors.validTarget(caster, e) && e.position().distanceToSqr(dom.center) <= rSq)) {
            float dmg = (float) (dom.damage * Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(caster));
            if (dmg <= 0f) continue;
            BranchEffects.chaos(caster,target,trueDmg,dmg);
            if (!target.isAlive()) continue;
            applyArmorShred(target, dom.armorCut);
            FROZEN_TARGETS.put(target.getUUID(),
                    new FrozenEntry(dom.level, target.getX(), target.getY(), target.getZ(), dom.dmgMult, expires));
            HereticVfxEntity.redCrystalPrison(dom.level, target, dom.freezeTicks);
        }
    }

    private static void applyArmorShred(LivingEntity target, double reduction) {
        var attr = target.getAttribute(Attributes.ARMOR);
        if (attr == null) return;
        attr.removeModifier(RED_CRYSTAL_ARMOR_UUID);
        attr.addTransientModifier(new AttributeModifier(RED_CRYSTAL_ARMOR_UUID,
                "Red crystal armor shred", -reduction, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static void removeArmorShred(LivingEntity target) {
        var attr = target.getAttribute(Attributes.ARMOR);
        if (attr != null) attr.removeModifier(RED_CRYSTAL_ARMOR_UUID);
    }

    static void applySpearArmorShred(LivingEntity target, ServerLevel level,
                                     double reduction, double dmgMult, int ticks) {
        var attr = target.getAttribute(Attributes.ARMOR);
        if (attr != null) {
            attr.removeModifier(SPEAR_ARMOR_SHRED_UUID);
            attr.addTransientModifier(new AttributeModifier(SPEAR_ARMOR_SHRED_UUID,
                    "Demon Lord Spear armor shred", -reduction, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        SPEAR_DEBUFFED_TARGETS.put(target.getUUID(),
                new SpearDebuffEntry(level, dmgMult, level.getGameTime() + ticks));
    }

    private static void removeSpearArmorShred(LivingEntity target) {
        var attr = target.getAttribute(Attributes.ARMOR);
        if (attr != null) attr.removeModifier(SPEAR_ARMOR_SHRED_UUID);
    }

    @SubscribeEvent public static void onLivingHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0f) return;
        var victim = event.getEntity();
        var src = event.getSource();
        var tk = CastleMobs.CFG.tokoyami();
        var rCfg = CastleMobs.CFG.rewards();

        // Red Crystal frozen armor shred bonus
        var info = FROZEN_TARGETS.get(victim.getUUID());
        if (info != null && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) {
            event.setAmount((float) (event.getAmount() * info.dmgMult));
        }

        // Demon Lord's Spear 13s defense reduction bonus
        var spearDebuff = SPEAR_DEBUFFED_TARGETS.get(victim.getUUID());
        if (spearDebuff != null && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) {
            event.setAmount((float) (event.getAmount() * spearDebuff.dmgMult));
        }

        // Demon Lord's Spear direct left-click Chaos affinity scaling
        if (src.getDirectEntity() instanceof ServerPlayer attacker
                && src.getEntity() == attacker
                && attacker.getMainHandItem().is(CastleMobs.DEMON_LORD_SPEAR.get())) {
            double chaosPower = AffinityScaling.power(Solarion.get(attacker), PlayerData.Affinity.CHAOS);
            double factor = Encounters.factor(victim, PlayerData.Affinity.CHAOS);
            double setBonus = chaosSetDamageMultiplier(attacker);
            event.setAmount((float) (event.getAmount() * chaosPower * factor * setBonus));
        }
        // Crimson Wing Fan direct left-click Chaos affinity scaling
        if (src.getDirectEntity() instanceof ServerPlayer attacker
                && src.getEntity() == attacker
                && attacker.getMainHandItem().is(CastleMobs.CRIMSON_WING_FAN.get())) {
            double chaosPower = AffinityScaling.power(Solarion.get(attacker), PlayerData.Affinity.CHAOS);
            double factor = Encounters.factor(victim, PlayerData.Affinity.CHAOS);
            double setBonus = chaosSetDamageMultiplier(attacker);
            event.setAmount((float) (event.getAmount() * chaosPower * factor * setBonus));
        }

        // Tokoyami / Nocturne Coat: Chaos/magic/castle/undead resistance + crimson counter-drain
        var nc = CastleMobs.CFG.nocturne();
        var chest = victim.getItemBySlot(EquipmentSlot.CHEST);
        boolean nocturneCoat = chest.is(CastleMobs.NOCTURNE_COAT.get());
        if (nocturneCoat || chest.is(CastleMobs.TOKOYAMI_COAT.get())) {
            boolean magicOrDark = src.is(net.minecraft.tags.DamageTypeTags.WITCH_RESISTANT_TO)
                    || (src.getEntity() instanceof LivingEntity enemy && isDarkFoe(enemy));
            if (magicOrDark) {
                event.setAmount((float) (event.getAmount() * (nocturneCoat ? nc.coatChaosResistance() : tk.coatChaosResistance())));
            }
            if (victim instanceof ServerPlayer sp && src.getEntity() instanceof LivingEntity attacker && attacker != sp && attacker.isAlive()) {
                long now = sp.level().getGameTime();
                if (now >= COAT_COUNTER_COOLDOWN.getOrDefault(sp, 0L)) {
                    int cd = nocturneCoat ? nc.coatCounterCooldownTicks() : tk.coatCounterCooldownTicks();
                    double cDmg = nocturneCoat ? nc.coatCounterDamage() : tk.coatCounterDamage();
                    double cHeal = nocturneCoat ? nc.coatCounterHeal() : tk.coatCounterHeal();
                    COAT_COUNTER_COOLDOWN.put(sp, now + cd);
                    if (cDmg > 0) attacker.hurt(sp.damageSources().indirectMagic(sp, sp), (float) cDmg);
                    if (cHeal > 0) sp.heal((float) cHeal);
                    sp.serverLevel().sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                            attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.5, attacker.getZ(),
                            nocturneCoat ? 8 : 6, 0.25, 0.3, 0.25, 0.04);
                }
            }
        }

        // Tokoyami Greaves / Nocturne Slacks: Ranged / indirect-magic resistance
        var legs = victim.getItemBySlot(EquipmentSlot.LEGS);
        boolean nocturneLegs = legs.is(CastleMobs.NOCTURNE_SLACKS.get());
        if ((nocturneLegs || legs.is(CastleMobs.TOKOYAMI_GREAVES.get()))
                && (src.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE) || src.getDirectEntity() != src.getEntity())) {
            event.setAmount((float) (event.getAmount() * (nocturneLegs ? nc.slacksRangedResistance() : tk.greavesRangedResistance())));
        }

        // Fang Chalice (offhand): incoming dark/magic damage reduction
        if (victim instanceof ServerPlayer sp && sp.getOffhandItem().is(CastleMobs.FANG_CHALICE.get())
                && (src.is(net.minecraft.tags.DamageTypeTags.WITCH_RESISTANT_TO)
                    || (src.getEntity() instanceof LivingEntity enemy && isDarkFoe(enemy)))) {
            event.setAmount((float) (event.getAmount() * (1.0 - rCfg.fangChaliceDamageReduction())));
            sp.serverLevel().sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                    sp.getX(), sp.getY() + 1.0, sp.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
        }

        // Fang Chalice (offhand): HP & MP siphon on hitting enemies
        if (src.getEntity() instanceof ServerPlayer attacker && attacker != victim
                && attacker.getOffhandItem().is(CastleMobs.FANG_CHALICE.get())) {
            long now = attacker.level().getGameTime();
            if (now >= CHALICE_DRAIN_COOLDOWN.getOrDefault(attacker, 0L)) {
                CHALICE_DRAIN_COOLDOWN.put(attacker, now + rCfg.fangChaliceDrainCooldownTicks());
                if (rCfg.fangChaliceLifesteal() > 0) attacker.heal((float) rCfg.fangChaliceLifesteal());
                if (rCfg.fangChaliceManaSteal() > 0) {
                    var magic = MagicState.get(attacker);
                    magic.recharge(rCfg.fangChaliceManaSteal(), MagicState.capacity(attacker)).commit(attacker);
                }
            }
        }
    }

    private static boolean isDarkFoe(LivingEntity entity) {
        return HereticGear.isUndead(entity)
                || entity instanceof CastleMobEntities.DarkKnight
                || entity instanceof CastleMobEntities.Eima
                || entity instanceof CastleMobEntities.ArcaneTome
                || entity instanceof CastleMobEntities.Agra
                || entity instanceof CastleMobEntities.Satarat
                || entity instanceof CastleMobEntities.Guapal
                || entity instanceof CastleMobEntities.AbyssalDemon;
    }

    @SubscribeEvent public static void onLivingFall(net.minecraftforge.event.entity.living.LivingFallEvent event) {
        var feet = event.getEntity().getItemBySlot(EquipmentSlot.FEET);
        if (feet.is(CastleMobs.NOCTURNE_BOOTS.get())) {
            event.setDamageMultiplier((float) (event.getDamageMultiplier() * (1.0 - CastleMobs.CFG.nocturne().bootsFallReduction())));
        } else if (feet.is(CastleMobs.TOKOYAMI_BOOTS.get())) {
            event.setDamageMultiplier((float) (event.getDamageMultiplier() * (1.0 - CastleMobs.CFG.tokoyami().bootsFallReduction())));
        }
    }

    @SubscribeEvent public static void onPlayerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.is(CastleMobs.NOCTURNE_VEIL.get())) {
            int interval = CastleMobs.CFG.nocturne().veilCleanseIntervalTicks();
            if (player.tickCount % interval != 0) return;
            boolean cleansed = player.removeEffect(MobEffects.WEAKNESS);
            cleansed |= player.removeEffect(MobEffects.DARKNESS);
            cleansed |= player.removeEffect(MobEffects.BLINDNESS);
            cleansed |= player.removeEffect(MobEffects.WITHER);
            if (cleansed) {
                player.serverLevel().sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        player.getX(), player.getY() + player.getEyeHeight(), player.getZ(),
                        8, 0.28, 0.22, 0.28, 0.03);
            }
            return;
        }
        int interval = CastleMobs.CFG.tokoyami().crownCleanseIntervalTicks();
        if (player.tickCount % interval != 0) return;
        if (head.is(CastleMobs.TOKOYAMI_CROWN.get())) {
            boolean cleansed = player.removeEffect(MobEffects.WEAKNESS);
            cleansed |= player.removeEffect(MobEffects.DARKNESS);
            cleansed |= player.removeEffect(MobEffects.BLINDNESS);
            if (cleansed) {
                player.serverLevel().sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        player.getX(), player.getY() + player.getEyeHeight(), player.getZ(),
                        6, 0.25, 0.2, 0.25, 0.03);
            }
        }
    }

    @SubscribeEvent public static void onLivingDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (FROZEN_TARGETS.remove(event.getEntity().getUUID()) != null) removeArmorShred(event.getEntity());
        if (SPEAR_DEBUFFED_TARGETS.remove(event.getEntity().getUUID()) != null) removeSpearArmorShred(event.getEntity());
        SHOCKED_TARGETS.remove(event.getEntity().getUUID());
        if (!event.getEntity().level().isClientSide && event.getSource().getEntity() instanceof ServerPlayer killer) {
            if (hasFullNocturneArmor(killer)) {
                var nc = CastleMobs.CFG.nocturne();
                if (nc.fullSetKillHeal() > 0) killer.heal((float) nc.fullSetKillHeal());
                if (nc.fullSetKillMana() > 0) {
                    MagicState.get(killer).recharge(nc.fullSetKillMana(), MagicState.capacity(killer)).commit(killer);
                }
                killer.serverLevel().sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        killer.getX(), killer.getY() + 1.1, killer.getZ(), 10, 0.35, 0.35, 0.35, 0.04);
            } else if (hasFullTokoyamiArmor(killer)) {
                var tk = CastleMobs.CFG.tokoyami();
                if (tk.fullSetKillHeal() > 0) killer.heal((float) tk.fullSetKillHeal());
                if (tk.fullSetKillMana() > 0) {
                    MagicState.get(killer).recharge(tk.fullSetKillMana(), MagicState.capacity(killer)).commit(killer);
                }
                killer.serverLevel().sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                        killer.getX(), killer.getY() + 1.1, killer.getZ(), 8, 0.35, 0.35, 0.35, 0.04);
            }
        }
    }

    @SubscribeEvent public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        PENDING_SECOND_HITS.clear();
        PENDING_DOMAINS.clear();
        PENDING_PILLARS.clear();
        PENDING_SUMMONS.clear();
        ACTIVE_SATARAT_ALLIES.clear();
        ACTIVE_RETAINER_ALLIES.clear();
        FROZEN_TARGETS.clear();
        SPEAR_DEBUFFED_TARGETS.clear();
        SHOCKED_TARGETS.clear();
        BLEEDING_TARGETS.clear();
        GLIDE_UNTIL.clear();
        COAT_COUNTER_COOLDOWN.clear();
        CHALICE_DRAIN_COOLDOWN.clear();
    }

    static boolean hasFullTokoyamiArmor(LivingEntity entity) {
        return entity != null
                && entity.getItemBySlot(EquipmentSlot.HEAD).is(CastleMobs.TOKOYAMI_CROWN.get())
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(CastleMobs.TOKOYAMI_COAT.get())
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(CastleMobs.TOKOYAMI_GREAVES.get())
                && entity.getItemBySlot(EquipmentSlot.FEET).is(CastleMobs.TOKOYAMI_BOOTS.get());
    }

    static boolean hasFullNocturneArmor(LivingEntity entity) {
        return entity != null
                && entity.getItemBySlot(EquipmentSlot.HEAD).is(CastleMobs.NOCTURNE_VEIL.get())
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(CastleMobs.NOCTURNE_COAT.get())
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(CastleMobs.NOCTURNE_SLACKS.get())
                && entity.getItemBySlot(EquipmentSlot.FEET).is(CastleMobs.NOCTURNE_BOOTS.get());
    }

    static double chaosSetDamageMultiplier(LivingEntity entity) {
        if (hasFullNocturneArmor(entity)) return 1.0 + CastleMobs.CFG.nocturne().fullSetChaosDamageBonus();
        if (hasFullTokoyamiArmor(entity)) return 1.0 + CastleMobs.CFG.tokoyami().fullSetChaosDamageBonus();
        return 1.0;
    }

    static int scaleManaRegen(ServerPlayer player, int amount) {
        if (player == null || amount <= 0) return amount;
        var head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.is(CastleMobs.NOCTURNE_VEIL.get())) {
            return Math.max(amount, (int) Math.round(amount * CastleMobs.CFG.nocturne().veilManaRegenMultiplier()));
        }
        if (head.is(CastleMobs.TOKOYAMI_CROWN.get())) {
            return Math.max(amount, (int) Math.round(amount * CastleMobs.CFG.tokoyami().crownManaRegenMultiplier()));
        }
        return amount;
    }

    private static final String GROUP_SUMMON = "solarion_satarat_group";
    private static final String DISMISSED = "solarion_dismissed_allies";

    enum Summoner {
        BELL(List.of(RetainerKind.SATARAT)), NIGHT(RetainerKind.WALPURGIS), COFFIN(List.of(RetainerKind.ELISABETH));

        final List<RetainerKind> kinds;
        Summoner(List<RetainerKind> kinds) { this.kinds = kinds; }

        static Summoner of(ItemStack stack) { return of(stack.getItem()); }

        static Summoner of(Item item) {
            if(item==CastleMobs.BELL_OF_MEMORIES.get())return BELL;
            if(item==CastleMobs.WALPURGIS_NIGHT.get())return NIGHT;
            if(item==CastleMobs.QUEENS_COFFIN.get())return COFFIN;
            return null;
        }

        PlayerData.Affinity affinity(){
            return this==BELL ? PlayerData.Affinity.SPACE : PlayerData.Affinity.CHAOS;
        }

        int mana(){
            var cfg=CastleMobs.CFG.rewards();
            return switch(this){
                case BELL -> cfg.bellOfMemoriesMana();
                case NIGHT -> cfg.walpurgisMana();
                case COFFIN -> cfg.queensCoffinMana();
            };
        }

        int delay(){
            var cfg=CastleMobs.CFG.rewards();
            return switch(this){
                case BELL -> cfg.bellOfMemoriesDelayTicks();
                case NIGHT -> cfg.walpurgisDelayTicks();
                case COFFIN -> cfg.queensCoffinDelayTicks();
            };
        }

        String label(){return "ability_info.solarion.call."+name().toLowerCase(java.util.Locale.ROOT);}

        static Summoner held(Player player) {
            var main = of(player.getMainHandItem());
            return main != null ? main : of(player.getOffhandItem());
        }

        boolean matches(ServerPlayer player, RetainerKind kind) {
            var root = Solarion.persisted(player);
            // Pre-provenance saves allow either Satarat item.
            return root.hasUUID(kind.persistKey) && (kind != RetainerKind.SATARAT
                    || !root.contains(GROUP_SUMMON) || root.getBoolean(GROUP_SUMMON) == (this == NIGHT));
        }

        String hudKey() { return "summon_" + name(); }

        static void sync(ServerPlayer player, net.minecraft.nbt.CompoundTag out) {
            for (var item : values()) {
                int count = 0;
                for (var kind : item.kinds) if (item.matches(player, kind)) count++;
                if (count > 0) out.putInt(item.hudKey(), count);
            }
        }

        void dismiss(ServerPlayer player) {
            if (player == null || !player.isAlive() || player.isSpectator() || Form.active(player)
                    || held(player) != this) return;
            var root = Solarion.persisted(player);
            boolean changed = false;
            for (var kind : kinds) {
                if (!matches(player, kind)) continue;
                var id = root.getUUID(kind.persistKey);
                var ally = kind == RetainerKind.SATARAT ? findActiveSatarat(player.server, player)
                        : findActiveRetainer(player.server, player, kind);
                if (ally != null) {
                    if (!id.equals(ally.getUUID())) continue;
                    var level = (ServerLevel) ally.level();
                    if (ally instanceof CastleMobEntities.SataratAlly sat) sat.clearClones(level);
                    spawnRetainerBurst(level, kind, ally.position().add(0, ally.getBbHeight() * .5, 0));
                    ally.discard();
                } else {
                    // Never force-load the old chunk or revoke a future summon of the same kind.
                    var revoked = root.getCompound(DISMISSED);
                    revoked.putBoolean(id.toString(), true);
                    root.put(DISMISSED, revoked);
                }
                var active = kind == RetainerKind.SATARAT ? ACTIVE_SATARAT_ALLIES : ACTIVE_RETAINER_ALLIES.get(kind);
                if (active != null) active.remove(player.getUUID(), id);
                root.remove(kind.persistKey);
                changed = true;
            }
            if (changed) Navigation.send(player);
        }
    }

    private static boolean dismissOnLoad(net.minecraft.world.entity.TamableAnimal ally) {
        if (!(ally.level() instanceof ServerLevel level)) return false;
        var owner = level.getServer().getPlayerList().getPlayer(ally.getOwnerUUID());
        if (owner == null) return false;
        var root = Solarion.persisted(owner);
        if (!root.contains(DISMISSED)) return false;
        var revoked = root.getCompound(DISMISSED);
        if (!revoked.contains(ally.getStringUUID())) return false;
        revoked.remove(ally.getStringUUID());
        if (revoked.isEmpty()) root.remove(DISMISSED);
        if (ally instanceof CastleMobEntities.SataratAlly sat) sat.clearClones(level);
        ally.discard();
        return true;
    }

    static void trackSataratAlly(CastleMobEntities.SataratAlly ally) {
        if (ally.isIllusion() || ally.getOwnerUUID() == null) return;
        UUID ownerId = ally.getOwnerUUID();
        if (dismissOnLoad(ally)) return;
        UUID existing = ACTIVE_SATARAT_ALLIES.get(ownerId);
        if (existing == null || !existing.equals(ally.getUUID())) {
            ACTIVE_SATARAT_ALLIES.put(ownerId, ally.getUUID());
            if (ally.level() instanceof ServerLevel sl) {
                var sp = sl.getServer().getPlayerList().getPlayer(ownerId);
                if (sp != null) Solarion.persisted(sp).putUUID(SATARAT_ALLY_KEY, ally.getUUID());
            }
        }
    }

    static void onSataratAllyDied(CastleMobEntities.SataratAlly ally) {
        if (ally.isIllusion() || ally.getOwnerUUID() == null) return;
        UUID ownerId = ally.getOwnerUUID();
        if (ally.getUUID().equals(ACTIVE_SATARAT_ALLIES.get(ownerId))) {
            ACTIVE_SATARAT_ALLIES.remove(ownerId);
        }
        if (ally.level() instanceof ServerLevel sl) {
            var sp = sl.getServer().getPlayerList().getPlayer(ownerId);
            if (sp != null) {
                var root = Solarion.persisted(sp);
                if (root.hasUUID(SATARAT_ALLY_KEY) && ally.getUUID().equals(root.getUUID(SATARAT_ALLY_KEY))) {
                    root.remove(SATARAT_ALLY_KEY);
                }
                sp.displayClientMessage(Component.translatable("message.solarion.satarat_fallen"), true);
            }
        }
    }

    private static CastleMobEntities.SataratAlly findActiveSatarat(net.minecraft.server.MinecraftServer server, ServerPlayer owner) {
        UUID allyId = ACTIVE_SATARAT_ALLIES.get(owner.getUUID());
        if (allyId == null) {
            var root = Solarion.persisted(owner);
            if (root.hasUUID(SATARAT_ALLY_KEY)) allyId = root.getUUID(SATARAT_ALLY_KEY);
        }
        if (allyId == null) return null;
        for (ServerLevel lvl : server.getAllLevels()) {
            var ent = lvl.getEntity(allyId);
            if (ent instanceof CastleMobEntities.SataratAlly ally && ally.isAlive() && !ally.isIllusion()
                    && owner.getUUID().equals(ally.getOwnerUUID())) {
                ACTIVE_SATARAT_ALLIES.put(owner.getUUID(), allyId);
                return ally;
            }
        }
        ACTIVE_SATARAT_ALLIES.remove(owner.getUUID());
        Solarion.persisted(owner).remove(SATARAT_ALLY_KEY);
        return null;
    }

    private static boolean hasPendingSummon(UUID ownerId) {
        return hasPendingSummon(ownerId, RetainerKind.SATARAT);
    }

    private static boolean hasPendingSummon(UUID ownerId, RetainerKind kind) {
        for (var s : PENDING_SUMMONS) if (s.casterId.equals(ownerId) && s.kind == kind) return true;
        return false;
    }

    static void trackRetainerAlly(RetainerKind kind, CastleMobEntities.RetainerAlly ally) {
        if (ally.getOwnerUUID() == null) return;
        UUID ownerId = ally.getOwnerUUID();
        if (dismissOnLoad(ally)) return;
        var map = ACTIVE_RETAINER_ALLIES.computeIfAbsent(kind, k -> new HashMap<>());
        UUID existing = map.get(ownerId);
        if (existing == null || !existing.equals(ally.getUUID())) {
            map.put(ownerId, ally.getUUID());
            if (ally.level() instanceof ServerLevel sl) {
                var sp = sl.getServer().getPlayerList().getPlayer(ownerId);
                if (sp != null) Solarion.persisted(sp).putUUID(kind.persistKey, ally.getUUID());
            }
        }
    }

    static void onRetainerAllyDied(RetainerKind kind, CastleMobEntities.RetainerAlly ally) {
        if (ally.getOwnerUUID() == null) return;
        UUID ownerId = ally.getOwnerUUID();
        var map = ACTIVE_RETAINER_ALLIES.get(kind);
        if (map != null && ally.getUUID().equals(map.get(ownerId))) map.remove(ownerId);
        if (ally.level() instanceof ServerLevel sl) {
            var sp = sl.getServer().getPlayerList().getPlayer(ownerId);
            if (sp != null) {
                var root = Solarion.persisted(sp);
                if (root.hasUUID(kind.persistKey) && ally.getUUID().equals(root.getUUID(kind.persistKey))) {
                    root.remove(kind.persistKey);
                }
                sp.displayClientMessage(Component.translatable("message.solarion.retainer_fallen", ally.getDisplayName()), true);
            }
        }
    }

    private static LivingEntity findActiveRetainer(net.minecraft.server.MinecraftServer server, ServerPlayer owner, RetainerKind kind) {
        if (kind == RetainerKind.SATARAT) return findActiveSatarat(server, owner);
        var map = ACTIVE_RETAINER_ALLIES.computeIfAbsent(kind, k -> new HashMap<>());
        UUID allyId = map.get(owner.getUUID());
        if (allyId == null) {
            var root = Solarion.persisted(owner);
            if (root.hasUUID(kind.persistKey)) allyId = root.getUUID(kind.persistKey);
        }
        if (allyId == null) return null;
        for (ServerLevel lvl : server.getAllLevels()) {
            var ent = lvl.getEntity(allyId);
            if (ent instanceof CastleMobEntities.RetainerAlly ally && ally.isAlive()
                    && ally.retainerKind() == kind && owner.getUUID().equals(ally.getOwnerUUID())) {
                map.put(owner.getUUID(), allyId);
                return ally;
            }
        }
        map.remove(owner.getUUID());
        Solarion.persisted(owner).remove(kind.persistKey);
        return null;
    }

    private static void spawnRetainerSwirl(ServerLevel level, RetainerKind kind, Vec3 pos, long now, double frac) {
        switch (kind) {
            case ABYSSAL_DEMON -> {
                var redFlame = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.98f, 0.14f, 0.08f), 1.45f);
                var ember = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1.0f, 0.36f, 0.08f), 1.25f);
                for (int i = 0; i < 4; i++) {
                    double a = now * 0.20 + i * (Math.PI * 0.5);
                    double r = 2.3 * (1.0 - 0.50 * frac);
                    double px = pos.x + Math.cos(a) * r;
                    double py = pos.y + 0.2 + frac * 1.6;
                    double pz = pos.z + Math.sin(a) * r;
                    level.sendParticles(ParticleTypes.FLAME, px, py, pz, 2, 0.08, 0.14, 0.08, 0.03);
                    level.sendParticles(redFlame, px, py + 0.15, pz, 2, 0.10, 0.15, 0.10, 0.02);
                    if (i % 2 == 0) level.sendParticles(ember, px, py + 0.35, pz, 1, 0.12, 0.18, 0.12, 0.02);
                }
                if (now % 4 == 0) level.sendParticles(ParticleTypes.LAVA, pos.x, pos.y + 0.5 + frac, pos.z, 2, 0.45, 0.3, 0.45, 0.05);
            }
            case GUAPAL -> {
                var purpleGlow = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.76f, 0.30f, 1.0f), 1.15f);
                var lilacSpark = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.95f, 0.78f, 1.0f), 0.85f);
                for (int i = 0; i < 4; i++) {
                    double a = -now * 0.18 + i * (Math.PI * 0.5);
                    double r = 2.1 * (1.0 - 0.52 * frac);
                    double px = pos.x + Math.cos(a) * r;
                    double py = pos.y + 0.3 + frac * 1.5;
                    double pz = pos.z + Math.sin(a) * r;
                    level.sendParticles(ParticleTypes.WITCH, px, py, pz, 2, 0.12, 0.15, 0.12, 0.04);
                    level.sendParticles(purpleGlow, px, py + 0.12, pz, 1, 0.10, 0.12, 0.10, 0.02);
                    if (now % 4 == 0 && i % 2 == 0) {
                        level.sendParticles(lilacSpark, px, py + 0.25, pz, 1, 0.18, 0.22, 0.18, 0.03);
                        level.sendParticles(ParticleTypes.END_ROD, px, py + 0.2, pz, 1, 0.06, 0.06, 0.06, 0.01);
                    }
                }
            }
            case AGRA -> {
                var bloodAura = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.88f, 0.06f, 0.22f), 1.55f);
                var roseAura = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1.0f, 0.28f, 0.44f), 1.25f);
                for (int i = 0; i < 5; i++) {
                    double a = now * 0.14 + i * (Math.PI * 2.0 / 5.0);
                    double r = 2.0 * (1.0 - 0.42 * frac);
                    double px = pos.x + Math.cos(a) * r;
                    double py = pos.y + 0.15 + frac * 1.7 + Math.sin(now * 0.25 + i) * 0.18;
                    double pz = pos.z + Math.sin(a) * r;
                    level.sendParticles(bloodAura, px, py, pz, 2, 0.10, 0.20, 0.10, 0.02);
                    level.sendParticles(roseAura, px, py + 0.2, pz, 1, 0.12, 0.16, 0.12, 0.02);
                    if (i % 2 == 0) level.sendParticles(HereticForest.CRIMSON_GLYPH.get(), px, py + 0.1, pz, 1, 0.06, 0.08, 0.06, 0.02);
                }
                if (now % 4 == 0) level.sendParticles(ParticleTypes.CRIMSON_SPORE, pos.x, pos.y + 0.8 + frac * 0.6, pos.z, 3, 0.55, 0.45, 0.55, 0.03);
            }
            default -> {
                for (int i = 0; i < 4; i++) {
                    double a = (now * 0.16) + i * (Math.PI * 0.5);
                    double r = 2.1 * (1.0 - 0.55 * frac);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE,
                            pos.x + Math.cos(a) * r, pos.y + 0.15 + frac * 0.9, pos.z + Math.sin(a) * r,
                            1, 0, 0.05, 0, 0.01);
                    level.sendParticles(ParticleTypes.SQUID_INK,
                            pos.x + Math.cos(a) * r * 0.85, pos.y + 0.25 + frac * 0.6, pos.z + Math.sin(a) * r * 0.85,
                            1, 0, 0.06, 0, 0.02);
                }
                if (now % 4 == 0) {
                    level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(
                                    new org.joml.Vector3f(1.0f, 0.88f, 0.28f), 1.0f),
                            pos.x, pos.y + 0.7 + frac * 0.5, pos.z, 2, 0.35, 0.25, 0.35, 0.02);
                }
            }
        }
    }

    static void spawnRetainerBurst(ServerLevel level, RetainerKind kind, Vec3 pos) {
        switch (kind) {
            case ABYSSAL_DEMON -> {
                level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 48, 0.75, 1.0, 0.75, 0.12);
                level.sendParticles(ParticleTypes.LAVA, pos.x, pos.y + 0.4, pos.z, 18, 0.65, 0.75, 0.65, 0.1);
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.98f, 0.14f, 0.08f), 1.8f),
                        pos.x, pos.y + 0.3, pos.z, 36, 0.85, 0.95, 0.85, 0.08);
            }
            case GUAPAL -> {
                level.sendParticles(ParticleTypes.WITCH, pos.x, pos.y, pos.z, 48, 0.65, 0.95, 0.65, 0.12);
                level.sendParticles(ParticleTypes.DRAGON_BREATH, pos.x, pos.y + 0.2, pos.z, 32, 0.6, 0.8, 0.6, 0.08);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.5, pos.z, 20, 0.55, 0.75, 0.55, 0.08);
            }
            case AGRA -> {
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.88f, 0.06f, 0.22f), 1.8f),
                        pos.x, pos.y + 0.3, pos.z, 48, 0.75, 0.95, 0.75, 0.08);
                level.sendParticles(HereticForest.CRIMSON_GLYPH.get(), pos.x, pos.y + 0.4, pos.z, 28, 0.65, 0.85, 0.65, 0.08);
                level.sendParticles(ParticleTypes.CRIMSON_SPORE, pos.x, pos.y + 0.5, pos.z, 32, 0.7, 0.9, 0.7, 0.06);
            }
            case ELISABETH -> {
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.95f, 0.08f, 0.24f), 2.0f),
                        pos.x, pos.y + 0.5, pos.z, 42, 0.75, 1.15, 0.75, 0.08);
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.68f, 0.22f, 0.98f), 1.6f),
                        pos.x, pos.y + 0.5, pos.z, 28, 0.65, 1.0, 0.65, 0.08);
                level.sendParticles(HereticForest.CRIMSON_GLYPH.get(), pos.x, pos.y + 0.6, pos.z, 26, 0.65, 0.95, 0.65, 0.06);
            }
            default -> {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 36, 0.55, 0.45, 0.55, 0.08);
                level.sendParticles(ParticleTypes.SQUID_INK, pos.x, pos.y, pos.z, 24, 0.45, 0.45, 0.45, 0.06);
            }
        }
    }

    private static void spawnElisabethRiftSwirl(ServerLevel level, Vec3 groundPos, double skyY, long now, double frac) {
        var violet = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.68f, 0.22f, 0.98f), 1.5f);
        var crimson = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.95f, 0.10f, 0.26f), 1.6f);
        for (int i = 0; i < 4; i++) {
            double a = now * 0.22 + i * (Math.PI * 0.5);
            double r = 2.4 * (1.0 - 0.55 * frac);
            double px = groundPos.x + Math.cos(a) * r;
            double pz = groundPos.z + Math.sin(a) * r;
            level.sendParticles(i % 2 == 0 ? crimson : violet, px, skyY - 0.35, pz, 1, 0.08, 0.12, 0.08, 0.02);
            if (frac > 0.3) {
                double py = net.minecraft.util.Mth.lerp(Math.random(), groundPos.y + 0.2, skyY);
                level.sendParticles(HereticForest.CRIMSON_GLYPH.get(), groundPos.x + Math.cos(a) * 0.7, py, groundPos.z + Math.sin(a) * 0.7, 1, 0.05, 0.08, 0.05, 0.02);
            }
        }
    }

    static void dismissElisabethAlly(ServerPlayer player) {
        if (player == null) return;
        UUID ownerId = player.getUUID();
        PENDING_SUMMONS.removeIf(s -> s.casterId.equals(ownerId) && s.kind == RetainerKind.ELISABETH);
        var ent = findActiveRetainer(player.server, player, RetainerKind.ELISABETH);
        if (ent instanceof CastleMobEntities.RetainerAlly ally && ally.isAlive()) {
            if (ally.level() instanceof ServerLevel sl) {
                sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.06f, 0.03f, 0.08f), 2.1f),
                        ally.getX(), ally.getY() + 1.2, ally.getZ(), 28, 0.65, 1.0, 0.65, 0.04);
                sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), ally.getX(), ally.getY() + 1.2, ally.getZ(), 18, 0.55, 0.9, 0.55, 0.05);
                sl.playSound(null, ally.getX(), ally.getY() + 1.0, ally.getZ(),
                        CastleMobs.sound("queens_rose_detransform"), net.minecraft.sounds.SoundSource.PLAYERS,
                        Math.max(0.95f, MagicConfig.EFFECT_VOLUME.get().floatValue()), 1.05f);
            }
            ally.discard();
        }
        var map = ACTIVE_RETAINER_ALLIES.get(RetainerKind.ELISABETH);
        if (map != null) map.remove(ownerId);
        Solarion.persisted(player).remove(RetainerKind.ELISABETH.persistKey);
    }

    private static void finishRetainerSummon(ServerPlayer caster, PendingSummon sum) {
        if (findActiveRetainer(sum.level.getServer(), caster, sum.kind) != null) return;
        if (sum.kind == RetainerKind.ELISABETH) {
            var queen = CastleMobs.ELISABETH_ALLY.get().create(sum.level);
            if (queen == null) return;
            double spawnY = Math.max(sum.pos.y + 0.5, sum.skyY - 1.1);
            queen.moveTo(sum.pos.x, spawnY, sum.pos.z, caster.getYRot() + 180f, 0f);
            queen.setTame(true);
            queen.setOwnerUUID(caster.getUUID());
            queen.setOrderedToSit(false);
            if (sum.level.addFreshEntity(queen)) {
                trackRetainerAlly(RetainerKind.ELISABETH, queen);
                queen.beginRiftDescent(sum.pos.y);
                spawnRetainerBurst(sum.level, RetainerKind.ELISABETH, queen.position().add(0, 1.3, 0));
                sum.level.playSound(null, queen.getX(), queen.getY() + 1.2, queen.getZ(),
                        CastleMobs.sound("elisabeth_mist_appear"), net.minecraft.sounds.SoundSource.PLAYERS,
                        Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f), 0.94f);
                caster.displayClientMessage(Component.translatable("message.solarion.elisabeth_summoned"), true);
            }
            return;
        }
        CastleMobEntities.RetainerAlly ally = switch (sum.kind) {
            case ABYSSAL_DEMON -> CastleMobs.ABYSSAL_DEMON_ALLY.get().create(sum.level);
            case GUAPAL -> CastleMobs.GUAPAL_ALLY.get().create(sum.level);
            case AGRA -> CastleMobs.AGRA_ALLY.get().create(sum.level);
            default -> null;
        };
        if (ally == null) return;
        double y = sum.pos.y + (sum.kind == RetainerKind.GUAPAL ? 1.1 : sum.kind == RetainerKind.AGRA ? 0.55 : 0.0);
        ally.moveTo(sum.pos.x, y, sum.pos.z, caster.getYRot() + 180f, 0f);
        ally.setTame(true);
        ally.setOwnerUUID(caster.getUUID());
        ally.setOrderedToSit(false);
        if (sum.level.addFreshEntity(ally)) {
            trackRetainerAlly(sum.kind, ally);
            spawnRetainerBurst(sum.level, sum.kind, sum.pos.add(0, ally.getBbHeight() * 0.5, 0));
            String sfx = switch (sum.kind) {
                case ABYSSAL_DEMON -> "demon_slam";
                case GUAPAL -> "guapal_scythe";
                default -> "agra_cast";
            };
            sum.level.playSound(null, sum.pos.x, sum.pos.y, sum.pos.z,
                    CastleMobs.sound(sfx), net.minecraft.sounds.SoundSource.PLAYERS,
                    MagicConfig.EFFECT_VOLUME.get().floatValue(), 0.95f);
            caster.displayClientMessage(Component.translatable("message.solarion.walpurgis_summoned"), true);
        }
    }

    private static void sendSummonSigilNearby(ServerLevel server, ServerPlayer caster, String sigilId, Vec3 pos, long now, long seed) {
        var pkt = new SigilStart(sigilId, now, -1, pos, caster.getYRot(), 0f, seed);
        for (var viewer : server.players()) {
            if (viewer.position().closerThan(pos, 64)) PlayerSync.startCircle(viewer, pkt);
        }
    }

    private static void finishSataratSummon(ServerPlayer caster, PendingSummon sum) {
        if (findActiveSatarat(sum.level.getServer(), caster) != null) return;
        var ally = CastleMobs.SATARAT_ALLY.get().create(sum.level);
        if (ally == null) return;
        ally.moveTo(sum.pos.x, sum.pos.y, sum.pos.z, caster.getYRot() + 180f, 0f);
        ally.setTame(true);
        ally.setOwnerUUID(caster.getUUID());
        ally.setOrderedToSit(false);
        if (sum.level.addFreshEntity(ally)) {
            ACTIVE_SATARAT_ALLIES.put(caster.getUUID(), ally.getUUID());
            Solarion.persisted(caster).putUUID(SATARAT_ALLY_KEY, ally.getUUID());
            Solarion.persisted(caster).putBoolean(GROUP_SUMMON, sum.group);
            sum.level.sendParticles(ParticleTypes.LARGE_SMOKE, sum.pos.x, sum.pos.y + 0.5, sum.pos.z, 36, 0.55, 0.45, 0.55, 0.08);
            sum.level.sendParticles(ParticleTypes.SQUID_INK, sum.pos.x, sum.pos.y + 0.5, sum.pos.z, 24, 0.45, 0.45, 0.45, 0.06);
            sum.level.playSound(null, sum.pos.x, sum.pos.y, sum.pos.z,
                    CastleMobs.sound("satarat_mirage"), net.minecraft.sounds.SoundSource.PLAYERS,
                    MagicConfig.EFFECT_VOLUME.get().floatValue(), 0.9f);
            caster.displayClientMessage(Component.translatable("message.solarion.satarat_summoned"), true);
        }
    }

    @SubscribeEvent public static void onPlayerChangedDimension(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var dest = player.serverLevel();
        for (RetainerKind kind : RetainerKind.values()) {
            if (kind == RetainerKind.SATARAT) continue;
            var ent = findActiveRetainer(player.server, player, kind);
            if (!(ent instanceof CastleMobEntities.RetainerAlly oldAlly) || oldAlly.level() == dest
                    || SummonOrders.waiting(oldAlly)) continue;
            float hp = oldAlly.getHealth();
            oldAlly.discard();
            CastleMobEntities.RetainerAlly moved = switch (kind) {
                case ABYSSAL_DEMON -> CastleMobs.ABYSSAL_DEMON_ALLY.get().create(dest);
                case GUAPAL -> CastleMobs.GUAPAL_ALLY.get().create(dest);
                case AGRA -> CastleMobs.AGRA_ALLY.get().create(dest);
                case ELISABETH -> CastleMobs.ELISABETH_ALLY.get().create(dest);
                default -> null;
            };
            if (moved == null) continue;
            moved.moveTo(player.getX() + 1.5 * (kind.ordinal() - 2), player.getY() + 0.5, player.getZ() + 1.5, player.getYRot(), 0f);
            moved.setTame(true);
            moved.setOwnerUUID(player.getUUID());
            SummonOrders.apply(moved, SummonOrders.order(oldAlly));
            moved.setHealth(Math.min(moved.getMaxHealth(), Math.max(1f, hp)));
            if (dest.addFreshEntity(moved)) trackRetainerAlly(kind, moved);
        }
        var existing = findActiveSatarat(player.server, player);
        if (existing == null || existing.level() == dest || SummonOrders.waiting(existing)) return;
        float hp = existing.getHealth();
        if (existing.level() instanceof ServerLevel oldLevel) existing.clearClones(oldLevel);
        existing.discard();
        var moved = CastleMobs.SATARAT_ALLY.get().create(dest);
        if (moved == null) return;
        moved.moveTo(player.getX() + 1.5, player.getY(), player.getZ() + 1.5, player.getYRot(), 0f);
        moved.setTame(true);
        moved.setOwnerUUID(player.getUUID());
        SummonOrders.apply(moved, SummonOrders.order(existing));
        moved.setHealth(Math.min(moved.getMaxHealth(), Math.max(1f, hp)));
        if (dest.addFreshEntity(moved)) {
            ACTIVE_SATARAT_ALLIES.put(player.getUUID(), moved.getUUID());
            Solarion.persisted(player).putUUID(SATARAT_ALLY_KEY, moved.getUUID());
        }
    }

    private static void detonateDemonPillar(net.minecraft.server.MinecraftServer server, PendingPillar pillar) {
        var caster = server.getPlayerList().getPlayer(pillar.casterId);
        if (caster == null || caster.level() != pillar.level) return;
        double r = pillar.radius;
        var box = new net.minecraft.world.phys.AABB(
                pillar.groundPos.x - r, pillar.groundPos.y - 2.0, pillar.groundPos.z - r,
                pillar.groundPos.x + r, pillar.groundPos.y + pillar.skyHeight + 3.0, pillar.groundPos.z + r);
        HereticVfxEntity.demonPillar(pillar.level, pillar.groundPos, (float) r, (float) pillar.skyHeight);
        pillar.level.playSound(null, pillar.groundPos.x, pillar.groundPos.y, pillar.groundPos.z,
                HereticForest.sound("elder_vampire_nova"), net.minecraft.sounds.SoundSource.PLAYERS,
                MagicConfig.EFFECT_VOLUME.get().floatValue(), 0.85f);
        pillar.level.playSound(null, pillar.groundPos.x, pillar.groundPos.y, pillar.groundPos.z,
                CastleMobs.sound("demon_slam"), net.minecraft.sounds.SoundSource.PLAYERS,
                MagicConfig.EFFECT_VOLUME.get().floatValue(), 0.78f);
        var src = caster.damageSources().indirectMagic(caster, caster);
        for (LivingEntity target : pillar.level.getEntitiesOfClass(LivingEntity.class, box,
                e -> FormBehaviors.validTarget(caster, e)
                        && e.position().subtract(pillar.groundPos).horizontalDistance() <= r)) {
            float dmg = (float) (pillar.damage * Encounters.factor(target, PlayerData.Affinity.CHAOS) * Passives.power(caster));
            if (dmg > 0f) BranchEffects.chaos(caster,target,src,dmg);
        }
    }

    static void swing(ServerPlayer p) {
        if (p == null || !p.isAlive() || p.isSpectator() || Form.active(p)) return;
        var main = p.getMainHandItem();
        if (!isCustomSwing(main)) return;
        long now = p.level().getGameTime();
        if (now < SWINGS.getOrDefault(p, 0L)) return;

        var cfg = CastleMobs.CFG.rewards();
        if (main.is(CastleMobs.GUAPAL_SCYTHE.get())) {
            SWINGS.put(p, now + (long) Math.ceil(20.0 / cfg.guapalScytheSpeed()));
            p.resetAttackStrengthTicker();
            p.swing(InteractionHand.MAIN_HAND, true);
            reaperCleave(p, cfg);
        } else if (main.is(CastleMobs.DEMON_HEART_GREATSWORD.get())) {
            SWINGS.put(p, now + (long) Math.ceil(20.0 / cfg.demonGreatswordSpeed()));
            p.resetAttackStrengthTicker();
            p.swing(InteractionHand.MAIN_HAND, true);
            hellfireSlam(p, cfg);
        } else if (main.is(CastleMobs.CRIMSON_WING_FAN.get())) {
            SWINGS.put(p, now + (long) Math.ceil(20.0 / cfg.crimsonFanSpeed()));
            p.resetAttackStrengthTicker();
            p.swing(InteractionHand.MAIN_HAND, true);
            crimsonFanSweep(p, cfg);
        } else if (main.is(StoneCave.CRYSTAL_GOLEM_GAUNTLET.get())) {
            var gcfg = GolemRules.DATA.gauntlet();
            SWINGS.put(p, now + (long) Math.ceil(20.0 / gcfg.speed()));
            p.resetAttackStrengthTicker();
            p.swing(InteractionHand.MAIN_HAND, true);
            gauntletPunch(p, gcfg);
        }
    }

    private static void gauntletPunch(ServerPlayer p, GolemRules.GauntletSpec cfg) {
        double reachScale = AffinityScaling.range(Solarion.get(p), PlayerData.Affinity.SPACE) * ForgeGear.reach(p.getMainHandItem());
        double reach = cfg.reach() * reachScale;
        double minDot = Math.cos(Math.toRadians(cfg.sweepDegrees() * 0.5));
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot()).normalize();
        Vec3 eye = p.getEyePosition();
        ServerLevel server = p.serverLevel();
        for (LivingEntity mob : server.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach),
                e -> FormBehaviors.validTarget(p, e)
                        && e.getBoundingBox().distanceToSqr(eye) <= reach * reach
                        && p.hasLineOfSight(e))) {
            Vec3 delta = mob.position().subtract(p.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() > 1e-4 && delta.normalize().dot(forward) < minDot) continue;
            float dmg = AffinityScaling.damage(p, mob, PlayerData.Affinity.SPACE, cfg.damage());
            if (dmg > 0f && mob.hurt(p.damageSources().playerAttack(p), dmg)) {
                Vec3 push = delta.lengthSqr() > 1e-4 ? delta.normalize() : forward;
                mob.knockback(cfg.knockback(), -push.x, -push.z);
                mob.setDeltaMovement(mob.getDeltaMovement().add(0, 0.22, 0));
            }
        }
        Vec3 impact = p.position().add(forward.scale(2.1));
        server.sendParticles(StoneCave.RESONANCE.get(), impact.x, impact.y + 1.0, impact.z, 0, 1.85, 0, 1, 1);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, impact.x, impact.y + 1.1, impact.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.FLASH, impact.x, impact.y + 1.1, impact.z, 1, 0, 0, 0, 0);
        server.playSound(null, impact.x, impact.y, impact.z, net.minecraft.sounds.SoundEvents.IRON_GOLEM_ATTACK,
                net.minecraft.sounds.SoundSource.PLAYERS, 1.4f, 0.9f);
        server.playSound(null, impact.x, impact.y, impact.z, net.minecraft.sounds.SoundEvents.AMETHYST_CLUSTER_BREAK,
                net.minecraft.sounds.SoundSource.PLAYERS, 1.3f, 1.05f);
    }

    private static void crimsonFanSweep(ServerPlayer p, CastleMobsRules.RewardSpec cfg) {
        double reachScale = AffinityScaling.range(Solarion.get(p), PlayerData.Affinity.CHAOS) * ForgeGear.reach(p.getMainHandItem());
        double reach = cfg.crimsonFanSweepReach() * reachScale;
        double minDot = Math.cos(Math.toRadians(cfg.crimsonFanSweepDegrees() * 0.5));
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 eye = p.getEyePosition();
        ServerLevel server = p.serverLevel();
        for (LivingEntity mob : server.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach),
                e -> FormBehaviors.validTarget(p, e)
                        && e.getBoundingBox().distanceToSqr(eye) <= reach * reach
                        && p.hasLineOfSight(e))) {
            Vec3 delta = mob.position().subtract(p.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() > 1e-4 && delta.normalize().dot(forward) < minDot) continue;
            float dmg = AffinityScaling.damage(p, mob, PlayerData.Affinity.CHAOS, cfg.crimsonFanMeleeDamage());
            if (dmg > 0f && mob.hurt(p.damageSources().playerAttack(p), dmg)) {
                Vec3 push = delta.lengthSqr() > 1e-4 ? delta.normalize() : forward;
                mob.knockback(0.45, -push.x, -push.z);
            }
        }
        HereticVfxEntity.spawnFanSweep(server, p.position(), p.getYRot(), (float) reach, (float) cfg.crimsonFanSweepDegrees());
        server.playSound(null, p.getX(), p.getY() + 1.1, p.getZ(),
                CastleMobs.sound("satarat_slash"), net.minecraft.sounds.SoundSource.PLAYERS,
                Math.max(0.8f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 0.9f), 1.32f);
    }

    private static void reaperCleave(ServerPlayer p, CastleMobsRules.RewardSpec cfg) {
        double reachScale = AffinityScaling.range(Solarion.get(p), PlayerData.Affinity.CHAOS) * ForgeGear.reach(p.getMainHandItem());
        double reach = cfg.guapalScytheReach() * reachScale;
        double minDot = Math.cos(Math.toRadians(cfg.guapalScytheSweepDegrees() * 0.5));
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 eye = p.getEyePosition();
        ServerLevel server = p.serverLevel();
        for (LivingEntity mob : server.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach),
                e -> FormBehaviors.validTarget(p, e)
                        && e.getBoundingBox().distanceToSqr(eye) <= reach * reach
                        && p.hasLineOfSight(e))) {
            Vec3 delta = mob.position().subtract(p.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() > 1e-4 && delta.normalize().dot(forward) < minDot) continue;
            double base = cfg.guapalScytheDamage()
                    * (mob.getMobType() == MobType.UNDEAD ? cfg.guapalScytheUndeadMultiplier() : 1.0);
            float dmg = AffinityScaling.damage(p, mob, PlayerData.Affinity.CHAOS, base);
            if (dmg > 0f && mob.hurt(p.damageSources().playerAttack(p), dmg) && cfg.guapalScytheDebuffTicks() > 0) {
                mob.addEffect(BranchEffects.debuff(p,MobEffects.WITHER, cfg.guapalScytheDebuffTicks(), 0));
                mob.addEffect(BranchEffects.debuff(p,MobEffects.WEAKNESS, cfg.guapalScytheDebuffTicks(), 0));
            }
        }
        HereticVfxEntity.reaperSweep(server, eye.add(0, -0.35, 0), p.getYRot(),
                (float) reach, (float) cfg.guapalScytheSweepDegrees());
        CastleMobs.playSound(p, "guapal_scythe");
    }

    private static void hellfireSlam(ServerPlayer p, CastleMobsRules.RewardSpec cfg) {
        double reachScale = AffinityScaling.range(Solarion.get(p), PlayerData.Affinity.NATURE) * ForgeGear.reach(p.getMainHandItem());
        double range = cfg.demonGreatswordLineRange() * reachScale;
        double width = cfg.demonGreatswordLineWidth() * reachScale;
        double halfWidth = width * 0.5;
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot()).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        ServerLevel server = p.serverLevel();
        for (LivingEntity mob : server.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range + 1.0),
                e -> FormBehaviors.validTarget(p, e))) {
            Vec3 delta = mob.position().subtract(p.position());
            if (delta.y < -1.8 || delta.y > 2.8) continue;
            Vec3 horiz = new Vec3(delta.x, 0, delta.z);
            double along = horiz.dot(forward);
            double side = Math.abs(horiz.dot(right));
            if (along < -0.4 || along > range || side > halfWidth) continue;
            float dmg = AffinityScaling.damage(p, mob, PlayerData.Affinity.NATURE, cfg.demonGreatswordDamage());
            if (dmg > 0f && mob.hurt(p.damageSources().playerAttack(p), dmg)) {
                mob.knockback(0.65, -forward.x, -forward.z);
                mob.setSecondsOnFire(2);
            }
        }
        HereticVfxEntity.hellfireLine(server, p.position(), p.getYRot(),
                (float) range, (float) width);
        CastleMobs.playSound(p, "demon_slam");
    }

    static void wireHandClient(Consumer<IClientItemExtensions> consumer) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                consumer.accept((IClientItemExtensions) CastleMobsClient.createWeaponHandExtension()));
    }

    // -----------------------------------------------------------------------
    // 1. アグラの黒枝杖 — SpellWand("black_branch") with R-key cycling & 4 abilities
    // -----------------------------------------------------------------------
    static final class AgraStaffItem extends SpellWand {
        AgraStaffItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC), "black_branch");
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var result = super.use(level, player, hand);
            if (result.getResult().consumesAction()) {
                if (!level.isClientSide && player instanceof ServerPlayer sp) {
                    CastleMobs.playSound(sp, "agra_cast");
                } else {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                            CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_STAFF_CAST, 9));
                }
            }
            return result;
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            wireHandClient(consumer);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 2. サタラトの幻影鈴 (unchanged in Stage 2)
    // -----------------------------------------------------------------------
    static final class SataratBellItem extends Item implements DebugItems.AbilityItem {
        SataratBellItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"mana_cost",cfg.sataratBellMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                Passives.spaceCast(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(player)) player.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"cooldown",cfg.sataratBellCooldownTicks())));
                BranchRuntime.bless(caster,caster,new MobEffectInstance(MobEffects.INVISIBILITY, BranchEffects.buff(data,cfg.sataratBellInvisTicks()), 0));
                BranchRuntime.bless(caster,caster,new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BranchEffects.buff(data,cfg.sataratBellSpeedTicks()), 1));
                server.sendParticles(ParticleTypes.LARGE_SMOKE, caster.getX(), caster.getY() + 0.8, caster.getZ(), 18, 0.4, 0.5, 0.4, 0.04);
                double r = cfg.sataratBellSlashRadius() * AffinityScaling.range(data, PlayerData.Affinity.SPACE) * ForgeGear.reach(stack);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(r),
                        e -> FormBehaviors.validTarget(caster, e) && caster.distanceToSqr(e) <= r * r)) {
                    float dmg = AffinityScaling.damage(caster, target, PlayerData.Affinity.SPACE, cfg.sataratBellSlashDamage() * ForgeGear.power(stack));
                    if (dmg > 0f) BranchEffects.hurt(caster,PlayerData.Affinity.SPACE,target,new ForgeGear.SkillHit(caster),dmg);
                }
                HereticVfxEntity.spawnSlashArc(server, caster.getEyePosition().add(0, -0.3, 0), caster.getYRot(), 0f,
                        (float) (3.0 * AffinityScaling.range(data, PlayerData.Affinity.SPACE) * ForgeGear.reach(stack)));
                CastleMobs.playSound(caster, "satarat_mirage");
            }
            if (level.isClientSide) {
                Vec3 dir = player.getLookAngle().multiply(1, 0, 1).normalize();
                player.setDeltaMovement(dir.scale(CastleMobs.CFG.rewards().sataratBellDashSpeed()).add(0, 0.16, 0));
            }
            player.swing(hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.satarat_bell", WeaponTooltip.power(stack,cfg.sataratBellSlashDamage()), WeaponTooltip.mana(stack,cfg.sataratBellMana())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"radius_ct",
                    WeaponTooltip.reach(stack,cfg.sataratBellSlashRadius()), WeaponTooltip.cooldown(stack,cfg.sataratBellCooldownTicks()));
        }
    }

    // -----------------------------------------------------------------------
    // 3. 死神の鎌 (Chaos) — horizontal cleave + wall-piercing 3D spinning scythe
    // -----------------------------------------------------------------------
    static final class GuapalScytheItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        GuapalScytheItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var cfg = CastleMobs.CFG.rewards();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Guapal scythe damage", cfg.guapalScytheDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Guapal scythe speed", cfg.guapalScytheSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            wireHandClient(consumer);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.guapalScytheMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                Vec3 look = caster.getLookAngle().normalize();
                double range = cfg.guapalScytheThrowRange() * AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);
                float dmg = (float) (cfg.guapalScytheThrowDamage() * AffinityScaling.power(data, PlayerData.Affinity.CHAOS) * ForgeGear.power(stack));
                int maxTicks = Math.max(40, (int) Math.ceil(range / cfg.guapalScytheThrowSpeed()) + 12);
                CastleProjectile.fire(server, caster, CastleProjectile.KIND_REAPER_SCYTHE, 0,
                        caster.getEyePosition().add(look.scale(0.95)), look,
                        dmg, cfg.guapalScytheThrowSpeed(),
                        maxTicks, cfg.guapalScytheDebuffTicks(), true, range);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(player)) player.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.guapalScytheCooldownTicks())));
                CastleMobs.playSound(caster, "guapal_scythe");
            }
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_SCYTHE_THROW, 10));
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.guapal_scythe",
                    WeaponTooltip.power(stack,cfg.guapalScytheThrowDamage()),
                    WeaponTooltip.reach(stack,cfg.guapalScytheThrowRange()),
                    WeaponTooltip.mana(stack,cfg.guapalScytheMana()),
                    WeaponTooltip.cooldown(stack,cfg.guapalScytheCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 4. 地獄の豪剣 (Nature) — overhead 5-block wave + downward radial plunge (60 dmg)
    // -----------------------------------------------------------------------
    static final class DemonGreatswordItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        DemonGreatswordItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var cfg = CastleMobs.CFG.rewards();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Demon greatsword damage", cfg.demonGreatswordDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Demon greatsword speed", cfg.demonGreatswordSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            wireHandClient(consumer);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"mana_cost",cfg.demonGreatswordMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                double r = cfg.demonGreatswordWaveRadius() * AffinityScaling.range(data, PlayerData.Affinity.NATURE) * ForgeGear.reach(stack);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(r),
                        e -> FormBehaviors.validTarget(caster, e) && caster.distanceToSqr(e) <= r * r)) {
                    float dmg = AffinityScaling.damage(caster, target, PlayerData.Affinity.NATURE, cfg.demonGreatswordWaveDamage() * ForgeGear.power(stack));
                    if (dmg > 0f) BranchEffects.hurt(caster,PlayerData.Affinity.NATURE,target,new ForgeGear.SkillHit(caster),dmg);
                    Vec3 push = target.position().subtract(caster.position()).multiply(1, 0, 1);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize();
                        target.knockback(cfg.demonGreatswordWaveKnockback(), -push.x, -push.z);
                        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.32, 0));
                    }
                    target.setSecondsOnFire(5);
                }
                HereticVfxEntity.hellfireRadial(server, caster.position(), (float) r);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(player)) player.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"cooldown",cfg.demonGreatswordCooldownTicks())));
                CastleMobs.playSound(caster, "demon_slam");
            }
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_SWORD_PLUNGE, 16));
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.demon_heart_greatsword",
                    WeaponTooltip.reach(stack,cfg.demonGreatswordLineRange()),
                    WeaponTooltip.power(stack,cfg.demonGreatswordWaveDamage()),
                    WeaponTooltip.mana(stack,cfg.demonGreatswordMana()),
                    WeaponTooltip.cooldown(stack,cfg.demonGreatswordCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"radius",
                    WeaponTooltip.reach(stack,cfg.demonGreatswordWaveRadius()));
        }
    }

    // -----------------------------------------------------------------------
    // 5. Stage 3 Material Drop Items (破れた魔導書 / ヴァンパイアの牙)
    // -----------------------------------------------------------------------
    static final class CastleMaterialItem extends Item {
        private final String tooltipKey;

        CastleMaterialItem(String tooltipKey) {
            this(tooltipKey, Rarity.UNCOMMON);
        }

        CastleMaterialItem(String tooltipKey, Rarity rarity) {
            super(new Properties().rarity(rarity));
            this.tooltipKey = tooltipKey;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(tooltipKey));
        }
    }

    // -----------------------------------------------------------------------
    // 6. 黒騎士の剣 — Vanilla left-click sword (10 dmg, durability) + Right-click purple Chaos wave
    // -----------------------------------------------------------------------
    static final class DarkKnightSwordItem extends net.minecraft.world.item.SwordItem implements DebugItems.AbilityItem {
        private static final net.minecraft.world.item.Tier TIER = new net.minecraft.world.item.Tier() {
            @Override public int getUses() { return CastleMobs.CFG.rewards().darkKnightSwordDurability(); }
            @Override public float getSpeed() { return 8.0f; }
            @Override public float getAttackDamageBonus() { return 0.0f; }
            @Override public int getLevel() { return 3; }
            @Override public int getEnchantmentValue() { return 14; }
            @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
                return net.minecraft.world.item.crafting.Ingredient.of(HereticForest.SILVER_INGOT.get());
            }
        };

        DarkKnightSwordItem() {
            super(TIER,
                    (int) Math.round(CastleMobs.CFG.rewards().darkKnightSwordDamage()) - 1,
                    (float) (CastleMobs.CFG.rewards().darkKnightSwordSpeed() - 4.0),
                    new Properties().rarity(Rarity.RARE));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.darkKnightSwordMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                Vec3 look = caster.getLookAngle().normalize();
                double range = cfg.darkKnightSwordWaveRange() * AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);
                float dmg = (float) (cfg.darkKnightSwordWaveDamage() * AffinityScaling.power(data, PlayerData.Affinity.CHAOS) * ForgeGear.power(stack));
                int maxTicks = Math.max(20, (int) Math.ceil(range / cfg.darkKnightSwordWaveSpeed()) + 6);
                CastleProjectile.fire(server, caster, CastleProjectile.KIND_DARK_SLASH, 0,
                        caster.getEyePosition().add(look.scale(0.85)), look,
                        dmg, cfg.darkKnightSwordWaveSpeed(),
                        maxTicks, 0, true, range);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(player)) player.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.darkKnightSwordCooldownTicks())));
                stack.hurtAndBreak(1, caster, p -> p.broadcastBreakEvent(hand));
                CastleMobs.playSound(caster, "dark_knight_slash");
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.dark_knight_sword",
                    WeaponTooltip.power(stack,cfg.darkKnightSwordWaveDamage()),
                    WeaponTooltip.mana(stack,cfg.darkKnightSwordMana()),
                    WeaponTooltip.cooldown(stack,cfg.darkKnightSwordCooldownTicks())));
            WeaponTooltip.extra(lines,stack,"distance",
                    WeaponTooltip.reach(stack,cfg.darkKnightSwordWaveRange()));
        }
    }

    // -----------------------------------------------------------------------
    // 7. 紅 (Kurenai) — Unbreakable twin blood blades morphing into a blood greatbow
    // -----------------------------------------------------------------------
    static final class KurenaiItem extends Item implements DebugItems.AbilityItem {
        private final Multimap<Attribute, AttributeModifier> modifiers;

        KurenaiItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var cfg = CastleMobs.CFG.rewards();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Kurenai melee damage", cfg.kurenaiMeleeDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Kurenai melee speed", cfg.kurenaiSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
            return net.minecraft.world.item.UseAnim.BOW;
        }

        @Override public int getUseDuration(ItemStack stack) {
            return 72000;
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer sp && Form.active(sp)) {
                return InteractionResultHolder.fail(stack);
            }
            if (level.isClientSide && FormClient.active()) return InteractionResultHolder.fail(stack);
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
            if (!(living instanceof ServerPlayer caster) || !(level instanceof ServerLevel server)) return;
            int used = getUseDuration(stack) - timeLeft;
            if (used < 8 || !caster.isAlive() || caster.isSpectator() || Form.active(caster)) return;
            if (caster.getCooldowns().isOnCooldown(this)) return;
            var cfg = CastleMobs.CFG.rewards();
            var data = Solarion.get(caster);
            var magic = MagicState.get(caster);
            var price = AffinityScaling.price(caster, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.kurenaiBowMana()));
            if (magic.mana() < price.cost()) {
                caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                return;
            }
            Vec3 look = caster.getLookAngle().normalize();
            double reachScale = AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);
            double range = cfg.kurenaiBowRange() * reachScale;
            double aoeRadius = cfg.kurenaiBowRadius() * reachScale;
            float dmg = (float) (cfg.kurenaiBowDamage() * AffinityScaling.power(data, PlayerData.Affinity.CHAOS) * ForgeGear.power(stack));
            int maxTicks = Math.max(20, (int) Math.ceil(range / cfg.kurenaiBowSpeed()) + 6);
            CastleProjectile.fire(server, caster, CastleProjectile.KIND_BLOOD_ARROW, 0,
                    caster.getEyePosition().add(look.scale(0.8)), look,
                    dmg, cfg.kurenaiBowSpeed(),
                    maxTicks, 0, true, range, aoeRadius);
            price.apply(caster);
            magic.spendForm(price.cost()).commit(caster);
            if(!DebugItems.unlimited(caster)) caster.getCooldowns().addCooldown(this,
                    AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.kurenaiBowCooldownTicks())));
            HereticForest.playSound(caster, "vampire_knife_cast");
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.kurenai",
                    ForgeGear.number(cfg.kurenaiMeleeDamage()*ForgeGear.attack(stack)),
                    WeaponTooltip.power(stack,cfg.kurenaiBowDamage()),
                    WeaponTooltip.reach(stack,cfg.kurenaiBowRadius()),
                    WeaponTooltip.mana(stack,cfg.kurenaiBowMana()),
                    WeaponTooltip.cooldown(stack,cfg.kurenaiBowCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"distance",
                    WeaponTooltip.reach(stack,cfg.kurenaiBowRange()));
        }
    }

    // -----------------------------------------------------------------------
    // 8. レッドクリスタル — 12m ritual circle, 1s delay, 10 true dmg + 5s crystal freeze & armor shred
    // -----------------------------------------------------------------------
    static final class RedCrystalItem extends Item implements DebugItems.AbilityItem {
        RedCrystalItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.redCrystalMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(caster)) caster.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.redCrystalCooldownTicks())));
                long now = server.getGameTime();
                double radius = cfg.redCrystalRadius() * AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);
                float damage = (float) (cfg.redCrystalDamage() * AffinityScaling.power(data, PlayerData.Affinity.CHAOS) * ForgeGear.power(stack));
                PlayerSync.startCircle(caster, new SigilStart("red_crystal_domain", now, caster.getId(),
                        caster.position(), caster.getYRot(), 0f, caster.getUUID().getLeastSignificantBits() ^ now));
                PENDING_DOMAINS.add(new PendingDomain(server, caster.getUUID(), caster.position(),
                        radius, damage,
                        BranchEffects.duration(data,PlayerData.Affinity.CHAOS,cfg.redCrystalFreezeTicks()),
                        cfg.redCrystalArmorReduction()*BranchEffects.curse(data),
                        1+(cfg.redCrystalDamageTakenMultiplier()-1)*BranchEffects.curse(data), now + cfg.redCrystalDelayTicks()));
                HereticForest.playSound(caster, "elder_vampire_sigil");
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.red_crystal",
                    WeaponTooltip.reach(stack,cfg.redCrystalRadius()),
                    WeaponTooltip.power(stack,cfg.redCrystalDamage()),
                    cfg.redCrystalFreezeTicks() / 20,
                    WeaponTooltip.mana(stack,cfg.redCrystalMana()),
                    WeaponTooltip.cooldown(stack,cfg.redCrystalCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 9. 魔人の魔導書 (Demon Grimoire) — Chaos overhead 6-layer circle (2s) + crimson light pillar (90 dmg)
    // -----------------------------------------------------------------------
    static final class DemonGrimoireItem extends Item implements DebugItems.AbilityItem {
        DemonGrimoireItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                double range = cfg.demonGrimoireRange() * AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);
                double minCos = Math.cos(Math.toRadians(cfg.demonGrimoireAimDegrees()));
                Vec3 eye = caster.getEyePosition();
                Vec3 look = caster.getLookAngle();
                LivingEntity target = server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
                                e -> FormBehaviors.validTarget(caster, e)
                                        && caster.distanceToSqr(e) <= range * range
                                        && caster.hasLineOfSight(e))
                        .stream()
                        .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) >= minCos)
                        .max(java.util.Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look)))
                        .orElse(null);
                if (target == null) {
                    caster.displayClientMessage(Component.translatable("message.solarion.no_target"), true);
                    return InteractionResultHolder.fail(stack);
                }
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.demonGrimoireMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(caster)) caster.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.demonGrimoireCooldownTicks())));

                long now = server.getGameTime();
                Vec3 groundPos = target.position();
                double skyHeight = cfg.demonGrimoireSkyHeight();
                Vec3 skyPos = groundPos.add(0, skyHeight, 0);
                double radius = cfg.demonGrimoirePillarRadius() * AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);
                float dmg = (float) (cfg.demonGrimoireDamage() * AffinityScaling.power(data, PlayerData.Affinity.CHAOS) * ForgeGear.power(stack));
                PlayerSync.startCircle(caster, new SigilStart("demon_grimoire_sigil", now, caster.getId(),
                        skyPos, caster.getYRot(), 0f, caster.getUUID().getLeastSignificantBits() ^ now));
                PENDING_PILLARS.add(new PendingPillar(server, caster.getUUID(), groundPos, skyHeight,
                        radius, dmg, now + cfg.demonGrimoireDelayTicks()));
                CastleMobs.playSound(caster, "agra_cast");
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.demon_grimoire",
                    WeaponTooltip.power(stack,cfg.demonGrimoireDamage()),
                    WeaponTooltip.reach(stack,cfg.demonGrimoireRange()),
                    WeaponTooltip.mana(stack,cfg.demonGrimoireMana()),
                    WeaponTooltip.cooldown(stack,cfg.demonGrimoireCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"radius",
                    WeaponTooltip.reach(stack,cfg.demonGrimoirePillarRadius()));
        }
    }

    // -----------------------------------------------------------------------
    // 10. 思い出の鈴 (Bell of Memories) — 3s complex summoning circle -> permanent allied Satarat
    // -----------------------------------------------------------------------
    static final class BellOfMemoriesItem extends Item {
        BellOfMemoriesItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                if (findActiveSatarat(server.getServer(), caster) != null || hasPendingSummon(caster.getUUID())) {
                    caster.displayClientMessage(Component.translatable("message.solarion.satarat_already_summoned"), true);
                    return InteractionResultHolder.fail(stack);
                }
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, Summoner.BELL.affinity(), Summoner.BELL.mana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                Passives.spaceCast(caster);
                magic.spendForm(price.cost()).commit(caster);

                Vec3 fwd = Vec3.directionFromRotation(0, caster.getYRot()).normalize();
                Vec3 candidate = caster.position().add(fwd.scale(2.5));
                var blockHit = server.clip(new net.minecraft.world.level.ClipContext(
                        caster.getEyePosition(), candidate.add(0, 0.8, 0),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, caster));
                if (blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    candidate = caster.position().lerp(blockHit.getLocation(), 0.72);
                }
                var bp = net.minecraft.core.BlockPos.containing(candidate.x, caster.getY() + 1.0, candidate.z);
                for (int dy = 0; dy <= 4; dy++) {
                    if (!server.getBlockState(bp.below(dy)).getCollisionShape(server, bp.below(dy)).isEmpty()) {
                        candidate = new Vec3(candidate.x, bp.below(dy).getY() + 1.0, candidate.z);
                        break;
                    }
                }
                long now = server.getGameTime();
                PlayerSync.startCircle(caster, new SigilStart("satarat_summon_circle", now, caster.getId(),
                        candidate, caster.getYRot(), 0f, caster.getUUID().getLeastSignificantBits() ^ now));
                PENDING_SUMMONS.add(new PendingSummon(server, caster.getUUID(), RetainerKind.SATARAT, candidate,
                        now, now + Summoner.BELL.delay()));
                CastleMobs.playSound(caster, "satarat_mirage");
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }


    }

    // -----------------------------------------------------------------------
    // 10b. ワルプルギスの夜 (Walpurgis Night — Chaos, 120 MP, summons all 4 retainers)
    // -----------------------------------------------------------------------
    static final class WalpurgisNightItem extends Item {
        WalpurgisNightItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        private static Vec3 snapCirclePos(ServerLevel server, ServerPlayer caster, double angleRad, double radius) {
            Vec3 candidate = caster.position().add(Math.cos(angleRad) * radius, 0.0, Math.sin(angleRad) * radius);
            var hit = server.clip(new net.minecraft.world.level.ClipContext(
                    caster.getEyePosition(), candidate.add(0, 0.8, 0),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, caster));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                candidate = caster.position().lerp(hit.getLocation(), 0.72);
            }
            var bp = net.minecraft.core.BlockPos.containing(candidate.x, caster.getY() + 1.0, candidate.z);
            for (int dy = 0; dy <= 5; dy++) {
                if (!server.getBlockState(bp.below(dy)).getCollisionShape(server, bp.below(dy)).isEmpty()) {
                    return new Vec3(candidate.x, bp.below(dy).getY() + 1.0, candidate.z);
                }
            }
            return candidate;
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                List<RetainerKind> missing = new ArrayList<>();
                for (RetainerKind kind : RetainerKind.WALPURGIS) {
                    if (findActiveRetainer(server.getServer(), caster, kind) == null
                            && !hasPendingSummon(caster.getUUID(), kind)) {
                        missing.add(kind);
                    }
                }
                if (missing.isEmpty()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.walpurgis_already_summoned"), true);
                    return InteractionResultHolder.fail(stack);
                }
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, Summoner.NIGHT.affinity(), Summoner.NIGHT.mana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);

                long now = server.getGameTime();
                double baseYaw = Math.toRadians(caster.getYRot() + 90f);
                double[] offsets = {-Math.PI * 0.25, Math.PI * 0.25, Math.PI * 0.75, -Math.PI * 0.75};
                for (RetainerKind kind : missing) {
                    Vec3 pos = snapCirclePos(server, caster, baseYaw + offsets[kind.ordinal()], cfg.walpurgisRingRadius());
                    long seed = caster.getUUID().getLeastSignificantBits() ^ now ^ (kind.ordinal() * 0x9E3779B9L);
                    sendSummonSigilNearby(server, caster, kind.sigilId, pos, now, seed);
                    PENDING_SUMMONS.add(new PendingSummon(server, caster.getUUID(), kind, pos,
                            now, now + Summoner.NIGHT.delay(), pos.y, true));
                }
                float vol = MagicConfig.EFFECT_VOLUME.get().floatValue();
                server.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                        CastleMobs.sound("satarat_mirage"), net.minecraft.sounds.SoundSource.PLAYERS, vol * 0.75f, 0.9f);
                server.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                        CastleMobs.sound("agra_cast"), net.minecraft.sounds.SoundSource.PLAYERS, vol * 0.75f, 0.85f);
                server.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                        CastleMobs.sound("demon_slam"), net.minecraft.sounds.SoundSource.PLAYERS, vol * 0.65f, 0.8f);
                caster.displayClientMessage(Component.translatable("message.solarion.walpurgis_cast"), true);
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }


    }

    // -----------------------------------------------------------------------
    // 10c. 女王の髪飾り棺 (Queen's Adorned Coffin — Chaos, 150 MP, no CD, summons Queen Elisabeth ally)
    // -----------------------------------------------------------------------
    static final class QueensCoffinItem extends Item {
        QueensCoffinItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator()) return InteractionResultHolder.fail(stack);
                if (Form.active(caster) || QueensRoseForm.isQueenActive(caster)) {
                    caster.displayClientMessage(Component.translatable("message.solarion.queens_coffin_in_form"), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (findActiveRetainer(server.getServer(), caster, RetainerKind.ELISABETH) != null
                        || hasPendingSummon(caster.getUUID(), RetainerKind.ELISABETH)) {
                    caster.displayClientMessage(Component.translatable("message.solarion.elisabeth_already_summoned"), true);
                    return InteractionResultHolder.fail(stack);
                }
                var cfg = CastleMobs.CFG.rewards();
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, Summoner.COFFIN.affinity(), Summoner.COFFIN.mana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);

                Vec3 eye = caster.getEyePosition();
                Vec3 look = caster.getLookAngle().normalize();
                var hit = server.clip(new net.minecraft.world.level.ClipContext(
                        eye, eye.add(look.scale(cfg.queensCoffinAimRange())),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, caster));
                Vec3 basePos = hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                        ? hit.getLocation()
                        : caster.position().add(Vec3.directionFromRotation(0, caster.getYRot()).scale(5.0));
                var bp = net.minecraft.core.BlockPos.containing(basePos.x, basePos.y + 1.0, basePos.z);
                double groundY = basePos.y;
                for (int dy = 0; dy <= 6; dy++) {
                    if (!server.getBlockState(bp.below(dy)).getCollisionShape(server, bp.below(dy)).isEmpty()) {
                        groundY = bp.below(dy).getY() + 1.0;
                        break;
                    }
                }
                Vec3 groundPos = new Vec3(basePos.x, groundY, basePos.z);
                double skyY = groundY + cfg.queensCoffinSkyHeight();
                var ceilCheck = net.minecraft.core.BlockPos.containing(groundPos.x, groundY + 2.0, groundPos.z);
                for (int dy = 0; dy <= Math.ceil(cfg.queensCoffinSkyHeight()) + 1; dy++) {
                    if (!server.getBlockState(ceilCheck.above(dy)).getCollisionShape(server, ceilCheck.above(dy)).isEmpty()) {
                        skyY = Math.max(groundY + 3.2, ceilCheck.above(dy).getY() - 0.8);
                        break;
                    }
                }
                long now = server.getGameTime();
                Vec3 skySigilPos = new Vec3(groundPos.x, skyY + 0.45, groundPos.z);
                var pkt = new SigilStart(RetainerKind.ELISABETH.sigilId, now, -1, skySigilPos, 0f, -90f,
                        caster.getUUID().getLeastSignificantBits() ^ now);
                for (var viewer : server.players()) {
                    if (viewer.position().closerThan(skySigilPos, 96)) PlayerSync.startCircle(viewer, pkt);
                }
                PENDING_SUMMONS.add(new PendingSummon(server, caster.getUUID(), RetainerKind.ELISABETH,
                        groundPos, now, now + Summoner.COFFIN.delay(), skyY, false));
                server.playSound(null, skySigilPos.x, skySigilPos.y, skySigilPos.z,
                        CastleMobs.sound("elisabeth_apocalypse_deploy"), net.minecraft.sounds.SoundSource.PLAYERS,
                        Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.1f), 1.05f);
                caster.displayClientMessage(Component.translatable("message.solarion.queens_coffin_cast"), true);
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }


    }

    // -----------------------------------------------------------------------
    // 11. 常闇装備一式 (Tokoyami Armor Set) — Black Crown (2x MP regen!), Coat, Greaves, Boots
    // -----------------------------------------------------------------------
    static final net.minecraft.world.item.ArmorMaterial TOKOYAMI_ARMOR_MATERIAL = new net.minecraft.world.item.ArmorMaterial() {
        @Override public int getDurabilityForType(net.minecraft.world.item.ArmorItem.Type type) {
            int mult = CastleMobs.CFG.tokoyami().durabilityMultiplier();
            return mult <= 0 ? 0 : TOKOYAMI_BASE_DURABILITY[type.getSlot().getIndex()] * mult;
        }
        @Override public int getDefenseForType(net.minecraft.world.item.ArmorItem.Type type) {
            var t = CastleMobs.CFG.tokoyami();
            return switch (type) {
                case HELMET -> t.crownDefense();
                case CHESTPLATE -> t.coatDefense();
                case LEGGINGS -> t.greavesDefense();
                case BOOTS -> t.bootsDefense();
            };
        }
        @Override public int getEnchantmentValue() { return CastleMobs.CFG.tokoyami().enchantability(); }
        @Override public net.minecraft.sounds.SoundEvent getEquipSound() { return net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE; }
        @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
            return net.minecraft.world.item.crafting.Ingredient.of(CastleMobs.VAMPIRE_FANG.get());
        }
        @Override public String getName() { return Solarion.ID + ":tokoyami"; }
        @Override public float getToughness() { return CastleMobs.CFG.tokoyami().toughness(); }
        @Override public float getKnockbackResistance() { return 0.0f; }
    };

    static final class TokoyamiArmorItem extends net.minecraft.world.item.ArmorItem {
        private final Multimap<Attribute, AttributeModifier> bonusModifiers;

        TokoyamiArmorItem(net.minecraft.world.item.ArmorItem.Type type) {
            super(TOKOYAMI_ARMOR_MATERIAL, type, new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var t = CastleMobs.CFG.tokoyami();
            var builder = ImmutableMultimap.<Attribute, AttributeModifier>builder();
            builder.putAll(super.getDefaultAttributeModifiers(type.getSlot()));
            switch (type) {
                case CHESTPLATE -> builder.put(Attributes.MAX_HEALTH, new AttributeModifier(
                        TOKOYAMI_COAT_HP_UUID, "Tokoyami coat vitality", t.coatBonusHp(), AttributeModifier.Operation.ADDITION));
                case LEGGINGS -> builder.put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(
                        TOKOYAMI_GREAVES_KB_UUID, "Tokoyami greaves steadiness", t.greavesKnockbackResistance(), AttributeModifier.Operation.ADDITION));
                case BOOTS -> builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                        TOKOYAMI_BOOTS_SPD_UUID, "Tokoyami boots swiftness", t.bootsSpeedBonus(), AttributeModifier.Operation.MULTIPLY_TOTAL));
                default -> {}
            }
            bonusModifiers = builder.build();
        }

        @Override public boolean isDamageable(ItemStack stack) {
            return CastleMobs.CFG.tokoyami().durabilityMultiplier() > 0 && super.isDamageable(stack);
        }
        @Override public boolean isBarVisible(ItemStack stack) {
            return CastleMobs.CFG.tokoyami().durabilityMultiplier() > 0 && super.isBarVisible(stack);
        }
        @Override public void setDamage(ItemStack stack, int damage) {
            if (CastleMobs.CFG.tokoyami().durabilityMultiplier() > 0) super.setDamage(stack, damage);
        }
        @Override public boolean isEnchantable(ItemStack stack) { return true; }

        @Override public String getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity entity, EquipmentSlot slot, String type) {
            return Solarion.ID + ":textures/models/armor/tokoyami_armor_3d.png";
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept(new IClientItemExtensions() {
                @Override public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(
                        LivingEntity living, ItemStack stack, EquipmentSlot slot,
                        net.minecraft.client.model.HumanoidModel<?> original) {
                    return TokoyamiArmorClient.model(living, slot, original);
                }
            });
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == type.getSlot() ? bonusModifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var t = CastleMobs.CFG.tokoyami();
            switch (type) {
                case HELMET -> lines.add(Component.translatable("tooltip.solarion.tokoyami_crown",
                        (int) Math.round(t.crownManaRegenMultiplier())));
                case CHESTPLATE -> lines.add(Component.translatable("tooltip.solarion.tokoyami_coat",
                        (int) Math.round(t.coatBonusHp()),
                        (int) Math.round((1.0 - t.coatChaosResistance()) * 100.0)));
                case LEGGINGS -> lines.add(Component.translatable("tooltip.solarion.tokoyami_greaves",
                        (int) Math.round(t.greavesKnockbackResistance() * 100.0),
                        (int) Math.round((1.0 - t.greavesRangedResistance()) * 100.0)));
                case BOOTS -> lines.add(Component.translatable("tooltip.solarion.tokoyami_boots",
                        (int) Math.round(t.bootsSpeedBonus() * 100.0),
                        (int) Math.round(t.bootsFallReduction() * 100.0)));
            }
            if (t.durabilityMultiplier() <= 0) lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            lines.add(Component.translatable("tooltip.solarion.tokoyami_set_bonus",
                    (int) Math.round(t.fullSetChaosDamageBonus() * 100.0),
                    (int) Math.round(t.fullSetKillHeal()),
                    t.fullSetKillMana()));
        }
    }

    // -----------------------------------------------------------------------
    // 11b. 夜翼礼装一式 (Nocturne Wing Attire) — Evolved Gothic Winged Clothing
    // -----------------------------------------------------------------------
    static final net.minecraft.world.item.ArmorMaterial NOCTURNE_ARMOR_MATERIAL = new net.minecraft.world.item.ArmorMaterial() {
        @Override public int getDurabilityForType(net.minecraft.world.item.ArmorItem.Type type) {
            int mult = CastleMobs.CFG.nocturne().durabilityMultiplier();
            return mult <= 0 ? 0 : TOKOYAMI_BASE_DURABILITY[type.getSlot().getIndex()] * mult;
        }
        @Override public int getDefenseForType(net.minecraft.world.item.ArmorItem.Type type) {
            var n = CastleMobs.CFG.nocturne();
            return switch (type) {
                case HELMET -> n.veilDefense();
                case CHESTPLATE -> n.coatDefense();
                case LEGGINGS -> n.slacksDefense();
                case BOOTS -> n.bootsDefense();
            };
        }
        @Override public int getEnchantmentValue() { return CastleMobs.CFG.nocturne().enchantability(); }
        @Override public net.minecraft.sounds.SoundEvent getEquipSound() { return net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER; }
        @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
            return net.minecraft.world.item.crafting.Ingredient.of(CastleMobs.LUXURIOUS_WINGS.get());
        }
        @Override public String getName() { return Solarion.ID + ":nocturne"; }
        @Override public float getToughness() { return CastleMobs.CFG.nocturne().toughness(); }
        @Override public float getKnockbackResistance() { return 0.0f; }
    };

    static final class NocturneArmorItem extends net.minecraft.world.item.ArmorItem {
        private final Multimap<Attribute, AttributeModifier> bonusModifiers;

        NocturneArmorItem(net.minecraft.world.item.ArmorItem.Type type) {
            super(NOCTURNE_ARMOR_MATERIAL, type, new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var n = CastleMobs.CFG.nocturne();
            var builder = ImmutableMultimap.<Attribute, AttributeModifier>builder();
            builder.putAll(super.getDefaultAttributeModifiers(type.getSlot()));
            switch (type) {
                case CHESTPLATE -> builder.put(Attributes.MAX_HEALTH, new AttributeModifier(
                        NOCTURNE_COAT_HP_UUID, "Nocturne coat vitality", n.coatBonusHp(), AttributeModifier.Operation.ADDITION));
                case LEGGINGS -> builder.put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(
                        NOCTURNE_SLACKS_KB_UUID, "Nocturne slacks poise", n.slacksKnockbackResistance(), AttributeModifier.Operation.ADDITION));
                case BOOTS -> builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                        NOCTURNE_BOOTS_SPD_UUID, "Nocturne boots grace", n.bootsSpeedBonus(), AttributeModifier.Operation.MULTIPLY_TOTAL));
                default -> {}
            }
            bonusModifiers = builder.build();
        }

        @Override public boolean isDamageable(ItemStack stack) {
            return CastleMobs.CFG.nocturne().durabilityMultiplier() > 0 && super.isDamageable(stack);
        }
        @Override public boolean isBarVisible(ItemStack stack) {
            return CastleMobs.CFG.nocturne().durabilityMultiplier() > 0 && super.isBarVisible(stack);
        }
        @Override public void setDamage(ItemStack stack, int damage) {
            if (CastleMobs.CFG.nocturne().durabilityMultiplier() > 0) super.setDamage(stack, damage);
        }
        @Override public boolean isEnchantable(ItemStack stack) { return true; }

        @Override public String getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity entity, EquipmentSlot slot, String type) {
            return Solarion.ID + ":textures/models/armor/nocturne_armor_3d.png";
        }

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept(new IClientItemExtensions() {
                @Override public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(
                        LivingEntity living, ItemStack stack, EquipmentSlot slot,
                        net.minecraft.client.model.HumanoidModel<?> original) {
                    return NocturneArmorClient.model(living, slot, original);
                }
            });
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == type.getSlot() ? bonusModifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var n = CastleMobs.CFG.nocturne();
            switch (type) {
                case HELMET -> lines.add(Component.translatable("tooltip.solarion.nocturne_veil",
                        String.format(java.util.Locale.ROOT, "%.1f", n.veilManaRegenMultiplier())));
                case CHESTPLATE -> lines.add(Component.translatable("tooltip.solarion.nocturne_coat",
                        (int) Math.round(n.coatBonusHp()),
                        (int) Math.round((1.0 - n.coatChaosResistance()) * 100.0)));
                case LEGGINGS -> lines.add(Component.translatable("tooltip.solarion.nocturne_slacks",
                        (int) Math.round(n.slacksKnockbackResistance() * 100.0),
                        (int) Math.round((1.0 - n.slacksRangedResistance()) * 100.0)));
                case BOOTS -> lines.add(Component.translatable("tooltip.solarion.nocturne_boots",
                        (int) Math.round(n.bootsSpeedBonus() * 100.0),
                        (int) Math.round(n.bootsFallReduction() * 100.0)));
            }
            if (n.durabilityMultiplier() <= 0) lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            lines.add(Component.translatable("tooltip.solarion.nocturne_set_bonus",
                    (int) Math.round(n.fullSetChaosDamageBonus() * 100.0),
                    (int) Math.round(n.fullSetKillHeal()),
                    n.fullSetKillMana()));
        }
    }

    // -----------------------------------------------------------------------
    // 12. 紫電の魔導書 (Violet Lightning Grimoire) — Nature chain lightning + Slowness + Shock DoT
    // -----------------------------------------------------------------------
    static final class VioletLightningGrimoireItem extends Item implements DebugItems.AbilityItem {
        VioletLightningGrimoireItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                double reachScale = AffinityScaling.range(data, PlayerData.Affinity.NATURE) * ForgeGear.reach(stack);
                double range = cfg.violetLightningRange() * reachScale;
                double minCos = Math.cos(Math.toRadians(cfg.violetLightningAimDegrees()));
                Vec3 eye = caster.getEyePosition();
                Vec3 look = caster.getLookAngle();
                LivingEntity primary = server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
                                e -> FormBehaviors.validTarget(caster, e)
                                        && caster.distanceToSqr(e) <= range * range
                                        && caster.hasLineOfSight(e))
                        .stream()
                        .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) >= minCos)
                        .max(java.util.Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look)))
                        .orElse(null);
                if (primary == null) {
                    caster.displayClientMessage(Component.translatable("message.solarion.no_target"), true);
                    return InteractionResultHolder.fail(stack);
                }
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"mana_cost",cfg.violetLightningMana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if(!DebugItems.unlimited(caster)) caster.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.NATURE, ForgeGear.reduce(stack,"cooldown",cfg.violetLightningCooldownTicks())));

                // Sky bolt onto primary target + greedy chain jumps up to maxTargets
                double chainR = cfg.violetLightningChainRadius() * reachScale;
                double chainRSq = chainR * chainR;
                float shockTickDmg = (float) (cfg.violetLightningShockDamage() * AffinityScaling.power(data, PlayerData.Affinity.NATURE) * ForgeGear.power(stack));
                long now = server.getGameTime();
                var hitSet = new java.util.HashSet<UUID>();
                LivingEntity curr = primary;
                Vec3 prevPos = primary.getBoundingBox().getCenter().add(0, 12.0, 0);
                var src = caster.damageSources().indirectMagic(caster, caster);
                for (int step = 0; step < cfg.violetLightningMaxTargets() && curr != null; step++) {
                    hitSet.add(curr.getUUID());
                    Vec3 currPos = curr.getBoundingBox().getCenter();
                    HereticVfxEntity.violetLightningArc(server, prevPos, currPos, step == 0);
                    double base = step == 0 ? cfg.violetLightningDamage() : cfg.violetLightningChainDamage();
                    float dmg = AffinityScaling.damage(caster, curr, PlayerData.Affinity.NATURE, base * ForgeGear.power(stack));
                    if (dmg > 0f) BranchEffects.hurt(caster,PlayerData.Affinity.NATURE,curr,src,dmg);
                    if (curr.isAlive()) {
                        if (cfg.violetLightningSlowTicks() > 0) {
                            curr.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                                    BranchEffects.natureDuration(caster,data,cfg.violetLightningSlowTicks()), cfg.violetLightningSlowAmplifier()));
                        }
                        if (cfg.violetLightningShockTicks() > 0 && shockTickDmg > 0f) {
                            SHOCKED_TARGETS.put(curr.getUUID(), new ShockEntry(server, caster.getUUID(),
                                    shockTickDmg, cfg.violetLightningShockIntervalTicks(),
                                    now + cfg.violetLightningShockIntervalTicks(), now + BranchEffects.natureDuration(caster,data,cfg.violetLightningShockTicks())));
                        }
                    }
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, currPos.x, currPos.y, currPos.z, 10, 0.35, 0.4, 0.35, 0.14);
                    prevPos = currPos;
                    Vec3 anchor = currPos;
                    curr = server.getEntitiesOfClass(LivingEntity.class, curr.getBoundingBox().inflate(chainR),
                                    e -> !hitSet.contains(e.getUUID()) && FormBehaviors.validTarget(caster, e)
                                            && e.getBoundingBox().getCenter().distanceToSqr(anchor) <= chainRSq)
                            .stream()
                            .min(java.util.Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceToSqr(anchor)))
                            .orElse(null);
                }
                server.playSound(null, primary.getX(), primary.getY(), primary.getZ(),
                        net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.PLAYERS,
                        MagicConfig.EFFECT_VOLUME.get().floatValue() * 0.65f, 1.35f);
                HereticForest.playSound(primary, "silver_spark");
            }
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.violet_lightning_grimoire",
                    WeaponTooltip.power(stack,cfg.violetLightningDamage()),
                    cfg.violetLightningMaxTargets(),
                    WeaponTooltip.mana(stack,cfg.violetLightningMana()),
                    WeaponTooltip.cooldown(stack,cfg.violetLightningCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"chain",
                    WeaponTooltip.reach(stack,cfg.violetLightningRange()), WeaponTooltip.reach(stack,cfg.violetLightningChainRadius()), WeaponTooltip.power(stack,cfg.violetLightningChainDamage()), WeaponTooltip.power(stack,cfg.violetLightningShockDamage()));
        }
    }

    // -----------------------------------------------------------------------
    // 13. 牙の聖杯 (Fang Chalice) — Offhand siphon (HP/MP) & incoming dark/magic dmg reduction
    // -----------------------------------------------------------------------
    static final class FangChaliceItem extends Item {
        FangChaliceItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.fang_chalice",
                    String.format(java.util.Locale.ROOT, "%.1f", cfg.fangChaliceLifesteal()),
                    cfg.fangChaliceManaSteal(),
                    (int) Math.round(cfg.fangChaliceDamageReduction() * 100.0)));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    // -----------------------------------------------------------------------
    // 14. 魔王の槍 (Demon Lord's Spear) — Unbreakable Chaos Spear (30 melee, 0 MP)
    //     Hold Right-Click (Trident-style) -> Guaranteed wall-piercing homing impale,
    //     3 embedded lifesteal DoT pulses, 3rd pulse final burst + 13s multi-debuffs!
    // -----------------------------------------------------------------------
    static final class DemonLordSpearItem extends Item implements DebugItems.AbilityItem {
        private static final int MIN_CHARGE_TICKS = 10;
        private final Multimap<Attribute, AttributeModifier> modifiers;

        DemonLordSpearItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var cfg = CastleMobs.CFG.rewards();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Demon Lord Spear damage", cfg.demonLordSpearMeleeDamage() - baseAttack, AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Demon Lord Spear speed", cfg.demonLordSpearSpeed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            AttributeModifier.Operation.ADDITION));
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
            return net.minecraft.world.item.UseAnim.SPEAR;
        }

        @Override public int getUseDuration(ItemStack stack) {
            return 72000;
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer sp && Form.active(sp)) {
                return InteractionResultHolder.fail(stack);
            }
            if (level.isClientSide && FormClient.active()) return InteractionResultHolder.fail(stack);
            player.startUsingItem(hand);
            if (!level.isClientSide) {
                CastleMobs.playSound(player, "demon_lord_spear_charge");
            }
            return InteractionResultHolder.consume(stack);
        }

        @Override public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingTicks) {
            if (!(living instanceof ServerPlayer sp)) return;
            int used = getUseDuration(stack) - remainingTicks;
            var server = sp.serverLevel();
            if (used % 2 == 0) {
                Vec3 p = sp.getEyePosition().add(sp.getLookAngle().scale(0.65)).add(0, -0.25, 0);
                double a = used * 0.55;
                double r = 0.55;
                server.sendParticles(new net.minecraft.core.particles.DustParticleOptions(
                                new org.joml.Vector3f(1.0f, 0.14f, 0.28f), 1.3f),
                        p.x + Math.cos(a) * r, p.y + Math.sin(a * 0.7) * 0.25, p.z + Math.sin(a) * r,
                        1, 0, 0.02, 0, 0.01);
                if (used >= MIN_CHARGE_TICKS) {
                    server.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                            p.x, p.y, p.z, 1, 0.22, 0.22, 0.22, 0.03);
                }
            }
            if (used == MIN_CHARGE_TICKS) {
                server.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 1.45f);
            }
        }

        @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
            if (!(living instanceof ServerPlayer caster) || !(level instanceof ServerLevel server)) return;
            int used = getUseDuration(stack) - timeLeft;
            if (used < MIN_CHARGE_TICKS || !caster.isAlive() || caster.isSpectator() || Form.active(caster)) return;
            if (caster.getCooldowns().isOnCooldown(this)) return;

            var cfg = CastleMobs.CFG.rewards();
            var data = Solarion.get(caster);
            double range = cfg.demonLordSpearRange() * AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);
            double minCos = Math.cos(Math.toRadians(cfg.demonLordSpearAimDegrees()));
            Vec3 eye = caster.getEyePosition();
            Vec3 look = caster.getLookAngle().normalize();

            // Guaranteed wall-piercing homing: intentionally NO hasLineOfSight check!
            var candidates = server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
                    e -> FormBehaviors.validTarget(caster, e) && e.getBoundingBox().getCenter().distanceToSqr(eye) <= range * range);
            LivingEntity locked = candidates.stream()
                    .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) >= minCos)
                    .max(java.util.Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look)))
                    .orElseGet(() -> candidates.stream()
                            .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) >= 0.2)
                            .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(caster)))
                            .orElse(null));

            Vec3 aimDir = locked != null
                    ? locked.getBoundingBox().getCenter().subtract(eye).normalize()
                    : look;
            Vec3 start = eye.add(aimDir.scale(0.85));
            CastleProjectile.fireDemonLordSpear(server, caster, start, aimDir,
                    locked != null ? locked.getUUID() : null,
                    (float) (cfg.demonLordSpearImpactDamage() * ForgeGear.power(stack)),
                    (float) (cfg.demonLordSpearDotDamage() * ForgeGear.power(stack)),
                    (float) (cfg.demonLordSpearFinalDamage() * ForgeGear.power(stack)),
                    cfg.demonLordSpearDotIntervalTicks(),
                    (float) cfg.demonLordSpearHealRatio(),
                    cfg.demonLordSpearDebuffTicks(),
                    cfg.demonLordSpearArmorReduction(),
                    cfg.demonLordSpearDamageTakenMultiplier(),
                    cfg.demonLordSpearThrowSpeed(),
                    range);
            if (!DebugItems.unlimited(caster)) {
                caster.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.demonLordSpearCooldownTicks())));
            }
            float vol = Math.max(1.25f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.4f);
            server.playSound(null, start.x, start.y, start.z,
                    CastleMobs.sound("demon_lord_spear_throw"),
                    net.minecraft.sounds.SoundSource.PLAYERS, vol, 1.0f);
            caster.swing(caster.getUsedItemHand(), true);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.demon_lord_spear",
                    WeaponTooltip.power(stack,cfg.demonLordSpearImpactDamage()),
                    WeaponTooltip.power(stack,cfg.demonLordSpearDotDamage()),
                    WeaponTooltip.power(stack,cfg.demonLordSpearFinalDamage()),
                    cfg.demonLordSpearDebuffTicks() / 20));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"range_ct",
                    WeaponTooltip.reach(stack,cfg.demonLordSpearRange()), WeaponTooltip.cooldown(stack,cfg.demonLordSpearCooldownTicks()));
        }
    }

    // -----------------------------------------------------------------------
    // 14. 夜闇の翼外套 (Nightwing Mantle) — Space mobility cloak + AoE knockback
    // -----------------------------------------------------------------------
    static final class NightwingMantleItem extends Item implements DebugItems.AbilityItem {
        NightwingMantleItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof ServerPlayer caster && level instanceof ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);
                var cfg = CastleMobs.CFG.rewards();
                var data = Solarion.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"mana_cost",cfg.nightwingMantleMana()));
                var magic = MagicState.get(caster);
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                    return InteractionResultHolder.fail(stack);
                }
                price.apply(caster);
                Passives.spaceCast(caster);
                magic.spendForm(price.cost()).commit(caster);

                Vec3 look = caster.getLookAngle().normalize();
                caster.setDeltaMovement(look.scale(cfg.nightwingMantleDashSpeed()).add(0, cfg.nightwingMantleUpwardBoost(), 0));
                caster.fallDistance = 0f;
                caster.hurtMarked = true;
                GLIDE_UNTIL.put(caster.getUUID(), server.getGameTime() + cfg.nightwingMantleGlideTicks());

                double radius = cfg.nightwingMantleRadius() * AffinityScaling.range(data, PlayerData.Affinity.SPACE) * ForgeGear.reach(stack);
                double rSq = radius * radius;
                Vec3 center = caster.position();
                DamageSource src = caster.damageSources().indirectMagic(caster, caster);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(radius),
                        e -> FormBehaviors.validTarget(caster, e) && e.distanceToSqr(center) <= rSq)) {
                    float dmg = AffinityScaling.damage(caster, target, PlayerData.Affinity.SPACE, cfg.nightwingMantleDamage() * ForgeGear.power(stack));
                    if (dmg > 0f) BranchEffects.hurt(caster,PlayerData.Affinity.SPACE,target,src,dmg);
                    Vec3 push = target.position().subtract(center).multiply(1, 0, 1);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize();
                        target.knockback(cfg.nightwingMantleKnockback(), -push.x, -push.z);
                    }
                }
                HereticVfxEntity.spawnWingSurge(server, center, caster.getYRot(), (float) radius);
                server.sendParticles(HereticForest.CRIMSON_GLYPH.get(), center.x, center.y + 1.0, center.z, 18, 0.9, 0.5, 0.9, 0.08);
                float vol = Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.2f);
                server.playSound(null, center.x, center.y + 1.0, center.z,
                        CastleMobs.sound("elisabeth_mist_vanish"), net.minecraft.sounds.SoundSource.PLAYERS, vol, 1.18f);
                server.playSound(null, center.x, center.y + 1.0, center.z,
                        CastleMobs.sound("satarat_slash"), net.minecraft.sounds.SoundSource.PLAYERS, vol * 0.85f, 0.86f);
                if (!DebugItems.unlimited(caster)) {
                    caster.getCooldowns().addCooldown(this,
                            AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"cooldown",cfg.nightwingMantleCooldownTicks())));
                }
                caster.swing(hand, true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.nightwing_mantle",
                    WeaponTooltip.power(stack,cfg.nightwingMantleDamage()),
                    WeaponTooltip.mana(stack,cfg.nightwingMantleMana()),
                    WeaponTooltip.cooldown(stack,cfg.nightwingMantleCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"radius",
                    WeaponTooltip.reach(stack,cfg.nightwingMantleRadius()));
        }
    }

    // -----------------------------------------------------------------------
    // 15. 紅翼の扇 (Crimson Wing Fan) — 3D war-fan: sweep, 5 feather blades, bleed gale & backstep
    // -----------------------------------------------------------------------
    static final class CrimsonWingFanItem extends SwordItem implements DebugItems.AbilityItem {
        private static final Tier FAN_TIER = new Tier() {
            @Override public int getUses() { return 0; }
            @Override public float getSpeed() { return 8.0f; }
            @Override public float getAttackDamageBonus() { return 0.0f; }
            @Override public int getLevel() { return 4; }
            @Override public int getEnchantmentValue() { return 22; }
            @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
                return net.minecraft.world.item.crafting.Ingredient.EMPTY;
            }
        };

        CrimsonWingFanItem() {
            super(FAN_TIER,
                    (int) Math.round(CastleMobs.CFG.rewards().crimsonFanMeleeDamage()) - 1,
                    (float) (CastleMobs.CFG.rewards().crimsonFanSpeed() - 4.0),
                    new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override public boolean isDamageable(ItemStack stack) { return false; }
        @Override public boolean isBarVisible(ItemStack stack) { return false; }
        @Override public void setDamage(ItemStack stack, int damage) {}

        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept((IClientItemExtensions) CastleMobsClient.createWeaponHandExtension());
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (level.isClientSide) {
                if (!FormClient.active() && player.isAlive() && !player.isSpectator()) {
                    var magic = ClientPlayerData.magic;
                    int base = CastleMobs.CFG.rewards().crimsonFanMana();
                    int cost = magic == null ? base : magic.cost(AffinityScaling.mana(ClientPlayerData.current().orElse(null), PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",base)), ClientPlayerData.current().orElse(null));
                    if (magic == null || magic.mana() >= cost) {
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_FAN_GUST, 12);
                    }
                }
                return InteractionResultHolder.success(stack);
            }
            if (!(player instanceof ServerPlayer caster) || !(level instanceof ServerLevel server)) {
                return InteractionResultHolder.fail(stack);
            }
            if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) return InteractionResultHolder.fail(stack);

            var cfg = CastleMobs.CFG.rewards();
            var data = Solarion.get(caster);
            var price = AffinityScaling.price(caster, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"mana_cost",cfg.crimsonFanMana()));
            var magic = MagicState.get(caster);
            if (magic.mana() < price.cost()) {
                caster.displayClientMessage(Component.translatable("message.solarion.mana"), true);
                return InteractionResultHolder.fail(stack);
            }
            price.apply(caster);
            magic.spendForm(price.cost()).commit(caster);

            Vec3 eye = caster.getEyePosition();
            Vec3 look = caster.getLookAngle().normalize();
            double rangeScale = AffinityScaling.range(data, PlayerData.Affinity.CHAOS) * ForgeGear.reach(stack);

            // 1) Fire 5 piercing crimson feather-blade darts in a fan spread
            float[] angles = computeFeatherSpreadAngles(cfg.crimsonFanFeatherCount(), 44f);
            double fRange = cfg.crimsonFanFeatherRange() * rangeScale;
            int fMaxTicks = Math.max(18, (int) Math.ceil(fRange / cfg.crimsonFanFeatherSpeed()) + 6);
            for (float yawOff : angles) {
                Vec3 dir = look.yRot((float) Math.toRadians(yawOff)).normalize();
                CastleProjectile.fire(server, caster, CastleProjectile.KIND_FEATHER_BLADE, 0,
                        eye.add(dir.scale(0.9)).add(0, -0.15, 0), dir,
                        (float) (cfg.crimsonFanFeatherDamage() * ForgeGear.power(stack)), cfg.crimsonFanFeatherSpeed(),
                        fMaxTicks, 0, true, fRange, 0.0, ForgeGear.power(stack));
            }

            // 2) Frontal gale burst + knockback + Crimson Bleed
            double gustRange = cfg.crimsonFanGustRange() * rangeScale;
            Vec3 horizLook = look.multiply(1, 0, 1);
            if (horizLook.lengthSqr() < 1e-4) horizLook = Vec3.directionFromRotation(0, caster.getYRot());
            else horizLook = horizLook.normalize();
            double minDot = Math.cos(Math.toRadians(42.0));
            DamageSource src = caster.damageSources().indirectMagic(caster, caster);
            for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(gustRange),
                    e -> FormBehaviors.validTarget(caster, e) && e.distanceToSqr(caster) <= gustRange * gustRange)) {
                Vec3 delta = target.position().subtract(caster.position()).multiply(1, 0, 1);
                if (delta.lengthSqr() > 1e-4 && delta.normalize().dot(horizLook) < minDot) continue;
                float dmg = AffinityScaling.damage(caster, target, PlayerData.Affinity.CHAOS, cfg.crimsonFanGustDamage() * ForgeGear.power(stack));
                if (dmg > 0f && BranchEffects.chaos(caster,target,src,dmg)) {
                    applyCrimsonBleed(target, caster, (float) (cfg.crimsonFanBleedDamage() * ForgeGear.power(stack)),
                            cfg.crimsonFanBleedTicks(), cfg.crimsonFanBleedIntervalTicks());
                }
                Vec3 push = delta.lengthSqr() > 1e-4 ? delta.normalize() : horizLook;
                target.knockback(cfg.crimsonFanGustKnockback(), -push.x, -push.z);
            }

            // 3) Graceful backstep evasion leap
            caster.setDeltaMovement(horizLook.scale(-cfg.crimsonFanBackstepSpeed()).add(0, cfg.crimsonFanBackstepUp(), 0));
            caster.fallDistance = 0f;
            caster.hurtMarked = true;

            HereticVfxEntity.spawnFanSweep(server, caster.position(), caster.getYRot(), (float) Math.min(8.5, gustRange * 0.72), 118f);
            HereticVfxEntity.spawnWingSurge(server, caster.position(), caster.getYRot(), 4.2f);
            float vol = Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
            server.playSound(null, caster.getX(), caster.getY() + 1.1, caster.getZ(),
                    CastleMobs.sound("satarat_slash"), net.minecraft.sounds.SoundSource.PLAYERS, vol, 1.15f);
            server.playSound(null, caster.getX(), caster.getY() + 1.1, caster.getZ(),
                    CastleMobs.sound("elisabeth_vampire_sword_fire"), net.minecraft.sounds.SoundSource.PLAYERS, vol * 0.85f, 1.28f);

            if (!DebugItems.unlimited(caster)) {
                caster.getCooldowns().addCooldown(this,
                        AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.CHAOS, ForgeGear.reduce(stack,"cooldown",cfg.crimsonFanCooldownTicks())));
            }
            caster.swing(hand, true);
            return InteractionResultHolder.consume(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            var cfg = CastleMobs.CFG.rewards();
            lines.add(Component.translatable("tooltip.solarion.crimson_wing_fan",
                    cfg.crimsonFanFeatherCount(),
                    WeaponTooltip.power(stack,cfg.crimsonFanGustDamage()),
                    WeaponTooltip.power(stack,cfg.crimsonFanBleedDamage()),
                    WeaponTooltip.mana(stack,cfg.crimsonFanMana()),
                    WeaponTooltip.cooldown(stack,cfg.crimsonFanCooldownTicks())));
            lines.add(Component.translatable("tooltip.solarion.heretic_unbreakable"));
            WeaponTooltip.extra(lines,stack,"fan",
                    WeaponTooltip.power(stack,cfg.crimsonFanFeatherDamage()), WeaponTooltip.reach(stack,cfg.crimsonFanFeatherRange()), WeaponTooltip.reach(stack,cfg.crimsonFanGustRange()));
        }
    }
}
