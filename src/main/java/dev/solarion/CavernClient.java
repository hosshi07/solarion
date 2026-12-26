package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import dev.solarion.StoneCave.Resident;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class CavernClient {
    private static long echoEnd;
    private static float intensity;
    private static java.lang.ref.WeakReference<ClientLevel> echoWorld=new java.lang.ref.WeakReference<>(null);
    static void resonate(ClientLevel level,float progress){
        if(echoWorld.get()!=level) echoWorld=new java.lang.ref.WeakReference<>(level);
        echoEnd=level.getGameTime()+25;
        intensity=.15f+.85f*progress;
    }
    private static float echo(){
        var level=Minecraft.getInstance().level;
        return echoWorld.get()!=level || level==null ? 0 :
                intensity*Mth.clamp((echoEnd-level.getGameTime())/20f,0,1);
    }

    private static boolean inside(ViewportEvent e){
        var world=Minecraft.getInstance().level;
        return world!=null && e.getCamera().getFluidInCamera()==FogType.NONE &&
                world.getBiome(e.getCamera().getBlockPosition()).is(Cavern.KEY);
    }
    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor event){
        if(inside(event)){
            float t=echo();
            event.setRed(.115f+t*.23f);
            event.setGreen(.235f-t*.1f);
            event.setBlue(.39f+t*.15f);
        }
    }
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event){
        if(!inside(event) || event.getMode()!=FogRenderer.FogMode.FOG_TERRAIN) return;
        float end=Math.min(Cavern.CFG.fogDistance(),event.getFarPlaneDistance())*(1-.32f*echo());
        event.setNearPlaneDistance(end*.1f);
        event.setFarPlaneDistance(end);
        event.setCanceled(true);
    }

    @Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent public static void setup(FMLClientSetupEvent event){
            event.enqueueWork(()->{
                ItemBlockRenderTypes.setRenderLayer(StoneCave.SOURCE.get(),RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(StoneCave.FLOW.get(),RenderType.translucent());
            });
        }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
            StoneCave.MOBS.forEach((id,type)->event.registerEntityRenderer(type.get(),ctx->
                    new MobRenderer<Resident,Body>(ctx,new Body(id.equals("shard_beetle")),.45f){
                        final ResourceLocation skin=Meadow.id("textures/entity/"+id+".png");
                        @Override public ResourceLocation getTextureLocation(Resident e){return skin;}
                        @Override protected int getBlockLightLevel(Resident e,BlockPos pos){return Math.max(9,super.getBlockLightLevel(e,pos));}
                    }));
        }
    }
    private static final class Body extends HierarchicalModel<Resident> {
        final ModelPart root;
        final boolean beetle;
        Body(boolean beetle){
            this.beetle=beetle;
            var mesh=new MeshDefinition();
            var base=mesh.getRoot();
            var body=CubeListBuilder.create();
            if(beetle){
                body.addBox(-6,-4,-7,12,7,14).texOffs(0,24).addBox(-4,-3,-10,8,5,4);
                for(int side:new int[]{-1,1}){
                    body.texOffs(64,0).addBox(side*3-2.5f,-6,-5,5,3,11)
                        .texOffs(64,22).addBox(side*3-1,-3,-11,2,2,1)
                        .texOffs(0,0).addBox(side*3-1,0,-13,2,2,4);
                    for(int k=-1;k<=1;k++) base.addOrReplaceChild("leg"+side+"_"+k,
                            CubeListBuilder.create().addBox(-1,0,-1,2,6,2),PartPose.offset(side*6,18,k*5));
                }
            }else{
                body.addBox(-4,-6,-3,8,10,6).texOffs(64,0).addBox(-5,-11,-4,10,6,8)
                    .texOffs(0,20).addBox(-4,-10,-4.5f,8,3,1).texOffs(64,22).addBox(-1,-10,-5,2,3,1)
                    .texOffs(64,0).addBox(-2,5,-2,4,4,4);
                for(int side:new int[]{-1,1}){
                    body.texOffs(64,0).addBox(side*4-1,-14,0,2,4,2);
                    base.addOrReplaceChild("arm"+side,CubeListBuilder.create().texOffs(64,0)
                            .addBox(-2,-2,-2,4,5,4).texOffs(0,0).addBox(-2,4,-2,4,5,4),
                            PartPose.offset(side*7,9,0));
                }
            }
            var core=base.addOrReplaceChild("body",body,PartPose.offset(0,beetle?19:13,0));
            core.addOrReplaceChild("gem",CubeListBuilder.create().texOffs(64,16).addBox(-2,-2,-2,4,4,4),
                    PartPose.offsetAndRotation(0,beetle?-7:0,beetle?0:-4,0,0,Mth.PI/4));
            root=LayerDefinition.create(mesh,128,32).bakeRoot();
        }
        @Override public ModelPart root(){return root;}
        @Override public void setupAnim(Resident e,float walk,float strength,float age,float yaw,float pitch){
            var body=root.getChild("body");
            body.getChild("gem").yRot=age*.06f;
            for(int side:new int[]{-1,1}){
                if(beetle) for(int k=-1;k<=1;k++){
                    var leg=root.getChild("leg"+side+"_"+k);
                    leg.zRot=-side*.42f;
                    leg.xRot=side*strength*Mth.sin(walk+k*Mth.PI);
                }else{
                    body.y=13+Mth.sin(age*.13f);
                    var arm=root.getChild("arm"+side);
                    arm.y=9+side*Mth.sin(age*.13f);
                    arm.xRot=-1.6f*Mth.sin(attackTime*Mth.PI);
                    arm.zRot=-side*.22f;
                }
            }
        }
    }
}
