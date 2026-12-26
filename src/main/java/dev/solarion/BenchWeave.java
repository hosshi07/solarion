package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import org.joml.Vector3f;

import static dev.solarion.BenchRenderer.vertex;

/** Local, full-bright facets. No particles remain in the level when a station stops. */
final class BenchWeave {
    private static final int GOLD=0xffffcf59, WHITE=0xfffffce0;

    static void draw(MagicBench.Station bench,PoseStack pose,VertexConsumer b,float t,float progress,float burst){
        pose.pushPose();
        pose.translate(.5,1.012+BenchRenderer.altitude(t,3),.30);
        if(progress>=0 && burst>.60f){
            boolean paired=!bench.displayed(2).isEmpty();
            stream(b,pose,t,progress,1);
            if(paired) stream(b,pose,t,progress,2);
            if(bench.displayed(3).isEmpty() && progress>.12f){
                pose.pushPose();
                pose.mulPose(Axis.YP.rotation(t*48));
                pose.mulPose(Axis.ZP.rotationDegrees(12));
                shard(b,pose,0,0,0,.035f+.088f*progress,GOLD);
                pose.popPose();
            }
        }
        if(burst<1){
            float radius=.13f+.36f*(1-(1-burst)*(1-burst));
            for(int i=0;i<16;i++){
                double angle=i*Math.PI/8;
                float r=radius*(i%2==0?1:.75f);
                shard(b,pose,r*(float)Math.cos(angle),burst*(i%3-1)*.24f,r*(float)Math.sin(angle),
                        (.037f+.012f*(i%2))*(1-burst),i%3==0?WHITE:GOLD);
            }
            pose.pushPose();
            pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
            pose.translate(0,0,.26);
            for(int i=0;i<4;i++){
                pose.mulPose(Axis.ZP.rotationDegrees(90));
                float width=.045f*(1-burst), length=(i%2==0?.46f:.34f)*(1-burst);
                vertex(b,pose,-width,0,0,GOLD);
                vertex(b,pose,0,length,0,WHITE);
                vertex(b,pose,width,0,0,GOLD);
                vertex(b,pose,0,-width,0,WHITE);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static void stream(VertexConsumer b,PoseStack pose,float t,float progress,int slot){
        int side=slot==1?-1:1;
        float dy=(float)(BenchRenderer.altitude(t,slot)-BenchRenderer.altitude(t,3));
        var view=Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector();
        float reach=Math.min(1,progress*8);
        // Both strands share their endpoints. Only the loose middle winds around the rising arc.
        for(int strand=0;strand<2;strand++){
            var prev=new Vector3f();
            var point=new Vector3f();
            var offset=new Vector3f();
            var lastOffset=new Vector3f();
            int lastColor=0,lastCore=0;
            int steps=strand==0?32:22;
            double clock=t*(strand==0?108:84)/(2*Math.PI)+progress*progress+slot*.18+strand*.43;
            for(int i=0;i<=steps;i++){
                float u=reach*i/steps;
                double bend=Math.sin(u*Math.PI);
                double twist=u*7.2-t*30+strand*Math.PI;
                double r=bend*(strand==0?.034:.072);
                point.set((float)(side*(.26*(1-u)+bend*(.13-.13*u)+r*Math.cos(twist))),
                        (float)(dy*(1-u)+bend*(.105+.042*u)+r*Math.sin(twist)),
                        (float)(.38*(1-u)+r*Math.cos(twist+.85)));
                if(i==0){
                    prev.set(point);
                    continue;
                }
                // A short bright leading edge and a long fading wake accelerate towards the core.
                double phase=clock-(1.55*u-.55*u*u);
                double age=phase-Math.floor(phase);
                float pulse=(float)(Math.min(1,age*22)*Math.pow(1-age,2.6));
                float taper=Math.min(1,Math.min(u*12,(reach-u)*10));
                float width=(strand==0?.013f:.006f)*(1+1.6f*pulse)*taper;
                offset.set(point).sub(prev).cross(view);
                if(offset.lengthSquared()<1e-10f) offset.set(lastOffset);
                else offset.normalize(width);
                if(offset.dot(lastOffset)<0) offset.negate();
                int alpha=(int)((strand==0?142:65)+112*pulse);
                int color=(alpha<<24)|(u>.88?0xffca46:slot==1?0x00dfff:0xc054ff);
                int core=((int)(alpha*.86f+34)<<24)|(pulse>.45f || u>.88?0xfffee6:slot==1?0xa9fbff:0xffcaff);
                if(strand==0) strip(b,pose,prev,point,lastOffset,offset,-.24f,.24f,lastCore,core,lastCore,core);
                float inner=strand==0?.24f:0;
                strip(b,pose,prev,point,lastOffset,offset,inner,1,lastColor,color,lastColor&0xffffff,color&0xffffff);
                strip(b,pose,prev,point,lastOffset,offset,-inner,-1,lastColor,color,lastColor&0xffffff,color&0xffffff);
                prev.set(point);
                lastOffset.set(offset);
                lastColor=color;
                lastCore=core;
            }
        }
    }

    private static void strip(VertexConsumer b,PoseStack pose,Vector3f p,Vector3f q,Vector3f a,Vector3f c,
                              float inner,float outer,int from,int to,int edgeFrom,int edgeTo){
        edge(b,pose,p,a,inner,from);
        edge(b,pose,q,c,inner,to);
        edge(b,pose,q,c,outer,edgeTo);
        edge(b,pose,p,a,outer,edgeFrom);
    }

    private static void edge(VertexConsumer b,PoseStack pose,Vector3f p,Vector3f offset,float width,int color){
        vertex(b,pose,p.x+offset.x*width,p.y+offset.y*width,p.z+offset.z*width,color);
    }

    private static void shard(VertexConsumer b,PoseStack pose,float x,float y,float z,float r,int color){
        for(int i=0;i<4;i++){
            float a=i==0?r:i==2?-r:0, c=i==1?r:i==3?-r:0;
            vertex(b,pose,x,y+r*1.55f,z,i%2==0?WHITE:color);
            vertex(b,pose,x+a,y,z+c,color);
            vertex(b,pose,x,y-r*1.55f,z,color);
            vertex(b,pose,x-c,y,z+a,color);
        }
    }
}

