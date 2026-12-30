package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;
import static dev.solarion.MagicClient.setting;

@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
public final class CombatHud {
    private static final ResourceLocation SKILLS = Meadow.id("textures/gui/abilities.png");
    private static final ResourceLocation SPIRIT = Meadow.id("textures/gui/spirit_wings.png");
    private static Component notice, warning;
    private static long noticeEnd, warningEnd, flashEnd;

    private static boolean visible() {
        var mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null && !mc.player.isSpectator() && !mc.options.hideGui;
    }

    @SubscribeEvent public static void replace(RenderGuiOverlayEvent.Pre event) {
        if (!visible()) return;
        var layer = event.getOverlay();
        if (layer == VanillaGuiOverlay.POTION_ICONS.type() || layer == VanillaGuiOverlay.ARMOR_LEVEL.type()
                || layer == VanillaGuiOverlay.PLAYER_HEALTH.type() || layer == VanillaGuiOverlay.ITEM_NAME.type()
                || (layer == VanillaGuiOverlay.HOTBAR.type() || layer == VanillaGuiOverlay.FOOD_LEVEL.type()) && FormClient.active()) event.setCanceled(true);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        AnnaSpeech.clear();
        EffectHud.clear();
        notice = warning = null;
        noticeEnd = warningEnd = flashEnd = scanEnd = 0;
    }

    // Only move Solarion overlay messages. Never suppress ordinary chat or other mods’ messages.
    @SubscribeEvent public static void message(ClientChatReceivedEvent.System event) {
        var mc = Minecraft.getInstance();
        if (!event.isOverlay() || mc.level == null ||
                !(event.getMessage().getContents() instanceof TranslatableContents translation)) return;
        String key = translation.getKey();
        if (!(key.startsWith("message.solarion.")
                || key.equals("form.solarion.charge"))) return;
        event.setCanceled(true);
        long now = mc.level.getGameTime();
        switch (key) {
            case "message.solarion.switched" -> flashEnd = now + setting("switchTicks");
            case "message.solarion.golem_slam", "message.solarion.golem_eruption", "message.solarion.golem_omen",
                    "message.solarion.roots", "message.solarion.vines", "message.solarion.pollen" -> {
                warning = event.getMessage();
                warningEnd = now + setting("warningTicks");
            }
            default -> {
                notice = event.getMessage();
                noticeEnd = now + setting("noticeTicks");
            }
        }
    }

    static void health(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        if (!visible()) return;
        gui.setupOverlayRenderState(true, false);
        if (!gui.shouldDrawSurvivalElements()) return;
        var p = Minecraft.getInstance().player;
        int hp = Mth.ceil(p.getHealth()), bonus = Mth.ceil(p.getAbsorptionAmount());
        String tint = p.hasEffect(MobEffects.WITHER) ? "wither" : p.hasEffect(MobEffects.POISON) ? "poison"
                : p.isFullyFrozen() ? "frozen" : "healthFill";
        gauge(g, width/2-92, height-gui.leftHeight-5, 6, hp, Mth.ceil(p.getMaxHealth()), bonus,
                color(tint), tint.equals("healthFill") ? color("healthLight") : color(tint),
                p.hurtTime > 0 || hp <= p.getMaxHealth() / 4 && p.tickCount % 20 < 8);
        gui.leftHeight += 16;
    }

    static void mana(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        var magic = ClientPlayerData.magic;
        if (!visible()) return;
        gui.setupOverlayRenderState(true, false);
        if (magic == null) return;
        // Air and mount health stack above the gauge.
        gauge(g, width/2+10, height-gui.rightHeight-5, 7, magic.mana(), magic.capacity(), 0,
                color("manaFill"), color("manaLight"), false);
        gui.rightHeight += 16;
    }

