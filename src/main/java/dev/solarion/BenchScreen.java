package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static dev.solarion.GuideButton.frame;

final class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    private static final int GOLD=0xffdca65f, BASE=0xff17142d, EDGE=0xff50446e;
    private static final String[] LABELS={"fuel","material","option_slot","output"};
    BenchScreen(BenchMenu menu,Inventory inv,Component title){
        super(menu,inv,title);
        imageWidth=194;
        imageHeight=190;
    }
    private Component label(String key){return Component.translatable("bench.solarion."+key);}
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int x=leftPos,y=topPos;
        frame(g,x,y,imageWidth,imageHeight,GOLD,0xff33234c,BASE);
        frame(g,x+4,y+4,186,182,EDGE,BASE,0xff281c3a);
        g.fill(x+16,y+16,x+178,y+17,EDGE);
        for(int i=0;i<4;i++){
            int cx=x+BenchMenu.X[i];
            frame(g,cx-3,y+32,22,22,i==3?GOLD:EDGE,0xff0d0b19,0xff241b3c);
        }
        for(int row=0;row<4;row++)for(int col=0;col<9;col++)
            frame(g,x+16+18*col,y+101+18*row+(row==3?4:0),18,18,EDGE,0xff100d20,BASE);
        bar(g,x+13,y+59,72,0,0xff39cbe4);
        bar(g,x+102,y+59,78,2,0xffbd87ff);
        g.fill(x+125,y+42,x+149,y+44,GOLD);
        for(int i=0;i<5;i++) g.fill(x+145+i,y+38+i,x+146+i,y+48-i,GOLD);
    }

    private void bar(GuiGraphics g,int x,int y,int w,int i,int tint){
        frame(g,x,y,w,6,EDGE,BASE,BASE);
        int len=(w-4)*menu.data.get(i)/Math.max(1,menu.data.get(i+1));
        g.fill(x+2,y+2,x+2+len,y+4,tint);
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        g.drawCenteredString(font,title,97,7,0xffffd997);
        for(int i=0;i<4;i++) g.drawCenteredString(font,label(LABELS[i]),BenchMenu.X[i]+8,21,0xffeee0ce);
        g.drawCenteredString(font,Component.translatable("bench.solarion.amount",menu.data.get(0),menu.data.get(1)),49,69,0xff96efff);
        var status=MagicBench.Status.values()[menu.data.get(4)];
        g.drawCenteredString(font,label(status.name().toLowerCase(java.util.Locale.ROOT)),141,69,
                status==MagicBench.Status.RUNNING?0xffb8ffc5:0xffffb89c);
        g.drawString(font,playerInventoryTitle,16,88,0xffccb7ef,false);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);
        super.render(g,mx,my,partial);
        renderTooltip(g,mx,my);
    }
}
