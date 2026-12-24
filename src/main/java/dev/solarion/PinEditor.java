package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;

import static dev.solarion.Atlas.*;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

final class PinEditor extends Screen {
    private final AtlasScreen map;
    private final BlockPos pin;
    private final ResourceLocation dim;
    private int selected;
    private EditBox field;

    PinEditor(AtlasScreen map,BlockPos pin) {
        super(text("edit"));
        this.map=map;
        this.pin=pin;
        dim=ResourceLocation.tryParse(data.getString("dim"));
        selected=style(pin).getInt("tint");
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(map); }
    @Override public void tick() { field.tick(); }

    @Override protected void init() {
        int x=width/2-104,y=height/2-68;
        String name=field==null?style(pin).getString("name"):field.getValue();
        field=addRenderableWidget(new EditBox(font,x+12,y+34,184,20,text("name")));
        field.setMaxLength(AtlasRules.DATA.pinNameLength());
        field.setHint(text("name"));
        field.setValue(name);
        setInitialFocus(field);
        addRenderableWidget(new GuideButton(CommonComponents.GUI_CANCEL,-1,x+12,y+102,88,22,b->onClose()));
        addRenderableWidget(new GuideButton(text("save"),-1,x+108,y+102,88,22,b->save()));
    }

    private void save() {
        PlayerSync.editMap(new PlayerSync.MapEdit(PlayerSync.MapAction.STYLE,dim,pin.asLong(),field.getValue(),selected));
        onClose();
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(key==257 || key==335) {save();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        int x=width/2-92,y=height/2+6;
        if(button==0 && mx>=x && mx<x+184 && my>=y && my<y+20) {
            selected=(int)(mx-x)/23;
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        map.render(g,-1,-1,partial);
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0,0,350);
        g.fill(0,0,width,height,0xac09071c);
        int x=width/2-104,y=height/2-68;
        frame(g,x,y,208,136,color("gold"),color("panel"),color("ink"));
        g.drawString(font,title,x+12,y+13,color("gold"));
        fit(g,text("coords",pin.getX(),pin.getZ()),x+90,y+13,105,color("neighbor"));
        g.drawString(font,text("color"),x+12,y+61,color("paper"));
        for(int i=0;i<Navigation.PALETTE.length;i++) {
            int left=x+13+i*23,top=y+74;
            int border=i==selected?0xffffffff:color("rim");
            frame(g,left,top,20,20,border,color("ink"),Navigation.PALETTE[i]);
            g.fill(left+3,top+3,left+17,top+17,Navigation.PALETTE[i]);
            if(i==selected) diamond(g,left+10,top+10,color("ink"));
        }
        super.render(g,mx,my,partial);
        g.pose().popPose();
    }
}
