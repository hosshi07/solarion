package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.joml.Vector3f;

import java.util.*;

/**
 * Queen's Rose (女王のバラ) transformation into Queen Elisabeth.
 * Self-contained content module using existing FormBehaviors/FormClient extension points
 * and its own SimpleChannel for multiplayer mist/flight/cast-pose sync.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class QueensRoseForm {
    static final String ID = "solarion:elisabeth_queen";
    private static final String SYNC_PROTO = "1";
    private static SimpleChannel SYNC;

    private static final DustParticleOptions MIST_DUST =
            new DustParticleOptions(new Vector3f(0.76f, 0.05f, 0.16f), 2.1f);
    private static final DustParticleOptions MIST_DARK_DUST =
            new DustParticleOptions(new Vector3f(0.24f, 0.02f, 0.06f), 2.4f);
    private static final DustParticleOptions BLACK_MIST_DUST =
            new DustParticleOptions(new Vector3f(0.05f, 0.03f, 0.06f), 1.85f);
    private static final DustParticleOptions CHARGE_DUST =
            new DustParticleOptions(new Vector3f(1.00f, 0.14f, 0.30f), 1.55f);

    static final double TURN_RESET_TICK_DEG = 22.0;
    static final double TURN_RESET_WINDOW_DEG = 52.0;
    static final int RED_DEVIL_CHARGE_TICKS = 26;
    static final double RED_DEVIL_BASE_BLAST = 5.5;
    static final double APOCALYPSE_PILLAR_RADIUS = 0.62;
    static final int APOCALYPSE_DEPLOY_TICKS = 44;
    private static final int APOCALYPSE_PILLAR_INTERVAL = 5;
    static final int APOCALYPSE_WARNING_TICKS = 12;

    record FlightStatePacket(boolean wingFlying, float speedRatio) {}
    record QueenVisualStatePacket(UUID playerId, boolean mistActive, boolean wingFlying,
                                  float speedRatio, int castAction, int castDuration,
                                  int mistRemaining, int mistTotal) {}
    record CoatFlightPacket(boolean flying) {}
    record CoatFlightVisualPacket(UUID playerId, boolean flying) {}

    private static final class PlayerQueenState {
        boolean active;
        boolean mistActive;
        int mistRemaining;
        int mistTotal;
        int mistInterval = 5;
        double mistRadius = 2.1;
        double mistDamage = 8.0;
        boolean wingFlying;
        float speedRatio;
        int castAction;
        int castDuration;
        boolean abilitySaved;
        boolean prevMayfly;
        boolean prevFlying;
        float prevFlyingSpeed = 0.05f;
        double mpRatio = 0.18;
        int mpMin = 2;
        int mpMax = 12;
        double undeadRadius = 32.0;
        int regenDayInterval = 50;
        int regenNightInterval = 25;
        float regenAmount = 1.0f;
        int regenTicks = 0;
        boolean autoNightVision;
        final Set<UUID> provokedUndead = new HashSet<>();
    }

    private static final class PlayerBloodSea {
        final UUID ownerId;
        final ResourceKey<Level> dimension;
        final Vec3 center;
        final double radius;
        final float pulseDamage;
        final double healPerEnemyBase;
        final double affinityPower;
        final Set<UUID> caught = new HashSet<>();
        int age;
        int pulsesDone;
        static final int[] PULSE_TICKS = {4, 18, 32};

        PlayerBloodSea(UUID ownerId, ResourceKey<Level> dimension, Vec3 center,
                       double radius, float pulseDamage, double healPerEnemyBase, double affinityPower) {
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.center = center;
            this.radius = radius;
            this.pulseDamage = pulseDamage;
            this.healPerEnemyBase = healPerEnemyBase;
            this.affinityPower = affinityPower;
        }
    }

    static final int GATE_DELAY = 10;
    private static final class QueuedSword {
        final UUID ownerId;
        final ResourceKey<Level> dimension;
        final Vec3 origin;
        final Vec3 targetPoint;
        final float damage;
        final double speed;
        final double range;
        int countdown;
        boolean gateOpened;

        QueuedSword(UUID ownerId, ResourceKey<Level> dimension, Vec3 origin, Vec3 targetPoint,
                    float damage, double speed, double range, int gateDelayTicks) {
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.origin = origin;
            this.targetPoint = targetPoint;
            this.damage = damage;
            this.speed = speed;
            this.range = range;
            this.countdown = gateDelayTicks;
        }
    }

    private static final class PlayerApocalypseStorm {
        final UUID ownerId;
        final ResourceKey<Level> dimension;
        final Vec3 sigilCenter;
        final double groundY;
        final double areaRadius;
        final float pillarDamage;
        final int rainDurationTicks;
        int age;

        PlayerApocalypseStorm(UUID ownerId, ResourceKey<Level> dimension, Vec3 sigilCenter,
                              double groundY, double areaRadius, float pillarDamage, int rainDurationTicks) {
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.sigilCenter = sigilCenter;
            this.groundY = groundY;
            this.areaRadius = areaRadius;
            this.pillarDamage = pillarDamage;
            this.rainDurationTicks = rainDurationTicks;
        }
    }

    private static final class PendingPlayerPillar {
        final UUID ownerId;
        final ResourceKey<Level> dimension;
        final Vec3 groundPos;
        final double height;
        final float damage;
        int remaining;

        PendingPlayerPillar(UUID ownerId, ResourceKey<Level> dimension, Vec3 groundPos,
                            double height, float damage, int warningTicks) {
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.groundPos = groundPos;
            this.height = height;
            this.damage = damage;
            this.remaining = warningTicks;
        }
    }

    private static final class PendingRedDevilCharge {
        final UUID ownerId;
        final ResourceKey<Level> dimension;
        final float damage;
        final double speed;
        final double range;
        final double blastRadius;
        final double waveRadius;
        final int totalGates;
        Vec3 lockedDir;
        float maxGateDist;
        int age;
        int gatesSpawned;

        PendingRedDevilCharge(UUID ownerId, ResourceKey<Level> dimension, Vec3 initialDir,
                              float damage, double speed, double range,
                              double blastRadius, double waveRadius, int totalGates) {
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.lockedDir = initialDir;
            this.maxGateDist = (float) Math.min(28.0, range);
            this.damage = damage;
            this.speed = speed;
            this.range = range;
            this.blastRadius = blastRadius;
            this.waveRadius = waveRadius;
            this.totalGates = Math.max(1, totalGates);
        }
    }

    private static final Map<UUID, PlayerQueenState> STATES = new HashMap<>();
    private static final Map<UUID, Boolean> COAT_FLIGHT_SAVED_MAYFLY = new HashMap<>();
    private static final Set<UUID> COAT_FLYING = new HashSet<>();
    private static final List<PlayerBloodSea> BLOOD_SEAS = new ArrayList<>();
    private static final List<QueuedSword> QUEUED_SWORDS = new ArrayList<>();
    private static final List<PendingRedDevilCharge> RED_DEVILS = new ArrayList<>();
    private static final List<PlayerApocalypseStorm> STORMS = new ArrayList<>();
    private static final List<PendingPlayerPillar> PILLARS = new ArrayList<>();

    static int durationTicks(FormDefinitions.Skill skill){return Math.max(20,skill.count()*20);}
    static int pulseInterval(FormDefinitions.Skill skill){return Math.max(2,(int)Math.round(skill.speed()));}
    static float pillarDamage(FormConfig.Skill stats,FormDefinitions.Skill skill){return (float)(stats.damage()*skill.speed());}
    static float waveDamage(FormConfig.Skill stats,FormDefinitions.Skill skill){return (float)(stats.damage()/Math.max(1,skill.count()));}
    static double waveRadius(double blastRadius) {return blastRadius*2.0;}

    static FormDefinitions.Spec loadSpec() {
        return FormDefinitions.read("/solarion-queens-rose-form.json", FormDefinitions.Spec.class);
    }

    // -----------------------------------------------------------------------
    // Pure testable helpers
    // -----------------------------------------------------------------------
    static float computeBloodSeaHealRatio(int enemiesCaught, double basePerEnemy, double affinityPower) {
        if (enemiesCaught <= 0 || basePerEnemy <= 0.0 || affinityPower <= 0.0) return 0f;
        return (float) Math.min(1.50, enemiesCaught * basePerEnemy * affinityPower);
    }

    static double stepFlightSpeed(double currentSpeed, double baseSpeed, double maxSpeed, double accel,
                                  double turnDegTick, double turnDegWindow) {
        double base = Math.max(0.1, baseSpeed);
        double cap = Math.max(base, maxSpeed);
        if (turnDegTick >= TURN_RESET_TICK_DEG || turnDegWindow >= TURN_RESET_WINDOW_DEG) {
            return base;
        }
        return Math.min(cap, Math.max(base, currentSpeed) + Math.max(0.0, accel));
    }

    static int computeMpAbsorb(float dealt, double ratio, int minMp, int maxMp) {
        if (dealt <= 0f || ratio <= 0.0) return 0;
        int raw = Math.round((float) (dealt * ratio));
        return Mth.clamp(raw, Math.max(0, minMp), Math.max(minMp, maxMp));
    }

    static boolean isUndeadTarget(LivingEntity entity) {
        return entity != null && entity.getMobType() == MobType.UNDEAD;
    }

    static double computeCoatFlightSpeed(double configuredSpeed) {
        return Mth.clamp(configuredSpeed, 0.25, 0.90);
    }

    static int regenIntervalTicks(boolean isNight, int dayTicks, int nightTicks) {
        return Math.max(1, isNight ? nightTicks : dayTicks);
    }

    static boolean isQueenNight(ServerLevel level) {
        return level != null && (level.isNight() || level.dimension().equals(Castle.KEY));
    }

    static boolean shouldGrantNightVision(int maxLocalBrightness) {
        return maxLocalBrightness <= 7;
    }

    static float mistGaugeRatio(float remainingTicks, int totalTicks) {
        if (totalTicks <= 0) return 0f;
        return Mth.clamp(remainingTicks / (float) totalTicks, 0f, 1f);
    }

    static String formatMistSeconds(float remainingTicks) {
        return String.format(Locale.ROOT, "%.1fs", Math.max(0f, remainingTicks) / 20.0f);
    }

    // -----------------------------------------------------------------------
    // Self-contained network channel
    // -----------------------------------------------------------------------
    static void registerNetwork() {
        if (SYNC != null) return;
        SYNC = NetworkRegistry.newSimpleChannel(
                ResourceLocation.fromNamespaceAndPath(Solarion.ID, "queens_rose_sync"),
                () -> SYNC_PROTO, SYNC_PROTO::equals, SYNC_PROTO::equals);
        SYNC.messageBuilder(FlightStatePacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((pkt, buf) -> {
                    buf.writeBoolean(pkt.wingFlying());
                    buf.writeFloat(pkt.speedRatio());
                })
                .decoder(buf -> new FlightStatePacket(buf.readBoolean(), buf.readFloat()))
                .consumerMainThread((pkt, ctx) -> {
                    var sender = ctx.get().getSender();
                    if (sender != null) handleFlightPacket(sender, pkt);
                })
                .add();
        SYNC.messageBuilder(QueenVisualStatePacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((pkt, buf) -> {
                    buf.writeUUID(pkt.playerId());
                    buf.writeBoolean(pkt.mistActive());
                    buf.writeBoolean(pkt.wingFlying());
                    buf.writeFloat(pkt.speedRatio());
                    buf.writeVarInt(pkt.castAction());
                    buf.writeVarInt(pkt.castDuration());
                    buf.writeVarInt(pkt.mistRemaining());
                    buf.writeVarInt(pkt.mistTotal());
                })
                .decoder(buf -> new QueenVisualStatePacket(buf.readUUID(), buf.readBoolean(),
                        buf.readBoolean(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(),
                        buf.readVarInt(), buf.readVarInt()))
                .consumerMainThread((pkt, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> QueensRoseClient.receiveVisualState(pkt)))
                .add();
        SYNC.messageBuilder(CoatFlightPacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((pkt, buf) -> buf.writeBoolean(pkt.flying()))
                .decoder(buf -> new CoatFlightPacket(buf.readBoolean()))
                .consumerMainThread((pkt, ctx) -> {
                    var sender = ctx.get().getSender();
                    if (sender != null) handleCoatFlightPacket(sender, pkt.flying());
                })
                .add();
        SYNC.messageBuilder(CoatFlightVisualPacket.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((pkt, buf) -> {
                    buf.writeUUID(pkt.playerId());
                    buf.writeBoolean(pkt.flying());
                })
                .decoder(buf -> new CoatFlightVisualPacket(buf.readUUID(), buf.readBoolean()))
                .consumerMainThread((pkt, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> NocturneArmorClient.receiveCoatFlight(pkt.playerId(), pkt.flying())))
                .add();
    }

    static void sendCoatFlightState(boolean flying) {
        if (SYNC != null) {
            SYNC.sendToServer(new CoatFlightPacket(flying));
        }
    }

    private static void handleCoatFlightPacket(ServerPlayer player, boolean requested) {
        UUID id = player.getUUID();
        boolean wearing = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)
                .is(CastleMobs.NOCTURNE_COAT.get());
        boolean allowed = requested && wearing && !Form.active(player)
                && !player.isInWater() && !player.isInLava() && !player.isPassenger();
        if (allowed) {
            if (!COAT_FLYING.contains(id)) {
                COAT_FLIGHT_SAVED_MAYFLY.put(id, player.getAbilities().mayfly);
                COAT_FLYING.add(id);
            }
            // Server-only mayfly prevents anti-cheat fly kick without triggering Creative flight on client
            player.getAbilities().mayfly = true;
            player.fallDistance = 0f;
            SYNC.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new CoatFlightVisualPacket(id, true));
        } else {
            endCoatFlightServer(player);
        }
    }

    static void endCoatFlightServer(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        boolean wasFlying = COAT_FLYING.remove(id);
        Boolean saved = COAT_FLIGHT_SAVED_MAYFLY.remove(id);
        if (saved != null && !player.isCreative() && !player.isSpectator() && !isQueenActive(player)) {
            player.getAbilities().mayfly = saved;
            player.getAbilities().flying = false;
        }
        if (wasFlying && SYNC != null) {
            SYNC.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new CoatFlightVisualPacket(id, false));
        }
    }

    static void sendFlightState(boolean wingFlying, float speedRatio) {
        if (SYNC != null) {
            SYNC.sendToServer(new FlightStatePacket(wingFlying, speedRatio));
        }
    }

    private static void broadcastVisual(ServerPlayer player, PlayerQueenState st, int castAction, int castDuration) {
        if (SYNC == null) return;
        var pkt = new QueenVisualStatePacket(player.getUUID(), st.mistActive, st.wingFlying,
                st.speedRatio, castAction, castDuration, st.mistRemaining, st.mistTotal);
        SYNC.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), pkt);
    }

    private static void sendVisualToViewer(ServerPlayer viewer, ServerPlayer target, PlayerQueenState st) {
        if (SYNC == null) return;
        var pkt = new QueenVisualStatePacket(target.getUUID(), st.mistActive, st.wingFlying,
                st.speedRatio, st.castAction, st.castDuration, st.mistRemaining, st.mistTotal);
        SYNC.send(PacketDistributor.PLAYER.with(() -> viewer), pkt);
    }

    private static void handleFlightPacket(ServerPlayer player, FlightStatePacket pkt) {
        var st = STATES.get(player.getUUID());
        if (st == null || !st.active || st.mistActive) return;
        boolean flying = pkt.wingFlying() && !player.isInWater() && !player.isInLava() && !player.isPassenger();
        boolean changed = st.wingFlying != flying;
        st.wingFlying = flying;
        st.speedRatio = flying ? Mth.clamp(pkt.speedRatio(), 0f, 1f) : 0f;
        if (flying) {
            if (!st.abilitySaved) {
                captureAbilities(player, st);
            }
            // Server-only mayfly prevents anti-cheat flight kick without sending Creative flight to client
            player.getAbilities().mayfly = true;
            player.fallDistance = 0f;
        } else if (changed && !st.mistActive) {
            restoreAbilitiesServerOnly(player, st);
        }
        broadcastVisual(player, st, 0, 0);
    }

    private static void captureAbilities(ServerPlayer p, PlayerQueenState st) {
        st.abilitySaved = true;
        st.prevMayfly = p.getAbilities().mayfly;
        st.prevFlying = p.getAbilities().flying;
        st.prevFlyingSpeed = p.getAbilities().getFlyingSpeed();
    }

    private static void restoreAbilitiesAndSync(ServerPlayer p, PlayerQueenState st) {
        if (!st.abilitySaved) return;
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = st.prevMayfly;
            p.getAbilities().flying = st.prevMayfly && st.prevFlying;
            p.getAbilities().setFlyingSpeed(st.prevFlyingSpeed);
        } else {
            p.getAbilities().setFlyingSpeed(st.prevFlyingSpeed);
        }
        p.onUpdateAbilities();
        st.abilitySaved = false;
    }

    private static void restoreAbilitiesServerOnly(ServerPlayer p, PlayerQueenState st) {
        if (!st.abilitySaved) return;
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = st.prevMayfly;
            p.getAbilities().flying = st.prevMayfly && st.prevFlying;
            p.getAbilities().setFlyingSpeed(st.prevFlyingSpeed);
        }
        st.abilitySaved = false;
    }

    // -----------------------------------------------------------------------
    // Registration & Lifecycle Parts
    // -----------------------------------------------------------------------
    private static final java.util.concurrent.atomic.AtomicBoolean DEFINITIONS_REGISTERED = new java.util.concurrent.atomic.AtomicBoolean();

    static void registerDefinitions() {
        if (!DEFINITIONS_REGISTERED.compareAndSet(false, true)) return;
        registerNetwork();
        FormBehaviors.registerAction("solarion:queen_blood_orb", QueensRoseForm::castBloodOrb);
        FormBehaviors.registerAction("solarion:queen_blood_sea", QueensRoseForm::castBloodSea);
        FormBehaviors.registerAction("solarion:queen_vampire_sword", QueensRoseForm::castVampireSword);
        FormBehaviors.registerAction("solarion:queen_red_mist", QueensRoseForm::castRedMist);
        FormBehaviors.registerAction("solarion:queen_red_devil", QueensRoseForm::castRedDevil);
        FormBehaviors.registerAction("solarion:queen_apocalypse", QueensRoseForm::castApocalypse);

        FormBehaviors.registerPart("solarion:queen_mp_absorb", QueensRoseForm::mpAbsorbPart);
        FormBehaviors.registerPart("solarion:queen_wing_flight", QueensRoseForm::wingFlightPart);
        FormBehaviors.registerPart("solarion:queen_undead_neutral", QueensRoseForm::undeadNeutralPart);
        FormBehaviors.registerPart("solarion:queen_state_guard", QueensRoseForm::stateGuardPart);
        FormBehaviors.registerPart("solarion:queen_hidden_regen", QueensRoseForm::hiddenRegenPart);

        FormDefinitions.registerData(loadSpec());
    }

    static boolean isQueenActive(Player player) {
        if (player == null) return false;
        var st = STATES.get(player.getUUID());
        return st != null && st.active;
    }

    static boolean isMistActive(Player player) {
        if (player == null) return false;
        var st = STATES.get(player.getUUID());
        return st != null && st.active && st.mistActive;
    }

    /** Called on EVERY hit inflicted by Queen Elisabeth form skills/projectiles. */
    static void onQueenHit(ServerPlayer player, LivingEntity target, float dealt) {
        var st = STATES.get(player.getUUID());
        if (st == null || !st.active || dealt <= 0f) return;
        if (isUndeadTarget(target)) {
            st.provokedUndead.add(target.getUUID());
        }
        int gain = computeMpAbsorb(dealt, st.mpRatio, st.mpMin, st.mpMax);
        if (gain > 0) {
            MagicState.get(player).recharge(gain, MagicState.capacity(player)).commit(player);
        }
    }

    private static DamageSource bypassCooldownMagic(ServerPlayer owner) {
        DamageSource base = owner.damageSources().indirectMagic(owner, owner);
        return new DamageSource(base.typeHolder(), owner, owner) {
            @Override public boolean is(TagKey<DamageType> tag) {
                return tag == DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
            }
        };
    }

    private static void stateGuardPart(Form.Session s, FormDefinitions.Part part,
                                       FormBehaviors.Event event, LivingEntity target, float amount) {
        var p = s.player;
        if (event == FormBehaviors.Event.START) {
            var st = STATES.computeIfAbsent(p.getUUID(), k -> new PlayerQueenState());
            CastleRewards.dismissElisabethAlly(p);
            st.active = true;
            st.mistActive = false;
            st.mistRemaining = 0;
            st.mistTotal = 0;
            st.wingFlying = false;
            st.speedRatio = 0f;
            st.castAction = 0;
            st.castDuration = 0;
            st.provokedUndead.clear();
            // Restore charge immediately so Queen's Rose has zero gauge depletion
            var item = s.item();
            if (!item.isEmpty()) {
                var g = s.definition.gauge().get();
                FormItem.setCharge(item, g.capacity(), g);
            }
            // Subtle crimson mist burst & bespoke awakening SFX on transformation start
            ServerLevel sl = p.serverLevel();
            sl.sendParticles(MIST_DUST, p.getX(), p.getY() + 1.0, p.getZ(), 14, 0.45, 0.72, 0.45, 0.025);
            sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), p.getX(), p.getY() + 1.0, p.getZ(), 6, 0.42, 0.65, 0.42, 0.02);
            sl.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                    CastleMobs.sound("queens_rose_transform"), SoundSource.PLAYERS,
                    Math.max(1.1f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f), 1.0f);
            broadcastVisual(p, st, 0, 0);
        } else if (event == FormBehaviors.Event.END) {
            // Subtle black mist burst & bespoke dispersal SFX when cancelling transformation
            ServerLevel sl = p.serverLevel();
            sl.sendParticles(BLACK_MIST_DUST, p.getX(), p.getY() + 1.0, p.getZ(), 16, 0.48, 0.75, 0.48, 0.02);
            sl.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.0, p.getZ(), 8, 0.42, 0.65, 0.42, 0.02);
            sl.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                    CastleMobs.sound("queens_rose_detransform"), SoundSource.PLAYERS,
                    Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.15f), 1.0f);
            var st = STATES.remove(p.getUUID());
            if (st != null) {
                boolean wasMist = st.mistActive;
                p.noPhysics = p.isSpectator();
                if (wasMist) {
                    Vec3 safe = findSafeExitPos(sl, p, p.position());
                    if (safe.distanceToSqr(p.position()) > 1e-4) {
                        p.teleportTo(sl, safe.x, safe.y, safe.z, p.getYRot(), p.getXRot());
                    }
                }
                if (wasMist || st.wingFlying || st.abilitySaved) {
                    restoreAbilitiesAndSync(p, st);
                }
                if (st.autoNightVision) {
                    p.removeEffect(MobEffects.NIGHT_VISION);
                    st.autoNightVision = false;
                }
                st.active = false;
                st.mistActive = false;
                st.mistRemaining = 0;
                st.mistTotal = 0;
                st.wingFlying = false;
                st.speedRatio = 0f;
                broadcastVisual(p, st, 0, 0);
            }
            var item = s.item();
            if (!item.isEmpty()) {
                var g = s.definition.gauge().get();
                FormItem.setCharge(item, g.capacity(), g);
            }
        } else if (event == FormBehaviors.Event.MOVE) {
            var st = STATES.get(p.getUUID());
            if (st == null) return;
            if (st.mistActive) {
                tickPlayerMist(p, st);
            }
        }
    }

    private static void mpAbsorbPart(Form.Session s, FormDefinitions.Part part,
                                     FormBehaviors.Event event, LivingEntity target, float amount) {
        var st = STATES.get(s.player.getUUID());
        if (st == null) return;
        if (event == FormBehaviors.Event.START) {
            st.mpRatio = part.value();
            st.mpMin = (int) part.secondary();
            st.mpMax = (int) part.tertiary();
        } else if (event == FormBehaviors.Event.HIT && amount > 0f && target != null) {
            onQueenHit(s.player, target, amount);
        }
    }

    private static void wingFlightPart(Form.Session s, FormDefinitions.Part part,
                                       FormBehaviors.Event event, LivingEntity target, float amount) {
        var st = STATES.get(s.player.getUUID());
        if (st == null) return;
        if (event == FormBehaviors.Event.MOVE && st.wingFlying) {
            s.player.fallDistance = 0f;
        }
    }

    private static void hiddenRegenPart(Form.Session s, FormDefinitions.Part part,
                                        FormBehaviors.Event event, LivingEntity target, float amount) {
        if (event != FormBehaviors.Event.START) return;
        var st = STATES.get(s.player.getUUID());
        if (st == null) return;
        st.regenDayInterval = Math.max(1, (int) Math.round(part.value()));
        st.regenNightInterval = Math.max(1, (int) Math.round(part.secondary()));
        st.regenAmount = Math.max(0.1f, (float) part.tertiary());
        st.regenTicks = 0;
    }

    private static void undeadNeutralPart(Form.Session s, FormDefinitions.Part part,
                                          FormBehaviors.Event event, LivingEntity target, float amount) {
        var st = STATES.get(s.player.getUUID());
        if (st == null) return;
        if (event == FormBehaviors.Event.START) {
            st.undeadRadius = Math.max(8.0, part.value());
            deaggroUndeadAround(s.player, st);
        } else if (event == FormBehaviors.Event.MOVE && s.player.tickCount % 10 == 0) {
            deaggroUndeadAround(s.player, st);
        }
    }

    private static void deaggroUndeadAround(ServerPlayer player, PlayerQueenState st) {
        double r = st.undeadRadius;
        var box = player.getBoundingBox().inflate(r);
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, box,
                m -> isUndeadTarget(m) && !st.provokedUndead.contains(m.getUUID()))) {
            if (mob.getTarget() == player) {
                mob.setTarget(null);
            }
            if (mob.getLastHurtByMob() == player) {
                mob.setLastHurtByMob(null);
            }
        }
    }

    // -----------------------------------------------------------------------
    // Normal Attack & 4 Active Skills
    // -----------------------------------------------------------------------
    private static boolean castBloodOrb(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var p = s.player;
        var st = STATES.get(p.getUUID());
        if (st != null && st.mistActive) return false;
        ServerLevel sl = p.serverLevel();
        Vec3 dir = p.getLookAngle().normalize();
        Vec3 start = p.getEyePosition().add(dir.scale(0.85)).add(0, -0.18, 0);
        CastleProjectile.fire(sl, p, CastleProjectile.KIND_BLOOD_ORB, 0,
                start, dir, (float) stats.damage(), skill.speed(),
                Math.max(20, (int) Math.ceil(stats.range() / skill.speed()) + 10),
                0, true, stats.range(), 0.0);
        sl.sendParticles(CHARGE_DUST, start.x, start.y, start.z, 8, 0.2, 0.2, 0.2, 0.04);
        if (st != null) broadcastVisual(p, st, CastleStage3.Elisabeth.ACTION_BLOOD_ORB, 10);
        return true;
    }

    private static boolean castBloodSea(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var p = s.player;
        var st = STATES.get(p.getUUID());
        if (st != null && st.mistActive) return false;
        ServerLevel sl = p.serverLevel();
        double radius = stats.range();
        float pulseDmg = waveDamage(stats,skill);
        double affinityPow = AffinityScaling.power(Solarion.get(p), PlayerData.Affinity.CHAOS);
        Vec3 center = p.position();
        BLOOD_SEAS.add(new PlayerBloodSea(p.getUUID(), sl.dimension(), center,
                radius, pulseDmg, skill.speed(), affinityPow));
        HereticVfxEntity.spawnBloodSea(sl, center, (float) radius, 44);
        if (st != null) broadcastVisual(p, st, CastleStage3.Elisabeth.ACTION_BLOOD_SEA, 24);
        return true;
    }

    private static boolean castVampireSword(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var p = s.player;
        var st = STATES.get(p.getUUID());
        if (st != null && st.mistActive) return false;
        ServerLevel sl = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle().normalize();
        Vec3 targetPoint = findAimPoint(sl, p, eye, look, stats.range());

        double rad = p.getYRot() * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad));
        Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
        int total = Math.max(1, skill.count());
        for (int i = 0; i < total; i++) {
            float u = total <= 1 ? 0f : (i / (float) (total - 1)) * 2f - 1f;
            double sideOffset = u * 2.85;
            double heightOffset = 3.25 + (1.0 - u * u) * 1.15;
            Vec3 origin = p.position().add(right.scale(sideOffset)).add(fwd.scale(0.8)).add(0, heightOffset, 0);
            QUEUED_SWORDS.add(new QueuedSword(p.getUUID(), sl.dimension(), origin, targetPoint,
                    (float) stats.damage(), skill.speed(), stats.range(), i * 3));
        }
        if (st != null) broadcastVisual(p, st, CastleStage3.Elisabeth.ACTION_VAMPIRE_SWORD, 24);
        return true;
    }

    private static boolean castRedMist(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var p = s.player;
        var st = STATES.get(p.getUUID());
        if (st == null || st.mistActive) return false;
        st.wingFlying = false;
        st.speedRatio = 0f;
        if (!st.abilitySaved) {
            captureAbilities(p, st);
        }
        st.mistActive = true;
        st.mistTotal = durationTicks(skill);
        st.mistRemaining = st.mistTotal;
        st.mistInterval = pulseInterval(skill);
        st.mistRadius = stats.range();
        st.mistDamage = stats.damage();

        p.setSprinting(false);
        p.setOnGround(false);
        p.noPhysics = true;
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.getAbilities().setFlyingSpeed(0.065f);
        p.onUpdateAbilities();
        p.fallDistance = 0f;
        if (p.getDeltaMovement().y <= 0.05) {
            p.setDeltaMovement(p.getDeltaMovement().x, 0.18, p.getDeltaMovement().z);
            p.hurtMarked = true;
        }

        ServerLevel sl = p.serverLevel();
        sl.sendParticles(MIST_DARK_DUST, p.getX(), p.getY() + 1.2, p.getZ(), 24, 0.55, 0.85, 0.55, 0.03);
        sl.sendParticles(MIST_DUST, p.getX(), p.getY() + 1.2, p.getZ(), 20, 0.50, 0.78, 0.50, 0.04);
        float vol = Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.25f);
        sl.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                CastleMobs.sound("elisabeth_mist_vanish"), SoundSource.PLAYERS, vol, 1.02f);
        broadcastVisual(p, st, 0, 0);
        return true;
    }

    private static Vec3 findSafeExitPos(ServerLevel level, ServerPlayer player, Vec3 current) {
        var dims = player.getDimensions(player.getPose());
        if (level.noCollision(player, dims.makeBoundingBox(current))) {
            return current;
        }
        int bx = Mth.floor(current.x);
        int by = Mth.floor(current.y);
        int bz = Mth.floor(current.z);
        int[] dyOrder = {0, 1, -1, 2, -2, 3, -3, 4, 5, 6};
        for (int r = 0; r <= 6; r++) {
            for (int dy : dyOrder) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (r > 0 && Math.abs(dx) != r && Math.abs(dz) != r) continue;
                        Vec3 cand = new Vec3(bx + dx + 0.5, by + dy, bz + dz + 0.5);
                        if (level.noCollision(player, dims.makeBoundingBox(cand))) {
                            return cand;
                        }
                    }
                }
            }
        }
        return current;
    }

    private static void tickPlayerMist(ServerPlayer p, PlayerQueenState st) {
        st.mistRemaining--;
        p.setSprinting(false);
        p.setOnGround(false);
        p.noPhysics = true;
        p.fallDistance = 0f;
        if (!p.getAbilities().mayfly || !p.getAbilities().flying) {
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }
        if (st.mistRemaining > 0 && st.mistRemaining % 10 == 0) {
            broadcastVisual(p, st, 0, 0);
        }
        ServerLevel sl = p.serverLevel();
        if (st.mistRemaining % 2 == 0) {
            sl.sendParticles(MIST_DUST, p.getX(), p.getY() + 1.05, p.getZ(), 2, 0.55, 0.75, 0.55, 0.02);
            sl.sendParticles(MIST_DARK_DUST, p.getX(), p.getY() + 1.05, p.getZ(), 1, 0.50, 0.70, 0.50, 0.01);
        }
        if (st.mistRemaining % st.mistInterval == 0) {
            double r = st.mistRadius;
            double rSq = r * r;
            var box = new AABB(p.getX() - r, p.getY() - 0.6, p.getZ() - r,
                    p.getX() + r, p.getY() + 2.8, p.getZ() + r);
            DamageSource src = bypassCooldownMagic(p);
            for (LivingEntity victim : sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> FormBehaviors.validTarget(p, e))) {
                double dx = victim.getX() - p.getX();
                double dz = victim.getZ() - p.getZ();
                if (dx * dx + dz * dz > rSq) continue;
                float dmg = (float) (st.mistDamage
                        * Encounters.factor(victim, PlayerData.Affinity.SPACE)
                        * Passives.power(p));
                if (dmg <= 0f) continue;
                float before = victim.getHealth() + victim.getAbsorptionAmount();
                if (BranchEffects.chaos(p,victim,src,dmg)) {
                    float dealt = Math.max(0f, before - (victim.getHealth() + victim.getAbsorptionAmount()));
                    onQueenHit(p, victim, dealt);
                    sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(),
                            victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(),
                            4, 0.25, 0.25, 0.25, 0.04);
                }
            }
        }
        if (st.mistRemaining <= 0) {
            exitMist(p, st);
        }
    }

    private static void exitMist(ServerPlayer p, PlayerQueenState st) {
        st.mistActive = false;
        st.mistRemaining = 0;
        st.mistTotal = 0;
        p.noPhysics = p.isSpectator();
        ServerLevel sl = p.serverLevel();
        Vec3 safe = findSafeExitPos(sl, p, p.position());
        if (safe.distanceToSqr(p.position()) > 1e-4) {
            p.teleportTo(sl, safe.x, safe.y, safe.z, p.getYRot(), p.getXRot());
        }
        restoreAbilitiesAndSync(p, st);
        sl.sendParticles(MIST_DUST, p.getX(), p.getY() + 1.2, p.getZ(), 24, 0.60, 0.85, 0.60, 0.04);
        sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), p.getX(), p.getY() + 1.2, p.getZ(), 18, 0.55, 0.8, 0.55, 0.05);
        float vol = Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.2f);
        sl.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                CastleMobs.sound("elisabeth_mist_appear"), SoundSource.PLAYERS, vol, 1.0f);
        broadcastVisual(p, st, 0, 0);
    }

    private static Vec3 playerHandPos(ServerPlayer p) {
        double rad = p.getYRot() * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.cos(rad), 0, -Math.sin(rad));
        Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
        return p.position().add(right.scale(0.52)).add(fwd.scale(0.55)).add(0, 1.48, 0);
    }

    private static boolean castRedDevil(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var p = s.player;
        var st = STATES.get(p.getUUID());
        if (st != null && st.mistActive) return false;
        ServerLevel sl = p.serverLevel();
        Vec3 dir = p.getLookAngle().normalize();
        double rangeScale = AffinityScaling.range(Solarion.get(p), skill.affinity());
        double blastRadius = RED_DEVIL_BASE_BLAST * rangeScale;
        double waveRadius = waveRadius(blastRadius);
        RED_DEVILS.add(new PendingRedDevilCharge(p.getUUID(), sl.dimension(), dir,
                (float) stats.damage(), skill.speed(), stats.range(),
                blastRadius, waveRadius, skill.count()));
        Vec3 hand = playerHandPos(p);
        float vol = Math.max(1.2f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.35f);
        sl.playSound(null, hand.x, hand.y, hand.z,
                CastleMobs.sound("elisabeth_red_devil_charge"), SoundSource.PLAYERS, vol, 1.0f);
        if (st != null) broadcastVisual(p, st, CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE, RED_DEVIL_CHARGE_TICKS);
        return true;
    }

    private static boolean castApocalypse(Form.Session s, FormDefinitions.Skill skill, FormConfig.Skill stats) {
        var p = s.player;
        var st = STATES.get(p.getUUID());
        if (st != null && st.mistActive) return false;
        ServerLevel sl = p.serverLevel();

        // Anchor the 4-layer sky sigil fixed directly ABOVE the player's position
        Vec3 anchorBase = p.position();
        double groundY = anchorBase.y;
        double sigilY = groundY + 11.0;
        // Clamp below solid ceilings indoors while staying cleanly above the player
        var baseBlock = BlockPos.containing(anchorBase.x, groundY + 2, anchorBase.z);
        for (int dy = 2; dy <= 12; dy++) {
            if (!sl.getBlockState(baseBlock.offset(0, dy, 0)).getCollisionShape(sl, baseBlock.offset(0, dy, 0)).isEmpty()) {
                sigilY = Math.max(groundY + 5.0, baseBlock.getY() + dy - 1.2);
                break;
            }
        }
        Vec3 sigilCenter = new Vec3(anchorBase.x, sigilY, anchorBase.z);
        double areaRadius = stats.range();
        int rainTicks = durationTicks(skill);
        float pillarDmg = pillarDamage(stats,skill);

        var pkt = new SigilStart("apocalypse_sky_sigil", sl.getGameTime(), p.getId(),
                sigilCenter, 0f, -90f, sl.random.nextLong());
        for (ServerPlayer viewer : sl.players()) {
            if (viewer.distanceToSqr(sigilCenter) <= 130.0 * 130.0) {
                PlayerSync.startCircle(viewer, pkt);
            }
        }
        float vol = Math.max(1.35f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.55f);
        sl.playSound(null, sigilCenter.x, sigilCenter.y - 2.0, sigilCenter.z,
                CastleMobs.sound("elisabeth_apocalypse_deploy"), SoundSource.PLAYERS, vol, 0.96f);
        sl.sendParticles(CHARGE_DUST, sigilCenter.x, sigilCenter.y - 1.5, sigilCenter.z, 36, 4.5, 0.8, 4.5, 0.10);

        STORMS.add(new PlayerApocalypseStorm(p.getUUID(), sl.dimension(), sigilCenter,
                groundY, areaRadius, pillarDmg, rainTicks));
        if (st != null) broadcastVisual(p, st, CastleStage3.Elisabeth.ACTION_APOCALYPSE_DEPLOY, 22);
        return true;
    }

    private static Vec3 findAimPoint(ServerLevel sl, ServerPlayer p, Vec3 eye, Vec3 look, double range) {
        double bestDot = Math.cos(Math.toRadians(18.0));
        LivingEntity locked = null;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
                cand -> FormBehaviors.validTarget(p, cand) && cand.distanceToSqr(p) <= range * range && p.hasLineOfSight(cand))) {
            double dot = e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look);
            if (dot > bestDot) {
                bestDot = dot;
                locked = e;
            }
        }
        if (locked != null) return locked.position().add(0, locked.getBbHeight() * 0.5, 0);
        var hit = sl.clip(new ClipContext(eye, eye.add(look.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() != HitResult.Type.MISS ? hit.getLocation() : eye.add(look.scale(Math.min(18.0, range)));
    }

    // -----------------------------------------------------------------------
    // Server Tick & Forge Events
    // -----------------------------------------------------------------------
    @SubscribeEvent public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();

        // 1. Player Blood Sea zones
        if (!BLOOD_SEAS.isEmpty()) {
            var it = BLOOD_SEAS.iterator();
            while (it.hasNext()) {
                var z = it.next();
                var sl = server.getLevel(z.dimension);
                var owner = server.getPlayerList().getPlayer(z.ownerId);
                if (sl == null || owner == null || !owner.isAlive()) {
                    it.remove();
                    continue;
                }
                z.age++;
                if (z.pulsesDone < PlayerBloodSea.PULSE_TICKS.length
                        && z.age >= PlayerBloodSea.PULSE_TICKS[z.pulsesDone]) {
                    z.pulsesDone++;
                    double rSq = z.radius * z.radius;
                    var box = new AABB(
                            z.center.x - z.radius, z.center.y - 1.5, z.center.z - z.radius,
                            z.center.x + z.radius, z.center.y + 3.2, z.center.z + z.radius);
                    var src = bypassCooldownMagic(owner);
                    float pulseDealt = 0f;
                    List<LivingEntity> hitList = new ArrayList<>();
                    for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box,
                            e -> FormBehaviors.validTarget(owner, e))) {
                        double dx = target.getX() - z.center.x;
                        double dz = target.getZ() - z.center.z;
                        double dy = target.getY() - z.center.y;
                        if (dx * dx + dz * dz > rSq || dy < -1.5 || dy > 2.8) continue;
                        float dmg = (float) (z.pulseDamage
                                * Encounters.factor(target, PlayerData.Affinity.CHAOS)
                                * Passives.power(owner));
                        if (dmg <= 0f) continue;
                        float before = target.getHealth() + target.getAbsorptionAmount();
                        if (BranchEffects.chaos(owner,target,src,dmg)) {
                            float dealt = Math.max(0f, before - (target.getHealth() + target.getAbsorptionAmount()));
                            pulseDealt += dealt;
                            z.caught.add(target.getUUID());
                            hitList.add(target);
                            onQueenHit(owner, target, dealt);
                            sl.sendParticles(MIST_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                                    target.getZ(), 5, 0.25, 0.3, 0.25, 0.04);
                        }
                    }
                    if (pulseDealt > 0f && owner.isAlive()) {
                        float healRatio = computeBloodSeaHealRatio(z.caught.size(), z.healPerEnemyBase, z.affinityPower);
                        owner.heal(pulseDealt * healRatio);
                        for (LivingEntity h : hitList) {
                            HereticVfxEntity.spawnBloodSiphon(sl, h.getBoundingBox().getCenter(),
                                    owner.getBoundingBox().getCenter());
                        }
                    }
                }
                if (z.age >= 44) it.remove();
            }
        }

        // 2. Queued Vampire Swords (5 sequential overhead gates)
        if (!QUEUED_SWORDS.isEmpty()) {
            var it = QUEUED_SWORDS.iterator();
            while (it.hasNext()) {
                var q = it.next();
                var sl = server.getLevel(q.dimension);
                var owner = server.getPlayerList().getPlayer(q.ownerId);
                if (sl == null || owner == null || !owner.isAlive()) {
                    it.remove();
                    continue;
                }
                q.countdown--;
                if (!q.gateOpened && q.countdown <= 0) {
                    q.gateOpened = true;
                    q.countdown = GATE_DELAY;
                    Vec3 aim = q.targetPoint.subtract(q.origin);
                    if (aim.lengthSqr() < 1e-4) aim = owner.getLookAngle();
                    aim = aim.normalize();
                    float aimYaw = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0f;
                    float aimPitch = (float) (-Math.asin(Mth.clamp(aim.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
                    var pkt = new SigilStart("vampire_sword_gate", sl.getGameTime(), owner.getId(),
                            q.origin, aimYaw, aimPitch, sl.random.nextLong());
                    for (ServerPlayer viewer : sl.players()) {
                        if (viewer.distanceToSqr(q.origin) <= 80.0 * 80.0) {
                            PlayerSync.startCircle(viewer, pkt);
                        }
                    }
                    float vol = Math.max(0.9f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.05f);
                    sl.playSound(null, q.origin.x, q.origin.y, q.origin.z,
                            CastleMobs.sound("elisabeth_vampire_sword_cast"), SoundSource.PLAYERS, vol, 0.92f + sl.random.nextFloat() * 0.22f);
                    sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), q.origin.x, q.origin.y, q.origin.z,
                            8, 0.4, 0.4, 0.4, 0.04);
                } else if (q.gateOpened && q.countdown <= 0) {
                    Vec3 aim = q.targetPoint.subtract(q.origin);
                    if (aim.lengthSqr() < 1e-4) aim = owner.getLookAngle();
                    aim = aim.normalize();
                    CastleProjectile.fire(sl, owner, CastleProjectile.KIND_VAMPIRE_SWORD, 0,
                            q.origin, aim, q.damage, q.speed,
                            Math.max(24, (int) Math.ceil(q.range / q.speed) + 10),
                            0, true, q.range, 0.0);
                    float vol = Math.max(1.0f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.15f);
                    sl.playSound(null, q.origin.x, q.origin.y, q.origin.z,
                            CastleMobs.sound("elisabeth_vampire_sword_fire"), SoundSource.PLAYERS, vol, 0.94f + sl.random.nextFloat() * 0.16f);
                    sl.sendParticles(CHARGE_DUST, q.origin.x, q.origin.y, q.origin.z, 10, 0.3, 0.3, 0.3, 0.06);
                    it.remove();
                }
            }
        }

        // 2b. Red Devil charges (sequential upright crimson magic circles + spear launch)
        if (!RED_DEVILS.isEmpty()) {
            var it = RED_DEVILS.iterator();
            while (it.hasNext()) {
                var rd = it.next();
                var sl = server.getLevel(rd.dimension);
                var owner = server.getPlayerList().getPlayer(rd.ownerId);
                var st = owner != null ? STATES.get(owner.getUUID()) : null;
                if (sl == null || owner == null || !owner.isAlive() || st == null || !st.active || st.mistActive) {
                    it.remove();
                    continue;
                }
                rd.age++;
                Vec3 origin = playerHandPos(owner);
                if (rd.age <= 8) {
                    rd.lockedDir = owner.getLookAngle().normalize();
                }
                if (rd.age == 8) {
                    var hit = sl.clip(new ClipContext(origin, origin.add(rd.lockedDir.scale(rd.range)),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
                    rd.maxGateDist = hit.getType() != HitResult.Type.MISS
                            ? (float) Math.max(4.0, hit.getLocation().distanceTo(origin) - 0.8)
                            : (float) Math.min(28.0, rd.range);
                }

                // Swirling crimson charge particles around raised right hand
                for (int i = 0; i < 3; i++) {
                    double a = (rd.age * 0.65) + i * (Math.PI * 2 / 3);
                    double r = 1.35 * (1.0 - 0.55 * (rd.age / (float) RED_DEVIL_CHARGE_TICKS));
                    sl.sendParticles(CHARGE_DUST,
                            origin.x + Math.cos(a) * r,
                            origin.y + Math.sin(a) * r * 0.6,
                            origin.z + Math.sin(a) * r,
                            1, 0, 0.02, 0, 0.02);
                }

                int firstGateTick = 9;
                int lastGateTick = 22;
                int nextThreshold = firstGateTick + (rd.gatesSpawned * (lastGateTick - firstGateTick)) / Math.max(1, rd.totalGates - 1);
                if (rd.gatesSpawned < rd.totalGates && rd.age >= nextThreshold) {
                    float spacing = Math.min(4.8f, Math.max(2.4f, (rd.maxGateDist - 2.2f) / Math.max(1, rd.totalGates)));
                    double distAlong = 2.4 + rd.gatesSpawned * spacing;
                    if (distAlong <= rd.maxGateDist + 0.5) {
                        Vec3 gatePos = origin.add(rd.lockedDir.scale(distAlong));
                        float aimYaw = (float) (Mth.atan2(rd.lockedDir.z, rd.lockedDir.x) * Mth.RAD_TO_DEG) - 90.0f;
                        float aimPitch = (float) (-Math.asin(Mth.clamp(rd.lockedDir.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
                        var pkt = new SigilStart("red_devil_gate", sl.getGameTime(), owner.getId(),
                                gatePos, aimYaw, aimPitch, sl.random.nextLong());
                        for (ServerPlayer viewer : sl.players()) {
                            if (viewer.distanceToSqr(gatePos) <= 80.0 * 80.0) {
                                PlayerSync.startCircle(viewer, pkt);
                            }
                        }
                        sl.playSound(null, gatePos.x, gatePos.y, gatePos.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                                SoundSource.PLAYERS, 0.9f, 0.72f + rd.gatesSpawned * 0.14f);
                        sl.sendParticles(HereticForest.CRIMSON_GLYPH.get(), gatePos.x, gatePos.y, gatePos.z,
                                10, 0.55, 0.55, 0.55, 0.04);
                    }
                    rd.gatesSpawned++;
                }

                if (rd.age >= RED_DEVIL_CHARGE_TICKS) {
                    int maxTicks = Math.max(25, (int) Math.ceil(rd.range / rd.speed) + 10);
                    CastleProjectile.fireRedDevilSpear(sl, owner, origin, rd.lockedDir,
                            rd.damage, rd.speed, maxTicks, rd.range,
                            rd.blastRadius, rd.waveRadius, true);
                    float vol = Math.max(1.3f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 1.45f);
                    sl.playSound(null, origin.x, origin.y, origin.z,
                            CastleMobs.sound("elisabeth_red_devil_throw"), SoundSource.PLAYERS, vol, 1.0f);
                    broadcastVisual(owner, st, CastleStage3.Elisabeth.ACTION_RED_DEVIL_THROW, 14);
                    it.remove();
                }
            }
        }

        // 3. Fixed 4-layer Apocalypse storms (player moves & attacks freely!)
        if (!STORMS.isEmpty()) {
            var it = STORMS.iterator();
            while (it.hasNext()) {
                var storm = it.next();
                var sl = server.getLevel(storm.dimension);
                var owner = server.getPlayerList().getPlayer(storm.ownerId);
                if (sl == null || owner == null) {
                    it.remove();
                    continue;
                }
                storm.age++;
                if (storm.age < APOCALYPSE_DEPLOY_TICKS) continue;
                int rainAge = storm.age - APOCALYPSE_DEPLOY_TICKS;
                if (rainAge % APOCALYPSE_PILLAR_INTERVAL == 0 && rainAge <= storm.rainDurationTicks) {
                    double r = storm.areaRadius;
                    var scan = new AABB(
                            storm.sigilCenter.x - r, storm.groundY - 4.0, storm.sigilCenter.z - r,
                            storm.sigilCenter.x + r, storm.sigilCenter.y + 1.0, storm.sigilCenter.z + r);
                    var targets = sl.getEntitiesOfClass(LivingEntity.class, scan,
                            e -> FormBehaviors.validTarget(owner, e));
                    double sx, sz, floorY = storm.groundY;
                    if (!targets.isEmpty() && ((rainAge / APOCALYPSE_PILLAR_INTERVAL) % 2 == 0)) {
                        var pick = targets.get(sl.random.nextInt(targets.size()));
                        sx = pick.getX() + (sl.random.nextDouble() - 0.5) * 2.2;
                        sz = pick.getZ() + (sl.random.nextDouble() - 0.5) * 2.2;
                        floorY = pick.getY();
                    } else {
                        double a = sl.random.nextDouble() * Math.PI * 2;
                        double d = r * 0.85 * Math.sqrt(sl.random.nextDouble());
                        sx = storm.sigilCenter.x + Math.cos(a) * d;
                        sz = storm.sigilCenter.z + Math.sin(a) * d;
                    }
                    double h = Math.max(7.0, storm.sigilCenter.y - floorY);
                    Vec3 gPos = new Vec3(sx, floorY, sz);
                    HereticVfxEntity.spawnApocalypsePillar(sl, gPos, (float) APOCALYPSE_PILLAR_RADIUS, (float) h, APOCALYPSE_WARNING_TICKS);
                    PILLARS.add(new PendingPlayerPillar(storm.ownerId, storm.dimension, gPos, h, storm.pillarDamage, APOCALYPSE_WARNING_TICKS));
                }
                if (rainAge >= storm.rainDurationTicks) it.remove();
            }
        }

        // 4. Detonate pending Apocalypse pillars
        if (!PILLARS.isEmpty()) {
            var it = PILLARS.iterator();
            while (it.hasNext()) {
                var pl = it.next();
                var sl = server.getLevel(pl.dimension);
                if (sl == null) {
                    it.remove();
                    continue;
                }
                if (--pl.remaining > 0) continue;
                var owner = server.getPlayerList().getPlayer(pl.ownerId);
                if (owner != null && owner.isAlive()) {
                    double hitR = APOCALYPSE_PILLAR_RADIUS + 0.4;
                    double hitRSq = hitR * hitR;
                    var box = new AABB(
                            pl.groundPos.x - hitR, pl.groundPos.y - 1.2, pl.groundPos.z - hitR,
                            pl.groundPos.x + hitR, pl.groundPos.y + pl.height + 1.0, pl.groundPos.z + hitR);
                    var src = bypassCooldownMagic(owner);
                    for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box,
                            e -> FormBehaviors.validTarget(owner, e))) {
                        double dx = target.getX() - pl.groundPos.x;
                        double dz = target.getZ() - pl.groundPos.z;
                        if (dx * dx + dz * dz > hitRSq) continue;
                        float dmg = (float) (pl.damage
                                * Encounters.factor(target, PlayerData.Affinity.CHAOS)
                                * Passives.power(owner));
                        if (dmg <= 0f) continue;
                        float before = target.getHealth() + target.getAbsorptionAmount();
                        if (BranchEffects.chaos(owner,target,src,dmg)) {
                            float dealt = Math.max(0f, before - (target.getHealth() + target.getAbsorptionAmount()));
                            onQueenHit(owner, target, dealt);
                        }
                    }
                }
                sl.sendParticles(CHARGE_DUST, pl.groundPos.x, pl.groundPos.y + 0.6, pl.groundPos.z,
                        7, 0.3, 0.7, 0.3, 0.06);
                float vol = Math.max(0.65f, MagicConfig.EFFECT_VOLUME.get().floatValue() * 0.75f);
                sl.playSound(null, pl.groundPos.x, pl.groundPos.y + 1.0, pl.groundPos.z,
                        CastleMobs.sound("elisabeth_apocalypse_pillar"),
                        SoundSource.PLAYERS, vol, 0.90f + sl.random.nextFloat() * 0.24f);
                it.remove();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void onMistAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && isMistActive(p)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void onMistHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && isMistActive(p)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void onUndeadTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewTarget() instanceof ServerPlayer p)) return;
        var st = STATES.get(p.getUUID());
        if (st == null || !st.active) return;
        var mob = event.getEntity();
        if (!isUndeadTarget(mob)) return;
        if (st.provokedUndead.contains(mob.getUUID())) return;
        if (DebugItems.hostile(mob, p)) return;
        event.setNewTarget(null);
    }

    @SubscribeEvent public static void onQueenAttackProvoke(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.isCanceled() || event.getAmount() <= 0f) return;
        if (event.getSource().getEntity() instanceof ServerPlayer p) {
            var st = STATES.get(p.getUUID());
            if (st != null && st.active && isUndeadTarget(event.getEntity())) {
                st.provokedUndead.add(event.getEntity().getUUID());
            }
        }
    }

    @SubscribeEvent public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            var st = STATES.get(target.getUUID());
            if (st != null && st.active) {
                sendVisualToViewer(viewer, target, st);
            }
            if (COAT_FLYING.contains(target.getUUID()) && SYNC != null) {
                SYNC.send(PacketDistributor.PLAYER.with(() -> viewer),
                        new CoatFlightVisualPacket(target.getUUID(), true));
            }
        }
    }

    @SubscribeEvent public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && isMistActive(sp)) {
            sp.noPhysics = true;
            sp.setOnGround(false);
            sp.setSprinting(false);
            sp.fallDistance = 0f;
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
        }
    }

    @SubscribeEvent public static void onPlayerTickCoatGuard(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
        var queen = STATES.get(sp.getUUID());
        if (queen != null && queen.active && sp.isAlive() && !sp.isSpectator()) {
            if (queen.mistActive) {
                sp.noPhysics = true;
                sp.setOnGround(false);
                sp.getAbilities().mayfly = true;
                sp.getAbilities().flying = true;
            }
            // Hidden regeneration (no MobEffectInstance -> zero icon in HUD or inventory)
            queen.regenTicks++;
            int interval = regenIntervalTicks(isQueenNight(sp.serverLevel()), queen.regenDayInterval, queen.regenNightInterval);
            if (queen.regenTicks >= interval) {
                queen.regenTicks = 0;
                if (sp.getHealth() < sp.getMaxHealth()) {
                    sp.heal(queen.regenAmount);
                }
            }
            // Auto Night Vision in dark surroundings (no icon, no particles, >220t to prevent flicker)
            boolean dark = shouldGrantNightVision(sp.serverLevel().getMaxLocalRawBrightness(sp.blockPosition()));
            if (dark) {
                var cur = sp.getEffect(MobEffects.NIGHT_VISION);
                if (cur == null || (queen.autoNightVision && cur.getDuration() <= 220)) {
                    sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
                    queen.autoNightVision = true;
                }
            } else if (queen.autoNightVision) {
                sp.removeEffect(MobEffects.NIGHT_VISION);
                queen.autoNightVision = false;
            }
        }
        if (!COAT_FLYING.contains(sp.getUUID())) return;
        boolean valid = sp.isAlive() && !sp.isSpectator() && !Form.active(sp)
                && sp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(CastleMobs.NOCTURNE_COAT.get())
                && !sp.onGround() && !sp.isInWater() && !sp.isInLava() && !sp.isPassenger();
        if (!valid) endCoatFlightServer(sp);
        else sp.fallDistance = 0f;
    }

    @SubscribeEvent public static void onCoatLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) endCoatFlightServer(sp);
    }

    @SubscribeEvent public static void onCoatTravel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) endCoatFlightServer(sp);
    }

    @SubscribeEvent public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
        COAT_FLYING.clear();
        COAT_FLIGHT_SAVED_MAYFLY.clear();
        BLOOD_SEAS.clear();
        QUEUED_SWORDS.clear();
        RED_DEVILS.clear();
        STORMS.clear();
        PILLARS.clear();
    }

    // -----------------------------------------------------------------------
    // Queen's Rose Item: NO gauge bar, tooltip ONLY 「復活の時…」, instant use
    // -----------------------------------------------------------------------
    static final class QueensRoseItem extends FormItem {
        QueensRoseItem() {
            super(ID);
        }

        @Override public Rarity getRarity(ItemStack stack) {
            return Rarity.EPIC;
        }

        @Override public boolean isBarVisible(ItemStack stack) {
            return false;
        }

        @Override public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
            if (!(owner instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) return;
            var g = definition().gauge().get();
            if (charge(stack, g) < g.capacity()) {
                setCharge(stack, g.capacity(), g);
            }
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.queens_rose"));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            if (!(player instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || Form.active(p)) {
                return InteractionResultHolder.fail(stack);
            }
            var def = definition();
            var g = def.gauge().get();
            setCharge(stack, g.capacity(), g);
            return Form.start(p, stack, def)
                    ? InteractionResultHolder.consume(stack)
                    : InteractionResultHolder.fail(stack);
        }
    }
}
