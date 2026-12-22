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
        for (var route:new Route[]{Route.MEADOW,Route.CAVE,Route.VAULT}) {
            int icon=switch(route) { case MEADOW->8; case CAVE->GuideButton.CAVE; default->GuideButton.VAULT; };
            var button=new GuideButton(text("start"),icon,x,y,w,26,b->PlayerSync.route(route));
            button.navigation=true;
            button.visible=false;
            button.active=false;
            buttons.put(route,button);
            add.accept(button);
        }
    }

    private boolean contains(double mx,double my) {
        return mx>=mapX-5 && mx<mapX+side+5 && my>=mapY-5 && my<mapY+side+43;
    }

    boolean openMap(double mx,double my) {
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
        boolean failed=route==Route.MEADOW?data.getBoolean("meadowFailed"):route==Route.CAVE && data.getBoolean("failed");
        button.hint(text(failed?"retry":button.selected?"stop":"start"));
    }

    void render(GuiGraphics g,boolean visible,int mx,int my) {
        buttons.values().forEach(b->{ b.visible=false; b.active=false; });
        if (!visible) return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        int gap=Math.min(40,(h-62)/3);
        fit(g,text("main"),x+2,y+3,w,color("gold"));
        int next=y+17;
        row(Route.MEADOW,"meadow",next);
        next+=gap;
        if (data.getBoolean("goal")) {
            row(Route.CAVE,data.getBoolean("arrived")?"explore_short":"cave",next);
            next+=gap;
        }
        if (data.contains("vault")) {
            fit(g,text("sub"),x+2,next+1,w,color("gold"));
            row(Route.VAULT,"vault",next+15);
            next+=15+gap;
        }
        if (next+12<=y+h) fit(g,text("toggle"),x+2,next+4,w-4,color("neighbor"));
        frame(g,mapX-5,mapY-5,side+10,side+48,color(contains(mx,my)?"mana":"gold"),color("panel"),color("ink"));
        new View(mapX,mapY,side,side,p.getX(),p.getZ(),side/(2.0*AtlasRules.DATA.radius())).draw(g,false);
        g.drawCenteredString(mc.font,text("north"),mapX+side/2,mapY+2,color("gold"));
        var info=distance();
        fit(g,info,mapX+Math.max(1,(side-mc.font.width(info))/2),mapY+side+6,side,color("current"));
        var open=text("full");
        fit(g,open,mapX+Math.max(1,(side-mc.font.width(open))/2),mapY+side+23,side,color("mana"));
    }
}
