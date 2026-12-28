package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Client-side rendering for the 4 sculpted 512x512 Trade Town merchants,
 * cutout/translucent shop props, regional recipe book icons, and magnet active state.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class TradeTownClient {
    private TradeTownClient() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.gui.screens.MenuScreens.register(TradeMenu.TYPE.get(),TradeScreen::new);
            ItemBlockRenderTypes.setRenderLayer(TradeTownContent.SIGN_CONSUMABLES.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(TradeTownContent.SIGN_MATERIALS.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(TradeTownContent.SIGN_BOOKS.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(TradeTownContent.SIGN_UTILITIES.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(TradeTownContent.STREETLAMP.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(TradeTownContent.SPIRIT_LIGHT.get(), RenderType.translucent());

            ItemProperties.register(Magic.TRADE_BOOK.get(), TradeTownContent.id("book_variant"),
                    (stack, level, entity, seed) -> {
                        if (!stack.hasTag()) return 0.0f;
                        return switch (stack.getTag().getString(TradeCatalog.BOOK_ID)) {
                            case "meadow_recipes" -> 0.25f;
                            case "heretic_recipes" -> 0.50f;
                            case "cave_recipes" -> 0.75f;
                            case "temple_recipes" -> 1.00f;
                            default -> 0.0f;
                        };
                    });

            ItemProperties.register(TradeTownContent.COLLECTOR_MAGNET.get(), TradeTownContent.id("active"),
                    (stack, level, entity, seed) -> TradeUtilityItems.CollectorMagnetItem.isActive(stack) ? 1.0f : 0.0f);
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TradeTownContent.MERCHANT.get(), MerchantRenderer::new);
    }

    // -----------------------------------------------------------------------
    // 4-Role Sculpted Merchant Renderer (reuses ShrineClient .geo.json format)
    // -----------------------------------------------------------------------
    private static final class MerchantRenderer extends MobRenderer<TradeMerchantEntity, MerchantGeoModel> {
        private final Map<String, MerchantGeoModel> models = new HashMap<>();
        private final Map<String, ResourceLocation> textures = new HashMap<>();
        private final Map<String, ResourceLocation> glows = new HashMap<>();

        MerchantRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new MerchantGeoModel("merchant_consumables"), 0.52f);
            for (String role : TradeTownContent.allRoles()) {
                String name = "merchant_" + role;
                models.put(role, new MerchantGeoModel(name));
                textures.put(role, TradeTownContent.id("textures/entity/" + name + ".png"));
                glows.put(role, TradeTownContent.id("textures/entity/" + name + "_glow.png"));
            }
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return RenderType.eyes(glows.getOrDefault("consumables", textures.get("consumables")));
                }

                @Override
                public void render(PoseStack stack, net.minecraft.client.renderer.MultiBufferSource buffers,
                                   int packedLight, TradeMerchantEntity entity, float limbSwing, float limbAmt,
                                   float partial, float age, float headYaw, float headPitch) {
                    var tex = glows.get(entity.getRole());
                    if (tex == null) return;
                    var vc = buffers.getBuffer(RenderType.eyes(tex));
                    getParentModel().renderToBuffer(stack, vc, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(TradeMerchantEntity entity) {
            return textures.getOrDefault(entity.getRole(), textures.get("consumables"));
        }

        @Override
        public void render(TradeMerchantEntity entity, float yaw, float partial, PoseStack stack,
                           net.minecraft.client.renderer.MultiBufferSource buffers, int packedLight) {
            var m = models.get(entity.getRole());
            if (m != null) this.model = m;
            super.render(entity, yaw, partial, stack, buffers, packedLight);
        }
    }

    private static final class MerchantGeoModel extends HierarchicalModel<TradeMerchantEntity> {
        private final ModelPart root;
        private final Map<String, ModelPart> bones = new HashMap<>();
        private final Map<String, PartPose> rest = new HashMap<>();

        MerchantGeoModel(String name) {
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
                PartDefinition parentDef = p.has("parent") && !p.get("parent").isJsonNull()
                        ? defs.getOrDefault(p.get("parent").getAsString(), meshRoot)
                        : meshRoot;
                defs.put(pname, parentDef.addOrReplaceChild(pname, CubeListBuilder.create(), pose));
                rest.put(pname, pose);
            }

            int idx = 0;
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                PartDefinition dst = defs.get(p.get("name").getAsString());
                for (var bEl : p.getAsJsonArray("boxes")) {
                    addGeoBox(dst, "b" + (idx++), bEl.getAsJsonObject());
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
                    Objects.requireNonNull(TradeTownClient.class.getResourceAsStream(path)),
                    StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(in).getAsJsonObject();
            } catch (Exception e) {
                throw new RuntimeException("Failed to load merchant geo model " + path, e);
            }
        }

        private static void addGeoBox(PartDefinition parent, String id, JsonObject bx) {
            JsonArray orig = bx.getAsJsonArray("origin");
            JsonArray sz = bx.getAsJsonArray("size");
            JsonArray uv = bx.getAsJsonArray("uv");
            float ox = orig.get(0).getAsFloat(), oy = orig.get(1).getAsFloat(), oz = orig.get(2).getAsFloat();
            float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
            int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();

            if (!bx.has("rotation") || bx.get("rotation").isJsonNull()) {
                parent.addOrReplaceChild(id,
                        CubeListBuilder.create().texOffs(u, v).addBox(ox, oy, oz, sx, sy, szD),
                        PartPose.ZERO);
                return;
            }
            JsonArray rotArr = bx.getAsJsonArray("rotation");
            JsonArray piv = rotArr.get(0).getAsJsonArray();
            float rx0 = piv.get(0).getAsFloat(), ry0 = piv.get(1).getAsFloat(), rz0 = piv.get(2).getAsFloat();
            String axis = rotArr.get(1).getAsString();
            float angRad = (float) Math.toRadians(rotArr.get(2).getAsFloat());
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - rx0, oy - ry0, oz - rz0, sx, sy, szD),
                    PartPose.offsetAndRotation(rx0, ry0, rz0,
                            "x".equals(axis) ? angRad : 0f,
                            "y".equals(axis) ? angRad : 0f,
                            "z".equals(axis) ? angRad : 0f));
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

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(TradeMerchantEntity entity, float limbSwing, float limbAmt,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            for (var e : bones.entrySet()) {
                var r = rest.get(e.getKey());
                if (r != null) e.getValue().loadPose(r);
            }
            var head = bones.get("head");
            if (head != null) {
                head.yRot += netHeadYaw * Mth.DEG_TO_RAD * 0.72f;
                head.xRot += headPitch * Mth.DEG_TO_RAD * 0.55f;
            }
            float sway = Mth.sin(ageInTicks * 0.08f);
            var body = bones.get("body");
            if (body != null) body.y += sway * 0.25f;
            var la = bones.get("left_arm");
            var ra = bones.get("right_arm");
            if (la != null) la.xRot += sway * 0.04f;
            if (ra != null) ra.xRot += -0.18f - sway * 0.04f;
        }
    }
}
