package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static dev.solarion.WorldLibraryRules.DATA;

/**
 * Client-side rendering & mystical atmosphere for the World Library (世界の図書館):
 * - Translucent & cutout block render layers
 * - 28 orbiting 3D flapping open grimoires with emissive glowing runes
 * - Persistent 3D counter-rotating floor, shaft, dome, and floating magic circles
 * - Drifting gold, cyan, and amethyst arcane particles
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class WorldLibraryClient {
    private static final ResourceLocation GRIMOIRE_TEX =
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_flying_grimoire.png");
    private static final ResourceLocation GRIMOIRE_GLOW =
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_flying_grimoire_glow.png");

    private static final DustParticleOptions GOLD_MOTE = new DustParticleOptions(new Vector3f(0.96f, 0.84f, 0.48f), 0.78f);
    private static final DustParticleOptions CYAN_MOTE = new DustParticleOptions(new Vector3f(0.45f, 0.89f, 1.0f), 0.72f);
    private static final DustParticleOptions AMETHYST_MOTE = new DustParticleOptions(new Vector3f(0.77f, 0.55f, 1.0f), 0.75f);

    @Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class ModSetup {
        @SubscribeEvent
        public static void clientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.STAINED_GLASS.get(), RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.DOME_GLASS.get(), RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.BRASS_RAILING.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.STAR_LANTERN.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.CANDELABRA.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.GRIMOIRE_LECTERN.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.BOOK_STACK.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.CELESTIAL_ORRERY.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.BOOKSHELF.get(), RenderType.cutout());
                ItemBlockRenderTypes.setRenderLayer(WorldLibraryBlocks.ARCANE_BOOKSHELF.get(), RenderType.cutout());
            });
        }
    }

    static boolean hasAmbientSigils(ClientLevel level, Vec3 eye) {
        if (level.dimension() != Level.OVERWORLD || DATA.ambient().floatingSigilCount() <= 0) return false;
        BlockPos c = DATA.center((int) Math.floor(eye.x), (int) Math.floor(eye.z));
        double maxDist = DATA.ambient().renderDistance();
        return c.distToCenterSqr(eye.x, c.getY() + 18.0, eye.z) <= maxDist * maxDist;
    }

    static void renderAmbientSigils(SpellVisuals.Mesh mesh, ClientLevel level, Vec3 eye, double now,
                                    double pixel, int[] remaining) {
        BlockPos c = DATA.center((int) Math.floor(eye.x), (int) Math.floor(eye.z));
        double cx = c.getX() + 0.5;
        double baseY = DATA.baseY();
        double cz = c.getZ() + 0.5;
        double maxDist = DATA.ambient().renderDistance();
        if (Math.hypot(eye.x - cx, eye.z - cz) > maxDist) return;

        // 1. B1 Forbidden Vault floor sigil
        SigilRenderer.drawWorldSigil(mesh, new Vec3(cx, baseY - 11.75, cz), eye, new Vec3(0, 1, 0),
                "library_atrium_sigil", now, pixel, 0.9, 0.65, remaining);

        // 2. 1F Grand Atrium floor sigil (sweeping focal circle)
        SigilRenderer.drawWorldSigil(mesh, new Vec3(cx, baseY + 1.15, cz), eye, new Vec3(0, 1, 0),
                "library_atrium_sigil", now * 0.85, pixel, 1.15, 0.72, remaining);

        // 3. 2F Suspended Orrery halo ring
        SigilRenderer.drawWorldSigil(mesh, new Vec3(cx, baseY + 15.2, cz), eye, new Vec3(0, 1, 0),
                "library_atrium_sigil", -now * 0.7, pixel, 0.72, 0.62, remaining);

        // 4. 4F Celestial Star Dome crowning astrolabe
        SigilRenderer.drawWorldSigil(mesh, new Vec3(cx, baseY + 46.5, cz), eye, new Vec3(0, 1, 0),
                "library_dome_astrolabe", now * 0.65, pixel, 1.0, 0.78, remaining);

        // 5. Floating tilted magic circles drifting gently through atrium & wings
        int count = DATA.ambient().floatingSigilCount();
        for (int i = 0; i < count; i++) {
            double phase = i * (Math.PI * 2.0 / Math.max(1, count));
            double speed = (i % 2 == 0 ? 1.0 : -0.8) * (0.008 + (i % 3) * 0.0025);
            double ang = phase + now * speed;
            double radius = (i % 3 == 0) ? 11.2 : (i % 3 == 1 ? 8.8 : 13.5);
            double yOff = switch (i % 5) {
                case 0 -> 5.8;
                case 1 -> 18.5;
                case 2 -> 28.5;
                case 3 -> 40.5;
                default -> 10.5;
            };
            double bob = Math.sin(now * 0.045 + i * 1.7) * 0.9;
            Vec3 pos = new Vec3(cx + Math.cos(ang) * radius, baseY + yOff + bob, cz + Math.sin(ang) * radius);
            double tiltX = Math.sin(ang) * 0.55;
            double tiltZ = Math.cos(ang) * 0.55;
            Vec3 axis = new Vec3(tiltX, 0.72 + Math.sin(now * 0.02 + i) * 0.18, tiltZ).normalize();
            double scaleMul = 0.78 + (i % 3) * 0.18;
            SigilRenderer.drawWorldSigil(mesh, pos, eye, axis,
                    "library_floating_sigil", now * (1.0 + (i % 3) * 0.2), pixel, scaleMul, 0.66, remaining);
        }
    }

    @SubscribeEvent
    public static void renderFlyingGrimoires(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || level.dimension() != Level.OVERWORLD) return;
        int count = DATA.ambient().flyingGrimoireCount();
        if (count <= 0) return;

        Vec3 eye = event.getCamera().getPosition();
        BlockPos c = DATA.center((int) Math.floor(eye.x), (int) Math.floor(eye.z));
        double cx = c.getX() + 0.5;
        double baseY = DATA.baseY();
        double cz = c.getZ() + 0.5;
        double maxDist = DATA.ambient().renderDistance();
        if (Math.hypot(eye.x - cx, eye.z - cz) > maxDist) return;

        double time = level.getGameTime() + event.getPartialTick();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(GRIMOIRE_TEX));

        for (int i = 0; i < count; i++) {
            GrimoirePose gp = sampleGrimoirePose(i, cx, baseY, cz, time);
            if (gp.pos.distanceToSqr(eye) > 68 * 68) continue;
            drawOpenGrimoire(pose, solid, eye, gp, i % 4, LightTexture.FULL_BRIGHT, false);
        }
        buffers.endBatch(RenderType.entityCutoutNoCull(GRIMOIRE_TEX));

        VertexConsumer glow = buffers.getBuffer(RenderType.eyes(GRIMOIRE_GLOW));
        for (int i = 0; i < count; i++) {
            GrimoirePose gp = sampleGrimoirePose(i, cx, baseY, cz, time);
            if (gp.pos.distanceToSqr(eye) > 68 * 68) continue;
            drawOpenGrimoire(pose, glow, eye, gp, i % 4, LightTexture.FULL_BRIGHT, true);
        }
        buffers.endBatch(RenderType.eyes(GRIMOIRE_GLOW));
    }

    private record GrimoirePose(Vec3 pos, float yawRad, float pitchRad, float flapRad, float scale) {}

    private static GrimoirePose sampleGrimoirePose(int idx, double cx, double baseY, double cz, double time) {
        double phase = idx * 2.399963229728653; // golden angle spread
        double tierY = switch (idx % 6) {
            case 0 -> -6.8;  // B1 Forbidden Vault
            case 1 -> 5.2;   // 1F Grand Atrium
            case 2 -> 15.8;  // 2F Sky-Bridges
            case 3 -> 27.6;  // 3F Catwalks
            case 4 -> 41.2;  // 4F Celestial Dome
            default -> 9.4;  // 1F Reading Wing crossover
        };
        boolean wingDrift = (idx % 6 == 5);
        double speed = (idx % 2 == 0 ? 1.0 : -1.0) * (0.018 + (idx % 4) * 0.0045);
        double a = phase + time * speed;
        double rx = wingDrift ? 23.0 : (5.5 + (idx % 5) * 2.45);
        double rz = wingDrift ? 6.5 : (5.5 + ((idx * 3) % 5) * 2.25);
        if (idx % 6 == 0) {
            rx = Math.min(rx, 8.5);
            rz = Math.min(rz, 8.5);
        }
        double x = cx + Math.cos(a) * rx;
        double z = cz + Math.sin(a * (wingDrift ? 2.0 : 1.0)) * rz;
        double y = baseY + tierY + Math.sin(time * 0.065 + idx * 1.13) * 1.15;

        double vx = -Math.sin(a) * rx * speed;
        double vz = Math.cos(a * (wingDrift ? 2.0 : 1.0)) * rz * (wingDrift ? 2.0 : 1.0) * speed;
        double vy = Math.cos(time * 0.065 + idx * 1.13) * 1.15 * 0.065;
        float yaw = (float) Math.atan2(vx, vz);
        float pitch = (float) Mth.clamp(-vy * 2.2, -0.35, 0.35);
        float flap = 0.24f + 0.20f * (float) Math.sin(time * 0.14 + idx * 0.9);
        float scale = 0.85f + (idx % 3) * 0.18f;
        return new GrimoirePose(new Vec3(x, y, z), yaw, pitch, flap, scale);
    }

    private static void drawOpenGrimoire(PoseStack pose, VertexConsumer vc, Vec3 eye, GrimoirePose gp,
                                         int colorway, int light, boolean emissive) {
        pose.pushPose();
        pose.translate(gp.pos.x - eye.x, gp.pos.y - eye.y, gp.pos.z - eye.z);
        pose.mulPose(Axis.YP.rotation(gp.yawRad));
        pose.mulPose(Axis.XP.rotation(gp.pitchRad));
        pose.scale(gp.scale, gp.scale, gp.scale);

        float u0 = (colorway * 16.0f) / 64.0f;
        float u1 = ((colorway + 1) * 16.0f) / 64.0f;
        // Cover UV (y=0..15 / 32)
        float covV0 = 0.0f, covV1 = 0.5f;
        // Page UV (y=16..31 / 32)
        float pgV0 = 0.5f, pgV1 = 1.0f;

        // Spine bar
        emitFlatQuad(pose.last().pose(), vc, -0.05f, 0f, -0.26f, 0.05f, 0f, 0.26f, u0, covV0, u1, covV1, 0, -1, 0, light, emissive);

        // Left wing (cover + glowing open parchment page)
        pose.pushPose();
        pose.translate(-0.04f, 0f, 0f);
        pose.mulPose(Axis.ZP.rotation(-gp.flapRad));
        emitFlatQuad(pose.last().pose(), vc, -0.34f, -0.01f, -0.26f, 0f, -0.01f, 0.26f, u0, covV0, u1, covV1, 0, -1, 0, light, emissive);
        emitFlatQuad(pose.last().pose(), vc, -0.31f, 0.02f, -0.23f, 0f, 0.02f, 0.23f, u0, pgV0, u1, pgV1, 0, 1, 0, light, emissive);
        pose.popPose();

        // Right wing (cover + glowing open parchment page)
        pose.pushPose();
        pose.translate(0.04f, 0f, 0f);
        pose.mulPose(Axis.ZP.rotation(gp.flapRad));
        emitFlatQuad(pose.last().pose(), vc, 0f, -0.01f, -0.26f, 0.34f, -0.01f, 0.26f, u0, covV0, u1, covV1, 0, -1, 0, light, emissive);
        emitFlatQuad(pose.last().pose(), vc, 0f, 0.02f, -0.23f, 0.31f, 0.02f, 0.23f, u0, pgV0, u1, pgV1, 0, 1, 0, light, emissive);
        pose.popPose();

        pose.popPose();
    }

    private static void emitFlatQuad(Matrix4f mat, VertexConsumer vc,
                                     float x0, float y0, float z0, float x1, float y1, float z1,
                                     float u0, float v0, float u1, float v1,
                                     float nx, float ny, float nz, int light, boolean emissive) {
        int a = emissive ? 230 : 255;
        vc.vertex(mat, x0, y0, z0).color(255, 255, 255, a).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nx, ny, nz).endVertex();
        vc.vertex(mat, x0, y0, z1).color(255, 255, 255, a).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nx, ny, nz).endVertex();
        vc.vertex(mat, x1, y1, z1).color(255, 255, 255, a).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nx, ny, nz).endVertex();
        vc.vertex(mat, x1, y1, z0).color(255, 255, 255, a).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nx, ny, nz).endVertex();
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        var player = mc.player;
        if (level == null || player == null || mc.isPaused() || level.dimension() != Level.OVERWORLD) return;
        int rate = DATA.ambient().particleRate();
        if (rate <= 0 || !DATA.isNear(player.getX(), player.getZ(), 18.0)) return;

        BlockPos c = DATA.center(player.getBlockX(), player.getBlockZ());
        double cx = c.getX() + 0.5;
        double baseY = DATA.baseY();
        double cz = c.getZ() + 0.5;
        var rng = level.random;

        for (int i = 0; i < rate; i++) {
            double ang = rng.nextDouble() * Math.PI * 2.0;
            double r = 2.0 + rng.nextDouble() * 14.5;
            double x = cx + Math.cos(ang) * r;
            double z = cz + Math.sin(ang) * r;
            double y = baseY - 10.0 + rng.nextDouble() * 58.0;
            int pick = rng.nextInt(5);
            if (pick == 0) {
                level.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.02 + rng.nextDouble() * 0.025, 0);
            } else if (pick == 1) {
                level.addParticle(ParticleTypes.ENCHANT, x, y, z,
                        (rng.nextDouble() - 0.5) * 0.25, 0.14, (rng.nextDouble() - 0.5) * 0.25);
            } else {
                DustParticleOptions mote = switch (pick) {
                    case 2 -> GOLD_MOTE;
                    case 3 -> CYAN_MOTE;
                    default -> AMETHYST_MOTE;
                };
                level.addParticle(mote, x, y, z,
                        (rng.nextDouble() - 0.5) * 0.02, 0.03 + rng.nextDouble() * 0.02, (rng.nextDouble() - 0.5) * 0.02);
            }
        }
        // Subtle trail behind a couple flying grimoires each tick
        int books = DATA.ambient().flyingGrimoireCount();
        if (books > 0) {
            int idx = rng.nextInt(books);
            GrimoirePose gp = sampleGrimoirePose(idx, cx, baseY, cz, level.getGameTime());
            level.addParticle(idx % 2 == 0 ? GOLD_MOTE : CYAN_MOTE,
                    gp.pos.x, gp.pos.y, gp.pos.z, 0, 0.01, 0);
        }
    }
}
