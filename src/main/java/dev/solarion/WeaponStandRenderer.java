package dev.solarion;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class WeaponStandRenderer implements BlockEntityRenderer<WeaponStand.Display> {
    private static final TagKey<Item> BLADES=TagKey.create(Registries.ITEM,Meadow.id("stand_blades"));
    private static final TagKey<Item> SUPPORT=TagKey.create(Registries.ITEM,Meadow.id("stand_supported"));
    private static final ItemDisplayContext HAND=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    private static final RenderType METAL=RenderType.entitySolid(Meadow.id("textures/block/stand_pale.png"));
    private static final RenderType GLASS=RenderType.entityTranslucentEmissive(Meadow.id("textures/block/stand_pale.png"));
    private static final float TOP=7/16f;
    private final ItemRenderer items;
    private final Map<BakedModel,Map<Integer,Fit>> cache=new WeakHashMap<>();
    WeaponStandRenderer(BlockEntityRendererProvider.Context ctx){items=ctx.getItemRenderer();}

    record Rest(float x,float y,float z,float halfDepth){}
    record Fit(float angle,float x,float y,float z,float width,float height,float depth,
               Quaternionf inverse,Vector3f shift,List<Rest> rests){}

    @Override public void render(WeaponStand.Display stand,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light,int overlay){
        var stack=stand.item;
        if(stack.isEmpty()) return;
        var model=items.getModel(stack,stand.getLevel(),null,0);
        boolean blade=!stack.is(SUPPORT) && (stack.is(BLADES) || stack.getItem() instanceof SwordItem);
        int mode=stand.mode==0 ? (blade?1:2) : stand.mode==1 ? (blade?2:1) : stand.mode+1;
        int key=mode+(stack.is(Items.TRIDENT)?10:stack.is(Items.SHIELD)?20:0);
        var fit=cache.computeIfAbsent(model,k->new HashMap<>()).computeIfAbsent(key,k->measure(model,stack,mode));
        pose.pushPose();
        pose.translate(.5,TOP,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-stand.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
        var metal=buffers.getBuffer(METAL);
        for(var rest:fit.rests) support(pose,metal,rest,light,mode==1);
        pose.pushPose();
        pose.translate(fit.x,fit.y,fit.z);
        pose.mulPose(Axis.ZP.rotationDegrees(fit.angle));
        // Cancel only the grip's translation and rotation. ItemRenderer still supplies the held
        // model, its scale, animated textures, item tints, overrides and enchantment glint.
        pose.mulPose(fit.inverse);
        pose.translate(-fit.shift.x,-fit.shift.y,-fit.shift.z);
        FlowerBladeGeoRenderer.STAND_RENDERING.set(Boolean.TRUE);
        try {
            items.render(stack,HAND,false,pose,buffers,light,OverlayTexture.NO_OVERLAY,model);
        } finally {
            FlowerBladeGeoRenderer.STAND_RENDERING.set(Boolean.FALSE);
        }
        pose.popPose();
        if(stand.glass) showcase(pose,buffers,fit,light);
        pose.popPose();
    }

    private static Fit measure(BakedModel model,ItemStack stack,int mode){
        var grip=new PoseStack();
        var held=model.applyTransform(HAND,grip,false);
        var matrix=grip.last().pose();
        var scale=matrix.getScale(new Vector3f());
        var points=new ArrayList<Vector3f>();
        var rng=RandomSource.create(0);
        for(var face:new Direction[]{null,Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST,Direction.UP,Direction.DOWN}){
            rng.setSeed(0);
            for(var q:held.getQuads(null,face,rng)){
                // Sprite front/back quads include transparent padding. Their extruded edges trace the pixels.
                if(!held.isGui3d() && q.getDirection().getAxis()==Direction.Axis.Z) continue;
                var data=q.getVertices();
                for(int i=0;i<4;i++){
                    int j=i*(data.length/4);
                    points.add(new Vector3f(Float.intBitsToFloat(data[j])-.5f,
                            Float.intBitsToFloat(data[j+1])-.5f,Float.intBitsToFloat(data[j+2])-.5f).mul(scale));
                }
            }
        }
        if(points.isEmpty()){
            // Vanilla's animated equipment is drawn by a special renderer without baked quads.
            var min=stack.is(Items.TRIDENT)?new Vector3f(-.66f,-2.0625f,-.54f):
                    stack.is(Items.SHIELD)?new Vector3f(-.875f,-1.1875f,-.75f):new Vector3f(-.5f,-.5f,-.2f);
            var max=stack.is(Items.TRIDENT)?new Vector3f(-.34f,-.25f,-.46f):
                    stack.is(Items.SHIELD)?new Vector3f(-.125f,.1875f,-.375f):new Vector3f(.5f,.5f,.2f);
            for(float x:new float[]{min.x,max.x}) for(float y:new float[]{min.y,max.y})
                for(float z:new float[]{min.z,max.z}) points.add(new Vector3f(x,y,z).mul(scale));
        }
        float angle=0;
        if(!held.isGui3d()){
            float best=span(points,0);
            for(float a:new float[]{45,-45,90}){
                float width=span(points,a);
                if(width<best*.95f){best=width;angle=a;}
            }
        }
        angle+=switch(mode){case 1->180;case 3->90;case 4->-28;default->0;};
        var lo=new Vector3f(Float.MAX_VALUE);
        var hi=new Vector3f(-Float.MAX_VALUE);
        for(var v:points){
            v.rotateZ((float)Math.toRadians(angle));
            lo.min(v);hi.max(v);
        }
        float width=hi.x-lo.x,height=hi.y-lo.y,depth=hi.z-lo.z;
        float x=-(hi.x+lo.x)/2,z=-(hi.z+lo.z)/2;
        // A long asymmetric head (such as a scythe) must not move the fork off its shaft.
        float footMin=hi.x,footMax=lo.x;
        for(var v:points) if(v.y<=lo.y+.035f){
            footMin=Math.min(footMin,v.x);
            footMax=Math.max(footMax,v.x);
        }
        boolean shaft=mode==2 && height>width*1.35f && footMax-footMin<.3f;
        if(shaft || mode==1) x=-(footMin+footMax)/2;
        float y=-lo.y+(mode==1?-Math.min(.16f,height*.16f):.135f);
        var rests=new ArrayList<Rest>();
        if(mode==1){
            rests.add(new Rest(0,0,0,Math.max(.055f,depth*.23f)));
        }else{
            float spread=!shaft && (mode==3 || width>.55f) ? Math.min(.27f,width*.26f):0;
            for(float target:spread==0?new float[]{0}:new float[]{-spread,spread}){
                // Intersect the actual outline at each fork, including long unsplit faces.
                float bottom=Float.MAX_VALUE,front=-Float.MAX_VALUE,back=Float.MAX_VALUE;
                for(int i=0;i<points.size();i++){
                    var a=points.get(i);
                    var b=points.get((i&~3)+((i+1)&3));
                    float dx=b.x-a.x;
                    if(Math.abs(dx)<.00001f) continue;
                    float t=(target-x-a.x)/dx;
                    if(t<0 || t>1) continue;
                    float yy=a.y+(b.y-a.y)*t+y;
                    float zz=a.z+(b.z-a.z)*t+z;
                    if(yy<bottom-.025f){front=-Float.MAX_VALUE;back=Float.MAX_VALUE;}
                    bottom=Math.min(yy,bottom);
                    if(yy<bottom+.025f){front=Math.max(front,zz);back=Math.min(back,zz);}
                }
                if(bottom==Float.MAX_VALUE) rests.add(new Rest(target,.135f,0,depth/2));
                else rests.add(new Rest(target,bottom,(front+back)/2,Math.max(.035f,(front-back)/2)));
            }
        }
        return new Fit(angle,x,y,z,2*Math.max(hi.x+x,-lo.x-x),hi.y+y,depth,
                matrix.getUnnormalizedRotation(new Quaternionf()).conjugate(),matrix.getTranslation(new Vector3f()),rests);
    }

    private static float span(List<Vector3f> points,float degrees){
        double angle=Math.toRadians(degrees);
        float c=(float)Math.cos(angle),s=(float)Math.sin(angle),lo=Float.MAX_VALUE,hi=-Float.MAX_VALUE;
        for(var v:points){float x=v.x*c-v.y*s;lo=Math.min(lo,x);hi=Math.max(hi,x);}
        return hi-lo;
    }

    private static void support(PoseStack pose,VertexConsumer out,Rest rest,int light,boolean socket){
        float x=rest.x,z=rest.z,r=rest.halfDepth;
        float y=rest.y;
        if(!socket){
            box(pose,out,x-.077f,0,z-.075f,x+.077f,.035f,z+.075f,0xffb78d84,light);
            box(pose,out,x-.031f,.02f,z-.031f,x+.031f,y,z+.031f,0xff92768c,light);
        }
        float w=socket?.135f:.06f;
        box(pose,out,x-w,y-.03f,z-r-.035f,x+w,y+.018f,z+r+.035f,0xffb89b85,light);
        for(int side:new int[]{-1,1}){
            float edge=z+side*(r+.015f);
            box(pose,out,x-w,y,edge-.018f,x+w,y+.055f,edge+.018f,0xff645985,light);
            box(pose,out,x-w,y+.055f,edge-.018f,x+w,y+.078f,edge+.018f,0xffffefa8,light);
        }
    }

    private static void showcase(PoseStack pose,MultiBufferSource buffers,Fit f,int light){
        float w=Math.max(.412f,f.width/2+.08f),d=Math.max(.315f,f.depth/2+.09f),h=f.height+.14f;
        var out=buffers.getBuffer(METAL);
        box(pose,out,-w,-.008f,-d,w,.012f,d,0xff48518a,light);
        for(float y:new float[]{.006f,h}){
            for(int side:new int[]{-1,1}){
                float z=side*d,x=side*w;
                box(pose,out,-w,y,z-.013f,w,y+.025f,z+.013f,0xfffad38e,light);
                box(pose,out,x-.013f,y,-d,x+.013f,y+.025f,d,0xfffad38e,light);
            }
        }
        for(float x:new float[]{-w,w})for(float z:new float[]{-d,d}){
            box(pose,out,x-.009f,0,z-.009f,x+.009f,h,z+.009f,0xffb3a9ba,light);
            for(float y:new float[]{0,h-.055f})
                box(pose,out,x-.025f,y,z-.025f,x+.025f,y+.09f,z+.025f,0xffffefae,light);
        }
        out=buffers.getBuffer(GLASS);
        box(pose,out,-w,.025f,-d,w,h,d,0x1039ddff,light);
        for(int side:new int[]{-1,1}){
            float z=side*(d+.002f);
            for(float x:new float[]{-.79f,-.70f,.85f}){
                float len=x==-.79f?.19f:.09f;
                float y=x>0?.15f:h-.32f;
                quad(pose,out,x*w,y,z,x*w+.014f,y,z,x*w+.014f+len*.45f,y+len,z,x*w+len*.45f,y+len,z,
                        0,0,side,0x78b5ffff,light);
            }
        }
    }

    private static void box(PoseStack p,VertexConsumer v,float x,float y,float z,float X,float Y,float Z,int c,int l){
        quad(p,v,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,c,l);
        quad(p,v,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,c,l);
        quad(p,v,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,c,l);
        quad(p,v,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,c,l);
        quad(p,v,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,c,l);
        quad(p,v,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,c,l);
    }
    private static void quad(PoseStack p,VertexConsumer out,float ax,float ay,float az,float bx,float by,float bz,
                             float cx,float cy,float cz,float dx,float dy,float dz,int nx,int ny,int nz,int color,int light){
        vertex(p,out,ax,ay,az,0,1,nx,ny,nz,color,light);
        vertex(p,out,bx,by,bz,1,1,nx,ny,nz,color,light);
        vertex(p,out,cx,cy,cz,1,0,nx,ny,nz,color,light);
        vertex(p,out,dx,dy,dz,0,0,nx,ny,nz,color,light);
    }
    private static void vertex(PoseStack p,VertexConsumer v,float x,float y,float z,int u,int t,int nx,int ny,int nz,int c,int l){
        v.vertex(p.last().pose(),x,y,z).color(c).uv(u,t).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(l).normal(p.last().normal(),nx,ny,nz).endVertex();
    }
}