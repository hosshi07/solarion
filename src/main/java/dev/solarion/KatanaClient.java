package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Solarion.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
final class KatanaClient {
    private static final String POSE="solarion:blade_pose", START="solarion:blade_motion";
    private static final String DASH="solarion:blade_dash", CUT="solarion:blade_cut";
    private static final String FROM="solarion:blade_from", TO="solarion:blade_to", LENGTH="solarion:blade_time";
    private static final int DRAW_TICKS=6, RETURN_TICKS=8;
    private static HorizontalFlash.Dash predicted;
    private static boolean predictedRelease;
    private static ModelResourceLocation model(String suffix) {
        return new ModelResourceLocation(Meadow.id("iron_katana"+suffix),"inventory");
    }
    private static final ModelResourceLocation SHEATH=model("_scabbard");
    private static final ModelResourceLocation[] BLADES={
        model("_drawn"),model("_charge_1"),model("_charge_2"),model("_charge_3")
    };
    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) {
        event.register(SHEATH);
        for(var blade:BLADES) event.register(blade);
    }

    static void receive(Katana.Visual state) {
        var level=Minecraft.getInstance().level;
        if (level==null || !(level.getEntity(state.player()) instanceof AbstractClientPlayer player)) return;
        if (state.stage()==-1 && player==Minecraft.getInstance().player && player.isUsingItem()
                && player.getUseItem().getItem() instanceof Katana) player.stopUsingItem();
        KatanaTrail.sync(player,state);
        var data=player.getPersistentData();
        int next=state.stage()>0 ? state.stage()+1 : state.drawn()?1:0;
        boolean rushing=state.drawn() && state.stage()>0;
        int old=data.getInt(POSE);
        if (next!=old || rushing!=data.getBoolean(DASH) || data.contains(CUT)!=state.finishing()) {
            float from=progress(player,0);
            float target=next==0?0:1;
            int duration=next==0?RETURN_TICKS:DRAW_TICKS;
            if (next>1 && !rushing) {
                // Keep the tip inside the scabbard even at maximum charge.
                var stages=KatanaRules.IRON.stages();
                target=KatanaRules.IRON.chargeReveal()*PULL_END*state.stage()/stages.size();
                duration=state.stage()<stages.size()
                        ? stages.get(state.stage()).ticks()-stages.get(state.stage()-1).ticks()
                        : RETURN_TICKS;
                if (from>target) duration=RETURN_TICKS;
            } else if (rushing) {
                from=target=0;
            } else if (data.contains(CUT) && next==0) {
                from=0; // The dedicated return already seated the blade.
            }
            data.putFloat(FROM,from);
            data.putFloat(TO,target);
            data.putInt(LENGTH,duration);
            data.putInt(START,player.tickCount);
        }
        if (player==Minecraft.getInstance().player) {
            if (rushing && !predictedRelease) predict(player,state.stage());
            if (state.stage()<=0) { predicted=null; predictedRelease=false; }
        }
        if (state.finishing()) data.putInt(CUT,player.tickCount-state.elapsed());
        else data.remove(CUT);
        data.putBoolean(DASH,state.drawn() && state.stage()>0);
        data.putInt(POSE,next);
    }

    private static void predict(net.minecraft.world.entity.player.Player p,int stage) {
        var stack=p.getMainHandItem();
        if (!stack.is(Magic.IRON_KATANA.get()) || stage<1 || stage>KatanaRules.IRON.stages().size()) return;
        predicted=new HorizontalFlash.Dash(p,(Katana)stack.getItem(),stack,KatanaRules.IRON.stages().get(stage-1));
        predictedRelease=true;
    }

    private static boolean advancing(AbstractClientPlayer p) {
        return p.getPersistentData().getBoolean(DASH) || (p==Minecraft.getInstance().player && predictedRelease);
    }

    private static float finishAge(AbstractClientPlayer p,float partial) {
        var data=p.getPersistentData();
        return data.contains(CUT)?p.tickCount-data.getInt(CUT)+partial:-1;
    }

    private static float progress(AbstractClientPlayer p,float partial) {
        var data=p.getPersistentData();
        if (advancing(p)) return 0;
        if (data.contains(CUT)) return KatanaRules.IRON.finish().extension(finishAge(p,partial));
        if (!data.contains(START)) return 0;
        float t=Mth.clamp((p.tickCount-data.getInt(START)+partial)/Math.max(1,data.getInt(LENGTH)),0,1);
        return Mth.lerp(t*t*(3-2*t),data.getFloat(FROM),data.getFloat(TO));
    }

    // Both views slide along the saya first, then pivot the blade clear of the opening.
    private static final float PULL_END=.59f;
    private static float pull(float t) { return Math.min(1,t/PULL_END); }
    private static float turn(float t) {
        float u=Mth.clamp((t-KatanaRules.Finish.SEATED_TIP)/(1-KatanaRules.Finish.SEATED_TIP),0,1);
        return u*u*(3-2*u);
    }

    // The origin of both meshes is the mouth of the scabbard, just above the guard.
    private static void piece(PoseStack pose, MultiBufferSource buffers, int light,
                              ItemStack item, ModelResourceLocation part, float scale) {
        var mc=Minecraft.getInstance();
        pose.pushPose();
        pose.scale(scale,scale,scale);
        pose.translate(0,8.14/16,0);
        mc.getItemRenderer().render(item,ItemDisplayContext.NONE,false,pose,buffers,light,
                OverlayTexture.NO_OVERLAY,mc.getModelManager().getModel(part));
        pose.popPose();
    }

    @SubscribeEvent public static void layer(EntityRenderersEvent.AddLayers event) {
        for (String skin:event.getSkins()) {
            if (!(event.getSkin(skin) instanceof PlayerRenderer renderer)) continue;
            renderer.addLayer(new RenderLayer<>(renderer) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light,
                        AbstractClientPlayer p,float limb,float amount,float partial,float age,float yaw,float pitch) {
                    var item=p.getMainHandItem();
                    if (!item.is(Magic.IRON_KATANA.get()) || p.isInvisible() || FormClient.transformed(p.getUUID())) return;
                    var body=getParentModel();
                    var hip=new PoseStack();
                    body.body.translateAndRotate(hip);
                    hip.translate(.36,.63,-.22);
                    hip.mulPose(Axis.YP.rotationDegrees(14));
                    hip.mulPose(Axis.XP.rotationDegrees(77));
                    hip.mulPose(Axis.YP.rotationDegrees(-90));
                    pose.pushPose();
                    var a=hip.last().pose();
                    var origin=a.getTranslation(new Vector3f());
                    var sheathRotation=a.getUnnormalizedRotation(new Quaternionf());
                    pose.translate(origin.x,origin.y,origin.z);
                    pose.mulPose(sheathRotation);
                    piece(pose,buffers,light,item,SHEATH,.74f);
                    pose.popPose();

                    int state=advancing(p)?0:p.getPersistentData().getInt(POSE);
                    float t=progress(p,partial);
                    float ageSinceCut=finishAge(p,partial);
                    float wrist=KatanaRules.IRON.finish().wrist(ageSinceCut);
                    float sweep=KatanaRules.IRON.finish().sweep(ageSinceCut);
                    var hand=new PoseStack();
                    body.translateToHand(HumanoidArm.RIGHT,hand);
                    hand.translate(-.0625,.62,-.125);
                    hand.mulPose(Axis.YP.rotationDegrees(state>1?48:16-85*sweep+25*wrist));
                    hand.mulPose(Axis.XP.rotationDegrees(state>1?-113:-100));
                    hand.mulPose(Axis.YP.rotationDegrees(90+130*wrist));
                    var b=hand.last().pose();
                    float turn=turn(t);
                    var pos=origin.add(sheathRotation.transform(new Vector3f(0,-1.23f*pull(t),0)))
                            .lerp(b.getTranslation(new Vector3f()),turn);
                    var rotation=sheathRotation.slerp(b.getUnnormalizedRotation(new Quaternionf()),turn);
                    pose.pushPose();
                    pose.translate(pos.x,pos.y,pos.z);
                    pose.mulPose(rotation);
                    piece(pose,buffers,light,item,BLADES[Math.max(0,state-1)],.74f);
                    pose.popPose();
                }
            });
        }
    }

    @Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
    public static class Input {
        @SubscribeEvent public static void release(net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Stop event) {
            var p=Minecraft.getInstance().player;
            if (p==null || event.getEntity()!=p || p.getMainHandItem()!=event.getItem()
                    || !event.getItem().is(Magic.IRON_KATANA.get()) || p.isPassenger() || !p.isAlive()) return;
            int stage=p.getPersistentData().getInt(POSE)-1;
            if (!predictedRelease && stage>0) predict(p,stage);
        }
        @SubscribeEvent public static void move(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
            if (event.phase!=net.minecraftforge.event.TickEvent.Phase.END || predicted==null) return;
            var p=Minecraft.getInstance().player;
            if (event.player!=p) return;
            if (p.isPassenger() || !p.isAlive() || p.isSpectator() || !p.getMainHandItem().is(Magic.IRON_KATANA.get())
                    || predicted.interrupted(p) || predicted.advance(p)) predicted=null;
        }
        @SubscribeEvent public static void dashFov(ComputeFovModifierEvent event) {
            // Follow vanilla camera easing and respect the player's FOV effects setting.
            var mc=Minecraft.getInstance();
            if (event.getPlayer()==mc.player && mc.player!=null && mc.player.getPersistentData().getBoolean(DASH))
                event.setNewFovModifier(event.getNewFovModifier()*(1+KatanaRules.IRON.dashFovBoost()*mc.options.fovEffectScale().get().floatValue()));
        }
        @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            predicted=null;
            predictedRelease=false;
        }
        @SubscribeEvent public static void hand(RenderHandEvent e) {
            var p=Minecraft.getInstance().player;
            if (p==null || FormClient.active() || e.getHand()!=InteractionHand.MAIN_HAND
                    || !e.getItemStack().is(Magic.IRON_KATANA.get()) || !p.getMainHandItem().is(Magic.IRON_KATANA.get())) return;
            e.setCanceled(true);
            var pose=e.getPoseStack();
            int state=advancing(p)?0:p.getPersistentData().getInt(POSE);
            float t=progress(p,e.getPartialTick());
            float turn=turn(t);
            float ageSinceCut=finishAge(p,e.getPartialTick());
            float sweep=KatanaRules.IRON.finish().sweep(ageSinceCut);
            float wrist=KatanaRules.IRON.finish().wrist(ageSinceCut);
            float swing=state==1 && ageSinceCut<0 ? Mth.sin(Mth.PI*e.getSwingProgress())*turn : 0;
            boolean charge=state>1;
            // Vanilla equip progress dips on every attack. The belt must remain fixed.
            var belt=new Quaternionf().rotateZ(128*Mth.DEG_TO_RAD)
                    .rotateX(42*Mth.DEG_TO_RAD).rotateY(-58*Mth.DEG_TO_RAD);
            var mouth=new Vector3f(-.435f,-.327f,-.84f);
            pose.pushPose();
            pose.translate(mouth.x,mouth.y,mouth.z);
            pose.mulPose(belt);
            piece(pose,e.getMultiBufferSource(),e.getPackedLight(),e.getItemStack(),SHEATH,.5f);
            pose.popPose();

            pose.pushPose();
            var grip=mouth.add(belt.transform(new Vector3f(0,-.85f*pull(t),0)));
            grip.lerp(new Vector3f(charge?.39f:.455f,charge?-.29f:-.245f,-.80f),turn);
            // Follow through across the body, turn the edge out, then bring the tip to the mouth.
            pose.translate(grip.x-.22*swing-.42*sweep-.12*wrist,grip.y+.055*swing+.14*sweep+.08*wrist,
                    grip.z-.12*Mth.sin(Mth.PI*turn)-.08*swing-.14*sweep);
            float angle=charge?65:10;
            var raised=new Quaternionf().rotateZ((angle+54*swing+82*sweep+50*wrist)*Mth.DEG_TO_RAD)
                    .rotateX((-18-18*swing-21*wrist)*Mth.DEG_TO_RAD).rotateY((-55+130*wrist)*Mth.DEG_TO_RAD);
            pose.mulPose(belt.slerp(raised,turn));
            // Match the curved spine to the mouth while the tip is still inside.
            float bend=pull(t)*(1-turn);
            pose.translate(.08*bend*bend,0,0);
            pose.mulPose(Axis.ZP.rotationDegrees(11*bend));
            piece(pose,e.getMultiBufferSource(),e.getPackedLight(),e.getItemStack(),
                    BLADES[Math.max(0,state-1)],.50f);
            pose.popPose();
        }

        @SubscribeEvent public static void pressed(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
            var p=Minecraft.getInstance().player;
            if (p!=null && event.isUseItem() && event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND
                    && p.getMainHandItem().getItem() instanceof Katana blade && p.getCooldowns().isOnCooldown(blade))
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("katana.solarion.cooldown"),true);
        }
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(Magic.IRON_KATANA.get(),Meadow.id("blade_pose"),
            (stack,level,entity,seed)->{
                // The player layer draws both parts. The belt variant hides only vanilla hand transforms.
                return entity instanceof AbstractClientPlayer && stack==entity.getMainHandItem()?5:0;
            }));
    }
}