    private static void gauge(GuiGraphics g, int x, int y, int glyph, int value, int max, int bonus,
                              int fill, int light, boolean flash) {
        var ward=glyph==6?SpellVisuals.ward():null;
        int edge = color(flash ? "rose" : "gold");
        frame(g, x, y, 82, 14, edge, color("ink"), color("well"));
        double capacity = Math.max(1d, (double)max+bonus);
        int armor=glyph==6?Minecraft.getInstance().player.getArmorValue():0;
        int offset=armor>0?24:14;
        int filled = pixels(79-offset, value, capacity);
        int total = pixels(79-offset, (double)value+bonus, capacity);
        g.fillGradient(x+offset, y+2, x+offset+filled, y+12, light, fill);
        if (bonus>0) g.fillGradient(x+offset+filled, y+2, x+offset+total, y+12, color("current"), color("absorption"));
        g.fill(x+offset, y+3, x+79, y+11, 0x720d1024);
        if(armor>0) {
            shield(g,x+3,y+3);
            centered(g,Component.literal(Integer.toString(armor)),x+17,y+3,12,color("paper"));
        } else icon(g, glyph, x+1, y+1, 12);
        var label = bonus>0 ? Component.translatable("hud.solarion.shield", value, bonus, max)
                : Component.translatable("hud.solarion.value", value, max);
        if(ward!=null){
            g.fill(x+offset,y+11,x+offset+pixels(79-offset,ward.hp(),ward.capacity()),y+13,0xff000000|ward.tint());
            label=Component.translatable("hud.solarion.ward",label,Mth.ceil(ward.hp()));
        }
        centered(g, label, x+(offset+79)/2, y+3, 77-offset, color(glyph==6 ? "current" : "mana"));
    }

    private static void shield(GuiGraphics g,int x,int y) {
        int rim=color("gold");
        g.fill(x,y,x+7,y+5,rim);
        g.fill(x+1,y+5,x+6,y+6,rim);
        g.fill(x+2,y+6,x+5,y+7,rim);
        g.fill(x+3,y+7,x+4,y+8,rim);
        g.fill(x+1,y+1,x+6,y+5,color("rim"));
        g.fill(x+1,y+1,x+4,y+5,color("paper"));
        g.fill(x+3,y+5,x+4,y+6,color("paper"));
    }

    private static int pixels(int width, double amount, double max) {
        return amount<=0 ? 0 : Mth.clamp((int)Math.round(width*amount/Math.max(1,max)), 1, width);
    }

    private static void centered(GuiGraphics g, Component label, int x, int y, int width, int tint) {
        var font = Minecraft.getInstance().font;
        float scale = Math.min(1, width/(float)Math.max(1,font.width(label)));
        g.pose().pushPose();
        g.pose().translate(x, y+4, 0);
        g.pose().scale(scale,scale,1);
        g.drawCenteredString(font, label, 0, -4, tint);
        g.pose().popPose();
    }

    private static AbilityUi ui;

