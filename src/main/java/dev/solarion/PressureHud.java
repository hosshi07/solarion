package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class PressureHud {
    private static boolean exposed() {
        return Atlas.home() && "EXPOSED".equals(Atlas.data.getString("pressure"));
    }

    // Limit terrain visibility after vanilla applies night vision and water clarity.
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void fog(ViewportEvent.RenderFog event) {
        if (!exposed()) return;
        float end=Atlas.data.getFloat("fogEnd");
        if (event.getFarPlaneDistance()<=end) return;
        event.setFarPlaneDistance(end);
        event.setNearPlaneDistance(Atlas.data.getFloat("fogStart"));
        event.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tint(ViewportEvent.ComputeFogColor event) {
        if (!exposed()) return;
        event.setRed(Atlas.data.getFloat("fogR"));
        event.setGreen(Atlas.data.getFloat("fogG"));
        event.setBlue(Atlas.data.getFloat("fogB"));
    }

    static void draw(ForgeGui gui,GuiGraphics g,float partial,int width,int height) {
        var mc=Minecraft.getInstance();
        if (!Atlas.home() || mc.player==null || mc.options.hideGui || mc.screen!=null || mc.options.renderDebug) return;
        String state=Atlas.data.getString("pressure");
        Component title=switch (state) {
            case "EXPOSED" -> Component.translatable("pressure.solarion.exposed");
            case "CABIN" -> Component.translatable("pressure.solarion.cabin");
            case "WARD" -> Component.translatable("pressure.solarion.ward",Atlas.data.getInt("wardSeconds"));
            case "CLEARED" -> Component.translatable("pressure.solarion.cleared");
            default -> null;
        };
        if (title==null) return;
        gui.setupOverlayRenderState(true,false);
        boolean danger=exposed(), cabin="CABIN".equals(state);
        int accent=danger?0xffebadff:0xff75f4da;
        // Let the speech frame own the top left. Keep the warning as a small gauge on the rim.
        if (AnnaSpeech.speaking()) {
            int y=height/2;
            g.fill(2,y-9,11,y+10,0xd91a1331);
            g.fill(2,y-9,4,y+10,accent);
            g.drawCenteredString(mc.font,danger?"!":"+",7,y-4,accent);
            return;
        }
        int x=cabin?19:7,y=cabin?48:8;
        var f=mc.font;
        var detail=Component.translatable("pressure.solarion.detail");
        int w=Math.max(f.width(title),danger?f.width(detail):0)+14;
        int h=danger?28:16;
        g.fill(x,y,x+w,y+h,danger?0xe622103b:0xe60a2530);
        g.fill(x,y,x+2,y+h,accent);
        g.drawString(f,title,x+7,y+4,accent,false);
        if (danger) g.drawString(f,detail,x+7,y+16,0xfff1e8ff,false);
    }
}
