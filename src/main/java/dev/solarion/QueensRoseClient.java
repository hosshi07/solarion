package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Client-side renderer, volumetric Crimson Mist swap, royal obsidian-crimson aura,
 * and accelerating true 3D double-jump winged flight for Queen's Rose (女王のバラ).
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class QueensRoseClient {
    private static final DustParticleOptions DARK_AURA_DUST =
            new DustParticleOptions(new Vector3f(0.14f, 0.02f, 0.08f), 1.35f);
    private static final DustParticleOptions CRIMSON_SLIPSTREAM =
            new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.28f), 1.45f);

    private static final class VisualState {
        boolean mistActive;
        boolean wingFlying;
        float speedRatio;
        int castAction;
        int castDuration;
        long castStartTick;
    }

    private static final Map<UUID, VisualState> VISUALS = new HashMap<>();
    private static CastleStage3Client.ElisabethModel elisabethModel;

    // Local player double-jump accelerating flight state
    private static boolean wingFlying;
    private static boolean prevJumpDown;
    private static boolean airborneJumpReleased;
    private static double flightSpeed = 0.42;
    private static Vec3 prevLookDir;
    private static final double[] turnRing = new double[5];
    private static int turnRingIdx;
    private static int syncTicker;

    private static final java.util.concurrent.atomic.AtomicBoolean SETUP_DONE = new java.util.concurrent.atomic.AtomicBoolean();

    static void setup() {
        if (!SETUP_DONE.compareAndSet(false, true)) return;
        FormClient.registerRenderer("solarion:elisabeth_queen", QueensRoseClient::renderQueen);
        FormClient.registerAura("solarion:queens_rose_aura", QueensRoseClient::renderAura);
        FormClient.registerMovement("solarion:queen_wing_flight", QueensRoseClient::applyFlightMovement);
    }

    static void receiveVisualState(QueensRoseForm.QueenVisualStatePacket pkt) {
        var mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;
        var vs = VISUALS.computeIfAbsent(pkt.playerId(), k -> new VisualState());
        vs.mistActive = pkt.mistActive();
        vs.wingFlying = pkt.wingFlying();
        vs.speedRatio = pkt.speedRatio();
        if (pkt.castAction() > 0 && pkt.castDuration() > 0) {
            vs.castAction = pkt.castAction();
            vs.castDuration = pkt.castDuration();
            vs.castStartTick = now;
        }
        if (mc.player != null && pkt.playerId().equals(mc.player.getUUID()) && pkt.mistActive()) {
            wingFlying = false;
            flightSpeed = 0.42;
            prevLookDir = null;
        }
    }

    @SubscribeEvent public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        VISUALS.clear();
        resetFlightState();
    }

    private static void resetFlightState() {
        wingFlying = false;
        prevJumpDown = false;
        airborneJumpReleased = false;
        flightSpeed = 0.42;
        prevLookDir = null;
        java.util.Arrays.fill(turnRing, 0.0);
        turnRingIdx = 0;
        syncTicker = 0;
    }

    private static void renderQueen(RenderPlayerEvent.Pre event, net.minecraft.resources.ResourceLocation texture) {
        var p = event.getEntity();
        var vs = VISUALS.get(p.getUUID());
        float partial = event.getPartialTick();
        float age = p.tickCount + partial;

        if (vs != null && vs.mistActive) {
            CastleStage3Client.renderMistBody(event.getPoseStack(), event.getMultiBufferSource(), age);
            return;
        }
        if (elisabethModel == null) {
            elisabethModel = new CastleStage3Client.ElisabethModel();
        }
        boolean flying = (vs != null && vs.wingFlying)
                || (p == Minecraft.getInstance().player && wingFlying);
        float speedRatio = (p == Minecraft.getInstance().player && wingFlying)
                ? Mth.clamp((float) ((flightSpeed - 0.42) / (2.25 - 0.42)), 0f, 1f)
                : (vs != null ? vs.speedRatio : 0f);
        int castAction = 0;
        float castProgress = 0f;
        if (vs != null && vs.castAction > 0 && vs.castDuration > 0 && p.level() != null) {
            float elapsed = (p.level().getGameTime() - vs.castStartTick) + partial;
            if (elapsed >= 0f && elapsed < vs.castDuration) {
                castAction = vs.castAction;
                castProgress = Mth.clamp(elapsed / vs.castDuration, 0f, 1f);
            }
        }
        elisabethModel.renderForPlayer(event, texture, flying, speedRatio, castAction, castProgress);
    }

    private static void renderAura(RenderPlayerEvent.Pre event, FormDefinitions.Definition def) {
        var p = event.getEntity();
        var vs = VISUALS.get(p.getUUID());
        if (vs != null && vs.mistActive) return;
        if (p.level() == null) return;

        boolean flying = (vs != null && vs.wingFlying)
                || (p == Minecraft.getInstance().player && wingFlying);
        if (flying) {
            Vec3 vel = p.getDeltaMovement();
            double speed = vel.length();
            if (speed > 0.5 && p.getRandom().nextFloat() < 0.72f) {
                p.level().addParticle(CRIMSON_SLIPSTREAM,
                        p.getX() + (p.getRandom().nextDouble() - 0.5) * 1.4,
                        p.getY() + 0.7 + p.getRandom().nextDouble() * 1.2,
                        p.getZ() + (p.getRandom().nextDouble() - 0.5) * 1.4,
                        -vel.x * 0.2, -vel.y * 0.1, -vel.z * 0.2);
            }
        } else if (p.getRandom().nextFloat() < 0.22f) {
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            p.level().addParticle(p.getRandom().nextBoolean() ? DARK_AURA_DUST : HereticForest.CRIMSON_GLYPH.get(),
                    p.getX() + Math.cos(a) * 0.65,
                    p.getY() + 0.2 + p.getRandom().nextDouble() * 1.9,
                    p.getZ() + Math.sin(a) * 0.65,
                    0, 0.035, 0);
        }
    }

    private static void applyFlightMovement(LocalPlayer p, FormDefinitions.Part part, float original) {
        var vs = VISUALS.get(p.getUUID());
        if (vs != null && vs.mistActive) {
            p.setSprinting(false);
            if (wingFlying) {
                wingFlying = false;
                prevLookDir = null;
            }
            return;
        }

        double baseSpeed = Math.max(0.25, part.value());
        double maxSpeed = Math.max(baseSpeed, part.secondary());
        double accel = Math.max(0.004, part.tertiary());

        boolean jumpDown = p.input != null && p.input.jumping;
        boolean jumpPressed = jumpDown && !prevJumpDown;
        prevJumpDown = jumpDown;

        boolean canFlyHere = !p.isInWater() && !p.isInLava() && !p.isPassenger();
        if (p.onGround()) {
            airborneJumpReleased = false;
            if (wingFlying) stopLocalFlight(baseSpeed);
            return;
        }
        if (!jumpDown) {
            airborneJumpReleased = true;
        }

        if (!wingFlying) {
            if (jumpPressed && airborneJumpReleased && canFlyHere) {
                wingFlying = true;
                flightSpeed = baseSpeed;
                prevLookDir = p.getLookAngle().normalize();
                java.util.Arrays.fill(turnRing, 0.0);
                turnRingIdx = 0;
                syncTicker = 0;
                p.getAbilities().flying = false;
                QueensRoseForm.sendFlightState(true, 0f);
                p.level().addParticle(CRIMSON_SLIPSTREAM, p.getX(), p.getY() + 0.9, p.getZ(), 0, 0.12, 0);
            }
            return;
        }

        // Exit conditions while wing-flying
        if (!canFlyHere || (p.input != null && p.input.shiftKeyDown) || jumpPressed) {
            stopLocalFlight(baseSpeed);
            return;
        }

        // True 3D directional thrust following look vector (climbs straight UP when looking up!)
        p.getAbilities().flying = false;
        Vec3 look = p.getLookAngle();
        if (look.lengthSqr() < 1e-6) look = new Vec3(0, 0, 1);
        look = look.normalize();

        double turnDegTick = 0.0;
        if (prevLookDir != null) {
            double dot = Mth.clamp(prevLookDir.dot(look), -1.0, 1.0);
            turnDegTick = Math.toDegrees(Math.acos(dot));
        }
        prevLookDir = look;
        turnRing[turnRingIdx] = turnDegTick;
        turnRingIdx = (turnRingIdx + 1) % turnRing.length;
        double turnWindow = 0.0;
        for (double d : turnRing) turnWindow += d;

        double prevSpeed = flightSpeed;
        if (p.horizontalCollision) {
            flightSpeed = baseSpeed;
        } else {
            flightSpeed = QueensRoseForm.stepFlightSpeed(flightSpeed, baseSpeed, maxSpeed, accel,
                    turnDegTick, turnWindow);
        }

        if (prevSpeed > baseSpeed + 0.35 && flightSpeed == baseSpeed && p.level() != null) {
            // Subtle crimson wind-brake burst on sharp turn speed reset
            for (int i = 0; i < 6; i++) {
                p.level().addParticle(CRIMSON_SLIPSTREAM,
                        p.getX() + (p.getRandom().nextDouble() - 0.5) * 1.1,
                        p.getY() + 0.8 + (p.getRandom().nextDouble() - 0.5) * 0.6,
                        p.getZ() + (p.getRandom().nextDouble() - 0.5) * 1.1,
                        0, 0.04, 0);
            }
        }

        Vec3 moveDir = look;
        if (p.input != null && Math.abs(p.input.leftImpulse) > 0.05f) {
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() > 1e-4) {
                moveDir = look.add(right.normalize().scale(-p.input.leftImpulse * 0.32)).normalize();
            }
        }
        p.setDeltaMovement(moveDir.scale(flightSpeed));
        p.fallDistance = 0f;

        if (++syncTicker >= 5) {
            syncTicker = 0;
            float ratio = Mth.clamp((float) ((flightSpeed - baseSpeed) / Math.max(0.01, maxSpeed - baseSpeed)), 0f, 1f);
            QueensRoseForm.sendFlightState(true, ratio);
        }
    }

    private static void stopLocalFlight(double baseSpeed) {
        wingFlying = false;
        flightSpeed = baseSpeed;
        prevLookDir = null;
        java.util.Arrays.fill(turnRing, 0.0);
        QueensRoseForm.sendFlightState(false, 0f);
    }
}
