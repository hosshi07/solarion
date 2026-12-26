package dev.solarion;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
    private static final int TIP=14, GAUGE=192;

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
        int span=Math.min(DATA.width(),free)-2*TIP;
        if(span<1) return previous;
        int row=mc.font.lineHeight+3+Math.max(TIP,DATA.height()+2);
        double now=mc.level.getGameTime()+(double)partial;
        var candidates=new ArrayList<Bar>();
        for(var bar:tracked.values()){
            var mob=bar.mob;
            boolean near=mob==marked || mob.distanceToSqr(mc.player)<=(double)DATA.range()*DATA.range();
            if(mob.isAlive() && near && mob.level()==mc.level && mc.level.getEntity(mob.getId())==mob
                    && CastleStage3.isElisabethBossBarVisible(mob))
                candidates.add(bar);
            else bar.shown=false;
        }
        candidates.sort(Comparator.comparingDouble((Bar bar)->DATA.prioritizeMark() && bar.mob==marked
                ? -1 : bar.mob.distanceToSqr(mc.player)).thenComparingInt(bar->bar.mob.getId()));
        int bottom=previous;
        for(int i=0;i<candidates.size();i++){
            var bar=candidates.get(i);
            int y=Math.max(DATA.top(),bottom);
            if(i>=DATA.maxBars() || y+row>height/3f){bar.shown=false;continue;}
            bar.render(g,width,y,span,now);
            bottom=y+row+1;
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

        void render(GuiGraphics g,int width,int y,int span,double now){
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
            var font=Minecraft.getInstance().font;
            int cx=width/2, left=cx-span/2, right=left+span;
            int h=DATA.height(), top=y+font.lineHeight+3+Math.max(0,(TIP-h)/2);
            int mid=top+h/2;
            var name=font.substrByWidth(mob.getDisplayName(),span);
            g.drawCenteredString(font,name.getString(),cx,y,theme.name());

            g.fill(left-1,top-1,right+1,top+h+1,theme.rim());
            g.fill(left,top,right,top+h,theme.track());
            int end=Math.round(span*hp), tail=Math.round(span*trail);
            if(tail>end) g.fill(left+end,top,left+tail,top+h,theme.trail());
            if(end>0){
                var pose=g.pose();
                pose.pushPose();
                pose.translate(left,top,0);
                pose.scale(span/(float)GAUGE,h/10f,1);
                g.blit(theme.fill(),0,0,0,0,Math.round(GAUGE*hp),10,GAUGE,10);
                pose.popPose();
                shimmer(g,left,top,h,span,end,now-entered,hp);
            }
            int slide=Math.round(TIP*.5f*(1-t)*(1-t));
            g.blit(theme.ends(),left-TIP+2-slide,mid-TIP/2,TIP,TIP,0,0,40,40,80,40);
            g.blit(theme.ends(),right-2+slide,mid-TIP/2,TIP,TIP,40,0,40,40,80,40);
            g.blit(theme.center(),cx-6,top+h-1,12,5,0,0,28,13,28,13);
        }

        private void shimmer(GuiGraphics g,int x,int y,int h,int span,int end,double age,float hp){
            if(theme.waveTicks()<=0 || DATA.glowAlpha()<=0) return;
            float phase=(float)(age%theme.waveTicks())/theme.waveTicks();
            float strength=.23f;
            if(hp<=DATA.lowHealth() && DATA.pulseTicks()>0)
                strength+=.25f*(1+Mth.cos((float)(age%DATA.pulseTicks())*Mth.TWO_PI/DATA.pulseTicks()));
            // Clip each crest to the live fill so the empty track never appears lit.
            for(int i=0;i<end;i+=4){
                float wave=.5f+.5f*Mth.cos((i*theme.waves()/(float)span-phase)*Mth.TWO_PI);
                int alpha=Math.round(255*DATA.glowAlpha()*strength*wave*wave);
                if(alpha>0) g.fill(x+i,y,x+Math.min(end,i+4),y+h,(alpha<<24)|(theme.shimmer()&0xffffff));
            }
        }
    }
}
