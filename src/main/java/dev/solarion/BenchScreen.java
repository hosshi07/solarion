package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

final class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    static final ResourceLocation PANEL=Meadow.id("textures/gui/bench/panel.png");
    static final ResourceLocation LIGHT=Meadow.id("textures/gui/bench/light.png");
    private static final ResourceLocation ICONS=Meadow.id("textures/gui/bench/icons.png");
    static final String[] LABELS={"fuel","material","option_slot","output"};
    private static final int ARROW_X=187, ARROW_WIDTH=89, TANK_BOTTOM=141, TANK_HEIGHT=97;

    BenchScreen(BenchMenu menu,Inventory inv,Component title){
        super(menu,inv,title);
        imageWidth=194;
        imageHeight=190;
    }

    private MagicBench.Status status(){
        var values=MagicBench.Status.values();
        return values[Mth.clamp(menu.data.get(4),0,values.length-1)];
    }

    private void layer(GuiGraphics g,ResourceLocation image,int x,int y,int w,int h){
        if(w>0 && h>0) g.blit(image,x,y,x,y,w,h,imageWidth*2,imageHeight*2);
    }

    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        g.pose().scale(.5f,.5f,1);
        layer(g,PANEL,0,0,imageWidth*2,imageHeight*2);
        for(int i=0;i<4;i++){
            var slot=menu.getSlot(i);
            if(!slot.hasItem()) layer(g,ICONS,slot.x*2,slot.y*2,32,32);
        }

        int fuel=Mth.clamp(Mth.ceil(TANK_HEIGHT*menu.data.get(0)/(float)Math.max(1,menu.data.get(1))),0,TANK_HEIGHT);
        int surface=TANK_BOTTOM-fuel;
        layer(g,LIGHT,32,surface,12,fuel);
        if(fuel>0) g.fill(32,surface,44,surface+1,0xffe9ffff);

        var state=status();
        boolean running=state==MagicBench.Status.RUNNING;
        float time=(minecraft.level.getGameTime()%1200)+partial;
        if(menu.getSlot(2).hasItem()){
            layer(g,LIGHT,228,80,13,36);
            if(running) spark(g,234,112-(int)(time%24),0xffffd7ff);
        }

        int duration=menu.data.get(3);
        int progress=menu.data.get(2);
        int filled=duration>0?Mth.clamp(Math.round(ARROW_WIDTH*progress/(float)duration),0,ARROW_WIDTH):0;
        if(!running && duration==0 && menu.getSlot(3).hasItem() && !menu.getSlot(1).hasItem()) filled=ARROW_WIDTH;
        layer(g,LIGHT,ARROW_X,52,filled,33);
        if(running && filled>0) spark(g,ARROW_X+filled-1,68,0xfffff9d6);
        if(menu.getSlot(3).hasItem()) spark(g,316,32,0xffffe69c);

        int blocked=switch(state){
            case ENERGY -> 0;
            case OPTION -> 2;
            case UNKNOWN -> menu.getSlot(2).hasItem()?2:1;
            case FULL -> 3;
            default -> -1;
        };
        if(blocked>=0){
            var slot=menu.getSlot(blocked);
            int x=slot.x*2+36,y=slot.y*2-3;
            g.fill(x-5,y-5,x+6,y+6,0xff431730);
            int red=Mth.sin(time*.22f)>0?0xffffae82:0xffff637a;
            for(int i=-3;i<=3;i++){
                g.fill(x+i-1,y+i,x+i+2,y+i+1,red);
                g.fill(x+i-1,y-i,x+i+2,y-i+1,red);
            }
        }
        g.pose().popPose();
    }

    private static void spark(GuiGraphics g,int x,int y,int color){
        g.fill(x-4,y,x+5,y+1,color);
        g.fill(x,y-5,x+1,y+6,color);
        g.fill(x-1,y-1,x+2,y+2,0xffffffff);
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my){}

    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);
        super.render(g,mx,my,partial);
        renderTooltip(g,mx,my);
        if(!menu.getCarried().isEmpty()) return;
        Component hint=null;
        if(isHovering(13,19,12,55,mx,my))
            hint=Component.translatable("bench.solarion.amount",menu.data.get(0),menu.data.get(1));
        else if(isHovering(92,25,47,19,mx,my))
            hint=Component.translatable("bench.solarion."+status().name().toLowerCase(java.util.Locale.ROOT));
        else for(int i=0;i<4;i++){
            var slot=menu.getSlot(i);
            if(!slot.hasItem() && isHovering(slot.x,slot.y,16,16,mx,my))
                hint=Component.translatable("bench.solarion."+LABELS[i]);
        }
        if(hint!=null) g.renderTooltip(font,hint,mx,my);
    }
}
