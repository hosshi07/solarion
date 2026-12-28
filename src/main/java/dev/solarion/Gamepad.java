package dev.solarion;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.*;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.glfw.GLFW.*;
import static dev.solarion.PadConfig.*;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class Gamepad {
    private static int device=-1, prior, held, drag=-1, scrollTicks;
    private static boolean attack,use,sprint,list;
    private static float lx,ly,rx,ry;
    private static long stamp, nextDiscovery;
    private static Screen last;
    private static boolean ready;

    static boolean connected(){return device>=0;}
    static boolean icons(){return connected() && ENABLED.get() && ICONS.get();}
    @SubscribeEvent public static void options(ScreenEvent.Init.Post e){
        if(e.getScreen() instanceof OptionsScreen parent)
            e.addListener(Button.builder(GamepadScreen.label("title"),b->Minecraft.getInstance().setScreen(new GamepadScreen(parent)))
                    .bounds(parent.width-91,4,87,18).build());
    }

    @SubscribeEvent public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event){
        if(!icons())return;
        var lines=event.getToolTip();
        for(int i=1;i<lines.size();i++){
            var line=lines.get(i);
            if(line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().contains(".solarion."))lines.set(i,PadHints.controls(line));
        }
    }
    // XInput exposes no independent paddles. Connect can forward these as F6..F9.
    private static int tapped;
    @SubscribeEvent public static void extraKey(InputEvent.Key e){
        int i=e.getKey()-GLFW_KEY_F6;
        if(i<0 || i>=PADDLES.size() || e.getAction()!=GLFW_PRESS || !connected() || !ENABLED.get())return;
        var mc=Minecraft.getInstance();
        if(mc.screen==null && mc.player!=null && mc.isWindowActive())tapped|=paddleBit(i);
    }
    private static boolean read(GLFWGamepadState state){
        if(device>=0 && glfwGetGamepadState(device,state))return true;
        long now=System.nanoTime();
        if(device<0 && now<nextDiscovery)return false;
        nextDiscovery=now+500_000_000L;
        device=-1;
        for(int i=GLFW_JOYSTICK_1;i<=GLFW_JOYSTICK_LAST;i++){
            if(glfwJoystickIsGamepad(i) && glfwGetGamepadState(i,state)){device=i;return true;}
        }
        return false;
    }
    private static float scale(float x,float y){
        float length=Mth.sqrt(x*x+y*y),dead=DEAD.get()/100f;
        return length<=dead?0:(Math.min(length,1)-dead)/(length*(1-dead));
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        var mc=Minecraft.getInstance();
        try(var stack=MemoryStack.stackPush()){
            var pad=GLFWGamepadState.malloc(stack);
            int old=device;
            boolean active=read(pad) && mc.isWindowActive() && ENABLED.get() && mc.getOverlay()==null;
            if(!active && !ready && old==device && last==mc.screen)return;
            if(!active || old!=device || last!=mc.screen){
                release(mc);
                last=mc.screen;
                ready=false;
                if(!active)return;
            }
            int mask=tapped;
            tapped=0;
            if(mc.screen==null)for(int i=0;i<PADDLES.size();i++)
                if(glfwGetKey(mc.getWindow().getWindow(),GLFW_KEY_F6+i)==GLFW_PRESS)mask|=paddleBit(i);
            for(int i=0;i<15;i++)if(pad.buttons(i)==GLFW_PRESS)mask|=1<<i;
            if(pad.axes(4)>0)mask|=1<<15;
            if(pad.axes(5)>0)mask|=1<<16;
            float left=scale(pad.axes(0),pad.axes(1)),right=scale(pad.axes(2),pad.axes(3));
            lx=pad.axes(0)*left; ly=pad.axes(1)*left;
            rx=pad.axes(2)*right; ry=pad.axes(3)*right;
            if(!ready){
                prior=mask;
                ready=(mask & ~(1<<BACK))==0;
                return;
            }
            int pressed=mask & ~prior;
            if(bit(mask,BACK)!=bit(prior,BACK))held=0;
            prior=mask;
            // A chord can only begin with a fresh action press, never by releasing Back.
            held=(held & mask)|pressed;
            if(mc.screen!=null)menu(mc,mc.screen,mask,pressed);
            else if(mc.player!=null && mc.level!=null)play(mc,pressed);
        }
    }
    private static void release(Minecraft mc){
        if(drag!=-1 && last!=null && last==mc.screen)last.mouseReleased(x(mc),y(mc),drag);
        drag=-1;
        if(attack)mc.options.keyAttack.setDown(false);
        if(use)mc.options.keyUse.setDown(false);
        if(sprint)mc.options.keySprint.setDown(false);
        if(list)mc.options.keyPlayerList.setDown(false);
        attack=use=sprint=list=false;
        held=prior=scrollTicks=tapped=0;
        lx=ly=rx=ry=0;
    }
    private static boolean bit(int bits,int button){return (bits & (1<<button))!=0;}
    private static boolean down(Action action,int bits){
        int key=KEYS.get(action).get();
        return matches(key,bits,bit(prior,BACK));
    }
    private static void click(KeyMapping binding){
        if(!binding.isUnbound())KeyMapping.click(binding.getKey());
    }
    private static boolean hold(KeyMapping binding,boolean was,Action action,int press){
        boolean on=down(action,held) && (was || down(action,press));
        if(on!=was)binding.setDown(on);
        if(on && !was && (action==Action.ATTACK || action==Action.USE))click(binding);
        return on;
    }
    private static void play(Minecraft mc,int pressed){
        var p=mc.player;
        var o=mc.options;
        attack=hold(o.keyAttack,attack,Action.ATTACK,pressed);
        use=hold(o.keyUse,use,Action.USE,pressed);
        sprint=hold(o.keySprint,sprint,Action.SPRINT,pressed);
        list=hold(o.keyPlayerList,list,Action.LIST,pressed);
        for(Action a:Action.values()){
            if(!down(a,pressed))continue;
            switch(a){
                case JUMP -> Exploration.requestJump();
                case LEFT,RIGHT -> {
                    int step=a==Action.LEFT?-1:1;
                    if(FormClient.active())FormClient.cycle(step);
                    else p.getInventory().swapPaint(-step);
                }
                case INVENTORY -> click(o.keyInventory);
                case CRAFT -> {
                    var screen=new InventoryScreen(p);
                    mc.setScreen(screen);
                    if(mc.screen==screen && !screen.getRecipeBookComponent().isVisible()){
                        // Use the vanilla widget so slots shift with the recipe book.
                        for(var child:screen.children())if(child instanceof net.minecraft.client.gui.components.ImageButton button){
                            button.onPress();break;
                        }
                    }
                }
                case PAUSE -> mc.pauseGame(false);
                case DROP -> click(o.keyDrop);
                case CHAT -> click(o.keyChat);
                case SWAP -> click(o.keySwapOffhand);
                case CAMERA -> click(o.keyTogglePerspective);
                case MAP -> mc.setScreen(new AtlasScreen());
                case GUIDE -> PlayerSync.request(Guide.Action.OPEN);
                case RESEARCH -> MagicClient.scan(mc);
                case NEXT,PREVIOUS -> {
                    if(FormClient.active())FormClient.cycle(a==Action.NEXT?1:-1);
                    else if(Magic.holding(p))PlayerSync.cycle(a==Action.PREVIOUS);
                }
                case FORM_REFILL,FORM_END -> {
                    if(FormClient.active())FormClient.request(a==Action.FORM_END?Form.END:Form.REFILL);
                    else if(a==Action.FORM_END)PlayerSync.dismiss(p);
                }
            }
            if(mc.screen!=null)return;
        }
    }
    @SubscribeEvent public static void move(MovementInputUpdateEvent event){
        var mc=Minecraft.getInstance();
        if(!ready || last!=null || mc.screen!=null || mc.player!=event.getEntity())return;
        var input=event.getInput();
        input.jumping|=down(Action.JUMP,held);
        if(down(Action.CROUCH,held) && !input.shiftKeyDown){
            input.shiftKeyDown=true;
            input.forwardImpulse*=.3f;
            input.leftImpulse*=.3f;
        }
        float k=input.shiftKeyDown || mc.player.isMovingSlowly()?.3f:1;
        input.forwardImpulse=Mth.clamp(input.forwardImpulse-ly*k,-1,1);
        input.leftImpulse=Mth.clamp(input.leftImpulse-lx*k,-1,1);
        input.up|=ly<0;input.down|=ly>0;input.left|=lx<0;input.right|=lx>0;
    }
    private static double x(Minecraft mc){return mc.mouseHandler.xpos()*mc.screen.width/mc.getWindow().getScreenWidth();}
    private static double y(Minecraft mc){return mc.mouseHandler.ypos()*mc.screen.height/mc.getWindow().getScreenHeight();}
    static boolean editingPin(){return ready && bit(prior,9);}
    private static void menu(Minecraft mc,Screen s,int mask,int press){
        if(s instanceof GamepadScreen config && config.capture(mask,press))return;
        double x=x(mc),y=y(mc);
        if(drag!=-1 && !(drag==0?bit(mask,0)||bit(mask,16):bit(mask,2)||bit(mask,15))){
            s.mouseReleased(x,y,drag);drag=-1;
            if(mc.screen!=s)return;
        }
        if(bit(press,1)||bit(press,7)){
            if(!s.keyPressed(GLFW_KEY_ESCAPE,0,0) && s.shouldCloseOnEsc() && mc.screen==s)s.onClose();
            return;
        }
        if(bit(mask,BACK)){
            if(bit(press,3))MagicClient.switchMenu(s,k->k==MagicClient.MAP);
            return;
        }
        if(bit(press,3)){
            if(s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)s.onClose();
            else MagicClient.switchMenu(s,k->k==mc.options.keyInventory);
            return;
        }
        if(bit(press,11) && MagicClient.switchMenu(s,k->k==MagicClient.GUIDE))return;
        if(drag==-1){
            int button=bit(press,0)||bit(press,16)?0:bit(press,2)||bit(press,15)?1:-1;
            if(button>=0){drag=button;s.mouseClicked(x,y,button);return;}
        }
        int scroll=bit(mask,4)||ry<-.55?1:bit(mask,5)||ry>.55?-1:0;
        if(scroll==0)scrollTicks=0;
        else if(scrollTicks--<=0){s.mouseScrolled(x,y,scroll);scrollTicks=3;}
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        long now=System.nanoTime();
        double dt=Math.min(.05,(now-stamp)*1e-9);stamp=now;
        var mc=Minecraft.getInstance();
        if(!ready || !mc.isWindowActive() || last!=mc.screen)return;
        if(last==null){
            if(mc.player!=null && (rx!=0 || ry!=0)){
                double speed=dt*LOOK.get()*12;
                mc.player.turn(rx*speed,ry*speed*(INVERT.get()?-1:1));
            }
        }else if(lx!=0 || ly!=0){
            Window w=mc.getWindow();
            double speed=dt*CURSOR.get()*last.height/80, x=x(mc),y=y(mc);
            double nx=Mth.clamp(x+speed*lx,0,last.width-1),ny=Mth.clamp(y+speed*ly,0,last.height-1);
            glfwSetCursorPos(w.getWindow(),nx*w.getScreenWidth()/last.width,ny*w.getScreenHeight()/last.height);
            if(drag!=-1)last.mouseDragged(nx,ny,drag,nx-x,ny-y);
        }
    }
}
