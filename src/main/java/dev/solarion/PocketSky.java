package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class PocketSky extends DimensionSpecialEffects {
    private static final ResourceLocation SKY=Meadow.id("textures/environment/pocket_nebula.png");
    private static final ResourceLocation RIM=Meadow.id("textures/environment/pocket_rim.png");
    private static final int SIDES=80, ROWS=40;
    private static final float TAU=Mth.TWO_PI;
    private final Vector3f[] field=new Vector3f[(SIDES+1)*(ROWS+1)];
    private final Star[] stars=new Star[1800];
    private record Star(float x,float y,float z,float radius,float size,float phase,int tint,boolean flare){}

    private PocketSky(){
        super(Float.NaN,false,SkyType.NONE,false,false);
        for(int row=0;row<=ROWS;row++) for(int col=0;col<=SIDES;col++){
            double a=2*Math.PI*(col%SIDES)/(double)SIDES;
            double lat=Math.PI*(.5-row/(double)ROWS);
            double r=Math.cos(lat);
            field[row*(SIDES+1)+col]=new Vector3f((float)(r*Math.sin(a)),(float)Math.sin(lat),
                    (float)(r*Math.cos(a))).rotateY(-.57f).rotateZ(.42f);
        }
        var random=new Random(71822);
        int[] colors={0xffedc2,0xb4dcff,0xebdfff,0x96fff9,0xfbc6f5};
        for(int i=0;i<stars.length;i++){
            float y=random.nextFloat()*2-1, r=Mth.sqrt(1-y*y), a=TAU*random.nextFloat();
            float depth=i%15==0?7:i%4==0?14:28;
            boolean flare=i%27==0;
            stars[i]=new Star(r*Mth.sin(a),y,r*Mth.cos(a),depth,
                    flare?.0025f:.0005f+.00125f*random.nextFloat(),random.nextFloat()*TAU,
                    colors[random.nextInt(colors.length)],flare);
        }
    }

    @SubscribeEvent public static void register(RegisterDimensionSpecialEffectsEvent e){
        e.register(PocketSpace.KEY.location(),new PocketSky());
    }

    @Override public Vec3 getBrightnessDependentFogColor(Vec3 rgb,float daylight){return new Vec3(.03,.02,.10);}
    @Override public boolean isFoggyAt(int x,int z){return false;}

    // The synchronized ceiling is authoritative even after a stat reset or a reconnect.
    static PocketSpace.Room room(ClientLevel level,Camera camera){
        var anchor=PocketSpace.Room.nearestAnchor(camera.getBlockPosition());
        var probe=anchor.mutable();
        for(int y=anchor.getY()+PocketSpace.BASE;y<level.getMaxBuildHeight();y++){
            probe.setY(y);
            if(level.getBlockState(probe).is(PocketSpace.WALL.get()))
                return new PocketSpace.Room(anchor,y-anchor.getY());
        }
        return new PocketSpace.Room(anchor,PocketSpace.BASE);
    }

    @Override public boolean renderSky(ClientLevel level,int ticks,float partial,PoseStack pose,Camera camera,
                                        Matrix4f projection,boolean thick,Runnable setup){
        setup.run();
        int period=MagicConfig.POCKET_SKY_PERIOD.get();
        float time=TAU*((level.getGameTime()%period)+partial)/period;
        float amount=(float)Math.min(2,MagicConfig.POCKET_SHIMMER.get());
        var room=room(level,camera);
        var eye=camera.getPosition().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(room.anchor()));
        float dx=(float)eye.x, dz=(float)eye.z, dy=(float)eye.y-1.5f;
        float scale=Math.max(1,room.side()/(float)PocketSpace.BASE);
        float radius=20*scale;
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1,1,1,1);
        var m=pose.last().pose();
        var tess=Tesselator.getInstance();
        var b=tess.getBuilder();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,SKY);
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP,DefaultVertexFormat.POSITION_TEX);
        // Wave the surface in direction space, keeping the poles and longitude seam joined.
        for(int row=0;row<ROWS;row++) for(int j=0;j<=SIDES;j++){
            int col=row%2==0?j:SIDES-j;
            for(int k=0;k<2;k++){
                var p=field[(row+k)*(SIDES+1)+col];
                float a=.017f*amount*Mth.sin(time*5+p.y*5+p.z*3);
                float h=.012f*amount*Mth.sin(time*7+p.x*6-p.y*2);
                b.vertex(m,(p.x+a*p.z)*radius-dx*.28f,(p.y+h)*radius-dy*.28f,
                        (p.z-a*p.x)*radius-dz*.28f).uv((float)col/SIDES,(float)(row+k)/ROWS).endVertex();
            }
        }
        tess.end();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var v=new Vector3f();
        for(var star:stars){
            float drift=.009f*amount*Mth.sin(time*4+star.y*5+star.z*3);
            float d=star.radius*scale;
            m.transformPosition((star.x+drift*star.z)*d-dx,star.y*d-dy,(star.z-drift*star.x)*d-dz,v);
            if(v.z>=0) continue;
            float shine=.68f+.3f*Mth.sin(star.phase+time*(star.flare?19:12));
            float size=star.size*d;
            if(star.flare){
                float length=size*(2+shine*4);
                glint(b,v,length,size*.34f,star.tint,shine*.68f);
                glint(b,v,size*.34f,length*1.4f,star.tint,shine*.8f);
                glint(b,v,size*2,size*2,star.tint,shine*.24f);
            }
            glint(b,v,size,size,star.tint,shine);
        }
        tess.end();
        RenderSystem.defaultBlendFunc();
        // Lay the frame over the stars, behind the translucent floor and all placed blocks.
        float y=-1.5f-dy;
        if(y<0){
            float lo=room.low()-.5f;
            float west=lo-dx,north=lo-dz;
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0,RIM);
            b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
            // Repeat the middle edge tile so the luminous markers stay one block apart.
            for(int x=0;x<room.side();x++) for(int z=0;z<room.side();z++){
                int u=x==0?0:x==room.side()-1?2:1, tileV=z==0?0:z==room.side()-1?2:1;
                if(u==1 && tileV==1) continue;
                float left=west+x,back=north+z;
                b.vertex(m,left,y,back).uv(u/3f,tileV/3f).endVertex();
                b.vertex(m,left,y,back+1).uv(u/3f,(tileV+1)/3f).endVertex();
                b.vertex(m,left+1,y,back+1).uv((u+1)/3f,(tileV+1)/3f).endVertex();
                b.vertex(m,left+1,y,back).uv((u+1)/3f,tileV/3f).endVertex();
            }
            tess.end();
        }
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        return true;
    }

    private static void glint(BufferBuilder b,Vector3f v,float w,float h,int tint,float alpha){
        int c=tint|((int)(alpha*255)<<24);
        b.vertex(v.x-w,v.y-h,v.z).color(c).endVertex();
        b.vertex(v.x+w,v.y-h,v.z).color(c).endVertex();
        b.vertex(v.x+w,v.y+h,v.z).color(c).endVertex();
        b.vertex(v.x-w,v.y+h,v.z).color(c).endVertex();
    }
}

