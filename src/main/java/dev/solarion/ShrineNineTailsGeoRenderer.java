package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

final class ShrineNineTailsGeoRenderer<T extends Mob & ShrineNineTailsMotion.FoxVisual> extends GeoEntityRenderer<T> {
    private static final ResourceLocation GEO = ShrineDungeon.id("geo/shrine_nine_tails.geo.json");
    private static final ResourceLocation TEXTURE = ShrineDungeon.id("textures/entity/shrine_nine_tails.png");
    private static final ResourceLocation GLOW = ShrineDungeon.id("textures/entity/shrine_nine_tails_glow.png");
    private static final ResourceLocation CLIPS = ShrineDungeon.id("animations/shrine_nine_tails.animation.json");
    private final EntityRenderer<T> legacy;

    private static final class Model<T extends Mob & ShrineNineTailsMotion.FoxVisual> extends GeoModel<T> {
        @Override public ResourceLocation getModelResource(T entity) { return GEO; }
        @Override public ResourceLocation getTextureResource(T entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(T entity) { return CLIPS; }

        @Override public void setCustomAnimations(T entity, long id, AnimationState<T> state) {
            var look = state.getData(DataTickets.ENTITY_MODEL_DATA);
            var head = getAnimationProcessor().getBone("head");
            if (look == null || head == null || entity.isDeadOrDying()) return;
            float weight = entity.foxAction() > 0 ? 0.45f : 1.0f;
            head.setRotY(head.getRotY() + Mth.clamp(look.netHeadYaw(), -42f, 42f) * Mth.DEG_TO_RAD * weight);
            head.setRotX(head.getRotX() + Mth.clamp(look.headPitch(), -26f, 26f) * Mth.DEG_TO_RAD * 0.6f * weight);
        }
    }

    ShrineNineTailsGeoRenderer(EntityRendererProvider.Context ctx, EntityRenderer<T> legacy, float shadow) {
        super(ctx, new Model<>());
        this.legacy = legacy;
        this.shadowRadius = shadow;
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override public void render(PoseStack pose, T entity, BakedGeoModel model, RenderType base,
                                         MultiBufferSource buffers, VertexConsumer vertices, float partial, int light, int overlay) {
                if (entity.isInvisible() || entity.isSpectralFox()) return;
                var eyes = RenderType.eyes(GLOW);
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
        return animatable.isSpectralFox()
                ? RenderType.entityTranslucent(texture)
                : RenderType.entityCutoutNoCull(texture);
    }

    @Override public void preRender(PoseStack poseStack, T animatable, BakedGeoModel model,
                                    MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                                    float partialTick, int packedLight, int packedOverlay,
                                    float red, float green, float blue, float alpha) {
        float s = animatable.foxRenderScale();
        if (!isReRender && s != 1.0f) {
            poseStack.scale(s, s, s);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override public void actuallyRender(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType,
                                         MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                                         float partialTick, int packedLight, int packedOverlay,
                                         float red, float green, float blue, float alpha) {
        if (!isReRender && animatable.isSpectralFox()) {
            super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, false,
                    partialTick, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0.55f, 0.90f, 1.0f, 0.62f);
            return;
        }
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override public void render(T fox, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (!ViewPreferences.GECKO_NINE_TAILS.get()) {
            legacy.render(fox, yaw, partial, pose, buffers, light);
            return;
        }
        super.render(fox, yaw, partial, pose, buffers, light);
    }
}