    @Mod.EventBusSubscriber(modid=Solarion.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Assets {
        @SubscribeEvent public static void register(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
                try (var reader=manager.openAsReader(Meadow.id("ability_ui.json"))) {
                    ui=AbilityUi.read(reader);
                } catch (java.io.IOException | RuntimeException error) {
                    com.mojang.logging.LogUtils.getLogger().error("Cannot load ability_ui.json",error);
                }
            });
        }
    }

    private record Slot(String id,int glyph,int cost,int delay,long ready,Component title) {}

    private static void wand(GuiGraphics g, MagicState.Display data, long now, int x, int bottom) {
        var wand=SpellWand.held(Minecraft.getInstance().player);
        var item=wand==null ? Magic.WAND.get() : (net.minecraft.world.item.Item)wand;
        var theme=ui.items().get(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item));
        var playerData=ClientPlayerData.current().orElse(null);
        var layout=ui.layout();
        var settings=wand==null ? null : wand.settings(SpellVisuals.state);
        var abilities=Ability.values();
        int count=wand==null ? abilities.length : wand.book().skills().size();
        if (count==0) return;
        int selected=wand==null ? data.selected().ordinal() : Math.floorMod(settings.getInt("selected"),count);
        var window=layout.window(count,selected);
        int left=x+window.inset(), cy=bottom-34;
        int rim=theme==null ? color("rim") : theme.primary();
        int base=theme==null ? color("ink") : theme.shadow();
        int accent=theme==null ? color("mana") : theme.accent();
        int light=theme==null ? color("gold") : theme.light();
        boolean core=wand!=null && ForgeGear.core(ForgeGear.wand(Minecraft.getInstance().player));
        if(core){
            rim=0xffda7338; base=0xff24132d; accent=0xffff7130; light=0xffffec8a;
        }
        int highlight=now<flashEnd ? accent : light;
        for (int i=window.first();i<window.first()+window.count();i++) {
            Slot slot;
            if (wand==null) {
                var a=abilities[i];
                slot=new Slot(a.id(),i,AffinityScaling.mana(playerData,a.affinity(),a.cost()),
                        AffinityScaling.cooldownWithPassives(playerData,a.affinity(),a.cooldown()),data.ready(a),a.title());
            } else {
                var a=wand.book().slot(i);
                var gear=ForgeGear.wand(Minecraft.getInstance().player);
                slot=new Slot(a.id(),a.glyph(),AffinityScaling.mana(playerData,a.affinity(),ForgeGear.reduce(gear,"mana_cost",a.mana())),
                        AbilityNumbers.cooldown(playerData,gear,a.affinity(),a.cooldown()),
                        settings.getLong(a.id()),SpellWand.title(a));
            }
            boolean active=i==selected;
            int box=active ? layout.selected() : layout.cell();
            int cx=left+box/2;
            if (theme!=null) {
                if(core){
                    frame(g,left-2,cy-box/2-2,box+4,box+4,active?light:rim,base,base);
                    diamond(g,left+box/2,cy-box/2-2,active?light:accent);
                }
                g.blit(active ? theme.selected() : theme.motif(),left,cy-box/2,box,box,0f,0f,40,40,40,40);
            } else {
                frame(g,left,cy-box/2,box,box,active ? highlight : rim,rim,base);
            }
            int size=box*layout.iconPercent()/100;
            drawSkill(g,theme,slot,cx-size/2,cy-size/2,size,slot.ready()-now,
                    data.mana()<data.cost(slot.cost(),playerData));
            if (active) {
                int width=layout.width(), center=x+width/2;
                frame(g,x,bottom-14,width,14,rim,base,base);
                g.fill(cx-5,bottom-14,cx+5,bottom-13,highlight);
                g.fill(cx-2,bottom-13,cx+2,bottom-12,accent);
                centered(g,slot.title(),center,bottom-11,width-14,highlight);
                if (window.first()>0) centered(g,Component.literal("‹"),x+5,bottom-11,6,light);
                if (window.first()+window.count()<count)
                    centered(g,Component.literal("›"),x+width-5,bottom-11,6,light);
            }
            left+=box+layout.gap();
        }
    }

    static boolean guideIcon(GuiGraphics g,net.minecraft.world.item.Item item,Component title,int x,int y){
        if(!(title.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text))return false;
        String key=text.getKey();
        if(item instanceof FormItem token){
            var form=token.definition();
            var skill=form.normal();
            if(skill==null || !key.equals(skill.label())){
                skill=form.skills().stream().filter(k->key.equals(k.label())).findFirst().orElse(null);
            }
            if(skill==null)return false;
            formIcon(g,form.theme(),skill.icon(),x+8,y+8,16,0,0,false);
            return true;
        }
        if(ui==null || !key.startsWith("ability.solarion."))return false;
        var theme=ui.items().get(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item));
        var icon=theme==null?null:theme.icons().get(key.substring("ability.solarion.".length()));
        if(icon!=null){
            g.blit(icon,x,y,16,16,0f,0f,24,24,24,24);
            return true;
        }
        if(item instanceof SpellUser wand){
            var spell=wand.book().normal();
            if(spell==null || !key.equals(AbilityCatalog.spellKey(spell))){
                spell=wand.book().skills().stream().filter(s->key.equals(AbilityCatalog.spellKey(s))).findFirst().orElse(null);
            }
            if(spell==null)return false;
            g.blit(SKILLS,x,y,16,16,spell.glyph()*24f,0f,24,24,120,24);
            return true;
        }
        return false;
    }

    private static void drawSkill(GuiGraphics g,AbilityUi.Theme theme,Slot slot,int x,int y,int size,
                                  long remaining,boolean low) {
        var icon=theme==null ? null : theme.icons().get(slot.id());
        if (icon!=null) g.blit(icon,x,y,size,size,0f,0f,24,24,24,24);
        else g.blit(SKILLS,x,y,size,size,slot.glyph()*24f,0f,24,24,120,24);
        int shade=(theme==null ? color("ink") : theme.shadow()) & 0xffffff;
        if (remaining>0) {
            int mask=Math.max(1,pixels(size,remaining,Math.max(1,slot.delay())));
            int edge=theme==null ? color("lavender") : theme.cooldown();
            g.fill(x,y,x+size,y+mask,0x71000000 | shade);
            for (int i=0;i<size;i+=4)
                g.fill(x+i,y+mask-1,x+Math.min(size,i+3),y+mask,edge);
        }
        if (low) {
            int tint=theme==null ? color("rose") : theme.lowMana();
            g.fill(x,y,x+size,y+size,0x49000000 | shade);
            int dx=x+size-2, dy=y+size-3;
            g.fill(dx-3,dy-4,dx+4,dy+4,0xee000000 | shade);
            g.fill(dx,dy-3,dx+1,dy+3,tint);
            g.fill(dx-1,dy-1,dx+2,dy+3,tint);
            g.fill(dx-2,dy,dx+3,dy+2,tint);
            g.fill(dx-1,dy,dx,dy+1,0xffffffff);
        }
    }

    static boolean showRefill() {
        var state=FormClient.state();
        return state!=null && state.duration()>0 && FormClient.definition().theme().supplies() && !state.consumable().isEmpty();
    }

    static void spiritBar(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        var state=FormClient.state();
        if(!visible() || state==null || state.slots().isEmpty()) return;
        gui.setupOverlayRenderState(true,false);
        var theme=FormClient.definition().theme();
        int count=state.slots().size(), cx=width/2, y=height-23;
        // Reserve the left status emblem and the mirrored space on the right.
        int available=Math.max(48,width-2*(compact(width)?85:118));
        int cell=42;
        int visible=Math.max(1,Math.min(count,(available+4)/(cell+4)));
        int start=FormDefinitions.firstVisible(FormClient.selected(),visible,count);
        int span=visible*(cell+4)-4,left=cx-span/2;
        long now=Minecraft.getInstance().level.getGameTime();
        var magic=ClientPlayerData.magic;
        for(int j=0;j<visible;j++) {
            int i=start+j, x=left+j*(cell+4);
            boolean selected=i==FormClient.selected();
            var slot=state.slots().get(i);
            frame(g,x,y,cell,22,selected?theme.selected():theme.edge(),selected?theme.light():theme.base(),color("ink"));
            if(selected) g.fill(x+4,y+19,x+cell-4,y+21,theme.selected());
            formIcon(g,theme,slot.icon(),x+12,y+10,18,slot.ready()-now,slot.delay(),
                    magic!=null&&magic.mana()<magic.cost(slot.mana(),ClientPlayerData.current().orElse(null)));
            centered(g,Component.literal(Integer.toString(i+1)),x+cell-10,y+6,16,theme.text());
        }
        if(!theme.motif().isEmpty()) {
            var motif=ResourceLocation.tryParse(theme.motif());
            g.blit(motif,left-24,y,24,22,0f,0f,36,32,72,32);
            g.blit(motif,left+span,y,24,22,36f,0f,36,32,72,32);
        }
        if(start>0) centered(g,Component.literal("‹"),left-9,y+6,10,theme.selected());
        if(start+visible<count) centered(g,Component.literal("›"),left+span+9,y+6,10,theme.selected());
        if(showRefill()) {
            int x=width-setting("inset")-42, top=height-setting("inset")-18;
            centered(g,Component.translatable("form.solarion.refill_key",Gamepad.icons()?PadHints.button(PadConfig.Action.FORM_REFILL):MagicClient.REFILL.getTranslatedKeyMessage()),
                    x+21,top-11,42,theme.text());
            g.renderItem(CraftPanel.stack(state.consumable()),x,top);
            centered(g,Component.literal(Integer.toString(state.supplies())),x+30,top+4,24,theme.text());
        }
    }

    private static java.util.UUID titleSession;
    private static Component title;
    private static long titleEnd;

    static void castTitle(java.util.UUID session,int slot) {
        var state=FormClient.state();
        if(state==null || !session.equals(state.session()) || slot<0 || slot>=state.slots().size()) return;
        titleSession=session;
        title=Component.translatable(state.slots().get(slot).label());
        titleEnd=Minecraft.getInstance().level.getGameTime()+setting("castTitleTicks");
    }

    private static void drawTitle(GuiGraphics g,Form.View state,int width,long now,float partial,int speechBottom) {
        if(!state.session().equals(titleSession) || now>=titleEnd) return;
        var theme=FormClient.definition().theme();
        var font=Minecraft.getInstance().font;
        int span=Math.min(width-64,font.width(title)+26);
        int x=(width-span)/2, y=Math.max(9,Math.max(speechBottom,MarkingClient.overlayBottom())+4);
        float fade=Mth.clamp((titleEnd-now-partial)/5f,0,1);
        if(fade<.03f) return;
        int alpha=(int)(fade*255)<<24;
        g.fill(x,y,x+span,y+16,(theme.base()&0xffffff)|((int)(fade*190)<<24));
        int line=(theme.accent()&0xffffff)|alpha;
        g.fill(x+4,y+15,x+span-4,y+16,line);
        diamond(g,x,y+8,line);
        diamond(g,x+span,y+8,line);
        centered(g,title,width/2,y+4,span-12,(theme.text()&0xffffff)|alpha);
    }

    private static void formIcon(GuiGraphics g,FormDefinitions.Theme theme,int index,int cx,int cy,int size,
                                 long remaining,int delay,boolean shortMana) {
        int left=cx-size/2, top=cy-size/2;
        int columns=theme.atlasWidth()/theme.iconSize();
        if(index>=0 && index<columns*(theme.atlasHeight()/theme.iconSize()))
            g.blit(ResourceLocation.tryParse(theme.atlas()),left,top,size,size,index%columns*(float)theme.iconSize(),
                    index/columns*(float)theme.iconSize(),theme.iconSize(),theme.iconSize(),theme.atlasWidth(),theme.atlasHeight());
        if(remaining>0) {
            int mask=pixels(size,remaining,Math.max(1,delay));
            g.fill(left,top,left+size,top+mask,0xb30a0b23);
            g.fill(left,top+mask-1,left+size,top+mask,theme.accent());
        }
        if(shortMana) {
            g.fill(left,top,left+size,top+size,0x48150925);
            icon(g,7,left+size-9,top+size-9,10);
        }
    }

    private static void spirit(GuiGraphics g,Form.View state,long now,int x,int bottom,boolean small) {
        boolean charging=state==null;
        var def=charging?((FormItem)mantle().getItem()).definition():FormClient.definition();
        var theme=def.theme();
        var gauge=charging?def.gauge().get():null;
        boolean unlimited=!charging && state.duration()<0;
        long remaining=charging?FormItem.charge(mantle()):unlimited?state.charge():Math.max(0,state.end()-now);
        int max=charging?gauge.capacity():unlimited?state.capacity():state.duration();
        boolean ready=charging && remaining>=gauge.cost();
        int w=small?56:78, y=bottom-22;
        frame(g,x,y,w,22,ready?theme.selected():theme.edge(),theme.light(),theme.base());
        if(charging) g.renderItem(mantle(),x+3,y+3);
        else formIcon(g,theme,theme.emblem(),x+11,y+11,18,0,1,false);
        int left=x+22, track=w-26;
        g.fill(left,y+15,left+track,y+18,color("track"));
        g.fill(left,y+15,left+pixels(track,remaining,max),y+18,ready?theme.selected():theme.accent());
        if(charging && gauge.cost()<max) diamond(g,left+pixels(track,gauge.cost(),max),y+16,theme.selected());
        centered(g,charging || unlimited?Component.translatable("hud.solarion.value",remaining,max)
                :Component.translatable("hud.solarion.time",(remaining+19)/20),left+track/2,y+4,track,theme.text());
    }

    private static boolean compact(int width) {
        return width/2 - 120 < 110 + setting("inset");
    }

    private static int bottomOffset(int width) {
        // On small windows reserve the offhand slot and the hotbar attack indicator.
        return compact(width) && width/2-120 < 60 + setting("inset") ? 26 : setting("inset");
    }

    private static net.minecraft.world.item.ItemStack mantle() {
        var player = Minecraft.getInstance().player;
        return player.getMainHandItem().getItem() instanceof FormItem ? player.getMainHandItem() : player.getOffhandItem();
    }

    private static boolean showCharge() {
        var p = Minecraft.getInstance().player;
        return p.getMainHandItem().getItem() instanceof FormItem || p.getOffhandItem().getItem() instanceof FormItem;
    }

    private static boolean equipped() {
        return FormClient.active() || showCharge() || Magic.holding(Minecraft.getInstance().player);
    }

    private static long scanEnd;

    static void scan() {
        scanEnd = Minecraft.getInstance().level.getGameTime()+setting("scanTicks");
    }

    private static void reticle(GuiGraphics g, int x, int y, float remaining) {
        float life = remaining/setting("scanTicks");
        for (int i=0; i<16; i++) {
            double angle = Math.PI*i/8;
            double radius = 9+16*(1-life*life);
            int dx = (int)Math.round(radius*Math.cos(angle)), dy = (int)Math.round(radius*Math.sin(angle));
            int tint = (color(i%4==0 ? "gold" : "mana")&0xffffff) | ((int)(255*life)<<24);
            if (i%4==0) diamond(g,x+dx,y+dy,tint);
            else g.fill(x+dx,y+dy,x+dx+1,y+dy+1,tint);
        }
    }

    static void abilities(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        if (!visible() || Minecraft.getInstance().screen instanceof ChatScreen) return;
        gui.setupOverlayRenderState(true, false);
        int x = setting("inset"), bottom = height-bottomOffset(width);
        long now = Minecraft.getInstance().level.getGameTime();
        var state = FormClient.state();
        int speechBottom=AnnaSpeech.draw(g, width);
        if (now<scanEnd) reticle(g,width/2,height/2,scanEnd-now-partial);
        if (state!=null) {
            spirit(g,state,now,x,height-setting("inset"),compact(width));
            drawTitle(g,state,width,now,partial,speechBottom);
        }
        else {
            boolean wand = Magic.holding(Minecraft.getInstance().player) && ClientPlayerData.magic!=null;
            if (wand && ui!=null) {
                // Above the offhand, the limiting edge becomes the left end of the HP bar.
                int available=width/2-(bottom>=height-setting("inset") ? 120 : 92)-x-2;
                float scale=Math.min(1f,Math.max(1,available)/(float)ui.layout().width());
                g.pose().pushPose();
                g.pose().translate(x,bottom,0);
                g.pose().scale(scale,scale,1);
                wand(g,ClientPlayerData.magic,now,0,0);
                g.pose().popPose();
            }
            if (showCharge()) spirit(g,null,now,x,wand ? bottom-56 : bottom,compact(width));
        }
        int top = height-reserved(width);
        if (state == null) {
            var item = CastleRewards.Summoner.held(Minecraft.getInstance().player);
            int count = item == null ? 0 : Atlas.data.getInt(item.hudKey());
            if (count > 0) {
                var key = Gamepad.icons() ? PadHints.button(PadConfig.Action.FORM_END)
                        : MagicClient.DISMISS.getTranslatedKeyMessage();
                banner(g, Component.translatable("hud.solarion.dismiss", key, count), x, top, width, color("current"));
                top -= 20;
            }
        }
        if (now<warningEnd) banner(g, warning, x, top, width, color("rose"));
        else if (now<noticeEnd) banner(g, notice, x, top, width, color("current"));
    }

    private static int reserved(int width) {
        boolean both = !FormClient.active() && showCharge() && Magic.holding(Minecraft.getInstance().player);
        int space=equipped() ? bottomOffset(width)+58+(both ? 56 : 0) : 65;
        if(Minecraft.getInstance().gui instanceof ForgeGui gui)
            space=Math.max(space,Math.max(gui.leftHeight,gui.rightHeight));
        return space;
    }

    private static void banner(GuiGraphics g, Component message, int x, int bottom, int width, int tint) {
        var font = Minecraft.getInstance().font;
        var lines = font.split(message, Math.min(228, width-2*x-12));
        int top = bottom-lines.size()*11-5;
        int length = lines.stream().mapToInt(font::width).max().orElse(0);
        frame(g, x, top, length+12, bottom-top, tint, color("well"), color("ink"));
        for (int i=0; i<lines.size(); i++) g.drawString(font,lines.get(i),x+6,top+3+i*11,tint);
    }

    @SubscribeEvent public static void chat(CustomizeGuiOverlayEvent.Chat event) {
        var mc = Minecraft.getInstance();
        if (!visible() || mc.screen instanceof ChatScreen) return;
        int width = event.getWindow().getGuiScaledWidth();
        long now = mc.level.getGameTime();
        var message = now<warningEnd ? warning : now<noticeEnd ? notice : null;
        int extra = message == null ? 0 :
                mc.font.split(message, Math.min(228, width-2*setting("inset")-12)).size()*11+8;
        int limit = event.getWindow().getGuiScaledHeight()-reserved(width)-extra;
        event.setPosY(Math.min(event.getPosY(),limit));
    }
}
