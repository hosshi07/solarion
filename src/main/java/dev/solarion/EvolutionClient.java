package dev.solarion;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class EvolutionClient {
    private static final Map<UUID, Evolution.Look> LOOKS = new HashMap<>();
    private static final ModelPart PARTS = parts();

    static void receive(Evolution.Look look) { LOOKS.put(look.id(), look); }
    static boolean visible(UUID id) { return LOOKS.containsKey(id) && LOOKS.get(id).visible(); }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { LOOKS.clear(); }

    private static Vector3f color(PlayerData.Affinity affinity) {
        return switch (affinity) {
            case NATURE -> new Vector3f(.34f, 1, .43f);
            case SPACE -> new Vector3f(.45f, .48f, 1);
            case ORDER -> new Vector3f(1, .88f, .48f);
            case CHAOS -> new Vector3f(.8f, .15f, .53f);
        };
    }

    @SubscribeEvent public static void aura(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) return;
        for (var p : mc.level.players()) {
            var look = LOOKS.get(p.getUUID());
            if (look == null || p.isInvisible() || !p.isAlive() || FormClient.transformed(p.getUUID()) ||
                    p.tickCount % 3 != 0 || p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            double angle = p.tickCount * .19;
            mc.level.addParticle(new DustParticleOptions(color(look.affinity()), .85f),
                    p.getX() + .65 * Math.cos(angle), p.getY() + .15 + p.tickCount % 32 / 22.0,
                    p.getZ() + .65 * Math.sin(angle), 0, .02, 0);
        }
    }

    private static ModelPart parts() {
        var mesh = new MeshDefinition();
        for (var affinity : PlayerData.Affinity.values()) {
            var boxes = CubeListBuilder.create();
            for (int s : new int[]{-1, 1}) {
                switch (affinity) {
                    case NATURE -> boxes.addBox(3*s-1, -12, -1, 2, 5, 2).addBox(5*s-1, -13, -1, 2, 3, 2);
                    case SPACE -> boxes.addBox(5*s-1, -9, 0, 2, 6, 2).addBox(7*s-1, -11, 0, 2, 5, 1);
                    case ORDER -> boxes.addBox(-5, -11, 4*s, 10, 1, 1).addBox(5*s, -11, -4, 1, 1, 9);
                    case CHAOS -> boxes.addBox(4*s-1, -11, -2, 2, 4, 3).addBox(3*s-1, -14, 0, 2, 4, 2);
                }
            }
            mesh.getRoot().addOrReplaceChild(affinity.name(), boxes, PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @SubscribeEvent public static void render(RenderPlayerEvent.Post event) {
        var p = event.getEntity();
        var look = LOOKS.get(p.getUUID());
        if (look == null || !look.visible() || p.isInvisible() || FormClient.transformed(p.getUUID())) return;
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(event.getPartialTick(), p.yBodyRotO, p.yBodyRot)));
        pose.scale(-.9375f, -.9375f, .9375f);
        pose.translate(0, -1.501, 0);
        event.getRenderer().getModel().head.translateAndRotate(pose);
        var tint = color(look.affinity());
        var buffer = event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(
                Meadow.id("textures/entity/crest.png")));
        PARTS.getChild(look.affinity().name()).render(pose, buffer, event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, tint.x, tint.y, tint.z, 1);
        pose.popPose();
    }
}
