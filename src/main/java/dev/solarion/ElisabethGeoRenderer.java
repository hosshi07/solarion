package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.solarion.CastleStage3.Elisabeth;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

final class ElisabethGeoRenderer extends GeoEntityRenderer<Elisabeth> {
    private static final ResourceLocation GEO = HereticForest.id("geo/elisabeth.geo.json");
    private static final ResourceLocation TEXTURE = HereticForest.id("textures/entity/elisabeth.png");
    private static final ResourceLocation CLIPS = HereticForest.id("animations/elisabeth.animation.json");
    private static final ResourceLocation GLOW = HereticForest.id("textures/entity/elisabeth_glow.png");
    private final EntityRenderer<Elisabeth> legacy;

    private static final class Model extends GeoModel<Elisabeth> {
        @Override public ResourceLocation getModelResource(Elisabeth entity) { return GEO; }
        @Override public ResourceLocation getTextureResource(Elisabeth entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(Elisabeth entity) { return CLIPS; }

        @Override public void setCustomAnimations(Elisabeth entity, long id, AnimationState<Elisabeth> state) {
            var look = state.getData(DataTickets.ENTITY_MODEL_DATA);
            var head = getAnimationProcessor().getBone("head");
            if (look == null || head == null || entity.isDeadOrDying()) return;
            head.setRotY(head.getRotY() + Mth.clamp(look.netHeadYaw(), -48, 48) * Mth.DEG_TO_RAD);
            head.setRotX(head.getRotX() + Mth.clamp(look.headPitch(), -28, 32) * Mth.DEG_TO_RAD);
        }
    }

    ElisabethGeoRenderer(EntityRendererProvider.Context ctx, EntityRenderer<Elisabeth> legacy) {
        super(ctx, new Model());
        this.legacy = legacy;
        withScale(0.98f);
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override public void render(PoseStack pose, Elisabeth queen, BakedGeoModel model, RenderType base,
                                         MultiBufferSource buffers, VertexConsumer vertices, float partial, int light, int overlay) {
                if (queen.isInvisible()) return;
                var eyes = RenderType.eyes(GLOW);
                getRenderer().reRender(model, pose, buffers, queen, eyes, buffers.getBuffer(eyes), partial,
                        light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        });
    }

    @Override protected float getDeathMaxRotation(Elisabeth animatable) {
        return 0.0f;
    }

    @Override public RenderType getRenderType(Elisabeth animatable, ResourceLocation texture,
                                              MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override public void render(Elisabeth queen, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        shadowRadius = queen.isInMistForm() ? 0 : 0.85f;
        if (!ViewPreferences.GECKO_ELISABETH.get() || queen.isInMistForm()
                || (!queen.isDeadOrDying() && queen.action() != Elisabeth.ACTION_IDLE
                    && ElisabethMotion.attack(queen.action()) == null)) {
            legacy.render(queen, yaw, partial, pose, buffers, light);
            return;
        }
        super.render(queen, yaw, partial, pose, buffers, light);
    }
}
