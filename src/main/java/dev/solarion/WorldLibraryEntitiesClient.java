package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Dedicated hierarchical .geo.json renderers, emissive glow layers, action-synced animations,
 * square-section starlight beam, and arcane crystal orb renderers for World Library entities.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
final class WorldLibraryEntitiesClient {
    private static final DustParticleOptions CYAN_SPARK = new DustParticleOptions(new Vector3f(0.45f, 0.90f, 1.0f), 0.72f);
    private static final DustParticleOptions GOLD_SPARK = new DustParticleOptions(new Vector3f(0.96f, 0.84f, 0.48f), 0.68f);
    private static final DustParticleOptions VIOLET_SPARK = new DustParticleOptions(new Vector3f(0.77f, 0.55f, 1.0f), 0.72f);

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        registerMob(event, WorldLibraryEntities.AUTOMATON.get(), "library_automaton", AnimKind.AUTOMATON, 0.55f, 1.02f);
        registerMob(event, WorldLibraryEntities.WEAVER.get(), "library_weaver", AnimKind.WEAVER, 0.48f, 1.0f);

        ResourceLocation astTex = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_astrolabe.png");
        RenderType astGlow = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_astrolabe_glow.png"));
        event.registerEntityRenderer(WorldLibraryEntities.ASTROLABE.get(), ctx -> {
            var r = new MobRenderer<WorldLibraryEntities.LibraryAstrolabeEntity, LibraryGeoModel<WorldLibraryEntities.LibraryAstrolabeEntity>>(
                    ctx, new LibraryGeoModel<>("library_astrolabe", AnimKind.ASTROLABE), 0.88f) {
                @Override public ResourceLocation getTextureLocation(WorldLibraryEntities.LibraryAstrolabeEntity e) {
                    return astTex;
                }
                @Override protected void scale(WorldLibraryEntities.LibraryAstrolabeEntity e, PoseStack stack, float partial) {
                    stack.scale(1.18f, 1.18f, 1.18f);
                    stack.translate(0.0, -0.35, 0.0);
                }
                @Override public void render(WorldLibraryEntities.LibraryAstrolabeEntity e, float yaw, float partial,
                                             PoseStack stack, MultiBufferSource buffers, int packedLight) {
                    super.render(e, yaw, partial, stack, buffers, packedLight);
                    renderAstrolabeVfx(e, partial, stack);
                }
            };
            r.addLayer(new EyesLayer<>(r) {
                @Override public RenderType renderType() { return astGlow; }
            });
            return r;
        });

        event.registerEntityRenderer(WorldLibraryEntities.ARCANE_ORB.get(), ArcaneOrbRenderer::new);
        event.registerEntityRenderer(WorldLibraryEntities.DEUS_EX_MACHINA.get(), LibraryDeusExMachinaClient.DeusExMachinaGeoRenderer::new);
        event.registerEntityRenderer(WorldLibraryEntities.DEUS_VFX.get(), LibraryDeusExMachinaClient.DeusVfxRenderer::new);

