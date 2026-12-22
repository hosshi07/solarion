package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;
import static dev.solarion.Growth.Node.*;
import static dev.solarion.MagicClient.color;
import static dev.solarion.PassiveRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class Exploration {
    static PlayerSync.Preview preview;
    private static boolean jumping;
    private static final List<BlockPos> highlights = new ArrayList<>();
    private static final Set<Block> treasures = new HashSet<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        jumping=false;
        highlights.clear();
        world=null;
        preview=null;
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.player==null || mc.level==null || mc.isPaused()) return;
        var p = mc.player;
        var data = ClientPlayerData.current().orElse(null);
        boolean pressed = mc.options.keyJump.isDown();
        if (pressed && !jumping && mc.screen==null && !p.onGround() && JUMP.owned(data)) PlayerSync.jump();
        jumping=pressed;
        if (world!=mc.level) {
            highlights.clear();
            preview=null;
            world=mc.level;
        }
        int radius = TREASURE.value(data);
        if (radius<=0 || p.tickCount%DATA.glowTicks()!=0) return;
        highlights.clear();
        if (treasures.isEmpty()) for (String id : DATA.treasures()) {
            var block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryParse(id));
            if (block!=null && block!=net.minecraft.world.level.block.Blocks.AIR) treasures.add(block);
        }
        var center = p.blockPosition();
        // Skip unloaded chunks and sections whose palette contains no treasure.
        for (int x=(center.getX()-radius)>>4; x<=(center.getX()+radius)>>4; x++)
            for (int z=(center.getZ()-radius)>>4; z<=(center.getZ()+radius)>>4; z++) {
                var chunk = world.getChunkSource().getChunkNow(x,z);
                if (chunk==null) continue;
                for (int y=Math.max(world.getMinSection(),(center.getY()-radius)>>4);
                     y<=Math.min(world.getMaxSection()-1,(center.getY()+radius)>>4); y++) {
                    var section = chunk.getSection(world.getSectionIndexFromSectionY(y));
                    if (section.hasOnlyAir() || !section.maybeHas(s->treasures.contains(s.getBlock()))) continue;
                    for (int i=0;i<4096;i++) {
                        int dx=i&15, dy=i>>8, dz=(i>>4)&15;
                        if (!treasures.contains(section.getBlockState(dx,dy,dz).getBlock())) continue;
                        var pos = new BlockPos(x*16+dx,y*16+dy,z*16+dz);
                        if (pos.distSqr(center)<=radius*radius) highlights.add(pos);
                    }
                }
            }
    }

    @SubscribeEvent public static void glow(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || highlights.isEmpty()
                || Minecraft.getInstance().options.hideGui || world==null) return;
        var camera = e.getCamera().getPosition();
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x,-camera.y,-camera.z);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.lineWidth(2);
        var tess = Tesselator.getInstance();
        var buffer = tess.getBuilder();
        buffer.begin(VertexFormat.Mode.LINES,DefaultVertexFormat.POSITION_COLOR_NORMAL);
        float alpha = .53f+.2f*(float)Math.sin((world.getGameTime()+e.getPartialTick())*.13);
        for (var pos : highlights)
            LevelRenderer.renderLineBox(pose,buffer,new AABB(pos).inflate(.01),1,.81f,.33f,alpha);
        tess.end();
        RenderSystem.lineWidth(1);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    // Lift the current frame's light map only. Never change gamma or add a potion to the player.
    @SubscribeEvent public static void vision(TickEvent.RenderTickEvent e) {
        if (e.phase!=TickEvent.Phase.START) return;
        var mc = Minecraft.getInstance();
        double strength = VISION.fraction(ClientPlayerData.current().orElse(null));
        if (strength<=0 || mc.player==null || mc.level==null || mc.player.hasEffect(MobEffects.NIGHT_VISION)) return;
        var light = mc.gameRenderer.lightTexture();
        boolean dirty = ObfuscationReflectionHelper.getPrivateValue(LightTexture.class,light,"f_109873_");
        if (!dirty) return;
        light.updateLightTexture(e.renderTickTime);
        DynamicTexture texture = ObfuscationReflectionHelper.getPrivateValue(LightTexture.class,light,"f_109870_");
        var pixels = texture.getPixels();
        if (pixels==null) return;
        for (int i=0;i<256;i++) {
            int rgb = pixels.getPixelRGBA(i&15,i>>4);
            int peak = Math.max(rgb&255,Math.max((rgb>>8)&255,(rgb>>16)&255));
            int lift = (int)((255-peak)*strength);
            pixels.setPixelRGBA(i&15,i>>4,rgb+lift*0x010101);
        }
        texture.upload();
    }

    static void forecast(GuiGraphics g,int w,int h) {
        var mc = Minecraft.getInstance();
        int rank = FORECAST.value(ClientPlayerData.current().orElse(null));
        if (rank==0 || preview==null || preview.id()<0 || mc.screen!=null
                || !(mc.level.getEntity(preview.id()) instanceof net.minecraft.world.entity.LivingEntity mob)
                || !mob.isAlive() || !mc.player.hasLineOfSight(mob)) return;
        var rates = preview.entry().getCompound("rates");
        var items = preview.entry().getList("drops",Tag.TAG_STRING).stream().map(Tag::getAsString)
                .sorted(Comparator.comparingDouble((String id)->rates.getDouble(id)).reversed()).toList();
        int count = rank==1 ? Math.min(1,items.size()) : items.size();
        int cols = Math.max(1,Math.min(count,w/40));
        for (int i=0;i<count;i++) {
            int x=w/2-cols*10+(i%cols)*20,y=h/2+25+(i/cols)*20;
            String id=items.get(i);
            boolean rare = rank>=3 && rates.contains(id) && rates.getDouble(id)<=DATA.rareChance();
            GuideButton.frame(g,x,y,19,19,color(rare?"gold":"rim"),color("panel"),color("well"));
            g.renderItem(CraftPanel.stack(id),x+2,y+2);
            if (rare) GuideButton.diamond(g,x+17,y+2,color("gold"));
        }
    }
}
