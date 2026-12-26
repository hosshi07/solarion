package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PurpleBoxClient {
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(PurpleBox.ENTITY.get(), PurpleBoxRenderer::new);
    }

    @SubscribeEvent public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> MenuScreens.register(PurpleBox.MENU.get(), PurpleBoxScreen::new));
    }

    static final class PurpleBoxRenderer extends EntityRenderer<PurpleBoxEntity> {
        private static final ResourceLocation TEX = Meadow.id("textures/entity/purple_box.png");
        private static final ResourceLocation[] GLOW = new ResourceLocation[8];
        static {
            for (int i = 0; i < 8; i++) {
                GLOW[i] = Meadow.id("textures/entity/purple_box_glow_" + i + ".png");
            }
        }

        private final ModelPart root;
        private final ModelPart cube;
        private final ModelPart orbit;

        PurpleBoxRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var cubeDef = base.addOrReplaceChild("cube",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-5f, -5f, -5f, 10, 10, 10)
                            .texOffs(44, 0).addBox(-4f, -4f, -4f, 8, 8, 8),
                    PartPose.ZERO);
            for (int sx : new int[]{-1, 1}) {
                for (int sy : new int[]{-1, 1}) {
                    for (int sz : new int[]{-1, 1}) {
                        cubeDef.addOrReplaceChild("c" + (sx > 0 ? 1 : 0) + (sy > 0 ? 1 : 0) + (sz > 0 ? 1 : 0),
                                CubeListBuilder.create().texOffs(0, 24).addBox(-1.5f, -1.5f, -1.5f, 3, 3, 3),
                                PartPose.offset(sx * 4.4f, sy * 4.4f, sz * 4.4f));
                    }
                }
            }
            for (int a : new int[]{-1, 1}) {
                for (int b : new int[]{-1, 1}) {
                    cubeDef.addOrReplaceChild("rx" + (a > 0 ? 1 : 0) + (b > 0 ? 1 : 0),
                            CubeListBuilder.create().texOffs(16, 24).addBox(-3f, -1f, -1f, 6, 2, 2),
                            PartPose.offset(0f, a * 4.8f, b * 4.8f));
                    cubeDef.addOrReplaceChild("ry" + (a > 0 ? 1 : 0) + (b > 0 ? 1 : 0),
                            CubeListBuilder.create().texOffs(36, 24).addBox(-1f, -3f, -1f, 2, 6, 2),
                            PartPose.offset(a * 4.8f, 0f, b * 4.8f));
                    cubeDef.addOrReplaceChild("rz" + (a > 0 ? 1 : 0) + (b > 0 ? 1 : 0),
                            CubeListBuilder.create().texOffs(48, 24).addBox(-1f, -1f, -3f, 2, 2, 6),
                            PartPose.offset(a * 4.8f, b * 4.8f, 0f));
                }
            }
            cubeDef.addOrReplaceChild("em_n", CubeListBuilder.create().texOffs(80, 24).addBox(-2f, -2f, -0.5f, 4, 4, 1),
                    PartPose.offsetAndRotation(0f, 0f, -5.25f, 0f, 0f, Mth.PI / 4f));
            cubeDef.addOrReplaceChild("em_s", CubeListBuilder.create().texOffs(80, 24).addBox(-2f, -2f, -0.5f, 4, 4, 1),
                    PartPose.offsetAndRotation(0f, 0f, 5.25f, 0f, 0f, Mth.PI / 4f));
            cubeDef.addOrReplaceChild("em_e", CubeListBuilder.create().texOffs(80, 24).addBox(-2f, -2f, -0.5f, 4, 4, 1),
                    PartPose.offsetAndRotation(5.25f, 0f, 0f, 0f, Mth.PI / 2f, Mth.PI / 4f));
            cubeDef.addOrReplaceChild("em_w", CubeListBuilder.create().texOffs(80, 24).addBox(-2f, -2f, -0.5f, 4, 4, 1),
                    PartPose.offsetAndRotation(-5.25f, 0f, 0f, 0f, Mth.PI / 2f, Mth.PI / 4f));
            cubeDef.addOrReplaceChild("em_u", CubeListBuilder.create().texOffs(80, 24).addBox(-2f, -2f, -0.5f, 4, 4, 1),
                    PartPose.offsetAndRotation(0f, -5.25f, 0f, Mth.PI / 2f, 0f, Mth.PI / 4f));
            cubeDef.addOrReplaceChild("em_d", CubeListBuilder.create().texOffs(80, 24).addBox(-2f, -2f, -0.5f, 4, 4, 1),
                    PartPose.offsetAndRotation(0f, 5.25f, 0f, Mth.PI / 2f, 0f, Mth.PI / 4f));

            var orbitDef = base.addOrReplaceChild("orbit", CubeListBuilder.create(), PartPose.ZERO);
            for (int i = 0; i < 4; i++) {
                float ang = i * Mth.HALF_PI;
                orbitDef.addOrReplaceChild("s" + i,
                        CubeListBuilder.create().texOffs(68, 24).addBox(-0.6f, -0.6f, -0.6f, 1.2f, 1.2f, 1.2f),
                        PartPose.offset(Mth.cos(ang) * 8.6f, Mth.sin(i * 1.7f) * 3.0f, Mth.sin(ang) * 8.6f));
            }

            root = LayerDefinition.create(mesh, 128, 128).bakeRoot();
            cube = root.getChild("cube");
            orbit = root.getChild("orbit");
            shadowRadius = 0.36f;
        }

        @Override public ResourceLocation getTextureLocation(PurpleBoxEntity entity) { return TEX; }

        @Override protected int getBlockLightLevel(PurpleBoxEntity entity, BlockPos pos) { return 15; }

        @Override public void render(PurpleBoxEntity entity, float yaw, float partial,
                                       PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            float time = entity.tickCount + partial;
            float appear = Math.min(1f, time / 8f);
            float scale = (0.3f + 0.7f * appear) * 0.90f;
            float bob = 0.70f + 0.09f * Mth.sin(time * 0.06f);
            pose.translate(0.0, bob, 0.0);
            pose.scale(scale, scale, scale);

            cube.yRot = time * 0.026f;
            cube.xRot = 0.16f * Mth.sin(time * 0.022f);
            cube.zRot = 0.14f * Mth.cos(time * 0.022f);
            orbit.yRot = -time * 0.038f;
            orbit.y = Mth.sin(time * 0.075f) * 0.65f;

            int frame = ((int) (time / 4f)) & 7;
            root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY);
            root.render(pose, buffers.getBuffer(RenderType.eyes(GLOW[frame])), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    static final class PurpleBoxScreen extends AbstractContainerScreen<PurpleBoxMenu> {
        private static final ResourceLocation GUI = Meadow.id("textures/gui/purple_box.png");

        PurpleBoxScreen(PurpleBoxMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title);
            imageWidth = 176;
            imageHeight = 200;
        }

        @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
            g.blit(GUI, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
            float t = minecraft != null && minecraft.level != null ? (minecraft.level.getGameTime() + partial) : 0f;
            int alpha = (int) (36 + 26 * (0.5f + 0.5f * Mth.sin(t * 0.08f)));
            int rim = (alpha << 24) | 0xB86BFF;
            g.fill(leftPos + 6, topPos + 23, leftPos + 170, topPos + 24, rim);
            g.fill(leftPos + 6, topPos + 98, leftPos + 170, topPos + 99, rim);
            g.fill(leftPos + 6, topPos + 24, leftPos + 7, topPos + 98, rim);
            g.fill(leftPos + 169, topPos + 24, leftPos + 170, topPos + 98, rim);
        }

        @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
            g.drawCenteredString(font, title, imageWidth / 2, 8, 0xff3a1d62);
            g.drawString(font, playerInventoryTitle, 8, 106, 0xff533a7a, false);
        }

        @Override public void render(GuiGraphics g, int mx, int my, float partial) {
            renderBackground(g);
            super.render(g, mx, my, partial);
            renderTooltip(g, mx, my);
        }
    }
}
