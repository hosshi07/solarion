package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.extensions.common.IClientMobEffectExtensions;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.*;

import static dev.solarion.MagicClient.color;
import static dev.solarion.MagicClient.setting;

/** A single column below the minimap. The server sends remaining ticks, not the original duration. */
final class EffectHud {
    private static final int WIDTH=15, HEIGHT=17, STEP=19;
    private static final Map<MobEffect,Timer> timers=new HashMap<>();
    private static final List<Timer> effects=new ArrayList<>();
    private static final Comparator<Timer> priority=Comparator
            .comparingInt((Timer t)->t.effect.isInfiniteDuration()?Integer.MAX_VALUE:t.effect.getDuration())
            .thenComparingInt(t->MobEffect.getId(t.effect.getEffect()));

    private static final class Timer {
        MobEffectInstance effect;
        int total, level;

        void observe(MobEffectInstance current) {
            if(effect!=current || level!=current.getAmplifier()) total=0;
            effect=current;
            level=current.getAmplifier();
            total=current.isInfiniteDuration()?0:Math.max(total,current.getDuration());
        }
    }

    static void clear() {
        timers.clear();
        effects.clear();
    }

    static void update(Player player) {
        if(player==null || player.getActiveEffects().isEmpty()) {
            clear();
            return;
        }
        timers.keySet().removeIf(type->!player.hasEffect(type));
        effects.clear();
        for(var effect:player.getActiveEffects()) {
            if(!effect.showIcon() || !IClientMobEffectExtensions.of(effect).isVisibleInGui(effect)) continue;
            var type=effect.getEffect();
            var timer=timers.computeIfAbsent(type,key->new Timer());
            timer.observe(effect);
            effects.add(timer);
        }
        effects.sort(priority);
    }

    static void draw(ForgeGui gui,GuiGraphics g,float partial,int width,int height) {
        var mc=Minecraft.getInstance();
        if(effects.isEmpty() || mc.options.hideGui || mc.player==null || mc.player.isSpectator() || mc.screen!=null) return;
        int start=Atlas.miniBottom(width,height)+4;
        int bottom=height-setting("inset")-(CombatHud.showRefill()?33:0);
        int room=(bottom-start+STEP-HEIGHT)/STEP;
        if(room<=0) return;
        int limit=Mth.clamp(setting("effectSlots"),1,5);
        int icons=Math.min(limit,effects.size());
        if(icons>room || icons==room && icons<effects.size()) icons=room-1;
        int slots=icons+(icons<effects.size()?1:0);
        var theme=FormClient.active()?FormClient.definition().theme():null;
        int base=theme==null?color("ink"):theme.base();
        gui.setupOverlayRenderState(true,false);
        for(int i=0;i<slots;i++) {
            int x=width-4-WIDTH, y=start+i*STEP;
            boolean harmful=i<icons && effects.get(i).effect.getEffect().getCategory()==MobEffectCategory.HARMFUL;
            int edge=color(harmful?"rose":"gold");
            int top=theme==null?color(harmful?"chosenBase":"well"):theme.light();
            if(i==icons) {
                GuideButton.frame(g,x,y,WIDTH,HEIGHT,edge,top,base);
                var label=Component.translatable("hud.solarion.more_effects",effects.size()-icons);
                var font=Minecraft.getInstance().font;
                float scale=Math.min(1,13f/Math.max(1,font.width(label)));
                g.pose().pushPose();
                g.pose().translate(x+7.5f,y+8.5f,0);
                g.pose().scale(scale,scale,1);
                g.drawCenteredString(font,label,0,-4,color("paper"));
                g.pose().popPose();
                break;
            }
            var timer=effects.get(i);
            var effect=timer.effect;
            int ticks=effect.getDuration();
            boolean warn=!effect.isInfiniteDuration() && ticks<=setting("effectWarningTicks");
            int rim=warn?net.minecraft.util.FastColor.ARGB32.lerp(.4f+.35f*Mth.cos(ticks*.35f),edge,color("paper")):edge;
            GuideButton.frame(g,x,y,WIDTH,HEIGHT,rim,top,base);
            icon(gui,g,effect,x,y);
            // A finite effect drains inside its own frame. Permanent effects have no countdown.
            if(!effect.isInfiniteDuration()) {
                int fill=Mth.clamp(Mth.ceil(11f*ticks/Math.max(1,timer.total)),1,11);
                g.fill(x+1,y+12,x+14,y+16,color("ink"));
                g.fill(x+2,y+13,x+13,y+15,color("track"));
                int tint=harmful?color("rose"):theme==null?color("mana"):theme.text();
                g.fill(x+2,y+13,x+2+fill,y+15,tint);
            }
        }
    }

    private static void icon(ForgeGui gui,GuiGraphics g,MobEffectInstance effect,int x,int y) {
        g.pose().pushPose();
        g.pose().translate(x+2,y+(effect.isInfiniteDuration()?3:1),0);
        g.pose().scale(11f/18,11f/18,1);
        // Forge's custom renderer receives the tile origin, three pixels outside the sprite.
        if(!IClientMobEffectExtensions.of(effect).renderGuiIcon(effect,gui,g,-3,-3,0,1)) {
            var sprite=Minecraft.getInstance().getMobEffectTextures().get(effect.getEffect());
            g.blit(0,0,0,18,18,sprite);
        }
        g.pose().popPose();
    }
}
