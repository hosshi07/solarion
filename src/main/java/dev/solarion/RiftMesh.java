package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** One local rift. The world plane and the entry overlay use the same torn silhouette. */
final class RiftMesh {
    private static final int ROWS=64;
    private static final float[][] edge=new float[2][ROWS+1];

    private static float noise(int seed) {
        int h=seed*0x45d9f3b;
        h=(h^(h>>>16))*0x45d9f3b;
        return ((h^(h>>>16))&65535)/65535f;
    }
    private static float ease(float t) {
        t=Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    static void draw(PoseStack pose,ResourceLocation scene,float time,boolean back,boolean entering,boolean closing) {
        var cfg=Castle.CFG;
        float progress=closing?Mth.clamp(time/cfg.closeTicks(),0,1):0;
        float seal=ease(progress/.74f);
        float spark=ease((progress-.52f)/.21f)*(1-ease((progress-.73f)/.27f));
        if(closing) time+=cfg.durationTicks();
        float front=entering?1:Math.min(1,time/cfg.slashTicks());
        int rows=(int)(front*ROWS);
        if(rows==0) return;
        float burst=entering?1:1-ease((time-cfg.slashTicks())/cfg.splitTicks());
        for(int i=0;i<=rows;i++) {
            float v=(float)i/ROWS;
            float cut=.035f*Mth.sin(v*17)+.027f*(noise(i+19)-.5f);
            float split=entering?1:ease((time-v*cfg.slashTicks())/cfg.splitTicks());
            float shape=(float)Math.pow(Math.sin(Math.PI*v),.73);
            for(int side=0;side<2;side++) {
                float radius=.40f+.054f*(noise(i+101*side)-.5f)+.018f*Mth.sin(v*46+side*5+time*.13f);
                edge[side][i]=cut*(1-.55f*split)+(side*2-1)*shape*(.006f+radius*split);
            }
        }
        if(closing) {
            for(int i=0;i<=rows;i++) {
                float keep=1-ease((progress-.67f+Math.abs(i*2f/ROWS-1)*.32f)/.25f);
                for(int side=0;side<2;side++)
                    edge[side][i]=edge[side][i]*(1-seal)*keep+(side*2-1)*spark*.004f;
            }
            pose.scale(1,1-ease((progress-.72f)/.28f),1);
        }
        var m=pose.last().pose();
        var tess=Tesselator.getInstance();
        var b=tess.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,scene);
        // Forward view is a 3:2 capture of the actual gateway. Crop its centre to
        // the opening without stretching the moon. The return art is already 1:2.
        float span=back?1:(float)(cfg.width()/cfg.height()/1.5);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
        for(int i=0;i<rows;i++) {
            // UVs stay fixed in space as the cut advances. The moon never stretches.
            window(b,m,0,i,span);window(b,m,0,i+1,span);window(b,m,1,i+1,span);window(b,m,1,i,span);
        }
        tess.end();
        RenderSystem.depthMask(false);
        // Scroll translucent mist only inside the same aperture.
        RenderSystem.setShaderTexture(0,MIST);
        RenderSystem.setShaderColor(1,back?.72f:.53f,back?1:.56f,back?.58f:.25f);
        float drift=time*.0027f;
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
        for(int i=0;i<rows;i++) {
            mist(b,m,0,i,drift);mist(b,m,0,i+1,drift);mist(b,m,1,i+1,drift);mist(b,m,1,i,drift);
        }
        tess.end();
        RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        int glow=back?0x944bff:0xff103c, hot=back?0xd5faff:0xffefca;
        for(int side=0;side<2;side++) {
            float sign=side*2-1;
            for(int i=0;i<rows;i++) {
                float x=edge[side][i],xx=edge[side][i+1],y=.5f-(float)i/ROWS,yy=y-1f/ROWS;
                float flare=.5f+.5f*Mth.sin(time*.32f-i*.28f+side*3);
                float halo=.24f*spark+.08f+.06f*flare+.14f*burst;
                band(b,m,x,y,xx,yy,0,sign*halo,glow,185,0);
                band(b,m,x,y,xx,yy,0,-sign*.055f,glow,200,0);
                band(b,m,x,y,xx,yy,-sign*.013f,sign*.024f,glow,240,20);
                float core=.015f*spark+.0035f+.004f*flare+.009f*burst;
                band(b,m,x,y,xx,yy,-core,core,hot,255,220);
                if(seal<1 && i>1 && i<ROWS-2 && i%7==1+(int)(noise(i/7+side*41)*4)) {
                    float reach=sign*(.10f+noise(i+side)*.22f)*(.81f+burst)*(1-seal);
                    float dy=(noise(i+77)-.5f)*.34f*(1-seal);
                    float k=x+reach*.56f,h=y+dy*.35f;
                    stroke(b,m,x,y,k,h,.015f,0x300825,220);
                    stroke(b,m,k,h,k-reach*.1f,y+dy*.61f,.009f,glow,190);
                    stroke(b,m,x,y,k,h,.006f,hot,255);
                    stroke(b,m,k,h,k-reach*.1f,y+dy*.61f,.003f,hot,190);
                    stroke(b,m,k-reach*.1f,y+dy*.61f,x+reach,y+dy,.002f,glow,230);
                    stroke(b,m,k,h,x+reach*1.3f,h-dy*.23f,.002f,glow,200);
                }
            }
        }
        if(spark>0) {
            for(int sign:new int[]{-1,1})
                stroke(b,m,0,0,sign*spark*.72f,0,.017f,hot,(int)(255*spark));
        }
        for(int i=0;i<cfg.shards();i++) {
            int row=2+(int)(noise(i+344)*(ROWS-4));
            if(row>rows) continue;
            float phase=time*.018f+noise(i+25);
            phase-=Mth.floor(phase);
            if(closing) phase=(.25f+.65f*noise(i+25))*(1-seal);
            float spin=time*.09f+i*11,sign=(i%2)*2-1;
            float x=edge[i%2][row]+sign*(.03f+phase*(.12f+noise(i)*.30f));
            float y=.5f-(float)row/ROWS+phase*.09f;
            float z=entering?0:Mth.sin(spin*.5f)*.21f;
            float size=(.014f+noise(i+37)*.05f)*Mth.sin(phase*Mth.PI);
            float dx=size*Mth.cos(spin),dy=.56f*size*Mth.sin(spin);
            point(b,m,x-dx,y-dy,z,hot,245);
            point(b,m,x+dy,y-dx*.23f,z,glow,235);
            point(b,m,x+dx,y+dy,z,0x18091e,155);
            point(b,m,x-dy*.35f,y+dx*.12f,z,glow,220);
        }
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static final ResourceLocation MIST=Meadow.id("textures/environment/rift_mist.png");
    private static void mist(BufferBuilder b,Matrix4f m,int side,int row,float drift) {
        float x=edge[side][row],v=(float)row/ROWS;
        b.vertex(m,x,.5f-v,0).uv(.5f-x+drift,v).endVertex();
    }

    private static void window(BufferBuilder b,Matrix4f m,int side,int i,float span) {
        float x=edge[side][i],v=(float)i/ROWS;
        b.vertex(m,x,.5f-v,0).uv(.5f-x*span,v).endVertex();
    }
    private static void point(BufferBuilder b,Matrix4f m,float x,float y,float z,int color,int alpha) {
        b.vertex(m,x,y,z).color(color>>16,(color>>8)&255,color&255,alpha).endVertex();
    }
    private static void band(BufferBuilder b,Matrix4f m,float x,float y,float u,float v,float a,float c,int rgb,int start,int end) {
        point(b,m,x+a,y,0,rgb,start);point(b,m,u+a,v,0,rgb,start);
        point(b,m,u+c,v,0,rgb,end);point(b,m,x+c,y,0,rgb,end);
    }
    private static void stroke(BufferBuilder b,Matrix4f m,float x,float y,float u,float v,float w,int rgb,int alpha) {
        float k=w/Math.max(.001f,Mth.sqrt((x-u)*(x-u)+4*(y-v)*(y-v)));
        float dx=(y-v)*2*k,dy=(u-x)*.5f*k;
        point(b,m,x+dx,y+dy,0,rgb,alpha);point(b,m,u+dx*.4f,v+dy*.4f,0,rgb,alpha/2);
        point(b,m,u-dx*.4f,v-dy*.4f,0,rgb,alpha/2);point(b,m,x-dx,y-dy,0,rgb,alpha);
    }
}
