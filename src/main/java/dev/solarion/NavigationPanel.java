package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import java.util.EnumMap;
import java.util.function.Consumer;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;
import static dev.solarion.Atlas.*;
import static dev.solarion.PlayerSync.Route;

final class NavigationPanel {
    private final int x,y,w,h,side,mapX,mapY;
    private final EnumMap<Route,GuideButton> buttons=new EnumMap<>(Route.class);

    NavigationPanel(int x,int y,int width,int height,Consumer<GuideButton> add) {
        this.x=x;
        this.y=y;
        h=height;
        side=Math.min(height-56,width*43/100);
        w=width-side-20;
        mapX=x+width-side-6;
        mapY=y+6;
        for (var route:new Route[]{Route.TOWN,Route.MEADOW,Route.CAVE,Route.VAULT,Route.TEMPLE,Route.VOLCANO,Route.DEEP_SEA,Route.CHART_PETAL,Route.CHART_FOREST,Route.CHART_RUIN,Route.CHART_CEMETERY,Route.CHART_SHRINE,Route.CHART_ASTRAL,Route.CHART_LIBRARY}) {
            int icon=switch(route) { case TOWN->GuideButton.FLAG; case MEADOW->8; case CAVE->GuideButton.CAVE; case TEMPLE->GuideButton.CRYSTAL; case VOLCANO->GuideButton.CAVE; default->GuideButton.VAULT; };
            var button=new GuideButton(text("start"),icon,x,y,w,26,b->PlayerSync.route(route));
            button.navigation=true;
            button.visible=false;
            button.active=false;
            buttons.put(route,button);
            add.accept(button);
        }
    }

    private int tab;
    private int offset;
    private record Entry(net.minecraft.core.BlockPos pos,boolean death,double distance) {}
    private final java.util.List<Entry> entries=new java.util.ArrayList<>();
    private int rows(){return Math.max(1,(h-44)/27);}
    void scroll(int step) {
        if(tab==2) offset=net.minecraft.util.Mth.clamp(offset+step,0,Math.max(0,entries.size()-rows()));
    }
    private Entry entry(net.minecraft.core.BlockPos pos,boolean death) {
        var p=Minecraft.getInstance().player;
        return new Entry(pos,death,Math.hypot(p.getX()-pos.getX()-.5,p.getZ()-pos.getZ()-.5));
    }
    private void markers(GuiGraphics g,int mx,int my) {
        entries.clear();
        var pins=data.getCompound("pins");
        for(String key:pins.getAllKeys()) entries.add(entry(net.minecraft.core.BlockPos.of(pins.getLong(key)),false));
        entries.sort(java.util.Comparator.comparingDouble(Entry::distance));
        if(data.contains("death")) entries.add(0,entry(point("death"),true));
        scroll(0);
        if(entries.isEmpty()) g.drawWordWrap(Minecraft.getInstance().font,text("no_markers"),x+4,y+34,w-8,color("neighbor"));
        int count=Math.min(rows(),entries.size()-offset);
        for(int i=0;i<count;i++) {
            var item=entries.get(offset+i);
            int top=y+26+i*27;
            boolean hover=mx>=x && mx<x+w && my>=top && my<top+25;
            boolean active=item.pos.equals(destination()) && (item.death?"DEATH":"PIN").equals(data.getString("route"));
            int tint=item.death?0xffff5266:Atlas.tint(item.pos);
            frame(g,x,top,w,25,active?tint:color(hover?"gold":"rim"),color(hover||active?"chosen":"button"),color("ink"));
            if(item.death) {
                for(int d=-3;d<=3;d++)for(int sign:new int[]{-1,1})g.fill(x+10+d,top+12+sign*d,x+12+d,top+14+sign*d,tint);
            } else {
                diamond(g,x+11,top+10,tint);
                g.fill(x+10,top+10,x+12,top+18,tint);
            }
            String name=style(item.pos).getString("name");
            var title=item.death?text("death_short"):name.isEmpty()?text("pin_short"):net.minecraft.network.chat.Component.literal(name);
            fit(g,title,x+21,top+3,w-26,tint);
            var font=Minecraft.getInstance().font;
            if(hover && font.width(title)>w-26) g.renderTooltip(font,title,mx,my);
            var dist=text("distance",Math.round(item.distance));
            int dw=Minecraft.getInstance().font.width(dist);
            fit(g,text("coords",item.pos.getX(),item.pos.getZ()),x+21,top+14,w-dw-30,color("neighbor"));
            g.drawString(Minecraft.getInstance().font,dist,x+w-dw-5,top+14,color("paper"));
        }
        if(entries.size()>count) {
            int bottom=y+26+count*27;
            g.fill(x,bottom,x+w,bottom+14,color("ink"));
            fit(g,text("marker_count",offset+1,offset+count,entries.size()),x+4,bottom+3,w-8,color("neighbor"));
        }
    }

