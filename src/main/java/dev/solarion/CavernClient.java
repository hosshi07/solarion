package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import dev.solarion.StoneCave.Resident;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class CavernClient {
    private static final DustParticleOptions AETHER_POOL_MIST =
            new DustParticleOptions(new Vector3f(0.76f, 0.42f, 1.00f), 1.05f);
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

    /** Subtle glowing violet mist & crystal resonance sparkles rising from Aether pools. */
    @SubscribeEvent public static void poolShimmer(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        var player=mc.player;
        if(level==null || player==null || mc.isPaused() || player.tickCount%3!=0) return;
        var bp=player.blockPosition();
        if(!level.getBiome(bp).is(Cavern.KEY)) return;
        var rng=level.random;
        for(int i=0;i<12;i++){
            int dx=rng.nextInt(29)-14;
            int dy=rng.nextInt(11)-6;
            int dz=rng.nextInt(29)-14;
            var p=bp.offset(dx,dy,dz);
            if(level.getFluidState(p).is(StoneCave.SOURCE.get()) && level.isEmptyBlock(p.above())){
                double sx=p.getX()+rng.nextDouble();
                double sy=p.getY()+0.92;
                double sz=p.getZ()+rng.nextDouble();
                if(rng.nextFloat()<0.35f){
                    level.addParticle(StoneCave.RESONANCE.get(),sx,sy+0.1,sz,0,0.035,0);
                }else{
                    level.addParticle(AETHER_POOL_MIST,sx,sy,sz,0,0.025,0);
                }
            }
        }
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
            StoneCave.MOBS.forEach((id,type)->{
                if(id.equals("shard_beetle")){
                    event.registerEntityRenderer(type.get(),ctx->
                            new MobRenderer<Resident,BeetleBody>(ctx,new BeetleBody(),.48f){
                                final ResourceLocation skin=Meadow.id("textures/entity/"+id+".png");
                                @Override public ResourceLocation getTextureLocation(Resident e){return skin;}
                                @Override protected int getBlockLightLevel(Resident e,BlockPos pos){return Math.max(9,super.getBlockLightLevel(e,pos));}
                            });
                }else{
                    final ResourceLocation skin=Meadow.id("textures/entity/"+id+".png");
                    final RenderType glow=RenderType.eyes(Meadow.id("textures/entity/"+id+"_glow.png"));
                    event.registerEntityRenderer(type.get(),ctx->{
                        var r=new MobRenderer<Resident,ElementalModel>(ctx,new ElementalModel(id),.52f){
                            @Override public ResourceLocation getTextureLocation(Resident e){return skin;}
                            @Override protected int getBlockLightLevel(Resident e,BlockPos pos){return Math.max(10,super.getBlockLightLevel(e,pos));}
                        };
                        r.addLayer(new EyesLayer<>(r){
                            @Override public RenderType renderType(){return glow;}
                        });
                        return r;
                    });
                }
            });
        }
    }

    /** Preserved shard beetle model. */
    private static final class BeetleBody extends HierarchicalModel<Resident> {
        final ModelPart root;
        BeetleBody(){
            var mesh=new MeshDefinition();
            var base=mesh.getRoot();
            var body=CubeListBuilder.create()
                    .addBox(-6,-4,-7,12,7,14).texOffs(0,24).addBox(-4,-3,-10,8,5,4);
            for(int side:new int[]{-1,1}){
                body.texOffs(64,0).addBox(side*3-2.5f,-6,-5,5,3,11)
                    .texOffs(64,22).addBox(side*3-1,-3,-11,2,2,1)
                    .texOffs(0,0).addBox(side*3-1,0,-13,2,2,4);
                for(int k=-1;k<=1;k++) base.addOrReplaceChild("leg"+side+"_"+k,
                        CubeListBuilder.create().addBox(-1,0,-1,2,6,2),PartPose.offset(side*6,18,k*5));
            }
            var core=base.addOrReplaceChild("body",body,PartPose.offset(0,19,0));
            core.addOrReplaceChild("gem",CubeListBuilder.create().texOffs(64,16).addBox(-2,-2,-2,4,4,4),
                    PartPose.offsetAndRotation(0,-7,0,0,0,Mth.PI/4));
            root=LayerDefinition.create(mesh,128,32).bakeRoot();
        }
        @Override public ModelPart root(){return root;}
        @Override public void setupAnim(Resident e,float walk,float strength,float age,float yaw,float pitch){
            root.getChild("body").getChild("gem").yRot=age*.06f;
            for(int side:new int[]{-1,1}) for(int k=-1;k<=1;k++){
                var leg=root.getChild("leg"+side+"_"+k);
                leg.zRot=-side*.42f;
                leg.xRot=side*strength*Mth.sin(walk+k*Mth.PI);
            }
        }
    }

    /**
     * Bespoke 256x256 sculpted 3D archetypes for the 4 Magic Stone Cave Elementals:
     * - nature_elemental: gnarled bark mantle, emerald antlers, mossy vine arms, orbiting blossom petals
     * - space_elemental:  midnight astral torso, twin counter-rotating astrolabe rings, rift crescent halo
     * - order_elemental:  alabaster-gold seraph, 6-point golden sun halo, 4 articulated floating light wings
     * - chaos_elemental:  obsidian wraith, curved demon horns, exposed crimson core, 4 floating crown shards
     */
    private static final class ElementalModel extends HierarchicalModel<Resident> {
        private final String kind;
        private final ModelPart root, body, head, core, rightArm, leftArm, orbitA, orbitB;

        ElementalModel(String kind){
            this.kind=kind;
            var mesh=new MeshDefinition();
            var base=mesh.getRoot();

            var bodyDef=base.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0,0).addBox(-4,-5,-3,8,10,6)
                            .texOffs(36,0).addBox(-5.5f,-5.5f,-3.5f,11,5,7)
                            .texOffs(80,0).addBox(-2.5f,5,-2,5,7,4),
                    PartPose.offset(0,11,0));
            bodyDef.addOrReplaceChild("core",
                    CubeListBuilder.create().texOffs(112,0).addBox(-2,-2,-2,4,4,4),
                    PartPose.offsetAndRotation(0,0,-2.8f,0,0,Mth.PI/4));

            var headDef=bodyDef.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0,48).addBox(-4,-7,-3.5f,8,7,7)
                            .texOffs(36,48).addBox(-3.5f,-4.5f,-4.1f,7,3,1)
                            .texOffs(84,48).addBox(-5,0,2.8f,10,3,2),
                    PartPose.offset(0,-6,0));

            for(int side:new int[]{-1,1}){
                bodyDef.addOrReplaceChild(side<0?"right_arm":"left_arm",
                        CubeListBuilder.create()
                                .texOffs(0,96).addBox(-2,-2,-2,4,6,4)
                                .texOffs(24,96).addBox(-2,4.5f,-2,4,6,4)
                                .texOffs(48,96).addBox(-1,10,-1.5f,2,5,3),
                        PartPose.offset(side*7.5f,-3,0));
            }

            var orbitADef=bodyDef.addOrReplaceChild("orbit_a",CubeListBuilder.create(),PartPose.ZERO);
            var orbitBDef=bodyDef.addOrReplaceChild("orbit_b",CubeListBuilder.create(),PartPose.ZERO);

            switch(kind){
                case "nature_elemental" -> {
                    for(int s:new int[]{-1,1}){
                        headDef.addOrReplaceChild("antler_"+s,
                                CubeListBuilder.create()
                                        .texOffs(64,48).addBox(-1,-7,-1,2,7,2)
                                        .texOffs(80,144).addBox(s*1.2f-1,-8.5f,-1,2,4,2),
                                PartPose.offsetAndRotation(s*3.8f,-6.5f,0,0,0,s*0.24f));
                    }
                    for(int i=0;i<3;i++){
                        double ang=i*(Math.PI*2/3);
                        orbitADef.addOrReplaceChild("petal_"+i,
                                CubeListBuilder.create().texOffs(24,144).addBox(-0.5f,-3.5f,-2,1,7,4),
                                PartPose.offset((float)Math.cos(ang)*9.0f,-1f,(float)Math.sin(ang)*7.5f));
                    }
                }
                case "space_elemental" -> {
                    headDef.addOrReplaceChild("rift_crest",
                            CubeListBuilder.create()
                                    .texOffs(64,48).addBox(-1.0f,-12.5f,0.5f,2,6,2)
                                    .texOffs(64,48).addBox(-5.8f,-11.0f,0.2f,2,6,2)
                                    .texOffs(64,48).addBox(3.8f,-11.0f,0.2f,2,6,2),
                            PartPose.ZERO);
                    orbitADef.addOrReplaceChild("ring_a1",CubeListBuilder.create().texOffs(48,144).addBox(-10,-0.5f,-0.5f,10,1,1).texOffs(48,144).addBox(0,-0.5f,-0.5f,10,1,1),PartPose.offset(0,0,-8.5f));
                    orbitADef.addOrReplaceChild("ring_a2",CubeListBuilder.create().texOffs(48,144).addBox(-10,-0.5f,-0.5f,10,1,1).texOffs(48,144).addBox(0,-0.5f,-0.5f,10,1,1),PartPose.offset(0,0,8.5f));
                    orbitBDef.addOrReplaceChild("ring_b1",CubeListBuilder.create().texOffs(48,144).addBox(-9,-0.5f,-0.5f,9,1,1).texOffs(48,144).addBox(0,-0.5f,-0.5f,9,1,1),PartPose.offset(0,2.5f,-7.0f));
                    orbitBDef.addOrReplaceChild("ring_b2",CubeListBuilder.create().texOffs(48,144).addBox(-9,-0.5f,-0.5f,9,1,1).texOffs(48,144).addBox(0,-0.5f,-0.5f,9,1,1),PartPose.offset(0,2.5f,7.0f));
                }
                case "order_elemental" -> {
                    headDef.addOrReplaceChild("sun_halo",
                            CubeListBuilder.create()
                                    .texOffs(48,144).addBox(-5,-11.0f,3.6f,10,1,1)
                                    .texOffs(48,144).addBox(-5,-4.0f,3.6f,10,1,1)
                                    .texOffs(64,48).addBox(-1,-12.5f,3.6f,2,8,2),
                            PartPose.ZERO);
                    for(int s:new int[]{-1,1}){
                        orbitADef.addOrReplaceChild("wing_hi_"+s,
                                CubeListBuilder.create().texOffs(0,144).addBox(-0.5f,-5,-3,1,9,6),
                                PartPose.offsetAndRotation(s*8.2f,-3.0f,4.0f,0.12f,s*0.35f,s*0.32f));
                        orbitBDef.addOrReplaceChild("wing_lo_"+s,
                                CubeListBuilder.create().texOffs(24,144).addBox(-0.5f,-3.5f,-2,1,7,4),
                                PartPose.offsetAndRotation(s*11.5f,1.5f,4.6f,0.18f,s*0.45f,s*0.52f));
                    }
                }
                default -> { // chaos_elemental
                    for(int s:new int[]{-1,1}){
                        headDef.addOrReplaceChild("horn_"+s,
                                CubeListBuilder.create()
                                        .texOffs(64,48).addBox(-1,-8,-1,2,8,2)
                                        .texOffs(80,144).addBox(s*1.8f-1,-11,0.5f,2,6,2),
                                PartPose.offsetAndRotation(s*4.2f,-6.5f,-0.5f,-0.18f,0,s*0.30f));
                    }
                    for(int i=0;i<4;i++){
                        float sx=(i%2==0?-1:1)*(i<2?8.5f:10.5f);
                        float sy=i<2?-5.5f:2.5f;
                        (i<2?orbitADef:orbitBDef).addOrReplaceChild("shard_"+i,
                                CubeListBuilder.create().texOffs(80,144).addBox(-1,-4,-1,2,8,2),
                                PartPose.offsetAndRotation(sx,sy,4.2f,0.22f,0,(i%2==0?-0.22f:0.22f)));
                    }
                }
            }

            root=LayerDefinition.create(mesh,256,256).bakeRoot();
            body=root.getChild("body");
            head=body.getChild("head");
            core=body.getChild("core");
            rightArm=body.getChild("right_arm");
            leftArm=body.getChild("left_arm");
            orbitA=body.getChild("orbit_a");
            orbitB=body.getChild("orbit_b");
        }

        @Override public ModelPart root(){return root;}

        @Override public void setupAnim(Resident e,float walk,float strength,float age,float yaw,float pitch){
            float hover=Mth.sin(age*0.11f)*1.1f;
            float castEnv=e.castTicks()>0?Mth.sin((1f-e.castTicks()/14f)*Mth.PI):0f;
            float swing=Mth.sin(attackTime*Mth.PI);

            body.y=11f+hover;
            body.xRot=strength*0.24f-castEnv*0.12f;
            head.yRot=Mth.clamp(yaw,-48f,48f)*Mth.DEG_TO_RAD;
            head.xRot=Mth.clamp(pitch,-32f,32f)*Mth.DEG_TO_RAD;
            core.yRot=age*0.09f;
            core.xRot=age*0.04f;

            // Melee swing & two-handed ranged orb cast poses
            if(castEnv>0.02f){
                rightArm.xRot=-1.55f*castEnv;
                leftArm.xRot=-1.55f*castEnv;
                rightArm.zRot=0.22f*castEnv+0.12f;
                leftArm.zRot=-0.22f*castEnv-0.12f;
            }else{
                rightArm.xRot=-0.18f-swing*1.65f+Mth.cos(age*0.08f)*0.10f;
                leftArm.xRot=-0.18f-swing*0.65f-Mth.cos(age*0.08f)*0.10f;
                rightArm.zRot=0.14f+Mth.sin(age*0.09f)*0.08f;
                leftArm.zRot=-0.14f-Mth.sin(age*0.09f)*0.08f;
            }

            switch(kind){
                case "space_elemental" -> {
                    orbitA.yRot=age*0.06f;
                    orbitA.xRot=0.45f;
                    orbitB.yRot=-age*0.08f;
                    orbitB.zRot=-0.45f;
                }
                case "nature_elemental" -> {
                    orbitA.yRot=age*0.045f;
                    orbitB.yRot=-age*0.03f;
                }
                case "order_elemental" -> {
                    float wingBeat=Mth.sin(age*0.14f)*0.12f;
                    orbitA.zRot=wingBeat*0.2f;
                    orbitB.zRot=-wingBeat*0.2f;
                    orbitA.y=Mth.sin(age*0.12f)*0.5f;
                    orbitB.y=Mth.sin(age*0.12f-0.8f)*0.5f;
                }
                default -> {
                    orbitA.yRot=Mth.sin(age*0.07f)*0.18f;
                    orbitA.y=Mth.sin(age*0.13f)*0.6f;
                    orbitB.y=Mth.cos(age*0.11f)*0.6f;
                }
            }
        }
    }
}
