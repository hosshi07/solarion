package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.resources.ResourceLocation;

final class FlowerScreen extends AbstractContainerScreen<FlowerMenu> {
    private static final ResourceLocation CASE=Meadow.id("textures/gui/flower_case.png");

    FlowerScreen(FlowerMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);
        imageHeight=149;
    }

    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        g.blit(CASE,leftPos,topPos,0,0,imageWidth,imageHeight,imageWidth,imageHeight);
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
        g.drawCenteredString(font,title,imageWidth/2,10,0xffffe7a4);
        g.drawString(font,playerInventoryTitle,10,54,0xff4e241b,false);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g);
        super.render(g,mx,my,partial);
        renderTooltip(g,mx,my);
    }
}
