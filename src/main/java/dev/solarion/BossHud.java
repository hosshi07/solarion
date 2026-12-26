package dev.solarion;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.solarion.BossBars.DATA;

/** Only the local viewer's tracked bosses are candidates. No shared scan or animation state. */
@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class BossHud {
    private static final Map<LivingEntity,Bar> tracked=new IdentityHashMap<>();
    private static final int WIDTH=260,HEIGHT=40,GAUGE=192;

    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide || !(event.getEntity() instanceof LivingEntity mob)) return;
        var theme=BossBars.theme(mob);
        if(theme!=null) tracked.put(mob,new Bar(mob,theme));
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        if(event.getLevel().isClientSide) tracked.remove(event.getEntity());
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent event){tracked.clear();}

    static int draw(GuiGraphics g,float partial,int width,int height,int previous,LivingEntity marked){
        var mc=Minecraft.getInstance();
        if(tracked.isEmpty() || mc.player==null || mc.level==null) return previous;
        int free=width-2*(Atlas.miniSide(width,height)+15);
        float scale=Math.min(DATA.width(),Math.max(1,free))/(float)WIDTH;
        // Reserve enough vertical room for both native-size lines at the smallest GUI width.
        float scaleY=Math.max(26,Math.round(DATA.height()*scale*WIDTH/DATA.width()))/(float)HEIGHT;
        double now=mc.level.getGameTime()+(double)partial;
        var candidates=new ArrayList<Bar>();
        for(var bar:tracked.values()){
            var mob=bar.mob;
            boolean near=mob==marked || mob.distanceToSqr(mc.player)<=(double)DATA.range()*DATA.range();
            if(mob.isAlive() && near && mob.level()==mc.level && mc.level.getEntity(mob.getId())==mob)
                candidates.add(bar);
            else bar.shown=false;
        }
        candidates.sort(Comparator.comparingDouble((Bar bar)->DATA.prioritizeMark() && bar.mob==marked
                ? -1 : bar.mob.distanceToSqr(mc.player)).thenComparingInt(bar->bar.mob.getId()));
        int bottom=previous;
        for(int i=0;i<candidates.size();i++){
            var bar=candidates.get(i);
            int y=Math.max(DATA.top(),bottom);
            if(i>=DATA.maxBars() || y+HEIGHT*scaleY>height/3f){bar.shown=false;continue;}
            boolean scanned=bar.mob==marked;
            bar.render(g,width,y,scale,scaleY,now,scanned,scanned && MarkingClient.warning());
            bottom=y+Mth.ceil(HEIGHT*scaleY)+1;
        }
        return bottom;
    }

    private static final class Bar {
        final LivingEntity mob;
        final BossBars.Theme theme;
        boolean shown;
        double entered,hit;
        float health,from;

        Bar(LivingEntity mob,BossBars.Theme theme){this.mob=mob;this.theme=theme;}

        void render(GuiGraphics g,int width,int y,float scale,float scaleY,double now,boolean scanned,boolean warning){
            float hp=Mth.clamp(mob.getHealth()/Math.max(1,mob.getMaxHealth()),0,1);
            if(!shown || now<entered){
                shown=true;
                entered=hit=now;
                from=health=hp;
            }
            float trail=BossBars.trail(from,health,(float)(now-hit),DATA.holdTicks(),DATA.drainTicks());
            if(hp!=health){
                from=hp<health?trail:hp;
                hit=now;
                health=hp;
                trail=Math.max(hp,from);
            }
            float t=DATA.appearTicks()<=0?1:Mth.clamp((float)(now-entered)/DATA.appearTicks(),0,1);
            int slide=Math.round(13*(1-t)*(1-t));
            int x=Math.round((width-WIDTH*scale)*.5f);
            var pose=g.pose();
            pose.pushPose();
            pose.translate(x,y,0);
            pose.scale(scale,scaleY,1);
            sprite(g,theme.frame(),0,0,WIDTH,HEIGHT);
            int end=Math.round(GAUGE*hp);
            int tail=Math.round(GAUGE*trail);
            if(tail>end) g.fill(34+end,17,34+tail,27,theme.trail());
            if(end>0) g.blit(theme.fill(),34,17,0,0,end,10,GAUGE,10);
            g.blit(theme.ends(),-slide,0,0,0,40,40,80,40);
            g.blit(theme.ends(),220+slide,0,40,0,40,40,80,40);
            sprite(g,theme.center(),116,27-slide/2,28,13);
            if(warning || hp<=DATA.lowHealth() && DATA.pulseTicks()>0){
                float pulse=warning?MarkingClient.pulse((float)(now-entered)):
                        .5f+.5f*Mth.cos((float)((now-entered)%DATA.pulseTicks())*Mth.TWO_PI/DATA.pulseTicks());
                g.setColor(1,1,1,Mth.clamp(DATA.glowAlpha()*(.25f+.75f*pulse),0,1));
                sprite(g,theme.glow(),0,0,WIDTH,HEIGHT);
                g.setColor(1,1,1,1);
            }
            pose.popPose();
            // Keep labels at native GUI resolution on narrow windows.
            var font=Minecraft.getInstance().font;
            int cx=width/2, row=y+Math.round(22*scaleY);
            int span=Math.round(174*scale);
            var name=font.substrByWidth(mob.getDisplayName(),span);
            int nameY=row-Math.max(12,Math.round(18*scaleY));
            int nameHalf=font.width(name)/2+3;
            if(nameHalf>58*scale || scale<.86f)
                g.fill(cx-nameHalf,nameY-1,cx+nameHalf,nameY+9,0xbb100d1d);
            g.drawCenteredString(font,name.getString(),cx,nameY,warning?theme.warning():theme.name());
            if(scanned){
                var value=Component.translatable("hud.solarion.value",Mth.ceil(mob.getHealth()),Mth.ceil(mob.getMaxHealth()));
                int half=font.width(value)/2+3;
                g.fill(cx-half,row-5,cx+half,row+5,0x880b0715);
                g.drawCenteredString(font,value,cx,row-4,theme.number());
            }
        }
        private static void sprite(GuiGraphics g,ResourceLocation texture,int x,int y,int w,int h){
            g.blit(texture,x,y,0,0,w,h,w,h);
        }
    }
}
