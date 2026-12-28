package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class PinnedRecipes {
    private static final Set<String> pins=new TreeSet<>();
    private static int offset;
    static void clear() { pins.clear(); offset=0; }
    static void update(CompoundTag changes) {
        for(String id:changes.getAllKeys()) {
            if(changes.getCompound(id).getBoolean("pin")) pins.add(id);
            else pins.remove(id);
        }
    }

    private record Entry(net.minecraft.world.item.ItemStack result,CraftingRecipe craft,BenchRules.Recipe process) {}
    private record Strip(int x,int y,int rows,List<Entry> recipes) {
        int index(double mx,double my) {
            if(mx<x || mx>=x+22 || my<y || my>=y+rows*23) return -1;
            return offset+(int)(my-y)/23;
        }
    }
    private static Strip strip(ScreenEvent event) {
        var mc=Minecraft.getInstance();
        if(event.getScreen() instanceof TradeScreen || pins.isEmpty() || mc.level==null || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return null;
        int left=screen.getGuiLeft();
        if(screen instanceof RecipeUpdateListener r && r.getRecipeBookComponent().isVisible())
            left=Math.min(left,screen.width/2-(screen.width<379?100:178));
        int y=Math.max(8,screen.getGuiTop()+(screen instanceof CreativeModeInventoryScreen?32:0));
        int rows=Math.max(1,(screen.height-y-10)/23);
        var recipes=new ArrayList<Entry>();
        for(var id:pins) {
            var entry=CraftJournal.BY_ID.get(id);
            if(entry!=null && entry.process()!=null){
                recipes.add(new Entry(CraftPanel.stack(entry.item()).copyWithCount(entry.process().outputCount()),null,entry.process()));
                continue;
            }
            var recipe=mc.level.getRecipeManager().byKey(ResourceLocation.tryParse(id)).orElse(null);
            if(recipe instanceof CraftingRecipe craft && craft.getResultItem(mc.level.registryAccess()).is(CraftPanel.stack(id).getItem()))
                recipes.add(new Entry(craft.getResultItem(mc.level.registryAccess()),craft,null));
        }
        if(recipes.isEmpty()) return null;
        offset=Mth.clamp(offset,0,Math.max(0,recipes.size()-rows));
        return new Strip(Math.max(2,left-26),y,Math.min(rows,recipes.size()),recipes);
    }

    @SubscribeEvent public static void wheel(ScreenEvent.MouseScrolled.Pre event) {
        var strip=strip(event);
        if(strip==null || strip.index(event.getMouseX(),event.getMouseY())<0 || strip.rows>=strip.recipes.size()) return;
        offset=Mth.clamp(offset-(int)Math.signum(event.getScrollDelta()),0,strip.recipes.size()-strip.rows);
        event.setCanceled(true);
    }
    @SubscribeEvent public static void draw(ScreenEvent.Render.Post event) {
        var strip=strip(event);
        if(strip==null) return;
        var mc=Minecraft.getInstance();
        var g=event.getGuiGraphics();
        int selected=strip.index(event.getMouseX(),event.getMouseY());
        g.pose().pushPose();
        g.pose().translate(0,0,420);
        int x=strip.x;
        for(int i=0;i<strip.rows;i++) {
            int y=strip.y+i*23;
            frame(g,x,y,22,22,color(i+offset==selected?"mana":"gold"),color("button"),color("ink"));
            var res=strip.recipes.get(i+offset).result();
            g.renderItem(res,x+3,y+3);
            if(res.getCount()>1) g.renderItemDecorations(mc.font,res,x+3,y+3);
        }
        if(offset>0) diamond(g,x+11,strip.y-3,color("gold"));
        if(offset+strip.rows<strip.recipes.size()) diamond(g,x+11,strip.y+strip.rows*23+2,color("gold"));
        if(selected>=0) {
            g.pose().translate(0,0,220);
            preview(g,strip,selected,event.getScreen().height);
        }
        g.pose().popPose();
    }

    private static void preview(GuiGraphics g,Strip strip,int selected,int height) {
        var mc=Minecraft.getInstance();
        var entry=strip.recipes.get(selected);
        var recipe=entry.craft();
        var result=entry.result();
        int panelHeight=entry.process()==null?86:110;
        int my=strip.y+(selected-offset)*23;
        int w=entry.process()!=null?168:Math.max(110,Math.min(160,mc.font.width(result.getHoverName())+14));
        boolean beside=strip.x>=w+6;
        float scale=beside?1:Mth.clamp((strip.x+21f)/w,.75f,1);
        int h=Mth.ceil(panelHeight*scale),bottom=strip.y+strip.rows*23+2;
        int panelY=beside?my-32:bottom+h+3<=height?bottom:my+28+h<=height?my+25:my-h-3;
        g.pose().translate(Math.max(2,strip.x-w-4),Mth.clamp(panelY,3,height-h-3),0);
        g.pose().scale(scale,scale,1);
        int x=0,y=0;
        frame(g,x,y,w,panelHeight,color("gold"),color("well"),color("ink"));
        fit(g,result.getHoverName(),x+6,y+5,w-12,color("current"));
        if(entry.process()!=null){
            BenchGuide.preview(g,entry.process(),w);
            return;
        }
        fit(g,GuideScreen.text(recipe instanceof ShapedRecipe?"shaped":"shapeless"),x+6,y+16,w-12,color("mana"));
        for(int i=0;i<9;i++) {
            int left=x+6+i%3*18,top=y+27+i/3*18;
            frame(g,left,top,18,18,color("rim"),color("ink"),color("well"));
            g.renderItem(CraftPanel.ingredient(recipe,i,mc.level.getGameTime()),left+1,top+1);
        }
        icon(g,15,x+63,y+46,16);
        g.renderItem(result,x+84,y+46);
        g.renderItemDecorations(mc.font,result,x+84,y+46);
    }
}
