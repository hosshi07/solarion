package dev.solarion;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Client zoom, ADS/recoil 1st-person transform, and depth-tested additive 3D VFX
 * for the World Library Order arcane pistol 「ザピネーター」 (solarion:zapinator).
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class WorldLibraryWeaponsClient {
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

    private static final int[] GOLD_DEEP  = {196, 142, 44};
    private static final int[] GOLD_LIGHT = {255, 226, 134};
    private static final int[] CYAN_CORE  = {110, 236, 255};
    private static final int[] WHITE_CORE = {255, 253, 246};
    private static final int[] IRON_EDGE  = {218, 230, 244};
    private static final int[] IRON_DARK  = {112, 128, 148};
    private static final int[] GOLD_DARK  = {150, 96, 22};
    private static final int[] DIAM_DEEP  = {20, 152, 198};
    private static final int[] DIAM_EDGE  = {118, 246, 255};

    private static float aimAlpha = 0.0f;
    private static float recoilAlpha = 0.0f;
    private static int clientFireDelay = 0;

    static void requestShot() {
        if (clientFireDelay > 0) return;
        clientFireDelay = Math.max(4, WorldLibraryRules.DATA.weapons().zapinator().cooldownTicks());
        recoilAlpha = 1.0f;
        PlayerSync.slash();
    }

    static boolean applyHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm, float partialTick) {
        if (arm != player.getMainArm()) return false;
        float aim = aimAlpha;
        float rec = recoilAlpha;
        // Shift smoothly inward toward center sightline when aiming down sights (right-click)
        poseStack.translate(
                Mth.lerp(aim, 0.56, 0.16),
                Mth.lerp(aim, -0.44, -0.26) + rec * 0.025,
                Mth.lerp(aim, -0.78, -0.60) + rec * 0.16);
        // Subtle crisp muzzle kickback pitch on shot
        poseStack.mulPose(Axis.XP.rotationDegrees(rec * 10.5f));
        return true;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (clientFireDelay > 0) clientFireDelay--;
        if (recoilAlpha > 0.0f) recoilAlpha = Math.max(0.0f, recoilAlpha - 0.24f);

        boolean aiming = player != null && mc.screen == null && !FormClient.active()
                && player.isUsingItem() && player.getUseItem().is(WorldLibraryWeapons.ZAPINATOR.get());
        float targetAim = aiming ? 1.0f : 0.0f;
        aimAlpha = Mth.lerp(0.28f, aimAlpha, targetAim);
        if (Math.abs(aimAlpha - targetAim) < 0.005f) aimAlpha = targetAim;

        // Allow smooth sniping via left-click while holding right-click aim/zoom
        if (aiming && mc.options.keyAttack.isDown() && clientFireDelay <= 0
                && player.getMainHandItem().is(WorldLibraryWeapons.ZAPINATOR.get())) {
            requestShot();
        }
    }

    @SubscribeEvent
    public static void onComputeFov(ComputeFovModifierEvent event) {
        if (aimAlpha <= 0.005f) return;
        float zoom = (float) WorldLibraryRules.DATA.weapons().zapinator().zoomFovMultiplier();
        event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(aimAlpha, 1.0f, zoom));
    }

    @Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class ModBus {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(
                    WorldLibraryWeapons.SWORD_GRIMOIRE.get(),
                    Meadow.id("open"),
                    (stack, level, entity, seed) -> {
                        if (entity == null || level == null || !stack.hasTag()) return 0.0f;
                        if (entity.getMainHandItem() != stack && entity.getOffhandItem() != stack) return 0.0f;
                        long until = stack.getTag().getLong(WorldLibraryWeapons.SwordGrimoireItem.TAG_OPEN_UNTIL);
                        return level.getGameTime() < until ? 1.0f : 0.0f;
                    }));
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(WorldLibraryWeapons.ZAPINATOR_BOLT.get(), ZapinatorBoltRenderer::new);
            event.registerEntityRenderer(WorldLibraryWeapons.ZAPINATOR_VFX.get(), ZapinatorVfxRenderer::new);
            event.registerEntityRenderer(WorldLibraryWeapons.GRIMOIRE_SWORD.get(), GrimoireSwordRenderer::new);
        }
    }

    // -----------------------------------------------------------------------
    // 1. Order Energy Bolt Renderer (gold/cyan spearhead + twin helix ribbons)
    // -----------------------------------------------------------------------
    private static final class ZapinatorBoltRenderer extends EntityRenderer<WorldLibraryWeapons.ZapinatorBoltEntity> {
        ZapinatorBoltRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(WorldLibraryWeapons.ZapinatorBoltEntity e) { return WHITE_TEX; }

        @Override public boolean shouldRender(WorldLibraryWeapons.ZapinatorBoltEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 160.0 * 160.0;
        }

        @Override public void render(WorldLibraryWeapons.ZapinatorBoltEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float t = e.ageTicks() + partial;
            Vec3 dir = e.boltDir().normalize();
            Vec3 pos = e.getPosition(partial);
            Vec3 start = e.startPos();
            double distFromMuzzle = Math.min(4.2, Math.max(0.6, pos.distanceTo(start)));
            Vec3 tail = dir.scale(-distFromMuzzle);

            Vec3 side = dir.cross(Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 up = dir.cross(side).normalize();
            Quaternionf camRot = entityRenderDispatcher.cameraOrientation();

            stack.pushPose();
            beginAdditive();
            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f mat = stack.last().pose();

            // Outer gold envelope, vivid cyan lance, brilliant white core
            emitQuadBeam(buf, mat, tail, Vec3.ZERO, side, up, 0.22f, GOLD_DEEP, 115);
            emitQuadBeam(buf, mat, tail, Vec3.ZERO, side, up, 0.13f, CYAN_CORE, 215);
            emitQuadBeam(buf, mat, tail.scale(0.65), Vec3.ZERO, side, up, 0.06f, WHITE_CORE, 250);

            // Twin delicate helical ribbons spiraling down the bolt wake
            for (int r = 0; r < 2; r++) {
                int[] col = (r == 0) ? GOLD_LIGHT : CYAN_CORE;
                float phase = r * Mth.PI;
                int segs = 8;
                Vec3 prev = Vec3.ZERO;
                for (int s = 1; s <= segs; s++) {
                    float f = s / (float) segs;
                    float ang = f * 5.2f - t * 1.1f + phase;
                    float rad = 0.22f * Mth.sin(f * Mth.PI * 0.85f);
                    Vec3 curr = tail.scale(f).add(side.scale(Mth.cos(ang) * rad)).add(up.scale(Mth.sin(ang) * rad));
                    emitRibbon(buf, mat, prev, curr, 0.045f * (1f - f * 0.6f),
                            col, (int) (210 * (1f - f * 0.7f)), WHITE_CORE, (int) (185 * (1f - f * 0.8f)));
                    prev = curr;
                }
            }

            // Crisp diamond collar rings behind the spearhead
            for (int i = 0; i < 2; i++) {
                Vec3 c = tail.scale(0.18 + i * 0.34);
                emitDiamondCollar(buf, mat, c, side, up, 0.28f - i * 0.06f, 0.032f,
                        i == 0 ? GOLD_LIGHT : CYAN_CORE, 225 - i * 50);
            }

            // Brilliant tip star flare
            emitStar(buf, stack, camRot, 0f, 0f, 0f, 0.72f, CYAN_CORE, 245);
            emitStar(buf, stack, camRot, 0f, 0f, 0f, 0.44f, GOLD_LIGHT, 250);

            tess.end();
            endAdditive();
            stack.popPose();
        }
    }

    // -----------------------------------------------------------------------
    // 2. Muzzle Flash & Impact Clockwork Burst Renderer
    // -----------------------------------------------------------------------
    private static final class ZapinatorVfxRenderer extends EntityRenderer<WorldLibraryWeapons.ZapinatorVfxEntity> {
        ZapinatorVfxRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(WorldLibraryWeapons.ZapinatorVfxEntity e) { return WHITE_TEX; }

        @Override public void render(WorldLibraryWeapons.ZapinatorVfxEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float t = e.ageTicks() + partial;
            float u = Mth.clamp(t / e.durationTicks(), 0f, 1f);
            float ease = 1f - (1f - u) * (1f - u);
            float fade = 1f - u * u;
            float r = Mth.lerp(ease, 0.20f, e.radius());
            Quaternionf camRot = entityRenderDispatcher.cameraOrientation();

            stack.pushPose();
            beginAdditive();
            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f mat = stack.last().pose();

            if (e.vfxType() == WorldLibraryWeapons.ZapinatorVfxEntity.TYPE_MUZZLE) {
                emitStar(buf, stack, camRot, 0f, 0f, 0f, r * 1.15f, GOLD_LIGHT, (int) (245 * fade));
                emitStar(buf, stack, camRot, 0f, 0f, 0f, r * 0.78f, CYAN_CORE, (int) (255 * fade));
                emitTiltedRing(buf, mat, r * 0.55f, r * 0.68f, t * 0.35f, 0.4f, CYAN_CORE, (int) (210 * fade));
            } else {
                emitSphere(buf, mat, r * 0.30f, 8, 6, WHITE_CORE, (int) (245 * fade));
                emitSphere(buf, mat, r * 0.62f, 10, 6, CYAN_CORE, (int) (175 * fade));
                emitTiltedRing(buf, mat, r * 0.78f, r * 0.90f, t * 0.22f, 0.42f, GOLD_LIGHT, (int) (235 * fade));
                emitTiltedRing(buf, mat, r * 0.64f, r * 0.75f, -t * 0.26f, -0.52f, CYAN_CORE, (int) (220 * fade));
                for (int i = 0; i < 8; i++) {
                    float a = i * Mth.TWO_PI / 8f + t * 0.08f;
                    float rr = r * (0.55f + 0.45f * ease);
                    emitStar(buf, stack, camRot, Mth.cos(a) * rr, Mth.sin(i * 1.7f) * rr * 0.35f, Mth.sin(a) * rr,
                            0.36f, i % 2 == 0 ? GOLD_LIGHT : CYAN_CORE, (int) (235 * fade));
                }
            }

            tess.end();
            endAdditive();
            stack.popPose();
        }
    }

    // -----------------------------------------------------------------------
    // 3. Sculpted 3D Voxel Sword + Translucent Luminous Trail Renderer
    // -----------------------------------------------------------------------
    private static final class GrimoireSwordRenderer extends EntityRenderer<WorldLibraryWeapons.GrimoireSwordEntity> {
        GrimoireSwordRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(WorldLibraryWeapons.GrimoireSwordEntity e) { return WHITE_TEX; }

        @Override public boolean shouldRender(WorldLibraryWeapons.GrimoireSwordEntity e, Frustum cam, double cx, double cy, double cz) {
            return e.distanceToSqr(cx, cy, cz) < 128.0 * 128.0;
        }

        @Override public void render(WorldLibraryWeapons.GrimoireSwordEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            int kind = e.swordKind();
            int mode = e.mode();
            float t = e.ageTicks() + partial;
            float fade = 1.0f;
            float scale = 1.0f;
            float goldEmerge = 1.0f;
            if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_GOLD_PIERCE) {
                int sigilDelay = e.sigilDelayTicks();
                // Wait until the golden magic circle finishes unfolding BEFORE the sword appears
                if (t < sigilDelay) return;
                goldEmerge = Mth.clamp((t - sigilDelay) / Math.max(1f, (float) e.summonTicks()), 0f, 1f);
                scale = Mth.lerp(goldEmerge, 0.05f, 1.0f);
                if (e.durationTicks() - t < 8f) fade = Mth.clamp((e.durationTicks() - t) / 8f, 0f, 1f);
            } else if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_IRON_SLASH) {
                if (t < 6f) scale = Mth.clamp(t / 6f, 0.1f, 1.0f);
                float rem = e.durationTicks() - t;
                if (rem < 8f) fade = Mth.clamp(rem / 8f, 0f, 1f);
                scale *= 1.38f;
            } else if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_DIAMOND_ORBIT) {
                if (t < 6f) scale = Mth.clamp(t / 6f, 0.1f, 1.0f);
                float rem = e.durationTicks() - t;
                if (rem < 10f) fade = Mth.clamp(rem / 10f, 0f, 1f);
                scale *= 1.16f;
            }

            int[] bladeDark = kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_GOLD ? GOLD_DARK
                    : kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_DIAMOND ? DIAM_DEEP : IRON_DARK;
            int[] bladeMain = kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_GOLD ? GOLD_LIGHT
                    : kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_DIAMOND ? DIAM_EDGE : IRON_EDGE;
            int[] hiltCol = kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_GOLD ? new int[]{116, 62, 18}
                    : kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_DIAMOND ? GOLD_LIGHT : GOLD_DEEP;
            int[] auraCol = kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_GOLD ? GOLD_LIGHT
                    : kind == WorldLibraryWeapons.GrimoireSwordEntity.KIND_DIAMOND ? DIAM_EDGE : IRON_EDGE;

            Vec3 dir = e.swordDir().normalize();
            Vec3 side = dir.cross(Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 up = dir.cross(side).normalize();
            Quaternionf camRot = entityRenderDispatcher.cameraOrientation();

            float rotYaw = (float) Math.atan2(dir.x, dir.z);
            float rotPitch = (float) -Math.asin(Mth.clamp(dir.y, -1.0, 1.0));

            stack.pushPose();
            if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_GOLD_PIERCE && goldEmerge < 1.0f) {
                // Slide the sword smoothly forward out of the face of its magic circle
                float offset = -0.55f * (1f - goldEmerge);
                stack.translate(dir.x * offset, dir.y * offset, dir.z * offset);
            }
            // 1) Solid-feeling sculpted 3D sword body (crisp faceted voxels)
            stack.pushPose();
            stack.mulPose(Axis.YP.rotation(rotYaw));
            stack.mulPose(Axis.XP.rotation(rotPitch));
            if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_DIAMOND_ORBIT) {
                stack.mulPose(Axis.ZP.rotationDegrees(t * 9.0f));
            } else if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_IRON_SLASH) {
                stack.mulPose(Axis.ZP.rotationDegrees(e.extra() * 24f));
            }
            stack.scale(scale, scale, scale);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f mat = stack.last().pose();
            int solidA = (int) (245 * fade);

            // Pommel jewel
            emitBox(buf, mat, -0.075f, -0.075f, -0.92f, 0.075f, 0.075f, -0.78f, bladeMain, solidA);
            // Wrapped grip
            emitBox(buf, mat, -0.045f, -0.045f, -0.78f, 0.045f, 0.045f, -0.44f, hiltCol, solidA);
            // Sculpted winged crossguard
            emitBox(buf, mat, -0.34f, -0.06f, -0.44f, 0.34f, 0.06f, -0.31f, GOLD_LIGHT, solidA);
            emitBox(buf, mat, -0.40f, -0.04f, -0.38f, -0.30f, 0.04f, -0.26f, GOLD_DEEP, solidA);
            emitBox(buf, mat, 0.30f, -0.04f, -0.38f, 0.40f, 0.04f, -0.26f, GOLD_DEEP, solidA);
            // Main bevelled blade body + dark fuller ridge
            emitBox(buf, mat, -0.105f, -0.025f, -0.31f, 0.105f, 0.025f, 0.62f, bladeMain, solidA);
            emitBox(buf, mat, -0.045f, -0.036f, -0.28f, 0.045f, 0.036f, 0.56f, bladeDark, solidA);
            // Gleaming white bevel edge center
            emitBox(buf, mat, -0.022f, -0.040f, -0.22f, 0.022f, 0.040f, 0.86f, WHITE_CORE, solidA);
            // Stepped tapered sword point
            emitBox(buf, mat, -0.075f, -0.022f, 0.62f, 0.075f, 0.022f, 0.82f, bladeMain, solidA);
            emitBox(buf, mat, -0.040f, -0.016f, 0.82f, 0.040f, 0.016f, 0.98f, WHITE_CORE, solidA);
            tess.end();

            // 2) Pure additive outer blade aura + tip glint
            beginAdditive();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            mat = stack.last().pose();
            emitBox(buf, mat, -0.155f, -0.055f, -0.30f, 0.155f, 0.055f, 0.72f, auraCol, (int) (96 * fade));
            emitBox(buf, mat, -0.095f, -0.040f, 0.72f, 0.095f, 0.040f, 1.06f, WHITE_CORE, (int) (135 * fade));
            tess.end();
            stack.popPose();

            // 3) Mode-specific world-space trails & radiant accents
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f wmat = stack.last().pose();
            if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_NORMAL_BOLT) {
                emitQuadBeam(buf, wmat, dir.scale(-2.2), Vec3.ZERO, side, up, 0.12f, auraCol, (int) (165 * fade));
                emitStar(buf, stack, camRot, (float) dir.x * 0.9f, (float) dir.y * 0.9f, (float) dir.z * 0.9f, 0.42f, auraCol, (int) (220 * fade));
            } else if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_IRON_SLASH) {
                boolean active = t >= e.delayTicks();
                if (active) {
                    emitQuadBeam(buf, wmat, dir.scale(-3.4), dir.scale(0.8), side, up, 0.28f, IRON_EDGE, (int) (195 * fade));
                    emitQuadBeam(buf, wmat, dir.scale(-2.6), dir.scale(0.9), side, up, 0.11f, WHITE_CORE, (int) (245 * fade));
                    emitStar(buf, stack, camRot, (float) dir.x * 1.1f, (float) dir.y * 1.1f, (float) dir.z * 1.1f, 0.68f, IRON_EDGE, (int) (235 * fade));
                } else {
                    emitStar(buf, stack, camRot, 0f, 0f, 0f, 0.56f, IRON_EDGE, (int) (210 * fade));
                }
            } else if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_GOLD_PIERCE) {
                boolean launched = e.extra() > 0.5f;
                if (launched) {
                    emitQuadBeam(buf, wmat, dir.scale(-3.6), Vec3.ZERO, side, up, 0.16f, GOLD_LIGHT, (int) (205 * fade));
                    emitQuadBeam(buf, wmat, dir.scale(-2.4), Vec3.ZERO, side, up, 0.06f, WHITE_CORE, (int) (250 * fade));
                } else {
                    emitTiltedRing(buf, wmat, 0.46f * scale, 0.54f * scale, t * 0.28f, 0.35f, GOLD_LIGHT, (int) (185 * fade));
                }
                emitStar(buf, stack, camRot, (float) dir.x * 0.8f, (float) dir.y * 0.8f, (float) dir.z * 0.8f, 0.48f * scale, GOLD_LIGHT, (int) (235 * fade));
            } else if (mode == WorldLibraryWeapons.GrimoireSwordEntity.MODE_DIAMOND_ORBIT) {
                emitQuadBeam(buf, wmat, dir.scale(-2.6), dir.scale(0.5), side, up, 0.18f, DIAM_EDGE, (int) (185 * fade));
                emitQuadBeam(buf, wmat, dir.scale(-1.8), dir.scale(0.6), side, up, 0.07f, WHITE_CORE, (int) (235 * fade));
                emitStar(buf, stack, camRot, (float) dir.x * 0.9f, (float) dir.y * 0.9f, (float) dir.z * 0.9f, 0.52f, DIAM_EDGE, (int) (230 * fade));
            }
            tess.end();
            endAdditive();
            stack.popPose();
        }
    }

    private static void emitBox(BufferBuilder buf, Matrix4f mat,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int[] col, int al) {
        if (al <= 2) return;
        int r = col[0], g = col[1], b = col[2];
        int dr = Math.max(0, r * 72 / 100), dg = Math.max(0, g * 72 / 100), db = Math.max(0, b * 72 / 100);
        int ur = Math.min(255, r * 112 / 100), ug = Math.min(255, g * 112 / 100), ub = Math.min(255, b * 112 / 100);
        // Front (+Z)
        buf.vertex(mat, x0, y0, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y0, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y1, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x0, y1, z1).color(r, g, b, al).endVertex();
        // Back (-Z)
        buf.vertex(mat, x1, y0, z0).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x0, y0, z0).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x0, y1, z0).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x1, y1, z0).color(dr, dg, db, al).endVertex();
        // Top (+Y)
        buf.vertex(mat, x0, y1, z1).color(ur, ug, ub, al).endVertex();
        buf.vertex(mat, x1, y1, z1).color(ur, ug, ub, al).endVertex();
        buf.vertex(mat, x1, y1, z0).color(ur, ug, ub, al).endVertex();
        buf.vertex(mat, x0, y1, z0).color(ur, ug, ub, al).endVertex();
        // Bottom (-Y)
        buf.vertex(mat, x0, y0, z0).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x1, y0, z0).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x1, y0, z1).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x0, y0, z1).color(dr, dg, db, al).endVertex();
        // Right (+X)
        buf.vertex(mat, x1, y0, z1).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y0, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y1, z0).color(r, g, b, al).endVertex();
        buf.vertex(mat, x1, y1, z1).color(r, g, b, al).endVertex();
        // Left (-X)
        buf.vertex(mat, x0, y0, z0).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x0, y0, z1).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x0, y1, z1).color(dr, dg, db, al).endVertex();
        buf.vertex(mat, x0, y1, z0).color(dr, dg, db, al).endVertex();
    }

    // -----------------------------------------------------------------------
    // Additive Geometry Primitives (strictly depth-tested)
    // -----------------------------------------------------------------------
    private static void beginAdditive() {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        WorldEffectDepth.beginTranslucent();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
    }

    private static void endAdditive() {
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void emitQuadBeam(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b,
                                     Vec3 side, Vec3 up, float hw, int[] col, int al) {
        if (al <= 2) return;
        for (Vec3 off : new Vec3[]{side.scale(hw), up.scale(hw)}) {
            Vec3 a1 = a.add(off), a2 = a.subtract(off);
            Vec3 b1 = b.add(off), b2 = b.subtract(off);
            buf.vertex(mat, (float) a1.x, (float) a1.y, (float) a1.z).color(col[0], col[1], col[2], al / 3).endVertex();
            buf.vertex(mat, (float) a2.x, (float) a2.y, (float) a2.z).color(col[0], col[1], col[2], al / 3).endVertex();
            buf.vertex(mat, (float) b2.x, (float) b2.y, (float) b2.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).color(col[0], col[1], col[2], al).endVertex();
        }
    }

    private static void emitDiamondCollar(BufferBuilder buf, Matrix4f mat, Vec3 c,
                                          Vec3 side, Vec3 up, float r, float th, int[] col, int al) {
        Vec3[] pts = {c.add(side.scale(r)), c.add(up.scale(r)), c.subtract(side.scale(r)), c.subtract(up.scale(r))};
        for (int i = 0; i < 4; i++) {
            Vec3 p0 = pts[i], p1 = pts[(i + 1) & 3];
            Vec3 i0 = c.lerp(p0, Math.max(0.1, (r - th) / r));
            Vec3 i1 = c.lerp(p1, Math.max(0.1, (r - th) / r));
            buf.vertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) i1.x, (float) i1.y, (float) i1.z).color(col[0], col[1], col[2], al).endVertex();
            buf.vertex(mat, (float) i0.x, (float) i0.y, (float) i0.z).color(col[0], col[1], col[2], al).endVertex();
        }
    }

    private static void emitRibbon(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b, float hw,
                                   int[] c0, int a0, int[] c1, int a1) {
        Vec3 d = b.subtract(a);
        Vec3 side = new Vec3(-d.z, 0, d.x);
        side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 s = side.scale(hw);
        buf.vertex(mat, (float) (a.x - s.x), (float) (a.y - s.y), (float) (a.z - s.z)).color(c0[0], c0[1], c0[2], a0).endVertex();
        buf.vertex(mat, (float) (a.x + s.x), (float) (a.y + s.y), (float) (a.z + s.z)).color(c0[0], c0[1], c0[2], a0).endVertex();
        buf.vertex(mat, (float) (b.x + s.x), (float) (b.y + s.y), (float) (b.z + s.z)).color(c1[0], c1[1], c1[2], a1).endVertex();
        buf.vertex(mat, (float) (b.x - s.x), (float) (b.y - s.y), (float) (b.z - s.z)).color(c1[0], c1[1], c1[2], a1).endVertex();
    }

    private static void emitTiltedRing(BufferBuilder buf, Matrix4f mat, float rIn, float rOut,
                                       double yawRad, double tiltRad, int[] col, int alpha) {
        int segs = 24;
        float cy = (float) Math.cos(yawRad), sy = (float) Math.sin(yawRad);
        float ct = (float) Math.cos(tiltRad), st = (float) Math.sin(tiltRad);
        for (int i = 0; i < segs; i++) {
            float a0 = i * Mth.TWO_PI / segs;
            float a1 = (i + 1) * Mth.TWO_PI / segs;
            float[] p0i = tiltPt(Mth.cos(a0) * rIn, Mth.sin(a0) * rIn, cy, sy, ct, st);
            float[] p1i = tiltPt(Mth.cos(a1) * rIn, Mth.sin(a1) * rIn, cy, sy, ct, st);
            float[] p1o = tiltPt(Mth.cos(a1) * rOut, Mth.sin(a1) * rOut, cy, sy, ct, st);
            float[] p0o = tiltPt(Mth.cos(a0) * rOut, Mth.sin(a0) * rOut, cy, sy, ct, st);
            buf.vertex(mat, p0i[0], p0i[1], p0i[2]).color(col[0], col[1], col[2], alpha / 3).endVertex();
            buf.vertex(mat, p1i[0], p1i[1], p1i[2]).color(col[0], col[1], col[2], alpha / 3).endVertex();
            buf.vertex(mat, p1o[0], p1o[1], p1o[2]).color(col[0], col[1], col[2], alpha).endVertex();
            buf.vertex(mat, p0o[0], p0o[1], p0o[2]).color(col[0], col[1], col[2], alpha).endVertex();
        }
    }

    private static float[] tiltPt(float x, float z, float cy, float sy, float ct, float st) {
        return new float[]{x * cy - z * ct * sy, z * st, x * sy + z * ct * cy};
    }

    private static void emitSphere(BufferBuilder buf, Matrix4f mat, float r, int slices, int stacks, int[] col, int alpha) {
        for (int j = 0; j < stacks; j++) {
            float p0 = (float) (-Math.PI * 0.5 + Math.PI * j / stacks);
            float p1 = (float) (-Math.PI * 0.5 + Math.PI * (j + 1) / stacks);
            float y0 = Mth.sin(p0) * r, c0 = Mth.cos(p0) * r;
            float y1 = Mth.sin(p1) * r, c1 = Mth.cos(p1) * r;
            for (int i = 0; i < slices; i++) {
                float t0 = i * Mth.TWO_PI / slices;
                float t1 = (i + 1) * Mth.TWO_PI / slices;
                buf.vertex(mat, Mth.cos(t0) * c0, y0, Mth.sin(t0) * c0).color(col[0], col[1], col[2], alpha).endVertex();
                buf.vertex(mat, Mth.cos(t1) * c0, y0, Mth.sin(t1) * c0).color(col[0], col[1], col[2], alpha).endVertex();
                buf.vertex(mat, Mth.cos(t1) * c1, y1, Mth.sin(t1) * c1).color(col[0], col[1], col[2], alpha).endVertex();
                buf.vertex(mat, Mth.cos(t0) * c1, y1, Mth.sin(t0) * c1).color(col[0], col[1], col[2], alpha).endVertex();
            }
        }
    }

    private static void emitStar(BufferBuilder buf, PoseStack stack, Quaternionf camRot,
                                 float x, float y, float z, float len, int[] col, int alpha) {
        if (alpha <= 4) return;
        stack.pushPose();
        stack.translate(x, y, z);
        stack.mulPose(camRot);
        Matrix4f bm = stack.last().pose();
        float w = len * 0.22f;
        buf.vertex(bm, -len, 0, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, 0, -w, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();
        buf.vertex(bm, len, 0, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, 0, w, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();

        buf.vertex(bm, -w, 0, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();
        buf.vertex(bm, 0, -len, 0).color(col[0], col[1], col[2], 0).endVertex();
        buf.vertex(bm, w, 0, 0).color(WHITE_CORE[0], WHITE_CORE[1], WHITE_CORE[2], alpha).endVertex();
        buf.vertex(bm, 0, len, 0).color(col[0], col[1], col[2], 0).endVertex();
        stack.popPose();
    }

    private WorldLibraryWeaponsClient() {}
}
