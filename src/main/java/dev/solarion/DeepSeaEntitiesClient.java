package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** GeckoLib 4 renderers + emissive bioluminescent glow layers + ink bolt pixel renderer. */
@Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class DeepSeaEntitiesClient {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_SQUID.get(), ctx ->
                new AquaticGeoRenderer<>(ctx, "deep_sea_squid", 0.55f, 1.0f));
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_SHARK.get(), ctx ->
                new AquaticGeoRenderer<>(ctx, "deep_sea_shark", 0.95f, 1.35f));
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_ANGLER.get(), ctx ->
                new AquaticGeoRenderer<>(ctx, "deep_sea_angler", 0.62f, 1.0f));
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_JELLYFISH.get(), ctx ->
                new AquaticGeoRenderer<>(ctx, "deep_sea_jellyfish", 0.48f, 1.0f));
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_ISOPOD.get(), ctx ->
                new AquaticGeoRenderer<>(ctx, "deep_sea_isopod", 0.78f, 1.0f));
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_WHALE.get(), DeepSeaWhaleGeoRenderer::new);
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_WHALE_VFX.get(), DeepSeaWhaleVfxClient.WhaleVfxRenderer::new);
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_ABYSS_ORB.get(), DeepSeaWhaleVfxClient.AbyssOrbRenderer::new);
        event.registerEntityRenderer(DeepSeaEntities.DEEP_SEA_INK_BOLT.get(), InkBoltRenderer::new);
    }

    private static final class DeepSeaWhaleGeoRenderer extends GeoEntityRenderer<DeepSeaWhaleEntity> {
        private static final ResourceLocation GLOW =
                ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/deep_sea_whale_glow.png");

        DeepSeaWhaleGeoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new GeoModel<>() {
                private final ResourceLocation geo = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "geo/deep_sea_whale.geo.json");
                private final ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/deep_sea_whale.png");
                private final ResourceLocation anim = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "animations/deep_sea_whale.animation.json");
                @Override public ResourceLocation getModelResource(DeepSeaWhaleEntity e) { return geo; }
                @Override public ResourceLocation getTextureResource(DeepSeaWhaleEntity e) { return tex; }
                @Override public ResourceLocation getAnimationResource(DeepSeaWhaleEntity e) { return anim; }
            });
            this.shadowRadius = 4.2f;
            withScale(DeepSeaWhaleRules.DATA.renderScale());
            addRenderLayer(new GeoRenderLayer<>(this) {
                @Override public void render(PoseStack pose, DeepSeaWhaleEntity entity, BakedGeoModel model, RenderType base,
                                             MultiBufferSource buffers, VertexConsumer vertices, float partial, int light, int overlay) {
                    if (entity.isInvisible()) return;
                    float alpha = 0.85f;
                    if (entity.isDeadOrDying()) {
                        float fade = 1.0f - (entity.deathTicksSynced() + partial) / Math.max(1f, DeepSeaWhaleRules.DATA.deathFadeTicks());
                        alpha = Math.max(0.0f, Math.min(1.0f, fade));
                        if (alpha <= 0.01f) return;
                    } else if (entity.actionId() != DeepSeaWhaleEntity.ACT_NONE) {
                        alpha = 1.0f;
                    }
                    // Depth-tested emissive layer so bioluminescence never shines through walls.
                    var glowType = RenderType.entityTranslucentEmissive(GLOW);
                    getRenderer().reRender(model, pose, buffers, entity, glowType, buffers.getBuffer(glowType), partial,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, alpha);
                }
            });
        }

        @Override protected float getDeathMaxRotation(DeepSeaWhaleEntity animatable) {
            return 0.0f;
        }

        @Override public void render(DeepSeaWhaleEntity entity, float yaw, float partial,
                                     PoseStack pose, MultiBufferSource buffers, int packedLight) {
            super.render(entity, yaw, partial, pose, buffers, packedLight);
            DeepSeaWhaleVfxClient.renderWhaleCombatAura(entity, partial, pose, entityRenderDispatcher.cameraOrientation());
        }

        @Override public RenderType getRenderType(DeepSeaWhaleEntity animatable, ResourceLocation texture,
                                                  MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }
    }

    private static final class AquaticGeoRenderer<T extends DeepSeaEntities.DeepSeaAquaticMob> extends GeoEntityRenderer<T> {
        private final ResourceLocation glow;

        AquaticGeoRenderer(EntityRendererProvider.Context ctx, String name, float shadow, float modelScale) {
            super(ctx, new GeoModel<>() {
                private final ResourceLocation geo = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "geo/" + name + ".geo.json");
                private final ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/" + name + ".png");
                private final ResourceLocation anim = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "animations/" + name + ".animation.json");
                @Override public ResourceLocation getModelResource(T e) { return geo; }
                @Override public ResourceLocation getTextureResource(T e) { return tex; }
                @Override public ResourceLocation getAnimationResource(T e) { return anim; }
            });
            this.shadowRadius = shadow;
            if (modelScale != 1.0f) withScale(modelScale);
            this.glow = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/" + name + "_glow.png");
            addRenderLayer(new GeoRenderLayer<>(this) {
                @Override public void render(PoseStack pose, T entity, BakedGeoModel model, RenderType base,
                                             MultiBufferSource buffers, VertexConsumer vertices, float partial, int light, int overlay) {
                    if (entity.isInvisible()) return;
                    var eyes = RenderType.eyes(glow);
                    getRenderer().reRender(model, pose, buffers, entity, eyes, buffers.getBuffer(eyes), partial,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
                }
            });
        }

        @Override protected float getDeathMaxRotation(T animatable) {
            return 0.0f;
        }

        @Override public RenderType getRenderType(T animatable, ResourceLocation texture,
                                                  MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }
    }

    /** Crisp pixel-square violet ink orb with luminous amethyst center dot. */
    private static final class InkBoltRenderer extends EntityRenderer<DeepSeaEntities.DeepSeaInkBoltEntity> {
        private static final ResourceLocation TEX =
                ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/block/deep_sea_brazier_core.png");

        InkBoltRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(DeepSeaEntities.DeepSeaInkBoltEntity e) { return TEX; }

        @Override public void render(DeepSeaEntities.DeepSeaInkBoltEntity e, float yaw, float partial,
                                     PoseStack pose, MultiBufferSource buffers, int packedLight) {
            pose.pushPose();
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.mulPose(Axis.YP.rotationDegrees(180f));
            Matrix4f mat = pose.last().pose();
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
            float s = 0.28f;
            vc.vertex(mat, -s, -s, 0).color(145, 58, 225, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            vc.vertex(mat, s, -s, 0).color(145, 58, 225, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            vc.vertex(mat, s, s, 0).color(240, 175, 255, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            vc.vertex(mat, -s, s, 0).color(240, 175, 255, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            pose.popPose();
        }
    }

    private DeepSeaEntitiesClient() {}
}
