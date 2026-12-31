package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/** Client-side models, emissive layers, Nine-Tailed Fox form renderer, foxfire orbs & eerie mist ambiance. */
@Mod.EventBusSubscriber(modid = Solarion.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class ShrineClient {
    private static final DustParticleOptions FOXFIRE_DUST =
            new DustParticleOptions(new Vector3f(0.45f, 0.88f, 1.0f), 1.0f);
    private static final DustParticleOptions MIST_DUST =
            new DustParticleOptions(new Vector3f(0.76f, 0.82f, 0.90f), 1.8f);

    private static ShrineGeoModel formFoxModel;
    private static final Map<net.minecraft.world.entity.player.Player, FormImage> FORM_IMAGES = new WeakHashMap<>();
    private static final ResourceLocation NINE_TAILS_TEX = ShrineDungeon.id("textures/entity/shrine_nine_tails.png");
    private static final ResourceLocation NINE_TAILS_GLOW = ShrineDungeon.id("textures/entity/shrine_nine_tails_glow.png");

    // Render-only proxy entity per transformed player. Never added to the level or ticked by AI.
    private static final class FormImage extends ShrineEntities.ShrineNineTailsEntity {
        FormImage(net.minecraft.world.level.Level level) {
            super(ShrineDungeon.NINE_TAILS.get(), level);
        }
        @Override public float foxRenderScale() { return 1.38f; }
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(ShrineDungeon.SEAL_BARRIER.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ShrineDungeon.FOXFIRE_BRAZIER.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ShrineDungeon.SHIMENAWA.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ShrineDungeon.CEDAR_LATTICE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ShrineDungeon.EMA_RACK.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ShrineDungeon.KOMAINU.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ShrineDungeon.OFFERING_BOX.get(), RenderType.cutout());

            // Register Nine-Tailed Fox transformation renderer & aura onto existing FormClient!
            FormClient.registerRenderer("solarion:shrine_nine_tails", (pre, texture) -> {
                var player = pre.getEntity();
                float pt = pre.getPartialTick();
                if (ViewPreferences.GECKO_NINE_TAILS.get() && player.level() != null) {
                    var image = FORM_IMAGES.get(player);
                    if (image == null || image.level() != player.level()) {
                        image = new FormImage(player.level());
                        FORM_IMAGES.put(player, image);
                    }
                    image.tickCount = player.tickCount;
                    image.setPos(player.position());
                    image.xo = player.xo; image.yo = player.yo; image.zo = player.zo;
                    image.setYRot(player.getYRot()); image.yRotO = player.yRotO;
                    image.setXRot(player.getXRot()); image.xRotO = player.xRotO;
                    image.yBodyRot = player.yBodyRot; image.yBodyRotO = player.yBodyRotO;
                    image.yHeadRot = player.yHeadRot; image.yHeadRotO = player.yHeadRotO;
                    image.hurtTime = player.hurtTime; image.deathTime = player.deathTime;
                    image.walkAnimation.setSpeed(player.walkAnimation.speed(pt));
                    image.setDeltaMovement(player.getDeltaMovement());
                    image.setOnGround(player.onGround());
                    Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(image).render(image,
                            player.getYRot(), pt, pre.getPoseStack(), pre.getMultiBufferSource(), pre.getPackedLight());
                    return;
                }
                if (formFoxModel == null) {
                    formFoxModel = new ShrineGeoModel("shrine_nine_tails", ShrineGeoModel.AnimKind.NINE_TAILS);
                }
                float age = player.tickCount + pt;
                float yaw = Mth.lerp(pt, player.yBodyRotO, player.yBodyRot);
                float walk = player.walkAnimation.position(pt);
                float walkSpd = player.walkAnimation.speed(pt);
                float scale = 1.38f;

                formFoxModel.animate(age, walk, walkSpd, 0, player.getXRot() * 0.5f, 0f);

                PoseStack stack = pre.getPoseStack();
                stack.pushPose();
                stack.mulPose(Axis.YP.rotationDegrees(180.0f - yaw));
                stack.scale(-scale, -scale, scale);
                stack.translate(0.0, -1.501, 0.0);

                var buffers = pre.getMultiBufferSource();
                int light = pre.getPackedLight();
                VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(NINE_TAILS_TEX));
                formFoxModel.renderToBuffer(stack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                VertexConsumer gvc = buffers.getBuffer(RenderType.eyes(NINE_TAILS_GLOW));
                formFoxModel.renderToBuffer(stack, gvc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                stack.popPose();
            });

            FormClient.registerAura("solarion:shrine_fox_aura", (pre, def) -> {
                var p = pre.getEntity();
                if (p.tickCount % 3 == 0 && p.level().isClientSide) {
                    double a = (p.tickCount * 0.25) % (Math.PI * 2.0);
                    p.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                            p.getX() + Math.cos(a) * 1.15, p.getY() + 0.9 + Math.sin(a * 2.0) * 0.35,
                            p.getZ() + Math.sin(a) * 1.15, 0.0, 0.02, 0.0);
                }
            });
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        registerYokai(event, ShrineDungeon.ONI.get(), "shrine_oni", ShrineGeoModel.AnimKind.ONI, 0.72f, 1.12f);
        registerYokai(event, ShrineDungeon.TENGU.get(), "shrine_tengu", ShrineGeoModel.AnimKind.TENGU, 0.62f, 1.08f);
        registerYokai(event, ShrineDungeon.KAPPA.get(), "shrine_kappa", ShrineGeoModel.AnimKind.KAPPA, 0.56f, 1.06f);
        registerYokai(event, ShrineDungeon.LANTERN.get(), "shrine_lantern", ShrineGeoModel.AnimKind.LANTERN, 0.38f, 1.0f);
        registerYokai(event, ShrineDungeon.UMBRELLA.get(), "shrine_umbrella", ShrineGeoModel.AnimKind.UMBRELLA, 0.42f, 1.0f);
        registerYokai(event, ShrineDungeon.ONE_EYE.get(), "shrine_one_eye", ShrineGeoModel.AnimKind.ONE_EYE, 0.35f, 1.0f);
        float foxScale = ShrineMobsRules.DATA.nineTails().scale();
        event.registerEntityRenderer(ShrineDungeon.NINE_TAILS.get(), ctx -> {
            var legacy = new MobRenderer<ShrineEntities.ShrineNineTailsEntity, ShrineGeoModel<ShrineEntities.ShrineNineTailsEntity>>(
                    ctx, new ShrineGeoModel<>("shrine_nine_tails", ShrineGeoModel.AnimKind.NINE_TAILS), 0.95f) {
                @Override public ResourceLocation getTextureLocation(ShrineEntities.ShrineNineTailsEntity entity) { return NINE_TAILS_TEX; }
                @Override protected void scale(ShrineEntities.ShrineNineTailsEntity entity, PoseStack stack, float partial) {
                    if (foxScale != 1.0f) stack.scale(foxScale, foxScale, foxScale);
                }
            };
            legacy.addLayer(new EyesLayer<>(legacy) {
                private final RenderType rt = RenderType.eyes(NINE_TAILS_GLOW);
                @Override public RenderType renderType() { return rt; }
            });
            return new ShrineNineTailsGeoRenderer<>(ctx, legacy, 0.95f);
        });

        // Boss Spectral Clone (translucent eerie cyan-white)
        event.registerEntityRenderer(ShrineDungeon.FOX_CLONE.get(), ctx ->
                new ShrineNineTailsGeoRenderer<>(ctx, new TranslucentFoxRenderer<>(ctx, 0.85f, 1.22f), 0.85f));
        // Player Transformation Fox Ally (translucent cyan-white)
        event.registerEntityRenderer(ShrineDungeon.FOX_ALLY.get(), ctx ->
                new ShrineNineTailsGeoRenderer<>(ctx, new TranslucentFoxRenderer<>(ctx, 0.80f, 1.12f), 0.80f));
        // Foxfire Orb projectile
        event.registerEntityRenderer(ShrineDungeon.FOXFIRE_ORB.get(), FoxfireOrbRenderer::new);
    }

    private static <T extends ShrineEntities.ShrineYokaiBase> void registerYokai(
            EntityRenderersEvent.RegisterRenderers event,
            net.minecraft.world.entity.EntityType<T> type,
            String name,
            ShrineGeoModel.AnimKind kind,
            float shadow,
            float modelScale) {
        ResourceLocation tex = ShrineDungeon.id("textures/entity/" + name + ".png");
        ResourceLocation glow = ShrineDungeon.id("textures/entity/" + name + "_glow.png");
        event.registerEntityRenderer(type, ctx -> {
            var r = new MobRenderer<T, ShrineGeoModel<T>>(ctx, new ShrineGeoModel<>(name, kind), shadow) {
                @Override public ResourceLocation getTextureLocation(T entity) { return tex; }
                @Override protected void scale(T entity, PoseStack stack, float partial) {
                    if (modelScale != 1.0f) stack.scale(modelScale, modelScale, modelScale);
                }
            };
            r.addLayer(new EyesLayer<>(r) {
                private final RenderType rt = RenderType.eyes(glow);
                @Override public RenderType renderType() { return rt; }
            });
            return r;
        });
    }

    private static final class TranslucentFoxRenderer<T extends Mob> extends MobRenderer<T, ShrineGeoModel<T>> {
        private final float s;

        TranslucentFoxRenderer(EntityRendererProvider.Context ctx, float shadow, float s) {
            super(ctx, new ShrineGeoModel<>("shrine_nine_tails", ShrineGeoModel.AnimKind.NINE_TAILS), shadow);
            this.s = s;
        }

        @Override public ResourceLocation getTextureLocation(T entity) { return NINE_TAILS_TEX; }

        @Override protected void scale(T entity, PoseStack stack, float partial) {
            stack.scale(s, s, s);
        }

        @Override public void render(T entity, float yaw, float partial, PoseStack stack,
                                     MultiBufferSource buffers, int packedLight) {
            stack.pushPose();
            float bodyYaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
            float walk = entity.walkAnimation.position(partial);
            float walkSpd = entity.walkAnimation.speed(partial);
            model.animate(entity.tickCount + partial, walk, walkSpd, 0, 0f, 0f);
            stack.mulPose(Axis.YP.rotationDegrees(180.0f - bodyYaw));
            stack.scale(-s, -s, s);
            stack.translate(0.0, -1.501, 0.0);
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(NINE_TAILS_TEX));
            model.renderToBuffer(stack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0.55f, 0.90f, 1.0f, 0.62f);
            stack.popPose();
        }
    }

    // -----------------------------------------------------------------------
    // Glowing Foxfire Orb Renderer
    // -----------------------------------------------------------------------
    private static final class FoxfireOrbRenderer extends EntityRenderer<ShrineEntities.ShrineFoxfireOrb> {
        private static final ResourceLocation TEX =
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/particle/soul_fire_flame.png");

        FoxfireOrbRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.shadowRadius = 0.0f;
        }

        @Override public ResourceLocation getTextureLocation(ShrineEntities.ShrineFoxfireOrb entity) { return TEX; }

        @Override public void render(ShrineEntities.ShrineFoxfireOrb e, float yaw, float partial,
                                     PoseStack stack, MultiBufferSource buffers, int packedLight) {
            stack.pushPose();
            float pulse = 0.42f + 0.08f * Mth.sin((e.tickCount + partial) * 0.45f);
            stack.mulPose(entityRenderDispatcher.cameraOrientation());
            stack.mulPose(Axis.YP.rotationDegrees(180f));
            Matrix4f mat = stack.last().pose();
            VertexConsumer vc = buffers.getBuffer(RenderType.eyes(TEX));
            vc.vertex(mat, -pulse, -pulse, 0).color(140, 240, 255, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            vc.vertex(mat, pulse, -pulse, 0).color(140, 240, 255, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            vc.vertex(mat, pulse, pulse, 0).color(255, 255, 255, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            vc.vertex(mat, -pulse, pulse, 0).color(255, 255, 255, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            stack.popPose();
        }
    }

    // -----------------------------------------------------------------------
    // Forge-bus Ambient Eerie Shrine Mist & Foxfire Particles
    // -----------------------------------------------------------------------
    @Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
    public static final class Ambiance {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            var mc = Minecraft.getInstance();
            var level = mc.level;
            var p = mc.player;
            if (level == null || p == null || p.tickCount % 5 != 0) return;

            BlockPos base = p.blockPosition();
            for (int i = 0; i < 6; i++) {
                BlockPos probe = base.offset(
                        level.random.nextInt(21) - 10,
                        level.random.nextInt(7) - 3,
                        level.random.nextInt(21) - 10);
                var st = level.getBlockState(probe);
                if (st.is(ShrineDungeon.FOXFIRE_BRAZIER.get())) {
                    level.addParticle(FOXFIRE_DUST, probe.getX() + 0.5, probe.getY() + 0.95, probe.getZ() + 0.5,
                            (level.random.nextDouble() - 0.5) * 0.03, 0.04, (level.random.nextDouble() - 0.5) * 0.03);
                } else if (st.is(ShrineDungeon.SEAL_BARRIER.get())) {
                    level.addParticle(ParticleTypes.WITCH, probe.getX() + 0.5, probe.getY() + level.random.nextDouble(),
                            probe.getZ() + 0.5, 0, 0.02, 0);
                } else if (st.is(ShrineDungeon.STONE_LANTERN.get()) || st.is(ShrineDungeon.KOMAINU.get())) {
                    level.addParticle(MIST_DUST, probe.getX() + (level.random.nextDouble() - 0.5) * 2.5,
                            probe.getY() + 0.2, probe.getZ() + (level.random.nextDouble() - 0.5) * 2.5,
                            0.01, 0.0, 0.01);
                } else if (st.is(ShrineDungeon.OFUDA_PILLAR.get())) {
                    level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, probe.getX() + 0.5, probe.getY() + 0.7,
                            probe.getZ() + 0.5, 0, 0.02, 0);
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Reusable Bedrock .geo.json Hierarchical Model + Procedural Animations
    // -----------------------------------------------------------------------
    static final class ShrineGeoModel<T extends Entity> extends HierarchicalModel<T> {
        enum AnimKind { ONI, TENGU, KAPPA, LANTERN, UMBRELLA, ONE_EYE, NINE_TAILS }

        private final ModelPart root;
        private final Map<String, ModelPart> bones = new HashMap<>();
        private final Map<String, PartPose> rest = new HashMap<>();
        private final AnimKind kind;

        ShrineGeoModel(String name, AnimKind kind) {
            this.kind = kind;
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
                String pname = p.get("name").getAsString();
                bones.put(pname, resolve(root, p, partsArr));
            }
        }

        private static JsonObject readGeo(String path) {
            try (var in = new InputStreamReader(
                    Objects.requireNonNull(ShrineClient.class.getResourceAsStream(path)),
                    StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(in).getAsJsonObject();
            } catch (Exception e) {
                throw new RuntimeException("Failed to load shrine geo model " + path, e);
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

        @Override public ModelPart root() { return root; }

        @Override
        public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            int action = entity instanceof ShrineEntities.ShrineYokaiBase y ? y.actionId() : 0;
            animate(ageInTicks, limbSwing, limbSwingAmount, action, netHeadYaw, headPitch);
        }

        void animate(float age, float limbSwing, float limbAmt, int action, float headYaw, float headPitch) {
            for (var e : bones.entrySet()) {
                var r = rest.get(e.getKey());
                if (r != null) e.getValue().loadPose(r);
            }
            var head = bones.get("head");
            if (head != null) {
                head.yRot += headYaw * Mth.DEG_TO_RAD * 0.7f;
                head.xRot += headPitch * Mth.DEG_TO_RAD * 0.6f;
            }
            float sway = Mth.sin(age * 0.10f);
            float walk = Mth.cos(limbSwing * 0.6662f) * 0.75f * limbAmt;

            switch (kind) {
                case ONI -> {
                    rot("left_leg", walk, 0, 0);
                    rot("right_leg", -walk, 0, 0);
                    rot("left_arm", -walk * 0.7f, 0, -0.06f + sway * 0.05f);
                    rot("right_arm", action == 1 ? -1.95f : (walk * 0.7f - 0.16f), 0, 0.06f);
                    rot("body", action == 1 ? 0.16f : (sway * 0.025f), 0, 0);
                }
                case TENGU -> {
                    var body = bones.get("body");
                    if (body != null) body.y += sway * 1.1f;
                    float flap = Mth.sin(age * 0.24f) * (action == 2 ? 0.60f : 0.32f);
                    rot("left_wing", 0, flap, -flap * 0.22f);
                    rot("right_wing", 0, -flap, flap * 0.22f);
                    rot("left_leg", walk * 0.5f, 0, 0);
                    rot("right_leg", -walk * 0.5f, 0, 0);
                    rot("right_arm", action == 1 ? -1.05f : -0.25f, action == 1 ? 0.28f : 0f, 0);
                }
                case KAPPA -> {
                    rot("left_leg", walk, 0, 0);
                    rot("right_leg", -walk, 0, 0);
                    rot("body", action == 1 ? 0.18f : 0.05f + sway * 0.02f, 0, 0);
                    rot("left_arm", action == 1 ? -1.45f : -walk * 0.85f, 0, -0.05f);
                    rot("right_arm", action == 1 ? -1.45f : walk * 0.85f, 0, 0.05f);
                }
                case LANTERN -> {
                    var body = bones.get("body");
                    if (body != null) body.y += sway * 1.8f;
                    rot("jaw", action == 1 ? 0.38f : Math.max(0f, Mth.sin(age * 0.18f)) * 0.22f, 0, 0);
                    rot("tongue", Mth.sin(age * 0.24f) * 0.30f, 0, Mth.cos(age * 0.18f) * 0.14f);
                    rot("tassel", 0, 0, Mth.sin(age * 0.14f) * 0.24f);
                    var wl = bones.get("wisp_left");
                    if (wl != null) wl.y += Mth.sin(age * 0.20f) * 1.8f;
                    var wr = bones.get("wisp_right");
                    if (wr != null) wr.y += Mth.cos(age * 0.20f) * 1.8f;
                }
                case UMBRELLA -> {
                    var body = bones.get("body");
                    if (body != null) {
                        body.y -= Math.abs(Mth.sin(age * 0.26f)) * (action == 1 ? 3.5f : 1.2f);
                        body.yRot += Mth.sin(age * 0.12f) * 0.22f;
                        body.zRot += Mth.sin(age * 0.20f) * 0.08f;
                    }
                    rot("left_arm", -0.35f + Mth.sin(age * 0.22f) * 0.22f, 0, -0.18f);
                    rot("right_arm", -0.35f - Mth.sin(age * 0.22f) * 0.22f, 0, 0.18f);
                    rot("tongue", Mth.sin(age * 0.28f) * 0.28f, 0, 0);
                }
                case ONE_EYE -> {
                    rot("left_leg", walk * 1.25f, 0, 0);
                    rot("right_leg", -walk * 1.25f, 0, 0);
                    rot("left_arm", -walk * 0.9f, 0, -0.10f);
                    rot("right_arm", walk * 0.9f, 0, 0.10f);
                    var w = bones.get("wisp");
                    if (w != null) w.y += Mth.sin(age * 0.22f) * 1.6f;
                }
                case NINE_TAILS -> {
                    rot("front_left_leg", walk, 0, 0);
                    rot("front_right_leg", -walk, 0, 0);
                    rot("back_left_leg", -walk, 0, 0);
                    rot("back_right_leg", walk, 0, 0);
                    if (action == 4) {
                        rot("body", -0.18f, 0, 0);
                    }
                    // Floating divine shoulder spirit orbs
                    var ol = bones.get("orb_left");
                    if (ol != null) {
                        ol.y += Mth.sin(age * 0.14f) * 2.0f;
                        ol.yRot += age * 0.04f;
                    }
                    var or = bones.get("orb_right");
                    if (or != null) {
                        or.y += Mth.cos(age * 0.14f) * 2.0f;
                        or.yRot -= age * 0.04f;
                    }
                    // Majestic colossal sweeping 9-tail halo!
                    for (int i = 0; i < 9; i++) {
                        int d = i - 4;
                        float fan = d * 16.0f * Mth.DEG_TO_RAD;
                        float roll = d * 15.0f * Mth.DEG_TO_RAD;
                        float lift = -(18.0f - Math.abs(d) * 3.0f) * Mth.DEG_TO_RAD;
                        float wave = Mth.sin(age * 0.11f + i * 0.62f) * (action == 4 ? 0.28f : 0.10f);
                        rot("tail_" + i, lift + wave * 0.60f, fan + wave * 0.42f, roll + wave * 0.22f);
                    }
                }
            }
        }

        private void rot(String name, float rx, float ry, float rz) {
            var p = bones.get(name);
            if (p != null) {
                p.xRot += rx;
                p.yRot += ry;
                p.zRot += rz;
            }
        }
    }

    private ShrineClient() {}
}
