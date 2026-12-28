package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderBlockScreenEffectEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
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
    private static final ResourceLocation ABILITY_ATLAS =
            HereticForest.id("textures/gui/queens_rose_abilities.png");

    // Render-only instance per transformed player. Never added to the level or ticked by AI.
    static final class Image extends CastleStage3.Elisabeth {
        int cast, elapsed, duration;
        boolean flying;
        float speed;
        Image(net.minecraft.world.level.Level level) { super(CastleMobs.ELISABETH.get(), level); }
        @Override public int action() { return cast; }
        @Override public int actionTicks() { return elapsed; }
        @Override public int actionDuration() { return duration; }
        @Override public boolean playerImage() { return true; }
    }
    private static final class VisualState {
        Image image;
        boolean mistActive;
        int mistRemaining;
        int mistTotal;
        long mistSyncTick;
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
        boolean wasMist = vs.mistActive;
        vs.mistActive = pkt.mistActive();
        vs.mistRemaining = pkt.mistRemaining();
        vs.mistTotal = pkt.mistTotal();
        vs.mistSyncTick = now;
        vs.wingFlying = pkt.wingFlying();
        vs.speedRatio = pkt.speedRatio();
        if (pkt.castAction() > 0 && pkt.castDuration() > 0) {
            vs.castAction = pkt.castAction();
            vs.castDuration = pkt.castDuration();
            vs.castStartTick = now;
        }
        if (mc.player != null && pkt.playerId().equals(mc.player.getUUID())) {
            if (pkt.mistActive()) {
                wingFlying = false;
                flightSpeed = 0.42;
                prevLookDir = null;
                mc.player.noPhysics = true;
                mc.player.setOnGround(false);
                mc.player.setSprinting(false);
                mc.player.getAbilities().mayfly = true;
                mc.player.getAbilities().flying = true;
                mc.player.getAbilities().setFlyingSpeed(0.065f);
            } else if (wasMist) {
                mc.player.noPhysics = mc.player.isSpectator();
            }
        }
    }

    private static boolean isLocalMistActive(LocalPlayer p) {
        if (p == null) return false;
        var vs = VISUALS.get(p.getUUID());
        return vs != null && vs.mistActive;
    }

    @SubscribeEvent public static void onClientLivingTick(LivingEvent.LivingTickEvent event) {
        if (!event.getEntity().level().isClientSide) return;
        if (event.getEntity() instanceof LocalPlayer p && isLocalMistActive(p)) {
            p.noPhysics = true;
            p.setOnGround(false);
            p.setSprinting(false);
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.getAbilities().setFlyingSpeed(0.065f);
            p.fallDistance = 0f;
        }
    }

    @SubscribeEvent public static void onClientPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !event.player.level().isClientSide) return;
        if (event.player instanceof LocalPlayer p && isLocalMistActive(p)) {
            p.noPhysics = true;
            p.setOnGround(false);
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
        }
    }

    @SubscribeEvent public static void onBlockOverlay(RenderBlockScreenEffectEvent event) {
        if (event.getPlayer() instanceof LocalPlayer p && isLocalMistActive(p)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void onRenderHud(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) return;
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) return;
        var vs = VISUALS.get(mc.player.getUUID());
        if (vs == null || !vs.mistActive || vs.mistTotal <= 0) return;

        float elapsed = Math.max(0f, (mc.level.getGameTime() - vs.mistSyncTick) + event.getPartialTick());
        float rem = Math.max(0f, vs.mistRemaining - elapsed);
        float ratio = QueensRoseForm.mistGaugeRatio(rem, vs.mistTotal);
        boolean urgent = rem <= 50f;

        GuiGraphics g = event.getGuiGraphics();
        int screenW = event.getWindow().getGuiScaledWidth();
        int screenH = event.getWindow().getGuiScaledHeight();
        int panelW = 132;
        int panelH = 34;
        int x = screenW - 10 - panelW;
        int y = screenH - 10 - panelH;

        int edgeCol = 0xFF6A1724;
        int baseCol = 0xE8120B12;
        int lightCol = 0xFF381224;
        int accentCol = 0xFFE10D38;
        int textCol = 0xFFFFC4E8;
        if (FormClient.active() && FormClient.definition() != null && FormClient.definition().theme() != null) {
            var theme = FormClient.definition().theme();
            edgeCol = theme.edge();
            baseCol = (theme.base() & 0x00FFFFFF) | 0xE8000000;
            lightCol = theme.light();
            accentCol = theme.accent();
            textCol = theme.text();
        }
        int pulseBright = urgent ? (0xFF000000 | (Mth.sin((mc.level.getGameTime() + event.getPartialTick()) * 0.55f) > 0f ? 0xFF4A62 : 0xB81834)) : accentCol;

        // Outer gothic frame with corner gold-crimson brackets
        g.fill(x, y, x + panelW, y + panelH, edgeCol);
        g.fill(x + 1, y + 1, x + panelW - 1, y + panelH - 1, baseCol);
        g.fill(x + 2, y + 2, x + panelW - 2, y + 3, lightCol);
        g.fill(x, y, x + 5, y + 1, pulseBright);
        g.fill(x, y, x + 1, y + 5, pulseBright);
        g.fill(x + panelW - 5, y, x + panelW, y + 1, pulseBright);
        g.fill(x + panelW - 1, y, x + panelW, y + 5, pulseBright);
        g.fill(x, y + panelH - 1, x + 5, y + panelH, pulseBright);
        g.fill(x, y + panelH - 5, x + 1, y + panelH, pulseBright);
        g.fill(x + panelW - 5, y + panelH - 1, x + panelW, y + panelH, pulseBright);
        g.fill(x + panelW - 1, y + panelH - 5, x + panelW, y + panelH, pulseBright);

        // Red Mist icon box (u=48, v=0 in 144x24 atlas)
        int ix = x + 6;
        int iy = y + 7;
        g.fill(ix - 1, iy - 1, ix + 19, iy + 19, edgeCol);
        g.fill(ix, iy, ix + 18, iy + 18, 0xFF1A0710);
        g.blit(ABILITY_ATLAS, ix, iy, 18, 18, 48f, 0f, 24, 24, 144, 24);

        // Top row: skill title & remaining countdown
        int tx = x + 28;
        int barW = 98;
        var font = mc.font;
        g.drawString(font, Component.translatable("form.solarion.queen_red_mist"), tx, y + 7, textCol, true);
        String secText = QueensRoseForm.formatMistSeconds(rem);
        int sw = font.width(secText);
        g.drawString(font, secText, tx + barW - sw, y + 7, urgent ? 0xFFFF7A8C : textCol, true);

        // Bottom row: gothic draining gauge trench + gradient fill + quarter ticks
        int by = y + 20;
        int barH = 8;
        g.fill(tx - 1, by - 1, tx + barW + 1, by + barH + 1, edgeCol);
        g.fill(tx, by, tx + barW, by + barH, 0xFF0A0408);
        int fillW = Math.round(barW * ratio);
        if (fillW > 0) {
            int topCol = urgent ? pulseBright : 0xFFE62045;
            int botCol = urgent ? 0xFF7D0A22 : 0xFF7A0920;
            g.fillGradient(tx, by, tx + fillW, by + barH, topCol, botCol);
            // Bright specular leading edge & top gleam
            g.fill(tx, by, tx + fillW, by + 1, 0xFFFF9DB0);
            int leadX = Math.max(tx, tx + fillW - 2);
            g.fill(leadX, by, tx + fillW, by + barH, 0xFFFFD8E0);
        }
        // Subtle 25 / 50 / 75% divider notches
        for (int q = 1; q <= 3; q++) {
            int nx = tx + (barW * q) / 4;
            g.fill(nx, by + 1, nx + 1, by + barH - 1, 0x66000000);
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
        if (ViewPreferences.GECKO_ELISABETH.get() && (castAction == 0 || ElisabethMotion.attack(castAction) != null)) {
            if (vs == null) vs = VISUALS.computeIfAbsent(p.getUUID(), id -> new VisualState());
            if (vs.image == null || vs.image.level() != p.level()) vs.image = new Image(p.level());
            var image = vs.image;
            image.cast = castAction;
            image.duration = Math.max(1, vs.castDuration);
            image.elapsed = castAction == 0 ? 0 : (int)(p.level().getGameTime() - vs.castStartTick);
            image.speed = speedRatio;
            image.flying = flying;
            image.tickCount = p.tickCount;
            image.setPos(p.position());
            image.xo = p.xo; image.yo = p.yo; image.zo = p.zo;
            image.setYRot(p.getYRot()); image.yRotO = p.yRotO;
            image.setXRot(p.getXRot()); image.xRotO = p.xRotO;
            image.yBodyRot = p.yBodyRot; image.yBodyRotO = p.yBodyRotO;
            image.yHeadRot = p.yHeadRot; image.yHeadRotO = p.yHeadRotO;
            image.hurtTime = p.hurtTime; image.deathTime = p.deathTime;
            image.walkAnimation.setSpeed(p.walkAnimation.speed());
            image.setDeltaMovement(p.getDeltaMovement());
            image.setOnGround(p.onGround());
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(image).render(image,
                    p.getYRot(), partial, event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
            return;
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
            p.noPhysics = true;
            p.setOnGround(false);
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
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
