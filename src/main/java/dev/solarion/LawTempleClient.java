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
import java.util.HashMap;
import java.util.Map;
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
        var archTex = HereticForest.id("textures/entity/archangel.png");
        var archGlow = RenderType.eyes(HereticForest.id("textures/entity/archangel_glow.png"));
        float archScale = LawTempleContent.CFG.archangel().scale();
        event.registerEntityRenderer(LawTempleContent.ARCHANGEL.get(), ctx -> {
            var renderer = new MobRenderer<LawTempleEntities.ArchangelBoss, ArchangelModel>(ctx, new ArchangelModel(), 0.85f) {
                @Override public ResourceLocation getTextureLocation(LawTempleEntities.ArchangelBoss entity) { return archTex; }
                @Override protected void scale(LawTempleEntities.ArchangelBoss entity, PoseStack stack, float partial) {
                    if (archScale != 1.0f) stack.scale(archScale, archScale, archScale);
                }
            };
            renderer.addLayer(new EyesLayer<>(renderer) {
                @Override public RenderType renderType() { return archGlow; }
            });
            return renderer;
        });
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
    // 1B. Dedicated Hierarchical ArchangelModel (512x512, 24 bones, 3-pair wings,
    //     dual unobstructed halos, articulated forearms/hands, greatsword & orb)
    // -----------------------------------------------------------------------
    static final class ArchangelModel extends HierarchicalModel<LawTempleEntities.ArchangelBoss> {
        private final ModelPart root;
        private final Map<String, ModelPart> bones = new HashMap<>();
        private final Map<String, PartPose> rest = new HashMap<>();

        ArchangelModel() {
            JsonObject geo = readGeo("/assets/solarion/models/entity/archangel.geo.json");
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
                float px = piv.get(0).getAsFloat(), py = piv.get(1).getAsFloat(), pz = piv.get(2).getAsFloat();
                float rx = 0f, ry = 0f, rz = 0f;
                if (p.has("rotation") && !p.get("rotation").isJsonNull()) {
                    JsonArray rot = p.getAsJsonArray("rotation");
                    rx = rot.get(0).getAsFloat() * Mth.DEG_TO_RAD;
                    ry = rot.get(1).getAsFloat() * Mth.DEG_TO_RAD;
                    rz = rot.get(2).getAsFloat() * Mth.DEG_TO_RAD;
                }
                PartPose pose = PartPose.offsetAndRotation(px, py, pz, rx, ry, rz);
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
                    addArchangelBox(dst, "b" + (idx++), bEl.getAsJsonObject());
                }
            }

            this.root = LayerDefinition.create(mesh, texW, texH).bakeRoot();
            for (var el : partsArr) {
                JsonObject p = el.getAsJsonObject();
                String pname = p.get("name").getAsString();
                bones.put(pname, resolveBone(root, p, partsArr));
            }
        }

        private static ModelPart resolveBone(ModelPart root, JsonObject target, JsonArray allParts) {
            java.util.ArrayList<String> chain = new java.util.ArrayList<>();
            Map<String, JsonObject> byName = new HashMap<>();
            for (var el : allParts) {
                JsonObject o = el.getAsJsonObject();
                byName.put(o.get("name").getAsString(), o);
            }
            JsonObject cur = target;
            while (cur != null) {
                chain.add(cur.get("name").getAsString());
                if (!cur.has("parent") || cur.get("parent").isJsonNull()) break;
                cur = byName.get(cur.get("parent").getAsString());
            }
            java.util.Collections.reverse(chain);
            ModelPart part = root;
            for (String n : chain) part = part.getChild(n);
            return part;
        }

        private static void addArchangelBox(PartDefinition parent, String id, JsonObject bx) {
            JsonArray orig = bx.getAsJsonArray("origin");
            JsonArray sz = bx.getAsJsonArray("size");
            JsonArray uv = bx.getAsJsonArray("uv");
            float ox = orig.get(0).getAsFloat(), oy = orig.get(1).getAsFloat(), oz = orig.get(2).getAsFloat();
            float sx = sz.get(0).getAsFloat(), sy = sz.get(1).getAsFloat(), szD = sz.get(2).getAsFloat();
            int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();

            if (!bx.has("rot") || bx.get("rot").isJsonNull()) {
                parent.addOrReplaceChild(id,
                        CubeListBuilder.create().texOffs(u, v).addBox(ox, oy, oz, sx, sy, szD),
                        PartPose.ZERO);
                return;
            }
            JsonArray rot = bx.getAsJsonArray("rot");
            JsonArray piv = bx.getAsJsonArray("rot_pivot");
            float rx0 = piv.get(0).getAsFloat(), ry0 = piv.get(1).getAsFloat(), rz0 = piv.get(2).getAsFloat();
            float rx = rot.get(0).getAsFloat() * Mth.DEG_TO_RAD;
            float ry = rot.get(1).getAsFloat() * Mth.DEG_TO_RAD;
            float rz = rot.get(2).getAsFloat() * Mth.DEG_TO_RAD;
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - rx0, oy - ry0, oz - rz0, sx, sy, szD),
                    PartPose.offsetAndRotation(rx0, ry0, rz0, rx, ry, rz));
        }

        private void reset(String name) {
            ModelPart mp = bones.get(name);
            PartPose r = rest.get(name);
            if (mp != null && r != null) mp.loadPose(r);
        }

        @Override public ModelPart root() { return root; }

        @Override public void setupAnim(LawTempleEntities.ArchangelBoss entity, float limbSwing, float limbSwingAmount,
                                        float ageInTicks, float netHeadYaw, float headPitch) {
            for (String key : bones.keySet()) reset(key);

            ModelPart rig = bones.get("rig");
            ModelPart head = bones.get("head");
            ModelPart hairBack = bones.get("hair_back");
            ModelPart haloV = bones.get("halo_vertical");
            ModelPart haloC = bones.get("halo_crown");
            ModelPart tablets = bones.get("tablets");
            ModelPart handOrb = bones.get("hand_orb");
            ModelPart rArm = bones.get("right_arm");
            ModelPart rFore = bones.get("right_forearm");
            ModelPart lArm = bones.get("left_arm");
            ModelPart lFore = bones.get("left_forearm");
            ModelPart rLeg = bones.get("right_leg");
            ModelPart lLeg = bones.get("left_leg");

            // Serene hovering bob
            rig.y += Mth.sin(ageInTicks * 0.10f) * 0.95f;
            head.yRot += netHeadYaw * Mth.DEG_TO_RAD * 0.65f;
            head.xRot += headPitch * Mth.DEG_TO_RAD * 0.55f;
            if (hairBack != null) hairBack.xRot += Mth.sin(ageInTicks * 0.08f) * 0.06f;

            // Dual halos: vertical sun-wheel rotates flat around Z (never cuts through head!)
            if (haloV != null) haloV.zRot += ageInTicks * 0.018f;
            if (haloC != null) haloC.yRot -= ageInTicks * 0.032f;

            // Floating rune tablets & palm orb
            if (tablets != null) {
                tablets.y += Mth.sin(ageInTicks * 0.09f) * 0.65f;
                tablets.yRot += Mth.sin(ageInTicks * 0.045f) * 0.08f;
            }
            if (handOrb != null) {
                handOrb.y += Mth.sin(ageInTicks * 0.16f) * 0.35f;
                handOrb.yRot += ageInTicks * 0.085f;
            }

            // Phase-offset soaring 3-pair angelic wing flap (stays clear of halo)
            float anim = entity.attackAnimTicks() > 0 ? Mth.sin((entity.attackAnimTicks() / 18f) * Mth.PI) : 0f;
            int skill = entity.activeSkill();
            float castSpread = skill > 0 ? anim * 0.16f : 0f;

            float fU = Mth.sin(ageInTicks * 0.13f) * 0.14f + castSpread;
            float fM = Mth.sin(ageInTicks * 0.13f - 0.55f) * 0.16f + castSpread * 0.85f;
            float fL = Mth.sin(ageInTicks * 0.13f - 1.05f) * 0.13f + castSpread * 0.65f;

            bones.get("wing_upper_l").yRot -= fU;
            bones.get("wing_upper_r").yRot += fU;
            bones.get("wing_upper_l").zRot += fU * 0.18f;
            bones.get("wing_upper_r").zRot -= fU * 0.18f;

            bones.get("wing_mid_l").yRot -= fM;
            bones.get("wing_mid_r").yRot += fM;
            bones.get("wing_mid_l").zRot += fM * 0.16f;
            bones.get("wing_mid_r").zRot -= fM * 0.16f;

            bones.get("wing_lower_l").yRot -= fL;
            bones.get("wing_lower_r").yRot += fL;

            // Gentle floating stride drift on greaved legs
            float stride = Mth.cos(limbSwing * 0.6662f) * 0.28f * limbSwingAmount;
            rLeg.xRot += stride + Mth.sin(ageInTicks * 0.09f) * 0.05f;
            lLeg.xRot -= stride + Mth.sin(ageInTicks * 0.09f) * 0.05f;

            // Articulated arm & forearm animations matching Archangel's 3 Order skills
            float breath = Mth.sin(ageInTicks * 0.09f) * 0.05f;
            if (skill == 3) { // Sacred Law Pillars — both arms raised skyward
                rArm.xRot -= anim * 1.85f;
                rFore.xRot -= anim * 0.35f;
                lArm.xRot -= anim * 1.65f;
                lFore.xRot -= anim * 0.30f;
            } else if (skill == 2) { // Seraphic Orb Choir — present orb & blade forward-outward
                rArm.xRot -= anim * 1.05f;
                rArm.yRot += anim * 0.22f;
                lArm.xRot -= anim * 0.95f;
                lArm.yRot -= anim * 0.24f;
                lFore.xRot += anim * 0.30f;
            } else if (skill == 1) { // Radiant Greatsword Cleave — grand sweeping strike
                rArm.xRot -= anim * 1.55f;
                rArm.zRot += anim * 0.35f;
                rFore.xRot += anim * 0.25f;
                lArm.xRot += anim * 0.25f;
            } else {
                rArm.xRot += breath;
                lArm.xRot -= breath;
                lFore.xRot += breath * 0.6f;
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
