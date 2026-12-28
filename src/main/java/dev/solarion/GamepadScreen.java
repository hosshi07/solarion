package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import static dev.solarion.PadConfig.*;

final class GamepadScreen extends Screen {
    private final Screen parent;
    private int page;
    private Action pending;
    private boolean dirty;
    private GuideButton status;

    GamepadScreen(Screen parent){super(label("title"));this.parent=parent;}
    static Component label(String key,Object... args){return Component.translatable("pad.solarion."+key,args);}

    private GuideButton button(int x,int y,int w,Component name,Runnable onClick){
        return addRenderableWidget(new GuideButton(name,-1,x,y,w,18,b->onClick.run()));
    }
    private void toggle(int x,int y,int w,String key,ForgeConfigSpec.BooleanValue value){
        button(x,y,w,label(key,label(value.get()?"on":"off")),()->{value.set(!value.get());changed();});
    }
    private void slider(int x,int y,int w,String key,ForgeConfigSpec.IntValue value,int step,int lo,int hi){
        button(x,y,20,Component.literal("−"),()->{value.set(Math.max(lo,value.get()-step));changed();});
        button(x+22,y,w-44,label(key,value.get()),()->{value.set(value.getDefault());changed();});
        button(x+w-20,y,20,Component.literal("+"),()->{value.set(Math.min(hi,value.get()+step));changed();});
    }
    private void changed(){dirty=true;rebuildWidgets();}
    @Override protected void init(){
        int w=Math.min(384,width-16),x=(width-w)/2,y=height/2-83,col=w/2;
        status=null;
        if(page==0){
            status=button(x,y,w,Component.empty(),()->{});status.active=false;
            toggle(x,y+21,col-2,"enabled",ENABLED);
            toggle(x+col+2,y+21,col-2,"icons",ICONS);
            toggle(x,y+42,w,"invert",INVERT);
            slider(x,y+63,w,"look",LOOK,25,25,250);
            slider(x,y+84,w,"cursor",CURSOR,25,25,250);
            slider(x,y+105,w,"dead",DEAD,1,5,50);
            button(x,y+126,w,label("reset"),()->{
                KEYS.forEach((a,v)->v.set(a.initial));
                ENABLED.set(true);ICONS.set(true);INVERT.set(false);
                for(var v:java.util.List.of(LOOK,CURSOR,DEAD))v.set(v.getDefault());
                changed();
            });
        }else{
            var actions=Action.values();
            for(int i=0;i<12;i++){
                int index=(page-1)*12+i;
                if(index>=actions.length)break;
                var a=actions[index];
                var b=button(x+i%2*col,y+i/2*21,col-2,
                        PadHints.icon(KEYS.get(a).get()).append(" ").append(label(a.id())),
                        ()->{if(ENABLED.get() && Gamepad.connected())pending=a;});
                b.hint(label("assign",label(a.id())));
            }
        }
        button(x,y+151,28,Component.literal("<"),()->{page=(page+2)%3;pending=null;rebuildWidgets();});
        button(x+30,y+151,w-60,Component.translatable("gui.done"),this::onClose);
        button(x+w-28,y+151,28,Component.literal(">"),()->{page=(page+1)%3;pending=null;rebuildWidgets();});
    }
    boolean capture(int mask,int press){
        if(pending==null)return false;
        for(int i=0;i<BANK;i++)if(i!=BACK && i!=8 && (press&(1<<i))!=0){
            assign(pending,i+((mask&(1<<BACK))!=0?BANK:0));pending=null;changed();break;
        }
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mod){
        int i=key-org.lwjgl.glfw.GLFW.GLFW_KEY_F6;
        if(pending!=null && i>=0 && i<PADDLES.size()){
            assign(pending,EXTRA+i);
            pending=null;
            changed();
            return true;
        }
        if(key==256 && pending!=null){pending=null;return true;}
        return super.keyPressed(key,scan,mod);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public void removed(){if(dirty)SPEC.save();}
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        renderBackground(g);
        if(!Gamepad.connected())pending=null;
        if(status!=null)status.setMessage(label(Gamepad.connected()?"connected":"offline"));
        int y=height/2;
        g.drawCenteredString(font,label("page",page==0?title:label("bindings"),page+1),width/2,y-100,0xfff5cf86);
        if(page!=0)g.drawCenteredString(font,pending==null?label("hint",PadHints.icon(BACK)):label("waiting",label(pending.id())),width/2,y+48,0xffffedbd);
        if(page!=0)g.drawCenteredString(font,label("paddles"),width/2,y+59,0xffbde8ff);
        super.render(g,mx,my,dt);
        g.drawCenteredString(font,label("menu",PadHints.icon(0),PadHints.icon(2),PadHints.icon(1),PadHints.icon(4),PadHints.icon(5)),width/2,y+93,0xffffffff);
    }
}
