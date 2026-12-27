package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.solarion.ForgeGear.*;
import static dev.solarion.ForgeMenu.*;
import static dev.solarion.ForgingRules.DATA;

final class ForgeScreen extends AbstractContainerScreen<ForgeMenu> {
    private int index;
    private ItemStack last=ItemStack.EMPTY;
    private Component hint;

    ForgeScreen(ForgeMenu menu,Inventory inv,Component title){
        super(menu,inv,title);
        imageWidth=194; imageHeight=190;
    }
    private void centered(GuiGraphics g,Component c,int x,int y,int max){
        float scale=Math.min(1,max/(float)Math.max(1,font.width(c)));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawCenteredString(font,c,0,0,0xffffdda1);
        g.pose().popPose();
    }
    private static boolean over(int x,int y,int cx,int cy){return Math.abs(x-cx)<=10 && Math.abs(y-cy)<=10;}
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int x=mx-leftPos,y=my-topPos;
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        g.blit(Meadow.id("textures/gui/forge_upgrade/panel.png"),0,0,194,190,0,0,388,380,388,380);
        var s=menu.input.getItem(0);
        if(!ItemStack.matches(last,s)){last=s.copy();index=0;}
        var options=choices(s);
        boolean make=s.isEmpty(), pick=pending(s);
        int rank=rank(s), h=52*rank/DATA.costs().size();
        if(h>0)g.fillGradient(16,75-h,23,75,0xffffdf65,0xffe53310);
        centered(g,text(make?"craft":pick?"select":"title"),97,8,72);
        centered(g,make?text("insert"):text("rank",rank,DATA.costs().size()),54,21,52);
        centered(g,Component.literal("▲"),137,25,14);
        centered(g,Component.literal("▼"),137,55,14);
        g.renderItem(new ItemStack(SHARD.get()),76,60);
        g.renderItem(new ItemStack(INGOT.get()),99,60);
        centered(g,Component.literal(""+menu.inventory.countItem(SHARD.get())),84,77,20);
        centered(g,Component.literal(""+menu.inventory.countItem(INGOT.get())),107,77,20);
        hint=null;
        if(!options.isEmpty()){
            index=Math.floorMod(index,options.size());
            var key=options.get(index);
            boolean max=rank==DATA.costs().size();
            Component action;
            if(make){
                var out=new ItemStack(GEAR.get(key).get());
                g.renderItem(out,155,36);
                action=text("make",out.getHoverName(),DATA.recipes().get(key));
            }else if(pick){
                int icon=java.util.List.of("attack","defense","mana_cost","cooldown","range").indexOf(key);
                g.blit(Meadow.id("textures/gui/forge_upgrade/traits.png"),155,36,16,16,icon*24,0,24,24,120,24);
                action=label(key);
            }else{
                centered(g,Component.literal(max?"◆":"＋"),163,40,16);
                action=max?text("max"):text("upgrade",rank+1,DATA.costs().get(rank));
            }
            centered(g,action,100,87,170);
            if(over(x,y,163,44))hint=action;
            if(!make && !selected(s).isEmpty()){
                centered(g,text("reset",DATA.reset()),48,68,44);
                if(x>=26 && x<=70 && y>=63 && y<=78)hint=text("reset_hint",DATA.reset());
            }
        }
        if(over(x,y,84,68))hint=text("smelt",DATA.shardsPerIngot());
        if(over(x,y,107,68))hint=INGOT.get().getDescription();
        if(over(x,y,137,29)||over(x,y,137,59))hint=text("cycle");
        g.pose().popPose();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        int x=(int)mx-leftPos,y=(int)my-topPos;
        var s=menu.input.getItem(0);
        var opts=choices(s);
        if(button==0 && menu.getCarried().isEmpty() && !opts.isEmpty()){
            if(over(x,y,137,29)||over(x,y,137,59)){
                index=Math.floorMod(index+(y<44?-1:1),opts.size());
                return true;
            }
            int action=-1;
            if(over(x,y,84,68))action=SMELT;
            else if(over(x,y,163,44))action=s.isEmpty()?MAKE+index:pending(s)?CHOOSE+index:UPGRADE;
            else if(x>=26 && x<=70 && y>=63 && y<=78 && !selected(s).isEmpty())action=RESET;
            if(action>=0){
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
                return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        renderBackground(g);
        super.render(g,x,y,partial);
        renderTooltip(g,x,y);
        if(hint!=null)g.renderTooltip(font,hint,x,y);
    }
}