    private boolean contains(double mx,double my) {
        return mx>=mapX-5 && mx<mapX+side+5 && my>=mapY-5 && my<mapY+side+43;
    }

    boolean openMap(double mx,double my) {
        if(mx>=x && mx<x+w && my>=y && my<y+21) {
            tab=Math.min(2,(int)(mx-x)*3/w);
            buttons.values().forEach(b->{b.visible=false;b.active=false;});
            return true;
        }
        if(tab==2 && mx>=x && mx<x+w && my>=y+26) {
            int index=(int)(my-y-26)/27;
            if(index<rows() && index+offset<entries.size()) {
                var item=entries.get(index+offset);
                var action=item.death?PlayerSync.MapAction.GUIDE_DEATH:PlayerSync.MapAction.GUIDE_PIN;
                PlayerSync.editMap(new PlayerSync.MapEdit(action,Minecraft.getInstance().level.dimension().location(),item.pos.asLong()));
            }
            return true;
        }
        if (!contains(mx,my)) return false;
        Minecraft.getInstance().setScreen(new AtlasScreen());
        return true;
    }

    private void row(Route route,String key,int top) {
        var button=buttons.get(route);
        button.setY(top);
        button.visible=true;
        button.active=true;
        button.selected=route.name().equals(data.getString("route"));
        button.setMessage(text(key));
        boolean failed=route==Route.DEEP_SEA?data.getBoolean("seaFailed"):route==Route.MEADOW?data.getBoolean("meadowFailed"):route==Route.TEMPLE?data.getBoolean("templeFailed"):route==Route.CAVE && data.getBoolean("failed");
        button.hint(text(failed?"retry":button.selected?"stop":"start"));
    }

    void render(GuiGraphics g,boolean visible,int mx,int my) {
        buttons.values().forEach(b->{ b.visible=false; b.active=false; });
        if (!visible) return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        for(int i=0;i<3;i++) {
            int left=x+i*w/3,span=x+(i+1)*w/3-left;
            boolean on=tab==i;
            frame(g,left,y,span-1,21,color(on?"gold":"rim"),color(on?"chosen":"button"),color("ink"));
            var label=text(i==0?"goals":i==1?"charts":"markers_short");
            fit(g,label,left+Math.max(3,(span-mc.font.width(label))/2),y+6,span-6,color(on?"gold":"paper"));
        }
        if(tab==2) markers(g,mx,my);
        else if(tab==1){
            int next=y+25;
            var known=data.getCompound("charts");
            int gap=Math.min(32,(h-25)/Math.max(1,known.size()));
            for(var chart:TownChart.Chart.ALL)if(known.getBoolean(chart.key())){
                buttons.get(chart.route()).setHeight(Math.min(26,gap-1));
                row(chart.route(),chart.key(),next);
                next+=gap;
            }
            if(known.isEmpty())g.drawWordWrap(mc.font,text("charts_empty"),x+4,y+34,w-8,color("neighbor"));
        }
        else {
            int next=y+25;
            int gap=Math.min(40,(h-25)/(4+(home()?1:0)+(data.getBoolean("templeGoal")?1:0)+(data.contains("volcano")?1:0)));
            for(var button:buttons.values())button.setHeight(Math.min(26,gap-1));
            if(data.contains("town")){row(Route.TOWN,"town",next);next+=gap;}
            row(Route.MEADOW,"meadow",next);
            next+=gap;
            if(data.getBoolean("goal")) {
                row(Route.CAVE,data.getBoolean("arrived")?"explore_short":"cave",next);
                next+=gap;
            }
            if(data.getBoolean("templeGoal")){
                row(Route.TEMPLE,"temple",next);
                next+=gap;
            }
            if(data.contains("volcano")){
                row(Route.VOLCANO,"volcano",next);
                next+=gap;
            }
            if(home()){
                row(Route.DEEP_SEA,"deep_sea",next);
                next+=gap;
            }
            if(data.contains("vault")) {
                row(Route.VAULT,"vault",next);
                next+=gap;
            }
            if(next+13<=y+h) fit(g,text("toggle"),x+2,next+1,w-4,color("neighbor"));
        }
        frame(g,mapX-5,mapY-5,side+10,side+48,color(contains(mx,my)?"mana":"gold"),color("panel"),color("ink"));
        new View(mapX,mapY,side,side,p.getX(),p.getZ(),side/(2.0*AtlasRules.DATA.radius())).draw(g,false);
        g.drawCenteredString(mc.font,text("north"),mapX+side/2,mapY+2,color("gold"));
        var info=distance();
        fit(g,info,mapX+Math.max(1,(side-mc.font.width(info))/2),mapY+side+6,side,color("current"));
        var open=text("full");
        fit(g,open,mapX+Math.max(1,(side-mc.font.width(open))/2),mapY+side+23,side,color("mana"));
    }
}
