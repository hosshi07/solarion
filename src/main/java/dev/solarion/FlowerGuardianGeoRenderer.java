package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

final class FlowerGuardianGeoRenderer extends GeoEntityRenderer<FlowerGuardian> {
    private static final ResourceLocation GEO = Meadow.id("geo/flower_guardian.geo.json");
    private static final ResourceLocation TEXTURE = Meadow.id("textures/entity/flower_guardian_gecko.png");
    private static final ResourceLocation GLOW = Meadow.id("textures/entity/flower_guardian_gecko_glow.png");
    private static final ResourceLocation CLIPS = Meadow.id("animations/flower_guardian.animation.json");
    private static final ResourceLocation LEGACY_TEXTURE = Meadow.id("textures/entity/flower_guardian.png");
    private final MobRenderer<FlowerGuardian, GuardianModel> legacy;

    private static final class Model extends GeoModel<FlowerGuardian> {
        @Override public ResourceLocation getModelResource(FlowerGuardian entity) { return GEO; }
        @Override public ResourceLocation getTextureResource(FlowerGuardian entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(FlowerGuardian entity) { return CLIPS; }

        @Override public void setCustomAnimations(FlowerGuardian entity, long id, AnimationState<FlowerGuardian> state) {
            var look = state.getData(DataTickets.ENTITY_MODEL_DATA);
            var crown = getAnimationProcessor().getBone("crown");
            if (look == null || crown == null || entity.isDeadOrDying()) return;
            // Dampen gaze tracking softly during attacks so it complements rather than fights the clip.
            float weight = entity.motionAttack() > 0 ? 0.4f : 1.0f;
            crown.setRotY(crown.getRotY() + Mth.clamp(look.netHeadYaw(), -45f, 45f) * Mth.DEG_TO_RAD * weight);
            crown.setRotX(crown.getRotX() + Mth.clamp(look.headPitch(), -25f, 25f) * Mth.DEG_TO_RAD * 0.4f * weight);
        }
    }

    FlowerGuardianGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model());
        this.shadowRadius = 1.5f;
        this.legacy = new MobRenderer<>(ctx, new GuardianModel(), 1.5f) {
            @Override public ResourceLocation getTextureLocation(FlowerGuardian entity) { return LEGACY_TEXTURE; }
        };
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override public void render(PoseStack pose, FlowerGuardian entity, BakedGeoModel model, RenderType base,
                                         MultiBufferSource buffers, VertexConsumer vertices, float partial, int light, int overlay) {
                if (entity.isInvisible()) return;
                var eyes = RenderType.eyes(GLOW);
                getRenderer().reRender(model, pose, buffers, entity, eyes, buffers.getBuffer(eyes), partial,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        });
    }

    @Override protected float getDeathMaxRotation(FlowerGuardian animatable) {
        return 0.0f;
    }

    @Override public RenderType getRenderType(FlowerGuardian animatable, ResourceLocation texture,
                                              MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override public void render(FlowerGuardian guardian, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (!ViewPreferences.GECKO_FLOWER_GUARDIAN.get()) {
            legacy.render(guardian, yaw, partial, pose, buffers, light);
            return;
        }
        super.render(guardian, yaw, partial, pose, buffers, light);
    }
}
