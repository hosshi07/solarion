package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class CrystalGolemClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(StoneCave.GOLEM.get(),ctx->new MobRenderer<CrystalGolem,Body>(ctx,new Body(),1.8f){
            private final ResourceLocation skin=Meadow.id("textures/entity/crystal_golem.png");
            @Override public ResourceLocation getTextureLocation(CrystalGolem mob){return skin;}
            @Override protected int getBlockLightLevel(CrystalGolem mob,BlockPos p){
                return mob.preparing()?15:Math.max(11,super.getBlockLightLevel(mob,p));
            }
        });
    }

    @SubscribeEvent public static void particles(RegisterParticleProvidersEvent e){
        e.registerSpriteSet(StoneCave.RESONANCE.get(),sprites->(type,level,x,y,z,radius,phase,impact)->{
            boolean burst=impact==1;
            if(impact>=2) CavernClient.resonate(level,(float)(impact-2));
            int count=burst?48:32;
            for(int i=1;i<count;i++) Minecraft.getInstance().particleEngine.add(
                    new Shard(level,sprites,x,y,z,radius,phase+i*Math.PI*2/count,burst));
            return new Shard(level,sprites,x,y,z,radius,phase,burst);
        });
    }
    private static final class Shard extends TextureSheetParticle {
        Shard(ClientLevel level,SpriteSet sprites,double x,double y,double z,double r,double angle,boolean burst){
            super(level,x+r*Math.cos(angle),y,z+r*Math.sin(angle));
            pickSprite(sprites);
            lifetime=burst?18:9;
            gravity=burst?1.2f:0;
            quadSize=burst?.65f:.36f;
            yd=burst?.36+random.nextDouble()*.55:.05;
            if(burst){
                xd=Math.cos(angle)*.16;
                zd=Math.sin(angle)*.16;
                roll=oRoll=(float)(angle*.25);
            }
            hasPhysics=false;
        }
        @Override public void tick(){super.tick();alpha=1-(float)age/lifetime;}
        @Override public int getLightColor(float t){return 0xf000f0;}
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    }

    private static final class Body extends HierarchicalModel<CrystalGolem>{
        private final ModelPart root;
        private static CubeListBuilder box(int tone,float x,float y,float z,int w,int h,int d){
            return CubeListBuilder.create().texOffs((tone%2)*128,tone/2*64).addBox(x,y,z,w,h,d);
        }
        private static void shard(PartDefinition parent,String name,float x,float y,float z,int width,int height,float lean){
            var part=parent.addOrReplaceChild(name,box(3,-width*.5f,-height,-width*.5f,width,height,width),
                    PartPose.offsetAndRotation(x,y,z,-.15f,.45f,lean));
            for(int i=1;i<=width/2;i++){
                int w=width-2*i;
                if(w>0) part.addOrReplaceChild("tip"+i,box(i==1?4:5,-w*.5f,-2,-w*.5f,w,2,w),
                        PartPose.offset(0,-height-2*(i-1),0));
            }
        }
        Body(){
            var mesh=new MeshDefinition();
            var base=mesh.getRoot();
            var chest=base.addOrReplaceChild("chest",box(0,-16,-15,-10,32,25,20),PartPose.offset(0,-16,0));
            chest.addOrReplaceChild("waist",box(1,-11,9,-7,22,10,14),PartPose.ZERO);
            chest.addOrReplaceChild("collar",box(2,-18,-17,-11,36,7,22),PartPose.ZERO);
            chest.addOrReplaceChild("socket",box(1,-9,-9,-1,18,18,3),PartPose.offsetAndRotation(0,-3,-12,0,0,Mth.PI/4));
            chest.addOrReplaceChild("core",box(4,-6,-6,-6,12,12,12),PartPose.offsetAndRotation(0,-3,-14,0,0,Mth.PI/4));
            var head=chest.addOrReplaceChild("head",box(1,-9,-13,-9,18,14,16),PartPose.offset(0,-16,-3));
            head.addOrReplaceChild("visor",box(5,-7,-7,-10,14,2,1),PartPose.ZERO);
            head.addOrReplaceChild("crown",box(2,-10,-14,-10,20,6,18),PartPose.ZERO);
            shard(head,"crest",0,-13,-5,6,9,0);
            for(int side:new int[]{-1,1}){
                shard(head,"horn"+side,side*8,-10,0,5,9,side*.42f);
                var arm=chest.addOrReplaceChild("arm"+side,box(1,-7,0,-6,14,28,12),PartPose.offset(side*23,-9,0));
                arm.addOrReplaceChild("shoulder",box(2,-11,-9,-11,22,18,22),PartPose.ZERO);
                arm.addOrReplaceChild("wrist",box(0,-10,18,-10,20,19,20),PartPose.ZERO);
                arm.addOrReplaceChild("band",box(3,-11,20,-11,22,4,22),PartPose.ZERO);
                for(int j=-1;j<=1;j++){
                    arm.addOrReplaceChild("fist"+j,box(1,j*6-2,31,-12,5,8,8),PartPose.ZERO);
                    shard(arm,"spike"+j,j*6,-7,j*4,7,j==0?18:11,side*(.38f+j*.17f));
                    shard(chest,"back"+side+"_"+j,side*(9+j*5),-10,8,8,22-j*3,side*(.28f+j*.19f));
                }
                var leg=base.addOrReplaceChild("leg"+side,box(1,-6,0,-6,12,21,12),PartPose.offset(side*9,0,0));
                leg.addOrReplaceChild("shin",box(0,-7,8,-8,14,12,16),PartPose.ZERO);
                leg.addOrReplaceChild("foot",box(2,-8,17,-12,16,7,20),PartPose.ZERO);
                shard(leg,"knee",side*5,14,-6,5,7,side*.32f);
            }
            root=LayerDefinition.create(mesh,256,192).bakeRoot();
        }
        @Override public ModelPart root(){return root;}
        @Override public void setupAnim(CrystalGolem mob,float step,float amount,float age,float yaw,float pitch){
            var chest=root.getChild("chest");
            var head=chest.getChild("head");
            var core=chest.getChild("core");
            int act=mob.action();
            float p=mob.actionProgress();
            float lift=Mth.sin(mob.raise()*Mth.HALF_PI);
            float strike=Mth.sin(attackTime*Mth.PI);

            chest.y=-16+Mth.sin(age*.09f)*.7f+strike*3-lift*2;
            chest.xRot=.09f+strike*.35f-lift*.18f;
            chest.yRot=0f;
            chest.zRot=0f;
            head.yRot=yaw*Mth.DEG_TO_RAD*.55f;
            head.xRot=pitch*Mth.DEG_TO_RAD*.5f;
            core.yRot=age*.06f+lift*1.5f;

            for(int side:new int[]{-1,1}){
                float stride=Mth.cos(step*.5f)*amount*side;
                var leg=root.getChild("leg"+side);
                leg.xRot=stride;
                var arm=chest.getChild("arm"+side);
                arm.xRot=-stride*.6f-lift*2.55f-strike*.7f;
                arm.yRot=0f;
                arm.zRot=-side*(.14f+lift*.15f);
            }

            if(act==CrystalGolem.ACTION_SWEEP){
                int s=mob.actionSide();
                float ease;
                float snap;
                if(p<0.82f){
                    float u=p/0.82f;
                    ease=u*u*(3f-2f*u);
                    snap=0f;
                }else{
                    ease=1f;
                    float u=(p-0.82f)/0.18f;
                    snap=u*u;
                }
                float post=Mth.sin(attackTime*Mth.PI);
                float whip=Math.max(snap,post);
                chest.y=-16+ease*1.2f+whip*1.8f;
                chest.yRot=s*(-0.65f*ease+1.35f*whip);
                chest.xRot=0.14f+0.26f*whip;
                chest.zRot=s*(0.08f*ease-0.14f*whip);
                head.yRot-=chest.yRot*0.65f;
                core.yRot=age*0.18f+p*2.8f;

                var sweepArm=chest.getChild("arm"+s);
                sweepArm.xRot=-0.35f-1.55f*ease+0.85f*whip;
                sweepArm.yRot=s*(-0.75f*ease+1.25f*whip);
                sweepArm.zRot=s*(0.25f+1.05f*ease-0.45f*whip);

                var offArm=chest.getChild("arm"+(-s));
                offArm.xRot=-0.45f*ease+0.35f*whip;
                offArm.zRot=-s*(0.22f+0.20f*ease);
            }else if(act==CrystalGolem.ACTION_CHARGE_WINDUP){
                float e=p*p*(3f-2f*p);
                chest.y=-13f+3f*e;
                chest.xRot=0.09f+0.48f*e;
                head.xRot=-0.35f*e;
                core.yRot=age*0.25f;
                root.getChild("leg1").xRot=-0.35f*e;
                root.getChild("leg-1").xRot=0.35f*e;
                for(int side:new int[]{-1,1}){
                    var arm=chest.getChild("arm"+side);
                    arm.xRot=0.85f*e;
                    arm.zRot=side*0.38f*e;
                }
            }else if(act==CrystalGolem.ACTION_CHARGE_RUSH){
                chest.y=-11.5f+Math.abs(Mth.sin(age*0.9f))*2.2f;
                chest.xRot=0.56f;
                chest.zRot=Mth.sin(age*0.9f)*0.06f;
                head.xRot=-0.38f;
                core.yRot=age*0.45f;
                for(int side:new int[]{-1,1}){
                    root.getChild("leg"+side).xRot=Mth.sin(age*1.15f)*0.95f*side;
                    var arm=chest.getChild("arm"+side);
                    arm.xRot=0.95f;
                    arm.zRot=side*0.45f;
                }
            }
        }
    }
}
