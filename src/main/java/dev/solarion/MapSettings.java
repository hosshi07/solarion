package dev.solarion;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraftforge.common.ForgeConfigSpec;
import static dev.solarion.Atlas.*;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;
import static dev.solarion.ViewPreferences.*;

final class MapSettings extends Screen {
    private final AtlasScreen parent;
    private final Map<Feature,GuideButton> buttons=new EnumMap<>(Feature.class);
    private int x,y;
    MapSettings(AtlasScreen parent){
        super(text("mini_title"));
        this.parent=parent;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public void removed(){SPEC.save();}
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(MagicClient.MAP.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override protected void init(){
        x=width/2-155;
        y=height/2-111;
        int i=0;
        for(var f:FEATURES){
            boolean master=f==Feature.VISIBLE;
            int left=x+148+(master?0:i%2*77),top=y+(master?29:102+i/2*22);
            var b=new GuideButton(text("mini_"+f.key()),-1,left,top,master?151:74,20,
                    ignored->{f.flag.set(!f.on());update();});
            buttons.put(f,addRenderableWidget(b));
            if(!master)i++;
        }
        adjust(52,SIZE,SIZES);
        adjust(77,RANGE,RANGES);
        addRenderableWidget(new GuideButton(text("mini_reset"),-1,x+148,y+194,74,20,b->{resetMap();update();}));
        addRenderableWidget(new GuideButton(CommonComponents.GUI_DONE,-1,x+225,y+194,74,20,b->onClose()));
        update();
    }
    private void update(){
        buttons.forEach((feature,b)->{
            b.selected=feature.on();
            b.setMessage(text(feature.on()?"mini_on":"mini_off",text("mini_"+feature.key())));
        });
    }
    private void adjust(int top,ForgeConfigSpec.ConfigValue<Integer> setting,List<Integer> steps){
        for(int sign:new int[]{-1,1}){
            var button=addRenderableWidget(new GuideButton(text(sign<0?"out":"in"),-1,x+(sign<0?148:279),y+top,20,20,
                    b->setting.set(steps.get(Math.max(0,Math.min(steps.indexOf(setting.get())+sign,steps.size()-1))))));
            button.hint(text(top==52?"mini_size_hint":"mini_range_hint"));
        }
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);
        frame(g,x,y,310,222,color("gold"),color("panel"),color("ink"));
        g.drawCenteredString(font,title,x+155,y+11,color("gold"));
        frame(g,x+9,y+29,133,185,color("rim"),color("well"),color("ink"));
        if(Feature.VISIBLE.on() && minecraft.player!=null && minecraft.level!=null && minecraft.level.dimension()!=PocketSpace.KEY){
            int largest=ViewPreferences.side(width,height,SIZES.get(SIZES.size()-1));
            int side=Math.round(miniSide(width,height)*Math.min(1f,112f/largest));
            drawMini(g,x+75-side/2,y+110-side/2,side);
        }else g.drawCenteredString(font,text("mini_hidden"),x+75,y+114,color("dim"));
        g.drawCenteredString(font,text("mini_preview"),x+75,y+36,color("neighbor"));
        g.drawCenteredString(font,text("mini_size",SIZE.get()),x+224,y+58,color("paper"));
        g.drawCenteredString(font,text("mini_range",miniRadius()),x+224,y+83,color("paper"));
        super.render(g,mouseX,mouseY,partial);
    }
}
