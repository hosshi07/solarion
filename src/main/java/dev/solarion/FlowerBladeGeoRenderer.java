package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.BakedModelWrapper;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

final class FlowerBladeGeoRenderer extends GeoItemRenderer<FlowerBlade> {
    private static final ResourceLocation GEO = Meadow.id("geo/red_flower_blade.geo.json");
    private static final ResourceLocation TEXTURE = Meadow.id("textures/item/red_flower_blade_gecko.png");
    private static final ResourceLocation GLOW = Meadow.id("textures/item/red_flower_blade_gecko_glow.png");
    private static final ResourceLocation CLIPS = Meadow.id("animations/red_flower_blade.animation.json");
    private static final long IDLE_ONLY_INSTANCE_ID = -1L;

    /** Guard toggled only around WeaponStandRenderer's item draw so stands always render the idle pose. */
    static final ThreadLocal<Boolean> STAND_RENDERING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private ItemDisplayContext activeContext = ItemDisplayContext.NONE;

    private static final class Model extends GeoModel<FlowerBlade> {
        @Override public ResourceLocation getModelResource(FlowerBlade item) { return GEO; }
        @Override public ResourceLocation getTextureResource(FlowerBlade item) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(FlowerBlade item) { return CLIPS; }
    }

    /** Wraps the original baked red_flower_blade.json so disabling geckoRedFlowerBlade restores it verbatim. */
    static final class BakedWrapper extends BakedModelWrapper<BakedModel> {
        BakedWrapper(BakedModel original) { super(original); }
        @Override public boolean isCustomRenderer() { return ViewPreferences.GECKO_RED_FLOWER_BLADE.get(); }
    }

    FlowerBladeGeoRenderer() {
        super(new Model());
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override public void render(PoseStack pose, FlowerBlade item, BakedGeoModel model, RenderType base,
                                         MultiBufferSource buffers, VertexConsumer vertices, float partial, int light, int overlay) {
                var eyes = RenderType.eyes(GLOW);
                getRenderer().reRender(model, pose, buffers, item, eyes, buffers.getBuffer(eyes), partial,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        });
    }

    @Override public RenderType getRenderType(FlowerBlade animatable, ResourceLocation texture,
                                              MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        this.activeContext = transformType;
        try {
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } finally {
            this.activeContext = ItemDisplayContext.NONE;
        }
    }

    @Override public long getInstanceId(FlowerBlade animatable) {
        // GUI, ground, item frames, and weapon stands share a dedicated idle-only instance ID.
        if (!FlowerBladeMotion.allowsActionAnim(this.activeContext, Boolean.TRUE.equals(STAND_RENDERING.get()))) {
            return IDLE_ONLY_INSTANCE_ID;
        }
        return super.getInstanceId(animatable);
    }
}
