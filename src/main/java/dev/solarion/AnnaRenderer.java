package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Properties;
import java.util.Locale;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class AnnaRenderer extends EntityRenderer<Anna> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "textures/entity/anna.png");

    private final EnumMap<Anna.Wing, ResourceLocation> textures = new EnumMap<>(Anna.Wing.class);

    AnnaRenderer(EntityRendererProvider.Context context) {
        super(context);
        var mc = Minecraft.getInstance();
        var palette = new Properties();
        try (var stream = AnnaRenderer.class.getResourceAsStream("/solarion-wings.properties");
             var image = mc.getResourceManager().open(TEXTURE);
             var base = NativeImage.read(image)) {
            palette.load(stream);
            String[] source = palette.getProperty("source").split(",");
            for (var wing : Anna.Wing.values()) {
                String name = wing.name().toLowerCase(Locale.ROOT);
                String[] colors = palette.getProperty(name).split(",");
                var pixels = new NativeImage(base.getWidth(), base.getHeight(), false);
                for (int y = 0; y < base.getHeight(); y++) {
                    for (int x = 0; x < base.getWidth(); x++) {
                        int color = base.getPixelRGBA(x, y);
                        for (int i = 0; i < source.length; i++) {
                            if (color == abgr(source[i])) {
                                color = abgr(colors[i]);
                                break;
                            }
                        }
                        pixels.setPixelRGBA(x, y, color);
                    }
                }
                var location = ResourceLocation.fromNamespaceAndPath(Solarion.ID, "dynamic/anna_" + name);
                mc.getTextureManager().register(location, new DynamicTexture(pixels));
                textures.put(wing, location);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int abgr(String rgb) {
        return Integer.reverseBytes((Integer.parseInt(rgb, 16) << 8) | 255);
    }

    @Override public ResourceLocation getTextureLocation(Anna entity) { return textures.get(entity.wing()); }

    @Override
    public void render(Anna anna, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float time = anna.tickCount + partial;
        pose.pushPose();
        pose.translate(0, .32 + .065 * Math.sin(time * .18), 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(time * .12) * 7));
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(anna)));
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(side * (float) (30 + 26 * Math.sin(time * .68))));
            float edge = side * .48f;
            vertex(vertices, pose.last(), 0, -.32f, 0, 1);
            vertex(vertices, pose.last(), edge, -.32f, 1, 1);
            vertex(vertices, pose.last(), edge, .32f, 1, 0);
            vertex(vertices, pose.last(), 0, .32f, 0, 0);
            pose.popPose();
        }
        pose.popPose();
        var player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().options.hideGui || FormClient.active() || !anna.lookingAt(player)) return;
        Component title = Component.translatable("message.solarion.talk", Component.keybind("key.use"))
                .withStyle(net.minecraft.ChatFormatting.GOLD);
        // Keep the prompt compact when Anna hovers beside the camera.
        pose.pushPose();
        pose.translate(0, .42, 0);
        pose.scale(.55f, .55f, .55f);
        renderNameTag(anna, title, pose, buffers, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v) {
        buffer.vertex(pose.pose(), x, y, 0).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 0, 1).endVertex();
    }
}
