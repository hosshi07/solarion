package dev.solarion;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class MarkingClient {
    private static Marking.View view = Marking.View.NONE;
    private static int bossBottom, speechOffset;
    private static boolean existingBar;

    static boolean isBoss(LivingEntity mob) {
        return (target()==mob && view.bossBar() != null) || GuideData.DATA.bosses().contains(EntityType.getKey(mob.getType()).toString());
    }

    // Draw in the entity's world pose so the marker follows movement and terrain occludes it.
    @SubscribeEvent public static void overhead(RenderLivingEvent.Post<?,?> e) {
        var mob = e.getEntity();
        var mc = Minecraft.getInstance();
        if (mc.player==null || mc.level==null || mc.options.hideGui || !mob.isAlive()
                || mc.level.getEntity(mob.getId())!=mob || mob.isInvisibleTo(mc.player)) return;
        var data = ClientPlayerData.current().orElse(null);
        int range = Growth.Node.SCAN.value(data);
        boolean marked = mob==target();
        boolean scanned = range>0 && mob instanceof net.minecraft.world.entity.monster.Enemy
                && mc.player.distanceToSqr(mob)<=range*range;
        if ((!marked && !scanned) || isBoss(mob)) return;
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(0,mob.getBbHeight()+MagicConfig.MARK_HEIGHT.get()+(mob.hasCustomName() ? .42 : 0),0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        float scale = MagicConfig.MARK_WIDTH.get().floatValue()/64;
        pose.scale(-scale,scale,scale); // camera-local X points left in the entity renderer.
        var m = pose.last().pose();
        var buffer = e.getMultiBufferSource().getBuffer(RenderType.entityTranslucentEmissive(AnnaRenderer.SOLID));
        int rim = color(marked && warning() ? (pulse(mob.tickCount+e.getPartialTick())>.5 ? "rose" : "current") : "gold");
        int ink = color("ink");
        int end = -29+Mth.ceil(58*ratio(mob));
        rect(buffer,m,-30,-4,30,-3,rim);
        rect(buffer,m,-30,3,30,4,rim);
        rect(buffer,m,-30,-3,30,-2,ink);
        rect(buffer,m,-30,2,30,3,ink);
        rect(buffer,m,-29,-2,end,1,color("healthFill"));
        rect(buffer,m,-29,1,end,2,color("healthLight"));
        rect(buffer,m,end,-2,29,2,color("track"));
        for (int side : new int[]{-1,1}) {
            rect(buffer,m,side*29,-2,side*30,2,ink);
            rect(buffer,m,side*30,-3,side*31,3,rim);
            rect(buffer,m,side*31,-1,side*33,1,rim);
        }
        int detail = scanned ? Growth.Node.VITALS.value(data) : 0;
        if (detail>0) {
            int hp = Mth.ceil(mob.getHealth()), max = Mth.ceil(mob.getMaxHealth());
            var label = switch(detail) {
                case 1 -> Component.translatable("guide.solarion.current_hp",hp);
                case 2 -> Component.translatable("hud.solarion.value",hp,max);
                default -> Component.translatable("guide.solarion.vital",hp,max,Math.round(100*ratio(mob)));
            };
            pose.scale(1,-1,1);
            mc.font.drawInBatch(label,-mc.font.width(label)/2f,-15,color("paper"),true,pose.last().pose(),
                    e.getMultiBufferSource(),net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    private static void rect(VertexConsumer b, Matrix4f m, int x, int y, int x2, int y2, int tint) {
        if (x == x2) return;
        int left = Math.min(x,x2), right = Math.max(x,x2);
        b.vertex(m,left,y,0).color(tint).uv(0,0).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
        b.vertex(m,right,y,0).color(tint).uv(0,0).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
        b.vertex(m,right,y2,0).color(tint).uv(0,0).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
        b.vertex(m,left,y2,0).color(tint).uv(0,0).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
    }

    private static float ratio(LivingEntity mob) {
        return Mth.clamp(mob.getHealth()/Math.max(1f,mob.getMaxHealth()),0,1);
    }

    static void receive(Marking.View next) { view = next; }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        receive(Marking.View.NONE);
    }

    static LivingEntity target() {
        var mc = Minecraft.getInstance();
        if (view.id() < 0 || mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator())
            return null;
        var entity = mc.level.getEntity(view.id());
        return entity instanceof LivingEntity living && living.isAlive() && view.uuid().equals(living.getUUID())
                ? living : null;
    }

    static boolean warning() { return view.warning(); }
    static float pulse(float time) {
        return .5f+.5f*Mth.cos(time*Mth.TWO_PI/MagicConfig.MARK_PULSE.get());
    }

    @SubscribeEvent public static void frameStart(RenderGuiEvent.Pre e) {
        bossBottom = speechOffset = 0;
        existingBar = false;
    }

    @SubscribeEvent public static void boss(CustomizeGuiOverlayEvent.BossEventProgress e) {
        if (e.getBossEvent().getId().equals(view.bossBar()) && target() != null) {
            e.setCanceled(true);
            e.setIncrement(0);
            return;
        }
        var enemy = target();
        if (enemy != null && isBoss(enemy) && view.bossBar() == null
                && e.getBossEvent().getName().getString().equals(enemy.getName().getString())) existingBar = true;
        bossBottom = Math.max(bossBottom, e.getY()+e.getIncrement());
        if (enemy != null) speechOffset = bossBottom;
    }

    static int speechOffset() { return speechOffset; }

    static void draw(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        var mc = Minecraft.getInstance();
        var target = target();
        if (target == null || mc.options.hideGui || !isBoss(target) || existingBar) return;
        gui.setupOverlayRenderState(true,false);
        int cx = width/2, x = cx-89, y = Math.max(6,bossBottom);
        speechOffset = y+27;
        boolean danger = warning();
        int accent = color(danger ? (pulse(target.tickCount+partial)>.5f ? "rose" : "current") : "gold");
        frame(g,x,y,178,24,accent,color(danger ? "chosenBase" : "well"),color("ink"));
        anna(g,x+3,y+4,23);
        var hp = Component.translatable("hud.solarion.value", Mth.ceil(target.getHealth()), Mth.ceil(target.getMaxHealth()));
        int right = x+171;
        int valueX = right-mc.font.width(hp);
        g.drawString(mc.font,hp,valueX,y+4,color("current"));
        int nameX = x+28;
        if (danger) {
            var alert = Component.translatable("hud.solarion.mark_warning");
            g.drawString(mc.font,alert,nameX,y+4,accent);
            nameX += mc.font.width(alert)+3;
        }
        fit(g,target.getName(),nameX,y+4,valueX-nameX-3,color("paper"));
        int left = x+28;
        g.fill(left,y+15,right,y+20,color("track"));
        int end = left+Mth.ceil((right-left)*ratio(target));
        g.fillGradient(left,y+15,end,y+20,color("healthLight"),color("healthFill"));
        diamond(g,x,y+12,accent);
        diamond(g,x+177,y+12,accent);
    }
}
