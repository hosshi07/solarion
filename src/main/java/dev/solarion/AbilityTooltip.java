package dev.solarion;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.solarion.AbilitySheet.tr;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class AbilityTooltip {
    private static net.minecraft.world.item.Item hovered;
    private static net.minecraft.world.inventory.Slot hoveredSlot;
    private static Screen owner;
    private static int page,total;
    private static boolean drawn;

    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn e){
        AbilityCatalog.validate(net.minecraft.locale.Language.getInstance()::has);
    }

    static List<Component> wrap(Font font,List<Component> fields,int width){
        var lines=new ArrayList<Component>();
        for(var value:fields){
            if(font.width(value)<=width){
                lines.add(value);
                continue;
            }
            for(var part:font.getSplitter().splitLines(value,Math.max(1,width),Style.EMPTY)){
                var row=Component.empty();
                part.visit((style,str)->{
                    row.append(Component.literal(str).setStyle(style));
                    return Optional.empty();
                },Style.EMPTY);
                lines.add(row);
            }
        }
        return lines;
    }

    @SubscribeEvent public static void begin(ScreenEvent.Render.Pre e){
        if(!drawn || owner!=e.getScreen())reset();
        drawn=false;
    }
    private static void reset(){
        page=total=0;
        hovered=null;
        hoveredSlot=null;
        owner=null;
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void wheel(ScreenEvent.MouseScrolled.Pre event){
        if(owner!=event.getScreen() || !Screen.hasShiftDown() || total<=1 || !drawn)return;
        scroll(event.getScrollDelta());
        event.setCanceled(true);
    }

    static void scroll(double delta){
        page=Math.max(0,Math.min(total-1,page-(int)Math.signum(delta)));
    }

    // A heading starts a new ability. Keep it visible on continuation pages.
    static List<List<Component>> pages(Font font,List<Component> fields,int width,int capacity){
        var pages=new ArrayList<List<Component>>();
        List<Component> rows=new ArrayList<>();
        Component heading=null;
        for(var field:fields){
            if(field.getStyle().isBold()){
                if(!rows.isEmpty())pages.add(rows);
                rows=new ArrayList<>();
                heading=field;
            }
            for(var line:wrap(font,List.of(field),width)){
                if(rows.size()>=capacity){
                    pages.add(rows);
                    rows=new ArrayList<>();
                    if(heading!=null && capacity>1 && font.width(heading)<=width)rows.add(heading);
                }
                rows.add(line);
            }
        }
        if(!rows.isEmpty())pages.add(rows);
        return pages;
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void tooltip(ItemTooltipEvent e){
        var stack=e.getItemStack();
        if(AbilityCatalog.entry(stack.getItem())==null)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || e.getEntity()!=mc.player || ClientPlayerData.current().isEmpty())return;
        append(stack,e.getToolTip(),Screen.hasShiftDown());
    }

    static void append(ItemStack stack,List<Component> base,boolean detailed){
        var mc=Minecraft.getInstance();
        int width=Math.max(1,Math.min(300,mc.getWindow().getGuiScaledWidth()/2-20));
        var rows=AbilitySheet.describe(stack,detailed,false);
        if(rows.isEmpty())return;
        if(!detailed){
            reset();
            base.addAll(wrap(mc.font,rows,width));
            return;
        }
        // A charging item can receive fresh NBT every second while the pointer stays on its slot.
        var slot=mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> menu
                ? menu.getSlotUnderMouse() : null;
        if(owner!=mc.screen || hovered!=stack.getItem() || hoveredSlot!=slot){
            page=0;
            hovered=stack.getItem();
            hoveredSlot=slot;
            owner=mc.screen;
        }
        drawn=true;
        int height=mc.getWindow().getGuiScaledHeight();
        // Leave space for the title, the tooltip frame and Forge's item attributes.
        var footer=new java.util.ArrayList<Component>();
        ForgeGear.appendUpgrades(stack,footer,mc.player);
        int available=Math.max(1,(height-38)/(mc.font.lineHeight+1)-base.size()-footer.size()-1);
        var sections=pages(mc.font,rows,width,available);
        total=sections.size();
        if(total==0)return;
        page=Math.min(page,total-1);
        base.addAll(sections.get(page));
        if(total>1)base.add(tr("page",page+1,total).withStyle(net.minecraft.ChatFormatting.YELLOW));
    }
}
