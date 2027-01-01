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

    static final ResourceLocation SOLID = Meadow.id("dynamic/mark_solid");
    private static final ResourceLocation HALO = Meadow.id("dynamic/anna_warning");

    private int anchor = -1, destination = -1;
    private float departure;
    private net.minecraft.world.phys.Vec3 start, position;

    private final EnumMap<Anna.Wing, ResourceLocation> textures = new EnumMap<>(Anna.Wing.class);

    AnnaRenderer(EntityRendererProvider.Context context) {
        super(context);
        var mc = Minecraft.getInstance();
        // A transparent centre keeps the stained-glass wings legible throughout the pulse.
        var solid = new NativeImage(1,1,false);
        solid.setPixelRGBA(0,0,0xffffffff);
        mc.getTextureManager().register(SOLID,new DynamicTexture(solid));
        var halo = new NativeImage(64,64,false);
        for (int y=0; y<64; y++) for (int x=0; x<64; x++) {
            double u = Math.abs(x-31.5), v = Math.abs(y-31.5);
            double distance = Math.abs(Math.hypot(u,v)-24);
            boolean star = Math.abs(Math.max(u,v)-24)+Math.min(u,v)*1.6 < 6;
            int alpha = star || distance<.9 ? 255 : (int)(180*Math.max(0,1-distance/7));
            halo.setPixelRGBA(x,y,(alpha<<24) | (star ? 0xbfffff : distance<1 ? 0x4ddfff : 0x255eff));
        }
        mc.getTextureManager().register(HALO,new DynamicTexture(halo));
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

    private static net.minecraft.world.entity.LivingEntity marked(Anna anna) {
        var player = Minecraft.getInstance().player;
        return player != null && anna.belongsTo(player) ? MarkingClient.target() : null;
    }

    @Override public boolean shouldRender(Anna anna, net.minecraft.client.renderer.culling.Frustum frustum,
                                          double x, double y, double z) {
        if (SubmarineHud.aboard()) return false;
        // The owner's butterfly can be on screen even if her ordinary anchor is behind the camera.
        return marked(anna) != null || (anchor==anna.getId() &&
                (destination!=-1 || anna.tickCount-departure<=MagicClient.setting("flightTicks"))) || super.shouldRender(anna,frustum,x,y,z);
    }

    @Override
    public void render(Anna anna, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float time = anna.tickCount + partial;
        pose.pushPose();
        var target = marked(anna);
        var origin = anna.getPosition(partial);
        var goal = origin;
        if (target != null) {
            // Only offset the local render pose. Other viewers still see ordinary following.
            var delta = target.getPosition(partial).subtract(anna.getPosition(partial));
            double angle = time*MagicConfig.MARK_RATE.get();
            double radius = target.getBbWidth()*.5+MagicConfig.MARK_RADIUS.get();
            double clearance = MarkingClient.isBoss(target) ? 0 : MagicConfig.MARK_HEIGHT.get()
                    + (target.hasCustomName() ? .42 : 0) + .55;
            goal = origin.add(delta.x+Math.cos(angle)*radius,delta.y+target.getBbHeight()+clearance
                    + Math.sin(angle*2)*MagicConfig.HOVER_RADIUS.get(),delta.z+Math.sin(angle)*radius);
        }
        var owner = Minecraft.getInstance().player;
        if (owner!=null && anna.belongsTo(owner)) {
            int next = target==null ? -1 : target.getId();
            if (anchor!=anna.getId() || destination!=next) {
                start = anchor!=anna.getId() ? origin : position;
                anchor = anna.getId();
                destination = next;
                departure = time;
            }
            double t = Math.min(1,Math.max(0,(time-departure)/MagicClient.setting("flightTicks")));
            position = start.lerp(goal,t*t*(3-2*t)).add(0,.48*Math.sin(Math.PI*t),0);
            if (t<1 && !start.equals(goal)) {
                var trail = buffers.getBuffer(RenderType.entityTranslucentEmissive(SOLID));
                for (int i=1; i<=6; i++) {
                    double u = Math.max(0,t-i*.022);
                    var point = start.lerp(goal,u*u*(3-2*u)).subtract(origin);
                    pose.pushPose();
                    pose.translate(point.x,point.y+.32+.48*Math.sin(Math.PI*u),point.z);
                    pose.mulPose(entityRenderDispatcher.cameraOrientation());
                    pose.mulPose(Axis.ZP.rotationDegrees(45));
                    float size = .008f*(7-i);
                    for (int j=0; j<4; j++)
                        trail.vertex(pose.last().pose(),j==0||j==3 ? -size : size,j<2 ? -size : size,0)
                                .color(255,229,153,210-i*27).uv(0,0).overlayCoords(OverlayTexture.NO_OVERLAY)
                                .uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
                    pose.popPose();
                }
            }
            var offset = position.subtract(origin);
            pose.translate(offset.x,offset.y,offset.z);
        }
        pose.translate(0, .32 + .065 * Math.sin(time * .18), 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(time * .12) * 7));
        if (target != null && MarkingClient.warning()) {
            float pulse = MarkingClient.pulse(time);
            float r = .75f+.21f*pulse;
            pose.pushPose();
            pose.translate(0,0,-.64);
            pose.mulPose(Axis.ZP.rotationDegrees(time*2));
            var halo = buffers.getBuffer(RenderType.entityTranslucentEmissive(HALO));
            vertex(halo,pose.last(),-r,-r,0,1);
            vertex(halo,pose.last(), r,-r,1,1);
            vertex(halo,pose.last(), r, r,1,0);
            vertex(halo,pose.last(),-r, r,0,0);
            pose.popPose();
            float size = 1+.35f*pulse;
            pose.scale(size,size,size);
        }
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
        if (target != null || player == null || player.isHolding(Castle.INVITATION.get())
                || Minecraft.getInstance().options.hideGui || FormClient.active() || !anna.lookingAt(player)) return;
        Component title = Component.translatable("message.solarion.talk", PadHints.key("key.use"))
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
