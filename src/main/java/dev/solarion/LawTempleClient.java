package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Loads our verified 256x256 .geo.json models for the 4 Angels, Archangel Boss, and 3D Chalk Armor,
 * animating wings, halos, floating tablets, weapons, and shields cleanly without flat placeholders.
 */
final class LawTempleClient {
    static final ResourceLocation CHALK_ARMOR_GLOW = HereticForest.id("textures/models/armor/chalk_armor_3d_glow.png");
    private static ChalkArmorModel cachedArmor;

    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        registerAngel(event, LawTempleContent.ANGEL_JUDGMENT.get(), "angel_judgment", 0.48f, LawTempleContent.CFG.judgment().scale());
        registerAngel(event, LawTempleContent.ANGEL_PRAYER.get(), "angel_prayer", 0.46f, LawTempleContent.CFG.prayer().scale());
        registerAngel(event, LawTempleContent.ANGEL_SUPPORT.get(), "angel_support", 0.46f, LawTempleContent.CFG.support().scale());
        registerAngel(event, LawTempleContent.ANGEL_GUARDIAN.get(), "angel_guardian", 0.56f, LawTempleContent.CFG.guardian().scale());
        registerAngel(event, LawTempleContent.ARCHANGEL.get(), "archangel", 0.85f, LawTempleContent.CFG.archangel().scale());
    }

    private static <T extends LawTempleEntities.LawAngelMob> void registerAngel(
            EntityRenderersEvent.RegisterRenderers event,
            net.minecraft.world.entity.EntityType<T> type,
            String name, float shadow, float scale) {
        var tex = HereticForest.id("textures/entity/" + name + ".png");
        var glow = RenderType.eyes(HereticForest.id("textures/entity/" + name + "_glow.png"));
        event.registerEntityRenderer(type, ctx -> {
            var renderer = new MobRenderer<T, AngelGeoModel<T>>(ctx, new AngelGeoModel<>(name), shadow) {
                @Override public ResourceLocation getTextureLocation(T entity) { return tex; }
                @Override protected void scale(T entity, PoseStack stack, float partial) {
                    if (scale != 1.0f) stack.scale(scale, scale, scale);
                }
            };
            renderer.addLayer(new EyesLayer<>(renderer) {
                @Override public RenderType renderType() { return glow; }
            });
            return renderer;
        });
    }

    static void addGlowLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new ChalkArmorGlowLayer(renderer));
            }
        }
    }

    static ChalkArmorModel chalkArmorModel(LivingEntity living, EquipmentSlot slot, HumanoidModel<?> original) {
        if (cachedArmor == null) cachedArmor = new ChalkArmorModel();
        cachedArmor.syncFrom(living, slot, original);
        return cachedArmor;
    }

    private static JsonObject readGeo(String resourcePath) {
        try (var in = new InputStreamReader(
                Objects.requireNonNull(LawTempleClient.class.getResourceAsStream(resourcePath)),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load geo model " + resourcePath, e);
        }
    }

    private static void addGeoBox(PartDefinition parent, String id, JsonObject bx) {
        JsonArray orig = bx.getAsJsonArray("origin");
        JsonArray sz = bx.getAsJsonArray("size");
        JsonArray uv = bx.getAsJsonArray("uv");
        float ox = orig.get(0).getAsFloat(), oy = orig.get(1).getAsFloat(), oz = orig.get(2).getAsFloat();
        float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
        int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();

        boolean hasRot = bx.has("rotation") && !bx.get("rotation").isJsonNull();
        float yawOff = bx.has("yaw_offset") && !bx.get("yaw_offset").isJsonNull() ? bx.get("yaw_offset").getAsFloat() : 0f;

        if (!hasRot && yawOff == 0f) {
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
        float rx = "x".equals(axis) ? angRad : 0f;
        float ry = "y".equals(axis) ? angRad : 0f;
        float rz = "z".equals(axis) ? angRad : 0f;

        PartDefinition target = parent;
        if (yawOff != 0f) {
            target = parent.addOrReplaceChild(id + "_yaw", CubeListBuilder.create(),
                    PartPose.offsetAndRotation(rx0, ry0, rz0, 0f, (float) Math.toRadians(yawOff), 0f));
            target.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - rx0, oy - ry0, oz - rz0, sx, sy, szD),
                    PartPose.offsetAndRotation(0f, 0f, 0f, rx, ry, rz));
        } else {
            target.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - rx0, oy - ry0, oz - rz0, sx, sy, szD),
                    PartPose.offsetAndRotation(rx0, ry0, rz0, rx, ry, rz));
        }
    }

    // -----------------------------------------------------------------------
    // 1. HierarchicalModel built directly from our verified angel *.geo.json
    // -----------------------------------------------------------------------
    static final class AngelGeoModel<T extends LawTempleEntities.LawAngelMob> extends HierarchicalModel<T> {
        private final ModelPart root, rig, head, body, rightArm, leftArm, rightLeg, leftLeg, leftWing, rightWing, halo, tablets;
        private final String name;

        AngelGeoModel(String name) {
            this.name = name;
            JsonObject geo = readGeo("/assets/solarion/models/entity/" + name + ".geo.json");
            int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();

            var mesh = new MeshDefinition();
            var base = mesh.getRoot();
            var rigDef = base.addOrReplaceChild("rig", CubeListBuilder.create(), PartPose.offset(0f, 12f, 0f));
            var leftWingDef = rigDef.addOrReplaceChild("left_wing", CubeListBuilder.create(), PartPose.offset(0f, 0f, 0f));
            var rightWingDef = rigDef.addOrReplaceChild("right_wing", CubeListBuilder.create(), PartPose.offset(0f, 0f, 0f));
            var haloDef = rigDef.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offset(0f, -12f, 0f));
            var tabletDef = rigDef.addOrReplaceChild("tablets", CubeListBuilder.create(), PartPose.offset(0f, -8f, 0f));

            PartDefinition headDef = rigDef.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0f, -12f, 0f));
            PartDefinition bodyDef = rigDef.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0f, 0f, 0f));
            PartDefinition rArmDef = rigDef.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.5f, -10.5f, 0f));
            PartDefinition lArmDef = rigDef.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.5f, -10.5f, 0f));
            PartDefinition rLegDef = rigDef.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-2.2f, 0f, 0f));
            PartDefinition lLegDef = rigDef.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(2.2f, 0f, 0f));

            int boxIdx = 0;
            for (var el : geo.getAsJsonArray("parts")) {
                JsonObject part = el.getAsJsonObject();
                String pname = part.get("name").getAsString();
                for (var bEl : part.getAsJsonArray("boxes")) {
                    JsonObject bx = bEl.getAsJsonObject();
                    String id = "b" + (boxIdx++);
                    if ("wings".equals(pname)) {
                        float ox = bx.getAsJsonArray("origin").get(0).getAsFloat();
                        addGeoBox(ox >= 0f ? leftWingDef : rightWingDef, id, bx);
                    } else if ("halo".equals(pname)) {
                        addGeoBox(haloDef, id, bx);
                    } else if ("tablets".equals(pname)) {
                        addGeoBox(tabletDef, id, bx);
                    } else {
                        PartDefinition dst = switch (pname) {
                            case "head" -> headDef;
                            case "body" -> bodyDef;
                            case "right_arm" -> rArmDef;
                            case "left_arm" -> lArmDef;
                            case "right_leg" -> rLegDef;
                            case "left_leg" -> lLegDef;
                            default -> bodyDef;
                        };
                        addGeoBox(dst, id, bx);
                    }
                }
            }

            this.root = LayerDefinition.create(mesh, texW, texH).bakeRoot();
            this.rig = root.getChild("rig");
            this.head = rig.getChild("head");
            this.body = rig.getChild("body");
            this.rightArm = rig.getChild("right_arm");
            this.leftArm = rig.getChild("left_arm");
            this.rightLeg = rig.getChild("right_leg");
            this.leftLeg = rig.getChild("left_leg");
            this.leftWing = rig.getChild("left_wing");
            this.rightWing = rig.getChild("right_wing");
            this.halo = rig.getChild("halo");
            this.tablets = rig.getChild("tablets");
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                                        float ageInTicks, float netHeadYaw, float headPitch) {
            boolean isBoss = "archangel".equals(name);
            boolean isGuardian = "angel_guardian".equals(name);

            // Subtle celestial hover bob
            rig.y = 12f - (isBoss ? 1.8f : 0.7f) + Mth.sin(ageInTicks * (isBoss ? 0.11f : 0.14f)) * (isBoss ? 1.1f : 0.65f);
            head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.65f;
            head.xRot = headPitch * Mth.DEG_TO_RAD * 0.55f;

            // Graceful wing flapping (asymmetric sway for Seraphic feel)
            float flap = Mth.sin(ageInTicks * (isBoss ? 0.16f : 0.22f)) * (isBoss ? 0.18f : 0.24f);
            leftWing.yRot = -flap;
            rightWing.yRot = flap;
            leftWing.zRot = flap * 0.25f;
            rightWing.zRot = -flap * 0.25f;

            // Rotating open halos & orbiting tablets
            halo.yRot = ageInTicks * (isBoss ? 0.035f : 0.045f);
            tablets.yRot = -ageInTicks * 0.035f;
            tablets.y = -8f + Mth.sin(ageInTicks * 0.09f) * 0.6f;

            // Walk leg drift (gentle floating sweep)
            float stride = Mth.cos(limbSwing * 0.6662f) * 0.35f * limbSwingAmount;
            rightLeg.xRot = stride + (isBoss ? 0.08f : 0.04f);
            leftLeg.xRot = -stride + (isBoss ? 0.08f : 0.04f);

            // Role-distinct attack animations
            float anim = entity.attackAnimTicks() > 0 ? Mth.sin((entity.attackAnimTicks() / 18f) * Mth.PI) : 0f;
            if (isGuardian && entity instanceof LawTempleEntities.GuardianAngel g && g.isGuarding()) {
                leftArm.xRot = -0.65f;
                leftArm.yRot = 0.32f;
                rightArm.xRot = -0.2f - anim * 1.1f;
            } else if (isBoss) {
                int skill = entity instanceof LawTempleEntities.ArchangelBoss b ? b.activeSkill() : 0;
                if (skill == 3) {
                    rightArm.xRot = -2.2f * anim;
                    leftArm.xRot = -1.9f * anim;
                } else if (skill == 2) {
                    rightArm.xRot = -1.2f * anim;
                    leftArm.xRot = -1.2f * anim;
                } else {
                    rightArm.xRot = -0.15f - anim * 1.55f;
                    leftArm.xRot = 0.1f + stride * 0.3f;
                }
            } else if ("angel_prayer".equals(name) || "angel_support".equals(name)) {
                rightArm.xRot = -0.25f - anim * 1.25f;
                leftArm.xRot = -0.25f - anim * 1.15f;
            } else {
                // Judgment spear thrust
                rightArm.xRot = -0.25f - anim * 1.45f;
                leftArm.xRot = stride * 0.35f;
            }
        }
    }

    // -----------------------------------------------------------------------
    // 2. 3D Chalk Armor (NO free flight / wings — stately Order vestments)
    // -----------------------------------------------------------------------
    static final class ChalkArmorModel extends HumanoidModel<LivingEntity> {
        ChalkArmorModel() {
            super(bakeArmor());
        }

        private static ModelPart bakeArmor() {
            JsonObject geo = readGeo("/assets/solarion/models/armor/chalk_armor_3d.geo.json");
            int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
            int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();

            var mesh = new MeshDefinition();
            var root = mesh.getRoot();
            PartDefinition headDef = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
            root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
            PartDefinition bodyDef = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
            PartDefinition rArmDef = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5f, 2f, 0f));
            PartDefinition lArmDef = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5f, 2f, 0f));
            PartDefinition rLegDef = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12f, 0f));
            PartDefinition lLegDef = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12f, 0f));

            int idx = 0;
            for (var el : geo.getAsJsonArray("parts")) {
                JsonObject part = el.getAsJsonObject();
                String pname = part.get("name").getAsString();
                PartDefinition dst = switch (pname) {
                    case "head" -> headDef;
                    case "body" -> bodyDef;
                    case "right_arm" -> rArmDef;
                    case "left_arm" -> lArmDef;
                    case "right_leg" -> rLegDef;
                    case "left_leg" -> lLegDef;
                    default -> bodyDef;
                };
                for (var bEl : part.getAsJsonArray("boxes")) {
                    addGeoBox(dst, "a" + (idx++), bEl.getAsJsonObject());
                }
            }
            return LayerDefinition.create(mesh, texW, texH).bakeRoot();
        }

        void syncFrom(LivingEntity living, EquipmentSlot slot, HumanoidModel<?> original) {
            setAllVisible(false);
            this.head.copyFrom(original.head);
            this.body.copyFrom(original.body);
            this.rightArm.copyFrom(original.rightArm);
            this.leftArm.copyFrom(original.leftArm);
            this.rightLeg.copyFrom(original.rightLeg);
            this.leftLeg.copyFrom(original.leftLeg);
            switch (slot) {
                case HEAD -> this.head.visible = true;
                case CHEST -> {
                    this.body.visible = true;
                    this.rightArm.visible = true;
                    this.leftArm.visible = true;
                }
                case LEGS, FEET -> {
                    this.rightLeg.visible = true;
                    this.leftLeg.visible = true;
                }
                default -> {}
            }
        }
    }

    private static final class ChalkArmorGlowLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private static final EquipmentSlot[] ARMOR_SLOTS = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };

        ChalkArmorGlowLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override public void render(PoseStack stack, MultiBufferSource buffer, int light,
                                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (player.isInvisible()) return;
            var vc = buffer.getBuffer(RenderType.eyes(CHALK_ARMOR_GLOW));
            for (var slot : ARMOR_SLOTS) {
                if (!(player.getItemBySlot(slot).getItem() instanceof LawTempleContent.ChalkArmorItem)) continue;
                var m = chalkArmorModel(player, slot, getParentModel());
                m.renderToBuffer(stack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
        }
    }
}
