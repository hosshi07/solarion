package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import static dev.solarion.Atlas.*;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

final class AtlasScreen extends Screen {
    private double cx,cz,scale=1;
    private GuideButton warp,goal,cave,temple,volcano;
    private boolean travelOpen,initialized;
    private java.util.List<CrystalMarkers.Icon> icons=java.util.List.of();
    private int first;
    private int top(){return 61+(cave.visible?29:0)+(temple.visible?29:0)+(volcano.visible?29:0);}
    private int capacity(){return Math.max(1,(height-59-top())/27);}
    private boolean inDrawer(double x,double y){
        return travelOpen && x>=width-14-drawer() && x<width-14 && y>=33 && y<height-45;
    }
    private int hovered(double x,double y){
        if(!inDrawer(x,y)||y<top()) return -1;
        int row=(int)(y-top())/27;
        return row<capacity() && first+row<stops.size()?first+row:-1;
    }
    private void drawStops(GuiGraphics g,int left,int mx,int my){
        first=Mth.clamp(first,0,Math.max(0,stops.size()-capacity()));
        int end=Math.min(stops.size(),first+capacity());
        for(int i=first;i<end;i++){
            int y=top()+(i-first)*27;
            var stop=stops.get(i);
            boolean hover=i==hovered(mx,my);
            frame(g,left+6,y,drawer()-12,25,color(hover?"gold":"rim"),color("panel"),color(hover?"chosenBase":"well"));
            icon(g,CRYSTAL,left+10,y+4,16);
            fit(g,net.minecraft.network.chat.Component.literal(stop.name()),left+29,y+3,drawer()-39,color("gold"));
            fit(g,text("xyz",stop.pos().getX(),stop.pos().getY(),stop.pos().getZ()),left+29,y+14,drawer()-39,color("neighbor"));
        }
        if(stops.size()>capacity()) fit(g,Gamepad.icons()?GamepadScreen.label("count",first+1,end,stops.size(),PadHints.icon(4),PadHints.icon(5)):text("marker_count",first+1,end,stops.size()),left+7,height-58,drawer()-14,color("neighbor"));
    }
    private int drawer() { return Math.min(150,width/3); }
    AtlasScreen() { super(text("title")); }
    @Override public boolean isPauseScreen() { return false; }
    private Atlas.View view() { return new Atlas.View(14,35,width-28-(travelOpen?drawer()+5:0),height-82,cx,cz,scale); }
    private void center(BlockPos pos) { cx=pos.getX()+.5; cz=pos.getZ()+.5; }
    @Override protected void init() {
        if(!initialized) {center(minecraft.player.blockPosition());initialized=true;}
        addRenderableWidget(new GuideButton(text("center"),5,14,height-38,68,22,b->center(minecraft.player.blockPosition())));
        goal=addRenderableWidget(new GuideButton(text("destination"),FLAG,86,height-38,70,22,b->{
            if (destination()!=null) center(destination());
        }));
        int fastWidth=Math.min(111,width-207);
        warp=addRenderableWidget(new GuideButton(text("fast"),CRYSTAL,width-14-fastWidth,height-38,fastWidth,22,b->travelOpen=!travelOpen));
        volcano=addRenderableWidget(new GuideButton(text("volcano"),CRYSTAL,width-8-drawer(),61,drawer()-12,24,b->volcanoTravel()));
        temple=addRenderableWidget(new GuideButton(text("templeWarp"),CRYSTAL,width-8-drawer(),61,drawer()-12,24,b->templeTravel()));
        cave=addRenderableWidget(new GuideButton(text("warp"),CAVE,width-8-drawer(),61,drawer()-12,24,b->travel()));
        addRenderableWidget(new GuideButton(GuideScreen.text("navigation"),COMPASS,160,height-38,
                Math.min(74,width-fastWidth-178),22,b->{
            onClose();
            PlayerSync.request(Guide.Action.NAVIGATION);
        }));
        addRenderableWidget(new GuideButton(text("mini_settings"),-1,width-135,10,69,20,
                b->minecraft.setScreen(new MapSettings(this))));
        addRenderableWidget(new GuideButton(text("out"),-1,width-62,10,22,20,b->zoom(-1,width/2,height/2)));
        addRenderableWidget(new GuideButton(text("in"),-1,width-36,10,22,20,b->zoom(1,width/2,height/2)));
    }
    private void volcanoTravel(){
        if(home() && data.contains("volcanoWarp")){ PlayerSync.route(PlayerSync.Route.VOLCANO_WARP); onClose(); }
    }
    private void templeTravel(){
        if(home() && data.contains("templeWarp")){ PlayerSync.route(PlayerSync.Route.TEMPLE_WARP); onClose(); }
    }
    private void travel() {
        if (home() && data.contains("warp")) { PlayerSync.route(PlayerSync.Route.WARP); onClose(); }
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (MagicClient.MAP.matches(key,scan)) { onClose(); return true; }
        return super.keyPressed(key,scan,mods);
    }
    private void zoom(double amount,double mx,double my) {
        var v=view();
        double next=Mth.clamp(scale*Math.pow(1.4,amount),Math.max(.125,Math.max(v.w(),v.h())/(7.0*Terrain.SPAN)),5);
        cx+=(mx-v.x()-v.w()*.5)*(1/scale-1/next);
        cz+=(my-v.y()-v.h()*.5)*(1/scale-1/next);
        scale=next;
    }
    @Override public boolean mouseScrolled(double a,double b,double amount) { if(inDrawer(a,b)){first-= (int)Math.signum(amount);return true;}
        zoom(amount,a,b); return true; }
    @Override public boolean mouseDragged(double a,double b,int button,double dx,double dy) {
        if (button!=0 || !view().inside((int)a,(int)b)) return false;
        cx=Mth.clamp(cx-dx/scale,-29999984,29999984);
        cz=Mth.clamp(cz-dy/scale,-29999984,29999984);
        return true;
    }
    private boolean crystal(String key,int x,int y) {
        var v=view();
        var p=point(key);
        return home() && data.contains(key) && v.inside(x,y) &&
                Math.abs(x-v.px(p.getX()+.5))<=6 && Math.abs(y-v.py(p.getZ()+.5))<=6;
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        var v=view();
        int index=hovered(x,y);
        var stop=index>=0?stops.get(index):v.inside((int)x,(int)y)?CrystalMarkers.at(icons,(int)x,(int)y):null;
        if(button==0 && stop!=null && minecraft.level.dimension()!=PocketSpace.KEY){
            PlayerSync.visit(new TravelCrystal.Visit(stop.pos(),stop.id()));
            onClose();
            return true;
        }
        if(v.inside((int)x,(int)y) && !data.isEmpty()) {
            var pin=v.pinAt((int)x,(int)y);
            boolean death=data.contains("death") && v.hits(point("death"),(int)x,(int)y);
            if(button==0 && (death || pin!=null)) {
                var action=death?PlayerSync.MapAction.GUIDE_DEATH:PlayerSync.MapAction.GUIDE_PIN;
                PlayerSync.editMap(new PlayerSync.MapEdit(action,minecraft.level.dimension().location(),
                        (death?point("death"):pin).asLong()));
                return true;
            }
            if(button==1 && pin!=null && (hasShiftDown() || Gamepad.editingPin())) {
                minecraft.setScreen(new PinEditor(this,pin));
                return true;
            }
            if(button==1) {
                var action=pin==null?PlayerSync.MapAction.PIN:PlayerSync.MapAction.UNPIN;
                var pos=pin==null?v.location(x,y):pin;
                PlayerSync.editMap(new PlayerSync.MapEdit(action,minecraft.level.dimension().location(),pos.asLong()));
                return true;
            }
        }
        if(button==0 && crystal("volcanoWarp",(int)x,(int)y)){volcanoTravel();return true;}
        if(button==0 && crystal("templeWarp",(int)x,(int)y)){templeTravel();return true;}
        if (button==0 && crystal("warp",(int)x,(int)y)) { travelOpen=true; center(point("warp")); return true; }
        return super.mouseClicked(x,y,button);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g);
        frame(g,6,5,width-12,height-10,color("gold"),color("panel"),color("ink"));
        anna(g,14,9,32);
        fit(g,title,51,16,83,color("gold"));
        fit(g,place(),134,16,width-273,color("paper"));
        var v=view();
        frame(g,v.x()-2,v.y()-2,v.w()+4,v.h()+4,color("rim"),color("panel"),color("well"));
        icons=v.draw(g,true);
        g.drawString(font,text("north"),20,40,color("gold"));
        if (width>490) fit(g,Gamepad.icons()?GamepadScreen.label("atlas",PadHints.icon(0),PadHints.icon(4),PadHints.icon(5),PadHints.icon(2)):text("controls"),239,height-31,width-370,color("neighbor"));
        warp.active=minecraft.level.dimension()!=PocketSpace.KEY;
        if(!warp.active) travelOpen=false;
        warp.selected=travelOpen;
        cave.visible=travelOpen && data.contains("warp");
        cave.active=home();
        temple.visible=travelOpen && data.contains("templeWarp");
        temple.setY(cave.visible?90:61);
        temple.active=home();
        volcano.visible=travelOpen && data.contains("volcanoWarp");
        volcano.setY(61+(cave.visible?29:0)+(temple.visible?29:0));
        volcano.active=home();
        if (travelOpen) {
            int left=width-14-drawer();
            frame(g,left,33,drawer(),v.h()+4,color("gold"),color("chosenBase"),color("ink"));
            fit(g,text("fast"),left+7,43,drawer()-14,color("gold"));
            g.fill(left+6,55,width-20,56,color("rim"));
            drawStops(g,left,mx,my);
            if (stops.isEmpty() && (!cave.visible && !temple.visible && !volcano.visible || !home())) {
                int y=top()+2;
                for (var line:font.split(text(cave.visible || temple.visible || volcano.visible?"overworld":"no_warp"),drawer()-16)) {
                    g.drawString(font,line,left+8,y,color("paper"));
                    y+=12;
                }
            }
        }
        goal.active=destination()!=null;
        super.render(g,mx,my,partial);
        int index=hovered(mx,my);
        if(index>=0) {
            var stop=stops.get(index);
            var coords=text("xyz",stop.pos().getX(),stop.pos().getY(),stop.pos().getZ());
            if(font.width(stop.name())>drawer()-39 || font.width(coords)>drawer()-39)
                g.renderComponentTooltip(font,java.util.List.of(net.minecraft.network.chat.Component.literal(stop.name()),coords),mx,my);
        }
        if(v.inside(mx,my)) {
            var crystal=CrystalMarkers.at(icons,mx,my);
            if(crystal!=null) {
                var pos=crystal.pos();
                g.renderComponentTooltip(font,java.util.List.of(
                        net.minecraft.network.chat.Component.literal(crystal.name()).withStyle(net.minecraft.ChatFormatting.GOLD),
                        text("xyz",pos.getX(),pos.getY(),pos.getZ()),text("crystal_click")),mx,my);
                return;
            }
            var pin=v.pinAt(mx,my);
            if(data.contains("death") && v.hits(point("death"),mx,my)) {
                var death=point("death");
                g.renderComponentTooltip(font,java.util.List.of(text("death",death.getX(),death.getY(),death.getZ()),
                        text("DEATH".equals(data.getString("route"))?"stop_marker":"guide")),mx,my);
            } else if(pin!=null) {
                var name=style(pin).getString("name");
                var lines=new java.util.ArrayList<net.minecraft.network.chat.Component>();
                if(!name.isEmpty()) lines.add(net.minecraft.network.chat.Component.literal(name).withStyle(s->s.withColor(tint(pin))));
                lines.add(text("pin",pin.getX(),pin.getZ()));
                lines.add(text("PIN".equals(data.getString("route")) && pin.equals(destination())?"stop_marker":"guide"));
                lines.add(Gamepad.icons()?GamepadScreen.label("edit",PadHints.icon(9),PadHints.icon(2)):text("edit_hint"));
                g.renderComponentTooltip(font,lines,mx,my);
            } else if(crystal("volcanoWarp",mx,my)) g.renderTooltip(font,text("volcano"),mx,my);
            else if(crystal("templeWarp",mx,my)) g.renderTooltip(font,text("templeWarp"),mx,my);
            else if(crystal("warp",mx,my)) g.renderTooltip(font,text("warp"),mx,my);
        }
    }
}