        ResourceLocation tomeTex = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_chained_tome.png");
        RenderType tomeGlow = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/library_chained_tome_glow.png"));
        event.registerEntityRenderer(WorldLibraryEntities.CHAINED_TOME.get(), ctx -> {
            var r = new MobRenderer<WorldLibraryEntities.LibraryChainedTomeEntity, LibraryGeoModel<WorldLibraryEntities.LibraryChainedTomeEntity>>(
                    ctx, new LibraryGeoModel<>("library_chained_tome", AnimKind.CHAINED_TOME), 1.15f) {
                @Override public ResourceLocation getTextureLocation(WorldLibraryEntities.LibraryChainedTomeEntity e) {
                    return tomeTex;
                }
                @Override protected void scale(WorldLibraryEntities.LibraryChainedTomeEntity e, PoseStack stack, float partial) {
                    stack.scale(1.22f, 1.22f, 1.22f);
                    stack.translate(0.0, -0.95, 0.0);
                }
                @Override public void render(WorldLibraryEntities.LibraryChainedTomeEntity e, float yaw, float partial,
                                             PoseStack stack, MultiBufferSource buffers, int packedLight) {
                    super.render(e, yaw, partial, stack, buffers, packedLight);
                    renderChainedTomeVfx(e, partial, stack);
                }
            };
            r.addLayer(new EyesLayer<>(r) {
                @Override public RenderType renderType() { return tomeGlow; }
            });
            return r;
        });
    }

    private static void renderChainedTomeVfx(WorldLibraryEntities.LibraryChainedTomeEntity e, float partial, PoseStack stack) {
        int act = e.actionId();
        if (act != WorldLibraryEntities.ACT_PAGE_PRESS && act != WorldLibraryEntities.ACT_CHAIN_SWEEP) return;
        float t = e.actionTick() + partial;

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        WorldEffectDepth.beginTranslucent();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f mat = stack.last().pose();

        if (act == WorldLibraryEntities.ACT_PAGE_PRESS && t >= 18f) {
            // Twin expanding crimson-amethyst-gold shockwave rings on violent book clap!
            float u = Mth.clamp((t - 18f) / 12f, 0f, 1f);
            float maxR = (float) WorldLibraryRules.DATA.mobs().chainedTome().pressRadius();
            float r1 = Mth.lerp(1f - (1f - u) * (1f - u), 1.0f, maxR);
            float r2 = Mth.lerp(u, 0.8f, maxR * 0.78f);
            int al = (int) (235 * (1f - u));
            for (int i = 0; i < 28; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / 28.0);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / 28.0);
                buf.vertex(mat, Mth.cos(a0) * r1 * 0.84f, 0.28f, Mth.sin(a0) * r1 * 0.84f).color(230, 88, 132, al).endVertex();
                buf.vertex(mat, Mth.cos(a1) * r1 * 0.84f, 0.28f, Mth.sin(a1) * r1 * 0.84f).color(230, 88, 132, al).endVertex();
                buf.vertex(mat, Mth.cos(a1) * r1, 0.28f, Mth.sin(a1) * r1).color(245, 214, 123, al).endVertex();
                buf.vertex(mat, Mth.cos(a0) * r1, 0.28f, Mth.sin(a0) * r1).color(245, 214, 123, al).endVertex();

                buf.vertex(mat, Mth.cos(a0) * r2 * 0.82f, 1.35f, Mth.sin(a0) * r2 * 0.82f).color(197, 139, 255, al).endVertex();
                buf.vertex(mat, Mth.cos(a1) * r2 * 0.82f, 1.35f, Mth.sin(a1) * r2 * 0.82f).color(197, 139, 255, al).endVertex();
                buf.vertex(mat, Mth.cos(a1) * r2, 1.35f, Mth.sin(a1) * r2).color(114, 229, 255, al).endVertex();
                buf.vertex(mat, Mth.cos(a0) * r2, 1.35f, Mth.sin(a0) * r2).color(114, 229, 255, al).endVertex();
            }
        } else if (act == WorldLibraryEntities.ACT_CHAIN_SWEEP && t >= 9f && t <= 16f) {
            float u = (t - 9f) / 7f;
            float r = (float) WorldLibraryRules.DATA.mobs().chainedTome().sweepRadius() * (0.65f + 0.35f * u);
            int al = (int) (220 * (1f - u * 0.85f));
            for (int i = 0; i < 20; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / 20.0);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / 20.0);
                buf.vertex(mat, Mth.cos(a0) * r * 0.78f, 1.45f, Mth.sin(a0) * r * 0.78f).color(226, 188, 94, al).endVertex();
                buf.vertex(mat, Mth.cos(a1) * r * 0.78f, 1.45f, Mth.sin(a1) * r * 0.78f).color(226, 188, 94, al).endVertex();
                buf.vertex(mat, Mth.cos(a1) * r, 1.45f, Mth.sin(a1) * r).color(255, 246, 200, al).endVertex();
                buf.vertex(mat, Mth.cos(a0) * r, 1.45f, Mth.sin(a0) * r).color(255, 246, 200, al).endVertex();
            }
        }

        tess.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static <T extends WorldLibraryEntities.LibraryMobBase> void registerMob(
            EntityRenderersEvent.RegisterRenderers event,
            net.minecraft.world.entity.EntityType<T> type,
            String name, AnimKind kind, float shadow, float scale) {
        ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/" + name + ".png");
        RenderType glow = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/" + name + "_glow.png"));
        event.registerEntityRenderer(type, ctx -> {
            var r = new MobRenderer<T, LibraryGeoModel<T>>(ctx, new LibraryGeoModel<>(name, kind), shadow) {
                @Override public ResourceLocation getTextureLocation(T entity) { return tex; }
                @Override protected void scale(T entity, PoseStack stack, float partial) {
                    if (scale != 1.0f) stack.scale(scale, scale, scale);
                }
            };
            r.addLayer(new EyesLayer<>(r) {
                @Override public RenderType renderType() { return glow; }
            });
            return r;
        });
    }

    private static void renderAstrolabeVfx(WorldLibraryEntities.LibraryAstrolabeEntity e, float partial, PoseStack stack) {
        int act = e.actionId();
        if (act != WorldLibraryEntities.ACT_BEAM && act != WorldLibraryEntities.ACT_GRAVITY) return;
        float t = e.actionTick() + partial;

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        WorldEffectDepth.beginTranslucent();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f mat = stack.last().pose();

        if (act == WorldLibraryEntities.ACT_BEAM) {
            int wind = WorldLibraryRules.DATA.mobs().astrolabe().beamWindupTicks();
            Vec3 origin = new Vec3(0, 1.5, 0);
            Vec3 target = e.beamTarget().subtract(e.getPosition(partial));
            Vec3 delta = target.subtract(origin);
            double len = Math.max(0.5, delta.length());
            Vec3 dir = delta.scale(1.0 / len);
            Vec3 side = dir.cross(Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 up = dir.cross(side).normalize();

            if (t < wind) {
                // Charging prism line telegraph
                float p = t / wind;
                emitQuadBeam(buf, mat, origin, target, side, up, 0.05f + 0.06f * p, 114, 229, 255, (int) (90 + 110 * p));
                emitQuadBeam(buf, mat, origin, target, side, up, 0.025f, 255, 246, 200, (int) (130 * p));
            } else {
                // Full square-section starlight beam with segmented luminous rings!
                float fireT = (t - wind) / Math.max(1f, WorldLibraryRules.DATA.mobs().astrolabe().beamDurationTicks());
                float fade = 1f - fireT * fireT;
                emitQuadBeam(buf, mat, origin, target, side, up, 0.56f * fade, 88, 144, 255, (int) (125 * fade));
                emitQuadBeam(buf, mat, origin, target, side, up, 0.30f * fade, 114, 229, 255, (int) (215 * fade));
                emitQuadBeam(buf, mat, origin, target, side, up, 0.14f * fade, 255, 253, 240, (int) (250 * fade));
                // Segmented square collar rings traveling along the beam
                int rings = (int) Math.min(8, len / 2.6);
                for (int i = 0; i < rings; i++) {
                    double dist = ((i * 2.6) + (t * 0.6)) % len;
                    Vec3 c = origin.add(dir.scale(dist));
                    float hr = 0.68f * (0.7f + 0.3f * fade);
                    emitSquareCollar(buf, mat, c, side, up, hr, 0.09f, 245, 214, 123, (int) (220 * fade));
                }
            }
        } else {
            // ACT_GRAVITY pixel shockwave ring on burst
            if (t >= 14f) {
                float u = Mth.clamp((t - 14f) / 10f, 0f, 1f);
                float maxR = (float) WorldLibraryRules.DATA.mobs().astrolabe().gravityRadius();
                float r = Mth.lerp(1f - (1f - u) * (1f - u), 0.9f, maxR);
                int al = (int) (220 * (1f - u));
                for (int i = 0; i < 24; i++) {
                    float a0 = (float) (i * Math.PI * 2.0 / 24.0);
                    float a1 = (float) ((i + 1) * Math.PI * 2.0 / 24.0);
                    float rIn = r * 0.86f;
                    buf.vertex(mat, Mth.cos(a0) * rIn, 0.25f, Mth.sin(a0) * rIn).color(152, 114, 255, al).endVertex();
                    buf.vertex(mat, Mth.cos(a1) * rIn, 0.25f, Mth.sin(a1) * rIn).color(152, 114, 255, al).endVertex();
                    buf.vertex(mat, Mth.cos(a1) * r, 0.25f, Mth.sin(a1) * r).color(245, 214, 123, al).endVertex();
                    buf.vertex(mat, Mth.cos(a0) * r, 0.25f, Mth.sin(a0) * r).color(245, 214, 123, al).endVertex();
                }
            }
        }

        tess.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void emitQuadBeam(BufferBuilder buf, Matrix4f mat, Vec3 a, Vec3 b,
                                     Vec3 side, Vec3 up, float hw, int r, int g, int bl, int al) {
        if (al <= 2) return;
        Vec3[] dirs = {side.scale(hw), up.scale(hw)};
        for (Vec3 off : dirs) {
            Vec3 a1 = a.add(off), a2 = a.subtract(off);
            Vec3 b1 = b.add(off), b2 = b.subtract(off);
            buf.vertex(mat, (float) a1.x, (float) a1.y, (float) a1.z).color(r, g, bl, al).endVertex();
            buf.vertex(mat, (float) a2.x, (float) a2.y, (float) a2.z).color(r, g, bl, al).endVertex();
            buf.vertex(mat, (float) b2.x, (float) b2.y, (float) b2.z).color(r, g, bl, al).endVertex();
            buf.vertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).color(r, g, bl, al).endVertex();
        }
    }

    private static void emitSquareCollar(BufferBuilder buf, Matrix4f mat, Vec3 c,
                                         Vec3 side, Vec3 up, float r, float th, int cr, int cg, int cb, int al) {
        Vec3[] corners = {
                c.add(side.scale(r)).add(up.scale(r)),
                c.subtract(side.scale(r)).add(up.scale(r)),
                c.subtract(side.scale(r)).subtract(up.scale(r)),
                c.add(side.scale(r)).subtract(up.scale(r))
        };
        for (int i = 0; i < 4; i++) {
            Vec3 p0 = corners[i];
            Vec3 p1 = corners[(i + 1) & 3];
            Vec3 in0 = c.lerp(p0, (r - th) / r);
            Vec3 in1 = c.lerp(p1, (r - th) / r);
            buf.vertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).color(cr, cg, cb, al).endVertex();
            buf.vertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).color(cr, cg, cb, al).endVertex();
            buf.vertex(mat, (float) in1.x, (float) in1.y, (float) in1.z).color(cr, cg, cb, al).endVertex();
            buf.vertex(mat, (float) in0.x, (float) in0.y, (float) in0.z).color(cr, cg, cb, al).endVertex();
        }
    }

    // -----------------------------------------------------------------------
    // Arcane Crystal Orb Renderer (used by Weaver & Astrolabe)
    // -----------------------------------------------------------------------
    private static final class ArcaneOrbRenderer extends EntityRenderer<WorldLibraryEntities.LibraryArcaneOrbEntity> {
        private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

        ArcaneOrbRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(WorldLibraryEntities.LibraryArcaneOrbEntity e) { return WHITE; }

        @Override public void render(WorldLibraryEntities.LibraryArcaneOrbEntity e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            float t = e.tickCount + partial;
            int[][] cols = {{114, 229, 255}, {197, 139, 255}, {245, 214, 123}};
            int[] col = cols[Math.floorMod(e.colorVariant(), 3)];

            stack.pushPose();
            stack.translate(0, 0.22, 0);
            stack.mulPose(entityRenderDispatcher.cameraOrientation());
            stack.mulPose(Axis.ZP.rotation(t * 0.24f));
            Matrix4f mat = stack.last().pose();

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            RenderSystem.disableCull();
            WorldEffectDepth.beginTranslucent();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tess = Tesselator.getInstance();
            BufferBuilder buf = tess.getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            float len = 0.56f;
            float hw = 0.14f;
            for (int i = 0; i < 4; i++) {
                float a = i * Mth.HALF_PI;
                float dx = Mth.cos(a), dy = Mth.sin(a);
                float px = -dy * hw, py = dx * hw;
                buf.vertex(mat, 0, 0, 0).color(255, 253, 244, 255).endVertex();
                buf.vertex(mat, dx * len * 0.22f + px, dy * len * 0.22f + py, 0).color(col[0], col[1], col[2], 230).endVertex();
                buf.vertex(mat, dx * len, dy * len, 0).color(col[0], col[1], col[2], 0).endVertex();
                buf.vertex(mat, dx * len * 0.22f - px, dy * len * 0.22f - py, 0).color(col[0], col[1], col[2], 230).endVertex();
            }
            float cr = 0.22f;
            buf.vertex(mat, 0, cr, 0).color(255, 255, 255, 255).endVertex();
            buf.vertex(mat, cr, 0, 0).color(col[0], col[1], col[2], 255).endVertex();
            buf.vertex(mat, 0, -cr, 0).color(255, 255, 255, 255).endVertex();
            buf.vertex(mat, -cr, 0, 0).color(col[0], col[1], col[2], 255).endVertex();
            tess.end();

            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }
    }

    // -----------------------------------------------------------------------
    // Subtle Ambient Sparks on Living World Library Mobs
    // -----------------------------------------------------------------------
    @Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
    static final class AmbientSparks {
        @SubscribeEvent
        public static void clientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            var mc = Minecraft.getInstance();
            var level = mc.level;
            var player = mc.player;
            if (level == null || player == null || mc.isPaused()) return;
            for (var entity : level.entitiesForRendering()) {
                if (!(entity instanceof WorldLibraryEntities.LibraryMobBase mob) || !mob.isAlive()) continue;
                if (mob.distanceToSqr(player) > 36 * 36 || (mob.tickCount + mob.getId()) % 6 != 0) continue;
                double rx = mob.getX() + (level.random.nextDouble() - 0.5) * mob.getBbWidth() * 1.4;
                double ry = mob.getY() + 0.4 + level.random.nextDouble() * mob.getBbHeight() * 0.9;
                double rz = mob.getZ() + (level.random.nextDouble() - 0.5) * mob.getBbWidth() * 1.4;
                if (mob instanceof WorldLibraryEntities.LibraryAutomatonEntity) {
                    level.addParticle(GOLD_SPARK, rx, ry, rz, 0, 0.025, 0);
                } else if (mob instanceof WorldLibraryEntities.LibraryWeaverEntity) {
                    level.addParticle(level.random.nextBoolean() ? VIOLET_SPARK : ParticleTypes.ENCHANT, rx, ry, rz, 0, 0.04, 0);
                } else if (mob instanceof WorldLibraryEntities.LibraryChainedTomeEntity tome) {
                    level.addParticle(tome.isEnraged() ? VIOLET_SPARK : GOLD_SPARK, rx, ry, rz, 0, 0.035, 0);
                    if (level.random.nextBoolean()) {
                        level.addParticle(ParticleTypes.ENCHANT, rx, ry, rz, 0, 0.05, 0);
                    }
                } else {
                    level.addParticle(level.random.nextBoolean() ? CYAN_SPARK : GOLD_SPARK, rx, ry, rz, 0, 0.03, 0);
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Hierarchical .geo.json Model + Procedural/Action Animations
    // -----------------------------------------------------------------------
    enum AnimKind { AUTOMATON, WEAVER, ASTROLABE, CHAINED_TOME }

    static final class LibraryGeoModel<T extends WorldLibraryEntities.LibraryMobBase> extends HierarchicalModel<T> {
        private final ModelPart root;
        private final Map<String, ModelPart> bones = new HashMap<>();
        private final Map<String, PartPose> rest = new HashMap<>();
        private final AnimKind kind;

        LibraryGeoModel(String name, AnimKind kind) {
            this.kind = kind;
            JsonObject geo = readGeo("/assets/solarion/models/entity/" + name + ".geo.json");
            int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();
            var mesh = new MeshDefinition();
            var meshRoot = mesh.getRoot();
            Map<String, PartDefinition> defs = new HashMap<>();
            var partsArr = geo.getAsJsonArray("parts");
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                String pname = p.get("name").getAsString();
                JsonArray piv = p.getAsJsonArray("pivot");
                PartPose pose = PartPose.offset(piv.get(0).getAsFloat(), piv.get(1).getAsFloat(), piv.get(2).getAsFloat());
                PartDefinition parent = p.has("parent") && !p.get("parent").isJsonNull()
                        ? defs.getOrDefault(p.get("parent").getAsString(), meshRoot) : meshRoot;
                defs.put(pname, parent.addOrReplaceChild(pname, CubeListBuilder.create(), pose));
                rest.put(pname, pose);
            }
            int idx = 0;
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                PartDefinition dst = defs.get(p.get("name").getAsString());
                for (var bEl : p.getAsJsonArray("boxes")) {
                    addBox(dst, "b" + (idx++), bEl.getAsJsonObject());
                }
            }
            this.root = LayerDefinition.create(mesh, texW, texH).bakeRoot();
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                bones.put(p.get("name").getAsString(), resolve(root, p, partsArr));
            }
        }

        private static JsonObject readGeo(String path) {
            try (var in = new InputStreamReader(
                    Objects.requireNonNull(WorldLibraryEntitiesClient.class.getResourceAsStream(path)),
                    StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(in).getAsJsonObject();
            } catch (Exception e) {
                throw new RuntimeException("Failed to load library geo " + path, e);
            }
        }

        private static void addBox(PartDefinition parent, String id, JsonObject bx) {
            JsonArray orig = bx.getAsJsonArray("origin");
            JsonArray sz = bx.getAsJsonArray("size");
            JsonArray uv = bx.getAsJsonArray("uv");
            float ox = orig.get(0).getAsFloat(), oy = orig.get(1).getAsFloat(), oz = orig.get(2).getAsFloat();
            float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
            int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
            if (!bx.has("rotation") || bx.get("rotation").isJsonNull()) {
                parent.addOrReplaceChild(id, CubeListBuilder.create().texOffs(u, v).addBox(ox, oy, oz, sx, sy, szD), PartPose.ZERO);
                return;
            }
            JsonArray r = bx.getAsJsonArray("rotation");
            JsonArray piv = r.get(0).getAsJsonArray();
            float rx0 = piv.get(0).getAsFloat(), ry0 = piv.get(1).getAsFloat(), rz0 = piv.get(2).getAsFloat();
            String axis = r.get(1).getAsString();
            float ang = (float) Math.toRadians(r.get(2).getAsFloat());
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - rx0, oy - ry0, oz - rz0, sx, sy, szD),
                    PartPose.offsetAndRotation(rx0, ry0, rz0,
                            "x".equals(axis) ? ang : 0f, "y".equals(axis) ? ang : 0f, "z".equals(axis) ? ang : 0f));
        }

        private static ModelPart resolve(ModelPart root, JsonObject target, JsonArray all) {
            if (!target.has("parent") || target.get("parent").isJsonNull()) {
                return root.getChild(target.get("name").getAsString());
            }
            String parentName = target.get("parent").getAsString();
            for (var el : all) {
                JsonObject cand = el.getAsJsonObject();
                if (parentName.equals(cand.get("name").getAsString())) {
                    return resolve(root, cand, all).getChild(target.get("name").getAsString());
                }
            }
            return root.getChild(target.get("name").getAsString());
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(T e, float swing, float amt, float age, float headYaw, float headPitch) {
            for (var en : bones.entrySet()) {
                var r = rest.get(en.getKey());
                if (r != null) en.getValue().loadPose(r);
            }
            int act = e.actionId();
            float actP = Mth.clamp(e.actionTick() / (float) e.actionDuration(), 0f, 1f);

            switch (kind) {
                case AUTOMATON -> animAutomaton(swing, amt, age, headYaw, headPitch, act, actP);
                case WEAVER -> animWeaver(age, act, actP);
                case ASTROLABE -> animAstrolabe(age, act, actP, e.actionTick());
                case CHAINED_TOME -> animChainedTome(age, act, actP, e.actionTick(), e.isEnraged());
            }
        }

        private void animAutomaton(float swing, float amt, float age, float yaw, float pitch, int act, float actP) {
            var head = bones.get("head");
            if (head != null) {
                head.yRot += yaw * Mth.DEG_TO_RAD * 0.7f;
                head.xRot += pitch * Mth.DEG_TO_RAD * 0.5f;
            }
            float walk = Mth.cos(swing * 0.6662f) * 0.72f * amt;
            var rLeg = bones.get("right_leg");
            var lLeg = bones.get("left_leg");
            var rArm = bones.get("right_arm");
            var lArm = bones.get("left_arm");
            var gear = bones.get("gear_ring");
            var qL = bones.get("quill_left");
            var qR = bones.get("quill_right");
            if (rLeg != null) rLeg.xRot += walk;
            if (lLeg != null) lLeg.xRot -= walk;
            if (lArm != null) lArm.xRot += walk * 0.6f;

            float gearSpd = (act == WorldLibraryEntities.ACT_THRUST || act == WorldLibraryEntities.ACT_SEAL) ? 0.24f : 0.045f;
            if (gear != null) gear.zRot += age * gearSpd;
            float wing = Mth.sin(age * 0.09f) * 0.14f;
            if (qL != null) qL.zRot -= wing;
            if (qR != null) qR.zRot += wing;

            if (rArm != null) {
                if (act == WorldLibraryEntities.ACT_SLASH) {
                    rArm.xRot -= Mth.sin(actP * Mth.PI) * 1.45f;
                    rArm.yRot += (actP - 0.5f) * 0.75f;
                } else if (act == WorldLibraryEntities.ACT_THRUST) {
                    rArm.xRot -= actP < 0.55f ? 0.65f * (actP / 0.55f) : 1.55f;
                } else if (act == WorldLibraryEntities.ACT_SEAL) {
                    rArm.xRot -= Mth.sin(actP * Mth.PI) * 1.25f;
                    if (lArm != null) lArm.xRot -= Mth.sin(actP * Mth.PI) * 1.1f;
                } else {
                    rArm.xRot -= 0.18f + walk * 0.35f;
                }
            }
        }

        private void animWeaver(float age, int act, float actP) {
            var body = bones.get("body");
            if (body != null) body.y += Mth.sin(age * 0.09f) * 1.6f;
            var ho = bones.get("head_outer");
            var hi = bones.get("head_inner");
            if (ho != null) { ho.zRot += age * 0.04f; ho.yRot += age * 0.025f; }
            if (hi != null) { hi.yRot -= age * 0.065f; hi.xRot += age * 0.035f; }
            var dt = bones.get("dress_top");
            var dm = bones.get("dress_mid");
            var db = bones.get("dress_bot");
            if (dt != null) dt.yRot += age * 0.025f;
            if (dm != null) dm.yRot -= age * 0.038f;
            if (db != null) db.yRot += age * 0.055f;

            boolean casting = (act == WorldLibraryEntities.ACT_VOLLEY || act == WorldLibraryEntities.ACT_NOVA);
            float orbitSpd = casting ? 0.16f : 0.055f;
            for (int i = 0; i < 3; i++) {
                var bk = bones.get("book_" + i);
                if (bk == null) continue;
                float a = age * orbitSpd + i * (Mth.TWO_PI / 3f);
                float rad = casting ? 13.5f : 11.5f;
                bk.x = Mth.cos(a) * rad;
                bk.z = Mth.sin(a) * rad;
                bk.y = -5.0f + Mth.sin(age * 0.12f + i * 2.0f) * 1.8f;
                bk.yRot = -a + Mth.HALF_PI;
                bk.zRot = casting ? Mth.sin(age * 0.4f + i) * 0.25f : 0f;
            }
            var lArm = bones.get("left_arm");
            var rArm = bones.get("right_arm");
            float lift = casting ? -1.15f * Mth.sin(actP * Mth.PI) : -0.22f + Mth.sin(age * 0.08f) * 0.08f;
            if (lArm != null) lArm.xRot += lift;
            if (rArm != null) rArm.xRot += lift;
        }

        private void animAstrolabe(float age, int act, float actP, int actTick) {
            var core = bones.get("core");
            if (core != null) core.y += Mth.sin(age * 0.06f) * 1.8f;
            var crown = bones.get("crown");
            if (crown != null) crown.yRot += age * 0.05f;
            var ro = bones.get("ring_outer");
            var rm = bones.get("ring_mid");
            var ri = bones.get("ring_inner");

            if (act == WorldLibraryEntities.ACT_BEAM) {
                int wind = WorldLibraryRules.DATA.mobs().astrolabe().beamWindupTicks();
                float align = Mth.clamp(actTick / (float) Math.max(1, wind - 4), 0f, 1f);
                // Smoothly snap all 3 rings into dramatic flat forward alignment to charge the starlight beam!
                if (ro != null) { ro.zRot = age * 0.18f; ro.xRot = Mth.lerp(align, Mth.sin(age * 0.03f) * 0.4f, 0f); }
                if (rm != null) { rm.xRot = Mth.lerp(align, age * 0.05f, Mth.HALF_PI); rm.zRot = -age * 0.22f; }
                if (ri != null) { ri.zRot = -age * 0.30f; ri.yRot = Mth.lerp(align, age * 0.06f, 0f); }
            } else {
                if (ro != null) { ro.zRot += age * 0.025f; ro.xRot += Mth.sin(age * 0.02f) * 0.28f; }
                if (rm != null) { rm.yRot -= age * 0.045f; rm.zRot += 0.35f; }
                if (ri != null) { ri.zRot += age * 0.075f; ri.yRot += age * 0.055f; }
            }

            var wL = bones.get("wing_left");
            var wR = bones.get("wing_right");
            float breath = Mth.sin(age * 0.07f) * 1.4f;
            if (wL != null) { wL.x += breath; wL.zRot += Mth.sin(age * 0.06f) * 0.08f; }
            if (wR != null) { wR.x -= breath; wR.zRot -= Mth.sin(age * 0.06f) * 0.08f; }
        }

        private void animChainedTome(float age, int act, float actP, int actTick, boolean enraged) {
            var core = bones.get("spine_core");
            if (core != null) core.y += Mth.sin(age * 0.075f) * 1.8f;
            var halo = bones.get("seal_halo");
            if (halo != null) halo.zRot += age * (enraged ? 0.085f : 0.038f);
            var ribbons = bones.get("ribbons");
            if (ribbons != null) ribbons.xRot += 0.14f + Mth.sin(age * 0.12f) * 0.14f;

            var cL = bones.get("cover_left");
            var cR = bones.get("cover_right");
            var pL = bones.get("pages_left");
            var pR = bones.get("pages_right");

            float openAngle = 0.22f + Mth.sin(age * 0.08f) * 0.12f;
            float pageFlutter = Mth.sin(age * 0.16f) * 0.08f;
            if (act == WorldLibraryEntities.ACT_FORBIDDEN_BARRAGE) {
                openAngle = 0.78f;
                pageFlutter = Mth.sin(age * 0.65f) * 0.28f;
            } else if (act == WorldLibraryEntities.ACT_PAGE_PRESS) {
                if (actTick < 18) {
                    openAngle = Mth.lerp(actTick / 18f, 0.25f, 0.92f);
                    pageFlutter = Mth.sin(age * 0.5f) * 0.18f;
                } else {
                    // VIOLENT BOOK CLAP SHUT!
                    float snap = Mth.clamp((actTick - 18f) / 3f, 0f, 1f);
                    openAngle = Mth.lerp(snap, 0.92f, -1.05f);
                }
            }
            if (cL != null) cL.yRot -= openAngle;
            if (cR != null) cR.yRot += openAngle;
            if (pL != null) pL.yRot -= pageFlutter;
            if (pR != null) pR.yRot += pageFlutter;

            // Four articulated golden sealing chain arms
            String[] chains = {"chain_ul", "chain_ur", "chain_ll", "chain_lr"};
            for (int i = 0; i < chains.length; i++) {
                var ch = bones.get(chains[i]);
                if (ch == null) continue;
                float sgn = (i % 2 == 0) ? -1f : 1f;
                float sway = Mth.sin(age * (enraged ? 0.14f : 0.085f) + i * 1.4f) * (enraged ? 0.22f : 0.14f);
                ch.xRot += sway;
                ch.yRot += sgn * Mth.cos(age * 0.07f + i) * 0.15f;
                if (act == WorldLibraryEntities.ACT_CHAIN_SWEEP) {
                    if (actTick < 10) {
                        ch.yRot += sgn * (actTick / 10f) * 0.55f;
                    } else {
                        float slash = Mth.clamp((actTick - 10f) / 6f, 0f, 1f);
                        ch.yRot += sgn * Mth.lerp(slash, 0.55f, -0.78f);
                    }
                }
            }
        }
    }
}
