package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.math.BigDecimal;
import java.util.List;

import static dev.solarion.CraftPanel.stack;
import static dev.solarion.GuideButton.fit;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;

final class BenchGuide {
    private static final List<String> FUELS = BenchRules.DATA.fuels().keySet().stream().sorted().toList();

    private static Component time(BenchRules.Recipe r) {
        return text("bench_time",BigDecimal.valueOf(r.ticks()).divide(BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString());
    }

    static void preview(GuiGraphics g,BenchRules.Recipe r,int w) {
        fit(g,text("bench_summary",text("bench_"+r.type()),r.energy(),time(r)),6,16,w-12,color("mana"));
        diagram(g,r,6,28,w-12,-1,-1,null);
    }

    static void detail(GuiGraphics g,BenchRules.Recipe r,int x,int y,int w,int h,int mx,int my,CraftPanel panel) {
        int width=Math.min(Math.min(w-88,h*194/94),240);
        int top=y+(h-width*94/194)/2;
        int left=x+width+7, space=w-width-10, ty=y+h/2-38;
        g.renderItem(stack("solarion:magic_workbench"),left,ty);
        fit(g,text("bench"),left+19,ty+4,space-19,color("current"));
        fit(g,text("bench_"+r.type()),left,ty+21,space,color("mana"));
        g.fill(left,ty+34,left+space,ty+35,color("rim"));
        fit(g,text("bench_energy",r.energy()),left,ty+40,space,color("paper"));
        fit(g,time(r),left,ty+54,space,color("paper"));
        fit(g,text(r.option()==null?"bench_none":"bench_extra"),left,ty+68,space,color("neighbor"));
        diagram(g,r,x,top,width,mx,my,panel);
    }

    private static void diagram(GuiGraphics g,BenchRules.Recipe r,int x,int y,int width,int mx,int my,CraftPanel panel) {
        var mc=Minecraft.getInstance();
        String fuel=FUELS.get((int)(mc.level.getGameTime()/50%FUELS.size()));
        String[] ids={fuel,r.input(),r.option(),r.output()};
        float scale=width/194f;
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale*.5f,scale*.5f,1);
        g.blit(BenchScreen.PANEL,0,0,0,0,388,177,388,380);
        g.blit(BenchScreen.PANEL,0,177,0,369,388,11,388,380);
        g.blit(BenchScreen.LIGHT,187,52,187,52,89,33,388,380);
        if(r.option()!=null) g.blit(BenchScreen.LIGHT,228,80,228,80,13,36,388,380);
        g.pose().scale(2,2,1);
        var tooltip=new java.util.ArrayList<Component>();
        for(int i=0;i<ids.length;i++) if(ids[i]!=null) {
            var s=i==3 ? stack(ids[i]).copyWithCount(r.outputCount()) : stack(ids[i]);
            g.renderItem(s,BenchMenu.X[i],BenchMenu.Y[i]);
            if(i==3 && r.outputCount()>1) g.renderItemDecorations(mc.font,s,BenchMenu.X[i],BenchMenu.Y[i]);
        }
        g.pose().popPose();
        if(panel==null) return;
        for(int i=0;i<ids.length;i++) {
            if(ids[i]==null) continue;
            int sx=BenchMenu.X[i], sy=BenchMenu.Y[i];
            var item=i==3 ? stack(ids[i]).copyWithCount(r.outputCount()) : stack(ids[i]);
            int left=Math.round(x+sx*scale), top=Math.round(y+sy*scale), size=Math.round(16*scale);
            boolean linked=i!=3 && panel.link(g,item,left,top,size);
            if(mx<left || my<top || mx>=left+size || my>=top+size) continue;
            tooltip.add(Component.translatable("bench.solarion."+BenchScreen.LABELS[i]));
            if(i==0) {
                for(String id:FUELS) tooltip.add(text("bench_fuel",stack(id).getHoverName(),BenchRules.DATA.fuels().get(id)));
            } else if(i==3 && r.outputCount()>1) {
                tooltip.add(item.getHoverName().copy().append(" ×"+r.outputCount()));
            } else tooltip.add(item.getHoverName());
            if(linked) tooltip.add(text("open_recipe").copy().withStyle(net.minecraft.ChatFormatting.AQUA));
        }
        if(!tooltip.isEmpty()) g.renderComponentTooltip(mc.font,tooltip,mx,my);
    }
}

