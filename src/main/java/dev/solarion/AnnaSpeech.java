package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;

import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.*;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class AnnaSpeech {
    private static final ArrayDeque<Component> queue = new ArrayDeque<>();
    private static int ticks;

    static boolean speaking() {
        var p=Minecraft.getInstance().player;
        return !queue.isEmpty() && p!=null && !p.isSpectator() && !SubmarineHud.aboard();
    }

    private static int available(int width) {
        var mc=Minecraft.getInstance();
        int mapLeft=width-Atlas.miniSide(width,mc.getWindow().getGuiScaledHeight())-12;
        int space=Math.min(setting("speechWidth"),mapLeft-setting("inset")-65);
        if(MarkingClient.speechOffset()>0) space=Math.min(space,width/2-82);
        return Math.max(60,space);
    }

    private static int pages=1;

    static void clear() {
        queue.clear();
        pages=1;
        ticks = 0;
    }

    static void receive(Component message) {
        if (queue.contains(message)) return;
        String key = message.getContents() instanceof TranslatableContents t ? t.getKey() : "";
        boolean warning = key.equals("anna.solarion.warning");
        if (queue.size() >= setting("speechQueue")) {
            if (!warning && !key.equals("anna.solarion.new_recipe")) return;
            queue.pollLast();
        }
        if (warning) {
            queue.addFirst(message);
            pages=1;
            ticks = 0;
        } else queue.addLast(message);
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || queue.isEmpty() || mc.screen != null ||
                mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        if (++ticks >= setting("speechTicks")*pages) {
            pages=1;
            queue.removeFirst();
            ticks = 0;
        }
    }

    static int draw(GuiGraphics g, int width) {
        var mc = Minecraft.getInstance();
        if (queue.isEmpty() || mc.screen != null) return 0;
        var all=mc.font.split(PadHints.message(queue.peekFirst()),available(width));
        pages=Math.max(1,(all.size()+1)/2);
        int first=Math.min(pages-1,ticks/setting("speechTicks"))*2;
        var lines=all.subList(first,Math.min(first+2,all.size()));
        int x = setting("inset"), y = x+5+MarkingClient.speechOffset(), left = x+44;
        int w = Math.max(68, lines.stream().mapToInt(mc.font::width).max().orElse(0)+16);
        int h = 14+lines.size()*11;
        int cy = y+h/2;
        int gold = color("gold");
        g.blit(SEAL, x, cy-18, 36, 36, 0f, 0f, 72, 72, 72, 72);
        anna(g, x-3, cy-14+(int)Math.round(Math.sin(ticks*.13)), 42);
        frame(g, left, y, w, h, gold, color("button"), color("ink"));
        for (int i=0; i<6; i++) {
            g.fill(left-6+i,cy-i,left-5+i,cy+i+1,gold);
            if (i>0) g.fill(left-6+i,cy-i+1,left-4+i,cy+i,color("well"));
        }
        var name = Component.translatable("entity.solarion.anna");
        frame(g, left+5,y-6,mc.font.width(name)+12,12,color("rim"),color("chosen"),color("ink"));
        g.drawString(mc.font,name,left+11,y-4,color("current"));
        diamond(g,left+w-8,y,gold);
        for (int i=0; i<lines.size(); i++) g.drawString(mc.font,lines.get(i),left+8,y+10+i*11,color("paper"));
        return y+h;
    }
}
