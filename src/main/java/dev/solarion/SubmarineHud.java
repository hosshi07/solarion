package dev.solarion;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class SubmarineHud {
    private static final int INK=0xff061721, RIM=0xff956331, BRASS=0xffffcd77,
            LAMP=0xff66f6db, PAPER=0xffe2f5ef, DIM=0xff88bdbc;
    private static final int WIDTH=390, HEIGHT=52;
    private static final String[] POINTS={"north","east","south","west"};

    static boolean aboard() {
        var player=Minecraft.getInstance().player;
        return player!=null && player.getVehicle() instanceof Submarine;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hand(RenderHandEvent e) {
        if (aboard()) e.setCanceled(true);
    }

    @SubscribeEvent public static void hide(RenderGuiOverlayEvent.Pre e) {
        if (!aboard()) return;
        var id=e.getOverlay().id();
        if (id.getNamespace().equals("minecraft")) {
            var layer=e.getOverlay();
            if (layer==VanillaGuiOverlay.HOTBAR.type() || layer==VanillaGuiOverlay.ITEM_NAME.type()
                    || layer==VanillaGuiOverlay.EXPERIENCE_BAR.type() || layer==VanillaGuiOverlay.FOOD_LEVEL.type()
                    || layer==VanillaGuiOverlay.AIR_LEVEL.type() || layer==VanillaGuiOverlay.JUMP_BAR.type()
                    || layer==VanillaGuiOverlay.CROSSHAIR.type()) e.setCanceled(true);
        } else if (id.getNamespace().equals(Solarion.ID)) {
            switch (id.getPath()) {
                case "mana", "vitality", "spirit_bar", "butterfly_wand" -> e.setCanceled(true);
            }
        }
    }

    private static String label(String name,Object... args) {
        return Component.translatable("submarine.solarion."+name,args).getString();
    }

    static void draw(ForgeGui gui,GuiGraphics g,float partial,int width,int height) {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if (mc.options.hideGui || mc.screen!=null || p==null || !(p.getVehicle() instanceof Submarine ship)) return;
        gui.setupOverlayRenderState(true,false);
        if (mc.options.getCameraType().isFirstPerson()) {
            g.drawManaged(()->window(g,width,height));
            for (int dx:new int[]{-8,4}) g.fill(width/2+dx,height/2,width/2+dx+4,height/2+1,0xb0a2fff3);
            g.fill(width/2,height/2-1,width/2+1,height/2+2,0xb0a2fff3);
        }
        var f=mc.font;
        if (!mc.options.renderDebug) compass(g,f,width/2,ship.getViewYRot(partial)+180);
        float scale=Math.min(1,(width-14f)/WIDTH);
        if (!mc.options.renderDebug) modules(g,f,ship,ship.getFirstPassenger()==p,width);
        g.pose().pushPose();
        g.pose().translate((width-WIDTH*scale)/2,height-HEIGHT*scale-3,0);
        g.pose().scale(scale,scale,1);
        panel(g,0,0,WIDTH,HEIGHT);
        g.fill(127,5,128,HEIGHT-5,RIM);
        g.fill(128,5,129,HEIGHT-5,INK);
        boolean pilot=ship.getFirstPassenger()==p;
        g.drawString(f,label("vessel"),10,7,BRASS,false);
        String role=label(pilot?"pilot":"passenger");
        g.drawString(f,role,120-f.width(role),7,LAMP,false);
        int depth=Math.max(0,Mth.floor(p.level().getSeaLevel()-ship.getY()-ship.getBbHeight()/2));
        g.drawString(f,label("depth",depth),10,20,PAPER,false);
        // Waterline ticks move past a fixed index as the vessel dives.
        for (int i=-6;i<=6;i++) {
            int x=98+i*3;
            int size=(depth+i)%5==0?6:3;
            g.fill(x,27-size,x+1,27,i==0?BRASS:DIM);
        }
        g.fill(97,19,100,21,BRASS);
        meter(g,f,10,label("air"),p.getAirSupply()/(float)Math.max(1,p.getMaxAirSupply()),LAMP);
        meter(g,f,68,label("health"),p.getHealth()/Math.max(1,p.getMaxHealth()),0xffff8e70);
        var o=mc.options;
        if (pilot) {
            row(g,f,8,new Key("drive",o.keyUp,o.keyDown),new Key("turn",o.keyLeft,o.keyRight),
                    new Key("rise",o.keyJump),new Key("dive",MagicClient.DIVE));
        } else if (ship.getFirstPassenger()!=null) {
            var name=f.plainSubstrByWidth(label("driver",ship.getFirstPassenger().getName()),242);
            g.drawCenteredString(f,name,258,11,DIM);
        }
        g.fill(136,25,381,26,0xff28515b);
        row(g,f,30,new Key("cargo",MagicClient.HOLD),new Key("bench",MagicClient.BENCH),new Key("exit",o.keyShift));
        g.pose().popPose();
    }

    private static void modules(GuiGraphics g,Font f,Submarine ship,boolean pilot,int width) {
        var lamp=ship.module(SubModules.Kind.LIGHT);
        var drive=ship.module(SubModules.Kind.BOOST);
        if (lamp==null && drive==null) return;
        String a=lamp==null?"":label(ship.lit()?"lamp_on":"lamp_off");
        String b=drive==null?"":ship.boosting()?label("boost_active"):ship.cooldown()>0
                ?label("boost_wait",(ship.cooldown()+19)/20):label("boost_ready",drive.mana());
        if (pilot && lamp!=null) a=MagicClient.LIGHT.getTranslatedKeyMessage().getString()+"  "+a;
        if (pilot && drive!=null) b=MagicClient.BOOST.getTranslatedKeyMessage().getString()+"  "+b;
        int w=f.width(a)+f.width(b)+(lamp!=null && drive!=null?32:18);
        float scale=Math.min(1,(width-166f)/w);
        g.pose().pushPose();
        g.pose().translate((width-w*scale)/2,25,0);
        g.pose().scale(scale,scale,1);
        panel(g,0,0,w,20);
        if (lamp!=null) g.drawString(f,a,9,6,ship.lit()?BRASS:DIM,false);
        if (drive!=null) g.drawString(f,b,w-9-f.width(b),6,ship.boosting()?BRASS:ship.cooldown()>0?DIM:LAMP,false);
        g.pose().popPose();
    }

    // Rounded pressure frame, recessed glass seal and faint reflections at the edges.
    private static void window(GuiGraphics g,int w,int h) {
        int radius=Math.min(w,h)/4;
        int lip=Mth.clamp(h/24,9,16);
        int base=h-HEIGHT/2;
        g.fill(0,base,w,h,INK);
        g.fill(0,0,w,4,INK);
        g.fill(0,4,w,6,RIM);
        g.fill(0,6,w,7,BRASS);
        g.fillGradient(0,7,w,30,0x682bc9cc,0x002bc9cc);
        g.fillGradient(0,base-35,w,base,0x00021620,0xcb021620);
        int last=0;
        for (int i=0;i<=radius;i++) {
            int inset=radius-Mth.floor(Math.sqrt(radius*radius-(radius-i)*(radius-i)));
            int edge=lip+inset;
            int bevel=Math.max(1,last-edge);
            if (i==radius) {
                rim(g,w,edge,bevel,7+i,base-i);
            } else {
                rim(g,w,edge,bevel,7+i,8+i);
                rim(g,w,edge,bevel,base-i-1,base-i);
            }
            last=edge;
        }
        for (int y:new int[]{17,base/2,base-16}) {
            int x=y==base/2?lip/2-1:lip+3;
            sides(g,w,x-2,x+2,y-2,y+2,INK);
            sides(g,w,x-1,x+2,y-1,y+1,RIM);
            sides(g,w,x-1,x+1,y-1,y,BRASS);
        }
        for (int i=0;i<radius/2;i++) {
            int x=lip+radius/2-i;
            sides(g,w,x,x+4,22+i,23+i,0x3262f6f0);
            sides(g,w,x+7,x+8,22+i,23+i,0x4262f6f0);
        }
    }

    private static void rim(GuiGraphics g,int width,int edge,int bevel,int y,int bottom) {
        sides(g,width,0,edge,y,bottom,INK);
        sides(g,width,2,edge-4,y,bottom,0xff21434b);
        sides(g,width,edge-5,edge-3,y,bottom,RIM);
        sides(g,width,edge-3,edge-2,y,bottom,BRASS);
        sides(g,width,edge,edge+bevel,y,bottom,0xad65ded9);
        sides(g,width,edge+bevel,edge+bevel+3,y,bottom,0x403bdedd);
    }

    private static void sides(GuiGraphics g,int width,int x,int end,int y,int bottom,int color) {
        g.fill(x,y,end,bottom,color);
        g.fill(width-end,y,width-x,bottom,color);
    }

    private static void panel(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x+3,y,x+w-3,y+h,INK);
        g.fill(x,y+3,x+w,y+h-3,INK);
        g.fill(x+3,y+1,x+w-3,y+h-1,RIM);
        g.fill(x+1,y+3,x+w-1,y+h-3,RIM);
        g.fill(x+4,y+1,x+w-4,y+2,BRASS);
        g.fillGradient(x+3,y+3,x+w-3,y+h-3,0xff153d46,INK);
        for (int u:new int[]{x+4,x+w-6}) for (int v:new int[]{y+4,y+h-6}) {
            g.fill(u,v,u+2,v+2,RIM);
            g.fill(u,v,u+1,v+1,BRASS);
        }
    }

    private static void compass(GuiGraphics g,Font f,int cx,float course) {
        panel(g,cx-68,2,136,23);
        int angle=Math.floorMod(Math.round(course),360);
        for (int i=-30;i<=30;i++) {
            int x=cx+i*2;
            if ((angle+i)%5!=0) continue;
            g.fill(x,7,x+1,(angle+i)%15==0?13:10,DIM);
        }
        g.fill(cx-1,6,cx+2,13,BRASS);
        g.drawCenteredString(f,label(POINTS[((angle+45)/90)%4])+"  "+angle+"°",cx,13,LAMP);
    }

    private static void meter(GuiGraphics g,Font f,int x,String name,float fraction,int color) {
        g.drawString(f,name,x,34,DIM,false);
        for (int i=0;i<8;i++) {
            int u=x+21+i*4;
            g.fill(u,35,u+3,42,i<Math.round(8*fraction)?color:0xff24464e);
        }
    }

    private record Key(String action,String key,boolean down) {
        Key(String action,KeyMapping binding) {
            this(label(action),binding.getTranslatedKeyMessage().getString(),binding.isDown());
        }
        Key(String action,KeyMapping a,KeyMapping b) {
            this(label(action),a.getTranslatedKeyMessage().getString()+"/"+b.getTranslatedKeyMessage().getString(),
                    a.isDown() || b.isDown());
        }
        int width(Font font) { return font.width(key)+font.width(action)+12; }
    }

    private static void row(GuiGraphics g,Font f,int y,Key... keys) {
        int total=0;
        for (var key:keys) total+=key.width(f);
        float scale=Math.min(1,246f/(total+4*(keys.length-1)));
        float gap=(246/scale-total)/(keys.length-1);
        g.pose().pushPose();
        g.pose().translate(136,y+7*(1-scale),0);
        g.pose().scale(scale,scale,1);
        float offset=0;
        for (var key:keys) {
            int x=Math.round(offset),w=f.width(key.key)+8;
            g.fill(x,0,x+w,14,key.down?LAMP:0xff497980);
            g.fill(x+1,1,x+w-1,13,key.down?LAMP:INK);
            g.drawString(f,key.key,x+4,3,key.down?INK:LAMP,false);
            g.drawString(f,key.action,x+w+4,3,PAPER,false);
            offset+=key.width(f)+gap;
        }
        g.pose().popPose();
    }
}
