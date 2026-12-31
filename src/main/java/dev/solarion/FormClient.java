package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class FormClient {
    @FunctionalInterface interface Renderer {void render(RenderPlayerEvent.Pre event,ResourceLocation texture);}
    @FunctionalInterface interface Aura {void render(RenderPlayerEvent.Pre event,FormDefinitions.Definition definition);}
    private static final Map<String,Renderer> RENDERERS=new HashMap<>();
    private static final Map<String,Aura> AURAS=new HashMap<>();
    @FunctionalInterface interface Movement { void apply(net.minecraft.client.player.LocalPlayer p,FormDefinitions.Part part,float original); }
    private static final Map<String,Movement> MOVEMENT=new HashMap<>();
    private static final Map<UUID,Form.View> VIEWS=new HashMap<>();
    private static final Set<String> WARNED=new HashSet<>();
    private static int selected;
    private static float originalStep=.6f;
    private static boolean stepCaptured;
    private static SpiritModel model;

    static void registerRenderer(String id,Renderer renderer) {
        if(RENDERERS.putIfAbsent(id,renderer)!=null) throw new IllegalArgumentException("Duplicate model "+id);
    }
    static void registerAura(String id,Aura aura) {
        if(AURAS.putIfAbsent(id,aura)!=null) throw new IllegalArgumentException("Duplicate aura "+id);
    }
    static void registerMovement(String id,Movement movement) {
        if(MOVEMENT.putIfAbsent(id,movement)!=null) throw new IllegalArgumentException("Duplicate movement "+id);
    }
    static void setup() {
        registerRenderer("solarion:star_spirit",(event,texture)->{
            if(model==null) model=new SpiritModel();
            model.render(event,texture);
        });
        registerAura("solarion:none",(e,d)->{});
        registerMovement("solarion:dash_float",(p,part,original)->{
            if(p.isSprinting() && !p.isInWaterOrBubble() && !p.isInLava() && !p.isFallFlying()
                    && !p.isPassenger() && !p.getAbilities().flying)
                p.setMaxUpStep(Math.max(original,(float)part.tertiary()));
        });
        for(var item:ForgeRegistries.ITEMS.getValues()) if(item instanceof FormItem form) {
            ItemProperties.register(form,Meadow.id("full"),(stack,world,entity,seed)->
                    FormItem.charge(stack)>=form.definition().gauge().get().capacity()?1:0);
            ItemProperties.register(form,Meadow.id("charge"),(stack,world,entity,seed)->
                    (float)FormItem.charge(stack)/form.definition().gauge().get().capacity());
            ItemProperties.register(form,Meadow.id("animation"),(stack,world,entity,seed)->
                    world!=null && FormItem.charge(stack)>=form.definition().gauge().get().capacity()?(world.getGameTime()%20)/20f:0);
        }
    }

    static void receive(Form.View view) {
        var p=Minecraft.getInstance().player;
        var previous=VIEWS.get(view.id());
        if(view.active()) VIEWS.put(view.id(),view); else VIEWS.remove(view.id());
        if(p!=null && view.id().equals(p.getUUID())) {
            if(previous==null || !previous.session().equals(view.session()) || !view.active()) selected=0;
            else selected=Math.min(selected,Math.max(0,view.slots().size()-1));
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {VIEWS.clear();selected=0;stepCaptured=false;}
    static boolean transformed(UUID id) {return VIEWS.containsKey(id);}
    static boolean active() {return state()!=null;}
    static Form.View state() {
        var p=Minecraft.getInstance().player;
        return p==null?null:VIEWS.get(p.getUUID());
    }
    static FormDefinitions.Definition definition() {return FormDefinitions.get(state().definition());}
    static int selected() {return selected;}
    static void cycle(int direction) {
        var view=state();
        if(view!=null&&!view.slots().isEmpty()) selected=FormDefinitions.wrap(selected,direction,view.slots().size());
    }
    static void request(int slot) {
        var state=state();
        if(state!=null) PlayerSync.cast(state.session(),slot);
    }
    @SubscribeEvent public static void player(RenderPlayerEvent.Pre e) {
        var p=e.getEntity();
        var view=VIEWS.get(p.getUUID());
        if(view==null) return;
        var def=FormDefinitions.get(view.definition());
        var renderer=RENDERERS.get(def.model());
        if(renderer==null) {
            if(WARNED.add(def.model())) Solarion.LOGGER.warn("Missing form renderer {}",def.model());
            return;
        }
        e.setCanceled(true);
        if(p.isInvisibleTo(Minecraft.getInstance().player)) return;
        renderer.render(e,ResourceLocation.tryParse(def.texture()));
        var aura=AURAS.get(def.aura());
        if(aura!=null) aura.render(e,def);
    }
    @SubscribeEvent public static void hands(RenderHandEvent e) {if(active()) e.setCanceled(true);}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        var mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.START || mc.level==null || mc.player==null) return;
        if(!active()) {
            if(stepCaptured) {mc.player.setMaxUpStep(originalStep);stepCaptured=false;}
            return;
        }
        if(!stepCaptured) {originalStep=mc.player.maxUpStep();stepCaptured=true;}
        mc.player.setMaxUpStep(originalStep);
        for(var part:definition().parts()) {
            var movement=MOVEMENT.get(part.id());
            if(movement!=null) movement.apply(mc.player,part,originalStep);
        }
        if(mc.screen!=null) return;
        var keys=mc.options;
        for(int i=0;i<keys.keyHotbarSlots.length;i++) {
            while(keys.keyHotbarSlots[i].consumeClick()) if(i<state().slots().size()) selected=i;
        }
        while(keys.keySwapOffhand.consumeClick()) {}
        while(keys.keyDrop.consumeClick()) {}
    }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent e) {
        if(!active() || Minecraft.getInstance().screen!=null) return;
        e.setCanceled(true);
        if(e.getScrollDelta()!=0) cycle(e.getScrollDelta()>0?-1:1);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void input(InputEvent.InteractionKeyMappingTriggered e) {
        var mc=Minecraft.getInstance();
        if(!active() || mc.screen!=null) return;
        if(e.isUseItem() && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult target
                && SummonOrders.handles(mc.player,target.getEntity()))return;
        if(e.isUseItem() && e.getHand()==InteractionHand.MAIN_HAND && !mc.player.isShiftKeyDown()) {
            if(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                    && hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK
                    && Form.canOpen(mc.player,hit.getBlockPos())) return;
            if(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                    && (hit.getEntity() instanceof StorageBloom || hit.getEntity() instanceof WhiteBoxEntity || hit.getEntity() instanceof PurpleBoxEntity)) return;
        }
        e.setCanceled(true);e.setSwingHand(false);
        if(!e.isPickBlock() && e.getHand()==InteractionHand.MAIN_HAND)
            request(e.isAttack() && definition().normal()!=null?Form.NORMAL:selected);
    }
    @SubscribeEvent public static void block(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if(e.getLevel().isClientSide && e.getEntity()==Minecraft.getInstance().player && active())
            e.setUseItem(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }
    @SubscribeEvent public static void item(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
        if(e.getLevel().isClientSide && e.getEntity()==Minecraft.getInstance().player && active()) e.setCanceled(true);
    }
}
