package dev.solarion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.scores.Team;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class EvolutionClient {
    private static final Map<UUID, Evolution.Look> LOOKS = new HashMap<>();
    private static final ResourceLocation PARTS_TEX = HereticForest.id("textures/entity/evolution_parts.png");
    private static final ResourceLocation PARTS_GLOW = HereticForest.id("textures/entity/evolution_parts_glow.png");
    private static final String GEO_PATH = "/assets/solarion/models/entity/evolution_parts.geo.json";

    private static final Map<String, String> ATTACH = new HashMap<>();
    private static final ModelPart PARTS = loadParts();

    private static final DustParticleOptions NATURE_MINT = new DustParticleOptions(new Vector3f(0.54f, 0.99f, 0.72f), 0.56f);
    private static final DustParticleOptions SPACE_CYAN = new DustParticleOptions(new Vector3f(0.58f, 0.88f, 1.00f), 0.58f);
    private static final DustParticleOptions ORDER_IVORY = new DustParticleOptions(new Vector3f(1.00f, 0.95f, 0.74f), 0.54f);
    private static final DustParticleOptions CHAOS_VIOLET = new DustParticleOptions(new Vector3f(0.68f, 0.16f, 0.54f), 0.58f);

    static void receive(Evolution.Look look) { LOOKS.put(look.id(), look); }
    static boolean visible(UUID id) { return LOOKS.containsKey(id) && LOOKS.get(id).visible(); }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { LOOKS.clear(); }

    private static Vector3f color(PlayerData.Affinity affinity) {
        int rgb = Evolution.style(affinity).rgb();
        return new Vector3f((rgb >> 16) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
    }

    private static ModelPart loadParts() {
        JsonObject geo;
        try (var in = new InputStreamReader(
                Objects.requireNonNull(EvolutionClient.class.getResourceAsStream(GEO_PATH)),
                StandardCharsets.UTF_8)) {
            geo = JsonParser.parseReader(in).getAsJsonObject();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load " + GEO_PATH, e);
        }
        int texW = geo.getAsJsonArray("texture_size").get(0).getAsInt();
        int texH = geo.getAsJsonArray("texture_size").get(1).getAsInt();
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        int idx = 0;
        for (var el : geo.getAsJsonArray("groups")) {
            JsonObject g = el.getAsJsonObject();
            String name = g.get("name").getAsString();
            ATTACH.put(name, g.get("attach").getAsString());
            PartDefinition groupDef = root.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.ZERO);
            for (var bEl : g.getAsJsonArray("boxes")) {
                addBox(groupDef, "b" + (idx++), bEl.getAsJsonObject());
            }
        }
        return LayerDefinition.create(mesh, texW, texH).bakeRoot();
    }

    private static void addBox(PartDefinition parent, String id, JsonObject bx) {
        JsonArray o = bx.getAsJsonArray("origin");
        JsonArray s = bx.getAsJsonArray("size");
        JsonArray uv = bx.getAsJsonArray("uv");
        float ox = o.get(0).getAsFloat(), oy = o.get(1).getAsFloat(), oz = o.get(2).getAsFloat();
        float sx = s.get(0).getAsFloat(), sy = s.get(1).getAsFloat(), sz = s.get(2).getAsFloat();
        int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
        if (bx.has("rot") && !bx.get("rot").isJsonNull()) {
            JsonArray r = bx.getAsJsonArray("rot");
            JsonArray p = bx.getAsJsonArray("rot_pivot");
            float px = p.get(0).getAsFloat(), py = p.get(1).getAsFloat(), pz = p.get(2).getAsFloat();
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox - px, oy - py, oz - pz, sx, sy, sz),
                    PartPose.offsetAndRotation(px, py, pz,
                            r.get(0).getAsFloat() * Mth.DEG_TO_RAD,
                            r.get(1).getAsFloat() * Mth.DEG_TO_RAD,
                            r.get(2).getAsFloat() * Mth.DEG_TO_RAD));
        } else {
            parent.addOrReplaceChild(id,
                    CubeListBuilder.create().texOffs(u, v).addBox(ox, oy, oz, sx, sy, sz),
                    PartPose.ZERO);
        }
    }

    @SubscribeEvent public static void aura(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) return;
        for (var p : mc.level.players()) {
            var look = LOOKS.get(p.getUUID());
            if (look == null || !look.visible() || look.layers().isEmpty()
                    || p.isInvisible() || p.isSpectator() || !p.isAlive()
                    || FormClient.transformed(p.getUUID())
                    || (p == mc.player && mc.options.getCameraType().isFirstPerson())) continue;

            // Count distinct affinities so multi-stacking keeps aura cohesive and FPS-safe
            var counts = new LinkedHashMap<PlayerData.Affinity, Integer>();
            for (var a : look.layers()) counts.merge(a, 1, Integer::sum);
            int idx = 0;
            int total = counts.size();
            int freq = total >= 3 ? 4 : 3;
            if (p.tickCount % freq != 0) continue;

            double baseAngle = p.tickCount * 0.085;
            for (var entry : counts.entrySet()) {
                var affinity = entry.getKey();
                double phase = baseAngle + (Math.PI * 2.0 * idx++) / Math.max(1, total);
                var primary = new DustParticleOptions(color(affinity), 0.58f);
                switch (affinity) {
                    case NATURE -> {
                        double r = 0.62 + 0.10 * Math.sin(p.tickCount * 0.07 + idx);
                        double y = p.getY() + 0.25 + ((p.tickCount + idx * 11) % 34) / 20.0;
                        mc.level.addParticle(primary, p.getX() + Math.cos(phase) * r, y, p.getZ() + Math.sin(phase) * r, 0, 0.025, 0);
                        if (p.tickCount % 16 == 0) {
                            mc.level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,
                                    p.getX() - Math.cos(phase) * 0.5, p.getY() + 1.45, p.getZ() - Math.sin(phase) * 0.5, 0, 0.01, 0);
                        } else if (entry.getValue() >= 2 && p.tickCount % 8 == 0) {
                            mc.level.addParticle(NATURE_MINT, p.getX() - Math.cos(phase) * r, y * 0.5 + p.getY() * 0.5, p.getZ() - Math.sin(phase) * r, 0, 0.02, 0);
                        }
                    }
                    case SPACE -> {
                        double r = 0.72;
                        double x = Math.cos(phase) * r;
                        double z = Math.sin(phase) * r;
                        double y = p.getY() + 1.15 + Math.sin(phase) * 0.42;
                        mc.level.addParticle(SPACE_CYAN, p.getX() + x, y, p.getZ() + z, 0, 0.008, 0);
                        if (p.tickCount % 18 == 0) {
                            mc.level.addParticle(ParticleTypes.END_ROD, p.getX() - x * 0.85, p.getY() + 1.25 - Math.sin(phase) * 0.35,
                                    p.getZ() - z * 0.85, 0, 0.005, 0);
                        } else if (entry.getValue() >= 2 && p.tickCount % 8 == 0) {
                            mc.level.addParticle(primary, p.getX() - x, y, p.getZ() - z, 0, 0.008, 0);
                        }
                    }
                    case ORDER -> {
                        double r = 0.56;
                        double y = p.getY() + 0.35 + ((p.tickCount + idx * 9) % 40) / 22.0;
                        mc.level.addParticle(primary, p.getX() + Math.cos(phase * 0.8) * r, y, p.getZ() + Math.sin(phase * 0.8) * r, 0, 0.028, 0);
                        if (p.tickCount % 8 == 0) {
                            mc.level.addParticle(ORDER_IVORY, p.getX() - Math.cos(phase * 0.8) * 0.48, p.getY() + 1.85, p.getZ() - Math.sin(phase * 0.8) * 0.48, 0, 0.015, 0);
                        }
                    }
                    case CHAOS -> {
                        double r = 0.64 + 0.08 * Math.cos(p.tickCount * 0.14);
                        double y = p.getY() + 0.20 + ((p.tickCount * 2 + idx * 13) % 36) / 20.0;
                        mc.level.addParticle(primary, p.getX() + Math.cos(-phase * 1.15) * r, y, p.getZ() + Math.sin(-phase * 1.15) * r, 0, 0.032, 0);
                        if (p.tickCount % 16 == 0) {
                            mc.level.addParticle(ParticleTypes.REVERSE_PORTAL, p.getX() - Math.cos(-phase) * 0.52,
                                    p.getY() + 1.15, p.getZ() - Math.sin(-phase) * 0.52, 0, -0.02, 0);
                        } else if (entry.getValue() >= 2 && p.tickCount % 8 == 0) {
                            mc.level.addParticle(CHAOS_VIOLET, p.getX() - Math.cos(-phase) * r, y, p.getZ() - Math.sin(-phase) * r, 0, 0.024, 0);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent public static void render(RenderPlayerEvent.Post event) {
        var p = event.getEntity();
        var look = LOOKS.get(p.getUUID());
        if (look == null || !look.visible() || look.layers().isEmpty()
                || p.isInvisible() || p.isSpectator() || FormClient.transformed(p.getUUID())) return;

        var counts = new LinkedHashMap<PlayerData.Affinity, Integer>();
        for (var a : look.layers()) counts.merge(a, 1, Integer::sum);

        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        var solid = buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS_TEX));
        var glow = buffers.getBuffer(RenderType.eyes(PARTS_GLOW));
        int light = event.getPackedLight();
        float age = p.tickCount + event.getPartialTick();
        float bodyYaw = Mth.rotLerp(event.getPartialTick(), p.yBodyRotO, p.yBodyRot);

        for (var entry : counts.entrySet()) {
            var affinity = entry.getKey();
            int stack = entry.getValue();
            String key = affinity.name();
            String extraKey = key + "_EXTRA";
            boolean onBody = "body".equals(ATTACH.get(key));
            float boost = Math.min(0.16f, (stack - 1) * 0.055f);

            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
            pose.scale(-0.9375f, -0.9375f, 0.9375f);
            pose.translate(0.0, -1.501, 0.0);
            if (onBody) event.getRenderer().getModel().body.translateAndRotate(pose);
            else event.getRenderer().getModel().head.translateAndRotate(pose);

            // Subtle living per-affinity idle motion in dedicated non-overlapping zone
            switch (affinity) {
                case NATURE -> pose.mulPose(Axis.ZP.rotation(Mth.sin(age * 0.06f) * 0.025f));
                case SPACE -> {
                    pose.translate(0.0, Mth.sin(age * 0.085f) * 0.032, 0.0);
                    pose.mulPose(Axis.XP.rotation(Mth.cos(age * 0.065f) * 0.03f));
                }
                case ORDER -> {
                    pose.translate(0.0, Mth.sin(age * 0.05f) * 0.020, 0.0);
                    pose.mulPose(Axis.ZP.rotation(Mth.sin(age * 0.032f) * 0.055f));
                }
                case CHAOS -> pose.mulPose(Axis.ZP.rotation(Mth.sin(age * 0.11f) * 0.022f));
            }
            if (boost > 0f) pose.scale(1f + boost, 1f + boost * 0.8f, 1f + boost);

            if (PARTS.hasChild(key)) {
                var part = PARTS.getChild(key);
                part.render(pose, solid, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                part.render(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
            if (stack >= 2 && PARTS.hasChild(extraKey)) {
                var extra = PARTS.getChild(extraKey);
                extra.render(pose, solid, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                extra.render(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
            pose.popPose();
        }

        // Styled translucent floating title ribbon
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || p.isDiscrete() || p.isSpectator() || mc.player == null
                || mc.player.distanceToSqr(p) > 32 * 32
                || (mc.player != p && p.getTeam() != null && p.getTeam().getNameTagVisibility() != Team.Visibility.ALWAYS)) return;

        var title = Component.empty();
        int leadRgb = Evolution.style(look.layers().get(0)).rgb();
        counts.forEach((a, n) -> {
            if (!title.getSiblings().isEmpty()) title.append(Component.translatable("evolution.solarion.separator"));
            var style = Evolution.style(a);
            var word = Component.translatable(style.title());
            if (n > 1) word.append(Component.translatable("evolution.solarion.repeat", n));
            title.append(word.withStyle(Style.EMPTY.withColor(style.rgb())));
        });

        int tw = mc.font.width(title);
        pose.pushPose();
        pose.translate(0.0, p.getBbHeight() + 0.86, 0.0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        float scale = Math.min(0.02f, 2.5f / Math.max(1, tw));
        pose.scale(-scale, -scale, scale);

        float x0 = -tw * 0.5f - 5f;
        float x1 = tw * 0.5f + 5f;
        float y0 = -2.0f;
        float y1 = 10.0f;
        drawRibbon(pose.last().pose(), x0, y0, x1, y1, leadRgb);

        mc.font.drawInBatch(title, -tw * 0.5f, 0.0f, 0xffffffff, true, pose.last().pose(),
                buffers, Font.DisplayMode.NORMAL, 0x00000000, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void drawRibbon(Matrix4f mat, float x0, float y0, float x1, float y1, int accentRgb) {
        int r = (accentRgb >> 16) & 255;
        int g = (accentRgb >> 8) & 255;
        int b = accentRgb & 255;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        var tess = Tesselator.getInstance();
        var buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // Dark obsidian translucent fill
        buf.vertex(mat, x0, y1, -0.02f).color(14, 10, 24, 178).endVertex();
        buf.vertex(mat, x1, y1, -0.02f).color(14, 10, 24, 178).endVertex();
        buf.vertex(mat, x1, y0, -0.02f).color(14, 10, 24, 178).endVertex();
        buf.vertex(mat, x0, y0, -0.02f).color(14, 10, 24, 178).endVertex();
        // Thin top accent line
        buf.vertex(mat, x0, y0 + 0.8f, -0.01f).color(r, g, b, 220).endVertex();
        buf.vertex(mat, x1, y0 + 0.8f, -0.01f).color(r, g, b, 220).endVertex();
        buf.vertex(mat, x1, y0, -0.01f).color(r, g, b, 220).endVertex();
        buf.vertex(mat, x0, y0, -0.01f).color(r, g, b, 220).endVertex();
        // Thin bottom antique-gold border line
        buf.vertex(mat, x0, y1, -0.01f).color(228, 188, 98, 200).endVertex();
        buf.vertex(mat, x1, y1, -0.01f).color(228, 188, 98, 200).endVertex();
        buf.vertex(mat, x1, y1 - 0.7f, -0.01f).color(228, 188, 98, 200).endVertex();
        buf.vertex(mat, x0, y1 - 0.7f, -0.01f).color(228, 188, 98, 200).endVertex();
        tess.end();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
