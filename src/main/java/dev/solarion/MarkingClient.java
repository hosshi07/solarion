package dev.solarion;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import java.util.ArrayList;
import java.util.Comparator;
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

import static dev.solarion.MagicClient.color;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class MarkingClient {
    private static Marking.View view = Marking.View.NONE;
    private static int bossBottom, speechOffset;

    static boolean isBoss(LivingEntity mob) {
        return BossBars.theme(mob)!=null || target()==mob || Exploration.boss(mob) || GuideData.DATA.bosses().contains(EntityType.getKey(mob.getType()).toString());
    }

    // Save the world pose before Forge changes stacks. Draw only after the translucent
    // terrain and particle passes, keeping the normal depth test against solid walls.
    private record Marker(LivingEntity mob,PoseStack pose,boolean boss,boolean companion,double distance) {}
    private static final ArrayList<Marker> markers=new ArrayList<>();
    private static final MultiBufferSource.BufferSource labels=MultiBufferSource.immediate(new BufferBuilder(16384));

    @SubscribeEvent public static void finishMarkers(RenderLevelStageEvent event){
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) markers.clear();
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL || markers.isEmpty()) return;
        markers.sort(Comparator.comparingDouble(Marker::distance).reversed());
        for(var marker:markers) drawMarker(marker);
        labels.endBatch();
        markers.clear();
    }

    @SubscribeEvent public static void overhead(RenderLivingEvent.Post<?,?> e) {
        recordOverhead(e.getEntity(), e.getPoseStack(), false);
    }

    @SubscribeEvent public static void overheadGeo(software.bernie.geckolib.event.GeoRenderEvent.Entity.Post e) {
        if (e.getEntity() instanceof LivingEntity mob) {
            recordOverhead(mob, e.getPoseStack(), true);
        }
    }

    private static void recordOverhead(LivingEntity mob, PoseStack sourcePose, boolean stripScale) {
        var mc = Minecraft.getInstance();
        if (mc.player==null || mc.level==null || mc.options.hideGui || !mob.isAlive()
                || mc.level.getEntity(mob.getId())!=mob || mob.isInvisibleTo(mc.player)) return;
        for (var existing : markers) if (existing.mob()==mob) return;
        boolean companion = mob instanceof FormSummon || CastleMobEntities.isRetainerAlly(mob);
        boolean boss = !companion && isBoss(mob);
        // A persistent area scan never substitutes for this viewer's live Anna mark.
        boolean erosion=mob.hasEffect(BranchRuntime.EROSION.get());
        if (boss && target()!=mob && !erosion) return;
        if (!erosion && !boss && !companion && !Exploration.scanned(mob)) return;
        var pose=new PoseStack();
        if (stripScale) {
            var m = new org.joml.Matrix4f(sourcePose.last().pose()).normalize3x3();
            pose.last().pose().set(m);
            pose.last().normal().set(m);
        } else {
            pose.last().pose().set(sourcePose.last().pose());
            pose.last().normal().set(sourcePose.last().normal());
        }
        markers.add(new Marker(mob,pose,boss,companion,mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(mob.position())));
    }

    private static void drawMarker(Marker marker){
        var mob=marker.mob();
        var mc=Minecraft.getInstance();
        var data=ClientPlayerData.current().orElse(null);
        boolean boss=marker.boss(), companion=marker.companion();
        var pose=marker.pose();
        pose.pushPose();
        pose.translate(0,BestiaryFace.overheadHeight(mob)+MagicConfig.MARK_HEIGHT.get()+(mob.hasCustomName() ? .42 : 0),0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        float scale = MagicConfig.MARK_WIDTH.get().floatValue()/64;
        pose.scale(-scale,scale,scale); // camera-local X points left in the entity renderer.
        var m = pose.last().pose();
        int detail = Growth.Node.VITALS.value(data);
        boolean showBar=boss || companion || (Exploration.scanned(mob) && Exploration.level(mob)>=0 && detail>0);
        boolean erosion=mob.hasEffect(BranchRuntime.EROSION.get());
        if(erosion){
            var tag=Component.translatable("effect.solarion.erosion");
            pose.pushPose();
            pose.translate(0,boss?18:showBar?30:12,0);
            pose.scale(.84f,-.84f,1);
            mc.font.drawInBatch(tag,-mc.font.width(tag)/2f,-9,0xffff72bc,true,pose.last().pose(),
                    labels,net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
            pose.popPose();
            if(boss && target()!=mob || !boss && !Exploration.scanned(mob)){pose.popPose();return;}
        }
        if (!companion && !boss) {
            int level=Exploration.level(mob);
            var name=Component.literal(mob.getName().getString()).withStyle(net.minecraft.ChatFormatting.WHITE);
            var label=level>=0 && Growth.Node.SCAN.rank(data)>=2
                    ? Component.translatable("guide.solarion.scan_target",level,name).withStyle(net.minecraft.ChatFormatting.GOLD)
                    : name;
            pose.pushPose();
            pose.translate(0,showBar?18:0,0);
            float size=Math.min(1.08f,106f/Math.max(1,mc.font.width(label)));
            pose.scale(size,-size,1);
            int half=(mc.font.width(label)+1)/2;
            var plate=labels.getBuffer(RenderType.entityTranslucentEmissive(AnnaRenderer.SOLID));
            rect(plate,pose.last().pose(),-half-3,-11,half+3,1,0x99070814);
            pose.translate(0,0,.5);
            mc.font.drawInBatch(label,-mc.font.width(label)/2f,-9,0xffffffff,true,pose.last().pose(),
                    labels,net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        if(showBar) {
            var buffer = labels.getBuffer(RenderType.entityTranslucentEmissive(AnnaRenderer.SOLID));
            int rim = color("gold");
            int ink = color("ink");
            int end = -29+Mth.ceil(58*ratio(mob));
            rect(buffer,m,-30,-4,30,-3,rim);
            rect(buffer,m,-30,3,30,4,rim);
            rect(buffer,m,-30,-3,30,-2,ink);
            rect(buffer,m,-30,2,30,3,ink);
            rect(buffer,m,-29,-2,end,1,companion?0xff3bc978:color("healthFill"));
            rect(buffer,m,-29,1,end,2,companion?0xff9afed0:color("healthLight"));
            rect(buffer,m,end,-2,29,2,color("track"));
            for (int side : new int[]{-1,1}) {
                rect(buffer,m,side*29,-2,side*30,2,ink);
                rect(buffer,m,side*30,-3,side*31,3,rim);
                rect(buffer,m,side*31,-1,side*33,1,rim);
            }
            if (boss || detail>0) {
                int hp = Mth.ceil(mob.getHealth()), max = Mth.ceil(mob.getMaxHealth());
                var label = boss ? Component.translatable("hud.solarion.value",hp,max) : switch(detail) {
                    case 1 -> Component.translatable("guide.solarion.percent",Math.round(100*ratio(mob)));
                    case 2 -> Component.translatable("guide.solarion.vital",hp,max,Math.round(100*ratio(mob)));
                    default -> Component.translatable("hud.solarion.value",hp,max);
                };
                pose.pushPose();
                pose.scale(1,-1,1);
                int half=(mc.font.width(label)+1)/2;
                rect(buffer,pose.last().pose(),-half-2,-16,half+2,-5,0x99070814);
                pose.translate(0,0,.5);
                mc.font.drawInBatch(label,-mc.font.width(label)/2f,-15,color("paper"),true,pose.last().pose(),
                        labels,net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        }
        var items=boss || companion?java.util.List.<Exploration.Drop>of():Exploration.drops(mob);
        int cols=Math.min(6,items.size());
        for (int i=0;i<items.size();i++) {
            int row=i/cols;
            int x=(2*(i%cols)+1-Math.min(cols,items.size()-row*cols))*9;
            int y=(showBar?38:21)+(erosion?11:0)+row*18;
            var item=items.get(i);
            boolean rare=item.rare() && Growth.Node.FORECAST.value(data)>=3;
            var buffer=labels.getBuffer(RenderType.entityTranslucentEmissive(AnnaRenderer.SOLID));
            rect(buffer,m,x-8,y-8,x+8,y+8,color(rare?"gold":"rim"));
            pose.pushPose();
            pose.translate(x,y,.5);
            rect(buffer,pose.last().pose(),-7,-7,7,7,color(rare?"chosen":"ink"));
            var model=mc.getItemRenderer().getModel(item.stack(),mc.level,null,0);
            if (model.isGui3d()) {
                pose.translate(0,0,3);
                pose.scale(-15,15,2);
                mc.getItemRenderer().renderStatic(item.stack(),net.minecraft.world.item.ItemDisplayContext.GUI,
                        LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,pose,labels,mc.level,0);
            } else {
                var sprite=model.getParticleIcon();
                var quad=labels.getBuffer(RenderType.entityTranslucentEmissive(sprite.atlasLocation()));
                int tint=mc.getItemColors().getColor(item.stack(),0)|0xff000000;
                for (int j=0;j<4;j++) {
                    boolean left=j==0 || j==3, top=j>=2;
                    quad.vertex(pose.last().pose(),left?-6:6,top?6:-6,1).color(tint)
                            .uv(left?sprite.getU0():sprite.getU1(),top?sprite.getV0():sprite.getV1())
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
                }
            }
            pose.popPose();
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
    }

    @SubscribeEvent public static void boss(CustomizeGuiOverlayEvent.BossEventProgress e) {
        if (e.getBossEvent().getId().equals(view.bossBar()) && target() != null) {
            e.setCanceled(true);
            e.setIncrement(0);
            return;
        }
        bossBottom = Math.max(bossBottom, e.getY()+e.getIncrement());
        if (target() != null) speechOffset = bossBottom;
    }

    static int overlayBottom() { return Math.max(bossBottom,speechOffset); }
    static int speechOffset() { return speechOffset; }

    static void draw(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        var mc = Minecraft.getInstance();
        var target = target();
        if (mc.options.hideGui) return;
        gui.setupOverlayRenderState(true,false);
        int bottom=BossHud.draw(g,partial,width,height,bossBottom,target);
        if(bottom>bossBottom) bossBottom=speechOffset=bottom;
    }
}
