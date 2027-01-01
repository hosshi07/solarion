package dev.solarion;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.*;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class SpellVisuals {
    private static final SpellBook GALAXIA=SpellBook.BOOKS.get("galaxia");
    private static final ResourceLocation GALAXIA_NEBULA_TEX=
            AstralCavern.id("textures/item/galaxia_nebula.png");
    private static final int[] GALAXIA_STAR_PALETTE={
            0xE0F4FF, // starlight white-cyan
            0x60D0FF, // sapphire-cyan
            0x52E8C0, // emerald-teal aurora
            0x8094F8, // cosmic indigo
            0xA078FF  // royal violet
    };

    static final net.minecraftforge.client.extensions.common.IClientItemExtensions GALAXIA_HAND=
            new net.minecraftforge.client.extensions.common.IClientItemExtensions(){
        @Override public boolean applyForgeHandTransform(PoseStack pose,net.minecraft.client.player.LocalPlayer player,
                net.minecraft.world.entity.HumanoidArm arm,net.minecraft.world.item.ItemStack item,
                float partial,float equip,float swing) {
            var sample=frames.get(player.getId());
            if(sample==null || (arm==player.getMainArm())!=player.getMainHandItem().is(item.getItem()))return false;
            for(var shape:sample.frame.shapes()) if(shape.kind()==SpellBook.Kind.RIFT){
                float t=Math.min(1f,phase(shape,partial)*1.55f);
                int sign=arm==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
                float lift=(float)Math.sin(Math.PI*t);
                pose.translate(sign*(.56-.32*lift),-.52+.36*lift,-.72-.12*lift);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float)(-78*Math.sin(2*Math.PI*t))));
                return true;
            }
            return false;
        }
    };
    // RIFT frames carry the normalized animation phase in the radius field.
    private static float phase(SpellCasting.Shape shape,float partial){
        return Math.max(0,shape.radius()-(1-partial)/GALAXIA.slot(2).duration());
    }
    static CompoundTag state=new CompoundTag();
    private record Sample(SpellCasting.Frame frame,long tick) {}
    private static final Map<Integer,Sample> frames=new HashMap<>();

    static void receive(SpellCasting.Frame frame){
        var level=Minecraft.getInstance().level;
        if(level==null) return;
        PixelFx.receive(frame);
        if(frame.hp()==0 && frame.shapes().isEmpty()) frames.remove(frame.owner());
        else frames.put(frame.owner(),new Sample(frame,level.getGameTime()));
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        frames.clear();
        PixelFx.clear();
        KatanaTrail.clear();
        state=new CompoundTag();
    }
    static SpellCasting.Frame ward(){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null) return null;
        var sample=frames.get(mc.player.getId());
        if(sample!=null && sample.frame.hp()>0 && Math.abs(mc.level.getGameTime()-sample.tick)<=4) return sample.frame;
        var antares=AstralWeapons.clientWardFor(mc.player);
        if(antares!=null && antares.hp()>0)
            return new SpellCasting.Frame(mc.player.getId(),antares.hp(),antares.capacity(),0xFF7A28,List.of());
        return null;
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || frames.isEmpty() && PixelFx.empty() && KatanaTrail.empty()) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null) return;
        long now=mc.level.getGameTime();
        frames.values().removeIf(v->Math.abs(now-v.tick)>4);
        if(frames.isEmpty() && PixelFx.empty() && KatanaTrail.empty()) return;
        var camera=event.getCamera();
        var pose=event.getPoseStack();
        pose.pushPose();
        var eye=camera.getPosition();
        float partial=event.getPartialTick();
        double time=(now%2400+partial)*Math.PI/60;
        double animTick=(now%4800)+partial;
        pose.translate(-eye.x,-eye.y,-eye.z);
        Matrix4f mat=pose.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        WorldEffectDepth.beginTranslucent();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var tess=Tesselator.getInstance();
        var buf=tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var mesh=new Mesh(buf,mat,eye,time);
        List<SpellCasting.Shape> waveStars=new ArrayList<>();
        List<SpellCasting.Shape> rifts=new ArrayList<>();
        for(var sample:frames.values()) {
            var frame=sample.frame;
            var owner=mc.level.getEntity(frame.owner());
            if(owner==null) continue;
            boolean first=owner==camera.getEntity() && mc.options.getCameraType().isFirstPerson();
            if(frame.hp()>0 && !first)
                mesh.barrier(owner.getPosition(partial).add(0,owner.getBbHeight()/2,0),frame.tint());
            for(var s:frame.shapes()) {
                if(PixelFx.has(s.visual())) continue;
                var axis=s.end().subtract(s.start()).normalize();
                if("wave_star".equals(s.visual())) {
                    if(s.kind()==SpellBook.Kind.CIRCLES) mesh.prism(s.start(),axis,s.radius());
                    else waveStars.add(s);
                } else if(s.kind()==SpellBook.Kind.RIFT) {
                    rifts.add(s);
                } else if(s.kind()==SpellBook.Kind.CIRCLES) {
                    mesh.sigil(first?s.start().add(axis.scale(1.6)):s.start(),axis,s.radius(),s.color());
                } else {
                    var start=s.start();
                    if(s.kind()==SpellBook.Kind.LASER || first && start.distanceToSqr(eye)<.1) {
                        var hand=Vec3.directionFromRotation(0,owner.getYRot()+90);
                        start=start.add(hand.scale(owner instanceof net.minecraft.world.entity.LivingEntity living && living.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT?-.35:.35)).add(0,-.24,0);
                    }
                    mesh.beam(start,s.end(),s.radius(),s.color());
                }
            }
        }
        PixelFx.render(mesh,partial);
        KatanaTrail.render(mesh,partial);
        tess.end();

        if(!rifts.isEmpty()) {
            // Pass 1: Normal-alpha textured dark cosmic nebula chasm & sweeping crescent slash
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0,GALAXIA_NEBULA_TEX);
            buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            int fi0=((int)(animTick*0.65))&15;
            for(var s:rifts) emitRiftTexturedChasm(buf,mat,s,partial,fi0,animTick);
            tess.end();

            // Pass 2: Additive textured aurora nebula veil billowing out of the dark tear
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0,GALAXIA_NEBULA_TEX);
            buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            int fi1=(fi0+5)&15;
            int fi2=(fi0+10)&15;
            for(var s:rifts) emitRiftAuroraVeil(buf,mat,s,partial,fi1,fi2,animTick);
            tess.end();
        }

        if(!rifts.isEmpty() || !waveStars.isEmpty()) {
            // Pass 3: Additive luminous rims, comet trails, crystalline stars & dimensional shatter
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            var addMesh=new Mesh(buf,mat,eye,time);
            for(var s:rifts) addMesh.ruptureGlow(s,partial,animTick);
            for(var s:waveStars) addMesh.waveStar(s,partial,animTick);
            tess.end();
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private record RiftFrame(Vec3 origin,Vec3 axis,Vec3 up,Vec3 side,double length,double maxHalfH,float t,float open,float fade) {}

    private static RiftFrame buildRiftFrame(SpellCasting.Shape s,float partial) {
        var delta=s.end().subtract(s.start());
        double len=Math.max(1.2,delta.length());
        var axis=delta.scale(1.0/len);
        var up=axis.cross(new Vec3(0,1,0)).cross(axis);
        if(up.lengthSqr()<0.01) up=new Vec3(0,0,1);
        else up=up.normalize();
        var side=axis.cross(up).normalize();
        float t=Mth.clamp(phase(s,partial),0f,1f);
        float open=(float)Math.sin(Math.min(1f,t*2.6f)*Math.PI*0.5);
        float fade=Math.max(0f,1f-t*t);
        double maxHalfH=GALAXIA.slot(2).radius()*(0.42+0.34*open)*(0.86+0.14*(1f-t));
        return new RiftFrame(s.start().add(axis.scale(0.55)),axis,up,side,Math.max(0.65,len-0.55),maxHalfH,t,open,fade);
    }

    /** Organic diamond-tapered silhouette height with subtle fracture jagging (zero perpendicular sticks). */
    private static double riftHalfHeight(RiftFrame rf,double f) {
        double env=Math.pow(Math.max(0,Math.sin(Math.PI*f)),0.78);
        double swell=0.82+0.18*Math.sin(f*Math.PI*3.0+0.4);
        double jag=0.90+0.10*Math.sin(f*Math.PI*11.0+1.1);
        return rf.maxHalfH*env*swell*jag;
    }

    private static double riftCurveY(RiftFrame rf,double f) {
        double env=Math.sin(Math.PI*f);
        return env*(0.52-rf.t*0.62)*GALAXIA.slot(2).radius()*0.26;
    }

    private static double riftJitterX(double f) {
        return Math.sin(f*Math.PI*7.0)*0.11+Math.sin(f*Math.PI*13.0+0.9)*0.05;
    }

    private static void emitTexQuad(BufferBuilder buf,Matrix4f mat,
                                    Vec3 a,float ua,float va,
                                    Vec3 b,float ub,float vb,
                                    Vec3 c,float uc,float vc,
                                    Vec3 d,float ud,float vd,
                                    int r,int g,int bl,int al) {
        if(al<=2) return;
        buf.vertex(mat,(float)a.x,(float)a.y,(float)a.z).uv(ua,va).color(r,g,bl,al).endVertex();
        buf.vertex(mat,(float)b.x,(float)b.y,(float)b.z).uv(ub,vb).color(r,g,bl,al).endVertex();
        buf.vertex(mat,(float)c.x,(float)c.y,(float)c.z).uv(uc,vc).color(r,g,bl,al).endVertex();
        buf.vertex(mat,(float)d.x,(float)d.y,(float)d.z).uv(ud,vd).color(r,g,bl,al).endVertex();
    }

    private static void emitRiftTexturedChasm(BufferBuilder buf,Matrix4f mat,SpellCasting.Shape s,
                                              float partial,int frameIdx,double animTick) {
        RiftFrame rf=buildRiftFrame(s,partial);
        int al=(int)(228*rf.fade);
        if(al<=2) return;
        float pad=0.002f;
        float vf0=frameIdx/16.0f+pad;
        float vf1=(frameIdx+1)/16.0f-pad;
        float uShift=(float)((animTick*0.02)%1.0);
        int segs=28;

        // 3 intersecting volumetric nebula chasm planes (vertical + ±32° oblique depth)
        double[] rolls={0.0,0.56,-0.56};
        int[][] tints={
                {40,64,148},   // deep dark cosmos core
                {26,46,118},   // oblique depth shadow plane
                {32,58,136}
        };
        double[] scales={1.0,0.82,0.82};
        for(int p=0;p<rolls.length;p++) {
            double cr=Math.cos(rolls[p]),sr=Math.sin(rolls[p]);
            Vec3 planeUp=rf.up.scale(cr).add(rf.side.scale(sr));
            int[] tc=tints[p];
            int pal=p==0?al:(int)(al*0.72);
            for(int i=0;i<segs;i++) {
                double f0=i/(double)segs,f1=(i+1)/(double)segs;
                double h0=riftHalfHeight(rf,f0)*scales[p];
                double h1=riftHalfHeight(rf,f1)*scales[p];
                Vec3 c0=rf.origin.add(rf.axis.scale(rf.length*f0)).add(rf.up.scale(riftCurveY(rf,f0))).add(rf.side.scale(riftJitterX(f0)));
                Vec3 c1=rf.origin.add(rf.axis.scale(rf.length*f1)).add(rf.up.scale(riftCurveY(rf,f1))).add(rf.side.scale(riftJitterX(f1)));
                float u0=(float)(f0*2.6+uShift+p*0.23);
                float u1=(float)(f1*2.6+uShift+p*0.23);
                emitTexQuad(buf,mat,
                        c0.add(planeUp.scale(h0)),u0,vf0,
                        c1.add(planeUp.scale(h1)),u1,vf0,
                        c1.subtract(planeUp.scale(h1)),u1,vf1,
                        c0.subtract(planeUp.scale(h0)),u0,vf1,
                        tc[0],tc[1],tc[2],pal);
            }
        }

        // Textured sweeping downward dark-nebula crescent slash near the caster
        if(rf.t<0.78f) {
            float slashFade=(1f-rf.t/0.78f);
            int sal=(int)(210*slashFade);
            int arcSegs=20;
            for(int i=0;i<arcSegs;i++) {
                double u0=i/(double)arcSegs,u1=(i+1)/(double)arcSegs;
                double a0=1.35-u0*2.65-0.45*rf.t;
                double a1=1.35-u1*2.65-0.45*rf.t;
                double env0=Math.sin(Math.PI*u0),env1=Math.sin(Math.PI*u1);
                Vec3 d0=rf.axis.scale(Math.cos(a0)).add(rf.up.scale(Math.sin(a0)));
                Vec3 d1=rf.axis.scale(Math.cos(a1)).add(rf.up.scale(Math.sin(a1)));
                double rIn0=2.35-0.72*env0,rOut0=2.55+1.32*env0;
                double rIn1=2.35-0.72*env1,rOut1=2.55+1.32*env1;
                emitTexQuad(buf,mat,
                        s.start().add(d0.scale(rIn0)),(float)u0,vf0,
                        s.start().add(d1.scale(rIn1)),(float)u1,vf0,
                        s.start().add(d1.scale(rOut1)),(float)u1,vf1,
                        s.start().add(d0.scale(rOut0)),(float)u0,vf1,
                        46,74,172,sal);
            }
        }
    }

    private static void emitRiftAuroraVeil(BufferBuilder buf,Matrix4f mat,SpellCasting.Shape s,
                                           float partial,int fi1,int fi2,double animTick) {
        RiftFrame rf=buildRiftFrame(s,partial);
        float pad=0.002f;
        int segs=26;
        // Two counter-drifting billowing aurora layers (emerald-teal & sapphire-violet)
        for(int layer=0;layer<2;layer++) {
            int fi=layer==0?fi1:fi2;
            float vf0=fi/16.0f+pad;
            float vf1=(fi+1)/16.0f-pad;
            double dirSign=layer==0?1.0:-1.0;
            double billow=1.18+0.42*rf.t;
            double roll=layer==0?0.36:-0.36;
            Vec3 planeUp=rf.up.scale(Math.cos(roll)).add(rf.side.scale(Math.sin(roll)));
            int cr=layer==0?88:118;
            int cg=layer==0?242:166;
            int cb=layer==0?202:255;
            int al=(int)((layer==0?148:142)*rf.fade);
            if(al<=2) continue;
            float uShift=(float)((animTick*0.03*dirSign)%1.0);
            for(int i=0;i<segs;i++) {
                double f0=i/(double)segs,f1=(i+1)/(double)segs;
                double h0=riftHalfHeight(rf,f0)*billow;
                double h1=riftHalfHeight(rf,f1)*billow;
                double wave0=Math.sin(f0*Math.PI*4.0+animTick*0.14*dirSign)*0.16*rf.t;
                double wave1=Math.sin(f1*Math.PI*4.0+animTick*0.14*dirSign)*0.16*rf.t;
                Vec3 c0=rf.origin.add(rf.axis.scale(rf.length*f0)).add(rf.up.scale(riftCurveY(rf,f0)+wave0)).add(rf.side.scale(riftJitterX(f0)*1.3+dirSign*0.08*rf.t));
                Vec3 c1=rf.origin.add(rf.axis.scale(rf.length*f1)).add(rf.up.scale(riftCurveY(rf,f1)+wave1)).add(rf.side.scale(riftJitterX(f1)*1.3+dirSign*0.08*rf.t));
                float u0=(float)(f0*2.1+uShift);
                float u1=(float)(f1*2.1+uShift);
                emitTexQuad(buf,mat,
                        c0.add(planeUp.scale(h0)),u0,vf0,
                        c1.add(planeUp.scale(h1)),u1,vf0,
                        c1.subtract(planeUp.scale(h1)),u1,vf1,
                        c0.subtract(planeUp.scale(h0)),u0,vf1,
                        cr,cg,cb,al);
            }
        }
    }

    record Mesh(BufferBuilder buf,Matrix4f matrix,Vec3 eye,double time) {
        void point(Vec3 p,int color,int alpha){
            buf.vertex(matrix,(float)p.x,(float)p.y,(float)p.z).color(color>>16&255,color>>8&255,color&255,Math.max(0,Math.min(255,alpha))).endVertex();
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int alpha){
            if(alpha<=1) return;
            point(a,color,alpha);point(b,color,alpha);point(c,color,alpha);point(d,color,alpha);
        }
        void tri(Vec3 a,Vec3 b,Vec3 c,int color,int alpha){
            quad(a,b,c,c,color,alpha);
        }
        void ribbon(Vec3 a,Vec3 b,Vec3 side,int color,int alpha){
            quad(a.add(side),a.subtract(side),b.subtract(side),b.add(side),color,alpha);
        }
        void line(Vec3 a,Vec3 b,double width,int color,int alpha){
            var d=b.subtract(a);
            if(d.lengthSqr()<1e-10) return;
            var n=d.cross(eye.subtract(a));
            if(n.lengthSqr()<1e-10) return;
            ribbon(a,b,n.normalize().scale(width),color,alpha);
        }
        void beam(Vec3 a,Vec3 b,double radius,int color){
            var axis=b.subtract(a).normalize();
            var side=axis.cross(Math.abs(axis.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
            for(int i=0;i<4;i++){
                var offset=side.scale(Math.cos(i*Math.PI/4)).add(axis.cross(side).scale(Math.sin(i*Math.PI/4)));
                ribbon(a,b,offset.scale(radius*1.45),color,36);
                ribbon(a,b,offset.scale(radius*.72),color,136);
                ribbon(a,b,offset.scale(radius*.19),0xfff8fc,230);
            }
        }
        void sigil(Vec3 center,Vec3 axis,double radius,int color){
            var u=axis.cross(Math.abs(axis.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize().scale(radius);
            var v=axis.cross(u);
            Vec3[] dots=new Vec3[24];
            for(int i=0;i<24;i++){
                double a=time+i*Math.PI/12;
                dots[i]=u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            }
            for(int i=0;i<24;i++) {
                var a=dots[i];var b=dots[(i+1)%24];
                quad(center.add(a),center.add(b),center.add(b.scale(.92)),center.add(a.scale(.92)),color,230);
                if(i%4==0) line(center.add(a.scale(.85)),center.add(dots[(i+8)%24].scale(.85)),radius*.024,color,245);
            }
        }
        Vec3 radial(Vec3 u,Vec3 v,double a){
            return u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
        }
        private void billboardBases(Vec3 pos,Vec3[] outUV) {
            var toEye=eye.subtract(pos);
            if(toEye.lengthSqr()<1e-6) toEye=new Vec3(0,0,1);
            else toEye=toEye.normalize();
            var u=toEye.cross(Math.abs(toEye.y)>0.92?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
            var v=toEye.cross(u).normalize();
            outUV[0]=u;
            outUV[1]=v;
        }
        /** Crisp 4-point tapered diamond diffraction star spike (matching Astral starlight aesthetic). */
        void diamondSpike(Vec3 c,Vec3 u,Vec3 v,double len,double halfW,double rot,int coreCol,int outerCol,int alpha) {
            if(alpha<=2) return;
            for(int i=0;i<4;i++) {
                double a=rot+i*Math.PI*0.5;
                var dir=radial(u,v,a);
                var perp=radial(u,v,a+Math.PI*0.5);
                var tip=c.add(dir.scale(len));
                var l=c.add(dir.scale(len*0.18)).add(perp.scale(halfW));
                var r=c.add(dir.scale(len*0.18)).subtract(perp.scale(halfW));
                quad(c,l,tip,r,outerCol,(int)(alpha*0.85));
                var il=c.add(dir.scale(len*0.16)).add(perp.scale(halfW*0.42));
                var ir=c.add(dir.scale(len*0.16)).subtract(perp.scale(halfW*0.42));
                quad(c,il,c.add(dir.scale(len*0.64)),ir,coreCol,alpha);
            }
        }
        /** Octahedral crystalline 3D star body spinning on arbitrary axes. */
        void octahedron(Vec3 c,double r,double rotY,double rotX,int color,int alpha) {
            double cy=Math.cos(rotY),sy=Math.sin(rotY);
            double cx=Math.cos(rotX),sx=Math.sin(rotX);
            Vec3[] base={
                    new Vec3(0,1,0), new Vec3(0,-1,0),
                    new Vec3(1,0,0), new Vec3(0,0,1), new Vec3(-1,0,0), new Vec3(0,0,-1)
            };
            Vec3[] v=new Vec3[6];
            for(int i=0;i<6;i++) {
                var p=base[i];
                double y1=p.y*cx-p.z*sx;
                double z1=p.y*sx+p.z*cx;
                double x2=p.x*cy+z1*sy;
                double z2=-p.x*sy+z1*cy;
                v[i]=c.add(x2*r,y1*r,z2*r);
            }
            int[][] tris={{0,2,3},{0,3,4},{0,4,5},{0,5,2},{1,3,2},{1,4,3},{1,5,4},{1,2,5}};
            for(int i=0;i<tris.length;i++) {
                int[] f=tris[i];
                int al=i%2==0?alpha:(int)(alpha*0.82);
                tri(v[f[0]],v[f[1]],v[f[2]],color,al);
            }
        }
        /** Tilted thin glowing orbital halo ring. */
        void haloRing(Vec3 c,Vec3 u,Vec3 v,double rIn,double rOut,int segs,int color,int alpha) {
            if(alpha<=2) return;
            for(int i=0;i<segs;i++) {
                double a0=i*Math.PI*2.0/segs;
                double a1=(i+1)*Math.PI*2.0/segs;
                var d0=radial(u,v,a0);
                var d1=radial(u,v,a1);
                quad(c.add(d0.scale(rIn)),c.add(d1.scale(rIn)),c.add(d1.scale(rOut)),c.add(d0.scale(rOut)),color,alpha);
            }
        }
        void prism(Vec3 center,Vec3 axis,double radius){
            var spell=GALAXIA.slot(1);
            var u=axis.cross(Math.abs(axis.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
            var v=axis.cross(u);
            for(int layer=0;layer<2;layer++){
                var c=center.add(axis.scale(.06*layer));
                double r=radius*(layer==0?1:.72);
                for(int i=0;i<48;i++){
                    double a=time*(layer==0?1:-1.6)+i*Math.PI/24;
                    var d=radial(u,v,a);
                    int color=spell.color(i/8+layer);
                    var p=c.add(d.scale(r));
                    line(p,c.add(radial(u,v,a+Math.PI/24).scale(r)),.009,color,220);
                    if(i%8==0){
                        line(p,c.add(radial(u,v,a+Math.PI*2/3).scale(r)),.005,color,185);
                        line(c.add(d.scale(r*.9)),c.add(d.scale(r*1.09)),.014,0xffffff,245);
                    }
                }
            }
        }
        /** Upgraded Wave Star projectile: comet trail, 3D faceted crystal star, orbital halo & 8-point spikes. */
        void waveStar(SpellCasting.Shape s,float partial,double animTick){
            var c=s.start().lerp(s.end(),partial);
            var vel=s.end().subtract(s.start());
            var dir=vel.lengthSqr()>1e-6?vel.normalize():new Vec3(0,0,1);
            double r=s.radius()*(s.impact()?1.12+0.35*partial:0.95);
            int tint=s.color();
            double spin=animTick*0.22+tint*0.001;

            // 1. Long tapered shooting-star comet trail (3.4 blocks behind current pos)
            double trailLen=s.impact()?1.8:3.4;
            int tSegs=8;
            for(int i=0;i<tSegs;i++) {
                double f0=i/(double)tSegs,f1=(i+1)/(double)tSegs;
                var p0=c.subtract(dir.scale(trailLen*f0));
                var p1=c.subtract(dir.scale(trailLen*f1));
                double w0=r*(0.52*(1-f0)+0.04);
                double w1=r*(0.52*(1-f1)+0.04);
                int al=(int)(175*(1-f0)*(1-f0));
                line(p0,p1,w0*0.95,tint,al/2);
                line(p0,p1,w0*0.42,tint,al);
                line(p0,p1,w1*0.18,0xFFFCEE,Math.min(255,(int)(al*1.3)));
            }

            // 8 twinkling pixel diamond stardust motes drifting along the comet wake
            Vec3[] uv=new Vec3[2];
            billboardBases(c,uv);
            var perp=dir.cross(Math.abs(dir.y)>0.92?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
            var up=dir.cross(perp).normalize();
            for(int i=0;i<8;i++) {
                double back=0.45+i*0.38;
                double ang=i*2.3999+animTick*0.15;
                double spread=0.14+0.06*(i%3);
                var sp=c.subtract(dir.scale(back))
                        .add(perp.scale(Math.cos(ang)*spread))
                        .add(up.scale(Math.sin(ang)*spread));
                float tw=0.45f+0.55f*Math.abs(Mth.sin((float)(animTick*0.32+i*1.9)));
                double ms=r*(0.16+0.12*(1-i/8.0))*tw;
                int mCol=(i%2==0)?0xFFFDF2:tint;
                quad(sp.add(uv[1].scale(ms)),sp.add(uv[0].scale(ms)),sp.subtract(uv[1].scale(ms)),sp.subtract(uv[0].scale(ms)),mCol,(int)(235*tw));
            }

            // 2. Spinning 3D faceted crystalline star core (bright white-gold inside tinted prism shell)
            octahedron(c,r*0.58,spin*1.3,-spin*0.7,tint,195);
            octahedron(c,r*0.34,-spin*1.7,spin*1.1,0xFFFDF6,252);

            // 3. Tilted rotating orbital halo ring around the star
            var ringU=perp.scale(Math.cos(spin*0.8)).add(dir.scale(Math.sin(spin*0.8))).normalize();
            var ringV=up.scale(Math.cos(0.45)).add(ringU.cross(up).scale(Math.sin(0.45))).normalize();
            haloRing(c,ringU,ringV,r*0.86,r*1.04,18,tint,178);
            haloRing(c,ringU,ringV,r*0.92,r*0.98,18,0xFFFFFF,155);

            // 4. 8-point tapered diamond diffraction spikes (4 long primary + 4 45°-rotated secondary)
            diamondSpike(c,uv[0],uv[1],r*1.95,r*0.20,spin*0.45,0xFFFDF5,tint,248);
            diamondSpike(c,uv[0],uv[1],r*1.25,r*0.14,spin*0.45+Math.PI*0.25,0xFFFFFF,tint,192);

            // 5. Impact starburst: expanding prismatic halo ring + 12 radial diamond shards + core flash
            if(s.impact()) {
                double ir=r*(1.35+1.15*partial);
                int ial=(int)(240*(1-partial*0.75));
                haloRing(c,uv[0],uv[1],ir*0.78,ir*0.98,20,tint,ial);
                haloRing(c,uv[0],uv[1],ir*0.86,ir*0.94,20,0xFFFFFF,ial);
                for(int i=0;i<12;i++) {
                    double a=i*Math.PI/6.0+partial*0.35;
                    var d=radial(uv[0],uv[1],a);
                    var p=radial(uv[0],uv[1],a+Math.PI*0.5);
                    var base=c.add(d.scale(ir*0.65));
                    var tip=c.add(d.scale(ir*1.48));
                    double sw=r*0.14*(1-partial*0.5);
                    quad(base,c.add(d.scale(ir*0.92)).add(p.scale(sw)),tip,c.add(d.scale(ir*0.92)).subtract(p.scale(sw)),
                            i%2==0?0xFFFDF4:tint,ial);
                }
            }
        }
        /** Additive highlight layer for Cosmic Rupture: jagged rift lips, crescent gleam, 40 stars & end shatter. */
        void ruptureGlow(SpellCasting.Shape s,float partial,double animTick){
            RiftFrame rf=buildRiftFrame(s,partial);
            int segs=28;
            int al=(int)(245*rf.fade);
            if(al<=2) return;

            // 1. Luminous jagged fracture rim tracing upper & lower chasm lips (NO perpendicular sticks!)
            Vec3 prevU=null,prevL=null;
            for(int i=0;i<=segs;i++) {
                double f=i/(double)segs;
                double h=riftHalfHeight(rf,f);
                var ctr=rf.origin.add(rf.axis.scale(rf.length*f)).add(rf.up.scale(riftCurveY(rf,f))).add(rf.side.scale(riftJitterX(f)));
                var upPt=ctr.add(rf.up.scale(h));
                var loPt=ctr.subtract(rf.up.scale(h));
                if(prevU!=null) {
                    // Outer sapphire-violet bloom, vivid cyan-teal edge, razor white highlight
                    line(prevU,upPt,0.22,0x5878FF,al/3);
                    line(prevU,upPt,0.085,0x56E4FF,(int)(al*0.88));
                    line(prevU,upPt,0.032,0xF2FDFF,al);

                    line(prevL,loPt,0.22,0x7A60FF,al/3);
                    line(prevL,loPt,0.085,0x52E8C0,(int)(al*0.88));
                    line(prevL,loPt,0.032,0xF2FDFF,al);

                    // Central fine starlight seam along the dimensional tear axis
                    double seamW=0.055*Math.sin(Math.PI*f);
                    var prevC=rf.origin.add(rf.axis.scale(rf.length*(i-1)/(double)segs))
                            .add(rf.up.scale(riftCurveY(rf,(i-1)/(double)segs)))
                            .add(rf.side.scale(riftJitterX((i-1)/(double)segs)));
                    line(prevC,ctr,seamW*1.9,0x60C8FF,al/2);
                    line(prevC,ctr,seamW*0.65,0xFFFFFF,(int)(al*0.92));
                }
                prevU=upPt;
                prevL=loPt;
            }

            // 2. Razor-bright crescent blade edge gleam arcing near the caster
            if(rf.t<0.78f) {
                float sf=1f-rf.t/0.78f;
                int sal=(int)(248*sf);
                int arcSegs=22;
                Vec3 prevEdge=null;
                for(int i=0;i<=arcSegs;i++) {
                    double u=i/(double)arcSegs;
                    double a=1.35-u*2.65-0.45*rf.t;
                    double env=Math.sin(Math.PI*u);
                    var d=rf.axis.scale(Math.cos(a)).add(rf.up.scale(Math.sin(a)));
                    var edge=s.start().add(d.scale(2.55+1.32*env));
                    if(prevEdge!=null) {
                        line(prevEdge,edge,0.16*env+0.02,0x52E8C0,sal/2);
                        line(prevEdge,edge,0.065*env+0.015,0x82E4FF,sal);
                        line(prevEdge,edge,0.026*env+0.01,0xFFFFFF,sal);
                    }
                    prevEdge=edge;
                }
            }

            // 3. 40 twinkling 4-point diamond stars & pixel stardust inside & around the dark cosmos tear
            Vec3[] uv=new Vec3[2];
            for(int i=0;i<40;i++) {
                double f=0.06+0.88*((i*0.6180339887)%1.0);
                double hMax=riftHalfHeight(rf,f)*1.18;
                double offY=((((i*37)%19)/18.0)*2.0-1.0)*hMax;
                double offX=((((i*53)%17)/16.0)*2.0-1.0)*(0.45+0.42*rf.t);
                var sp=rf.origin.add(rf.axis.scale(rf.length*f))
                        .add(rf.up.scale(riftCurveY(rf,f)+offY))
                        .add(rf.side.scale(riftJitterX(f)+offX));
                float twinkle=0.40f+0.60f*Math.abs(Mth.sin((float)(animTick*(0.24+(i%5)*0.04)+i*1.73)));
                int col=GALAXIA_STAR_PALETTE[i%GALAXIA_STAR_PALETTE.length];
                int sal=(int)(248*rf.fade*twinkle);
                if(sal<=4) continue;
                billboardBases(sp,uv);
                double slen=(0.18+0.19*(i%3))*twinkle*(0.75+0.35*rf.open);
                if(i%3==0) {
                    diamondSpike(sp,uv[0],uv[1],slen*1.45,slen*0.24,animTick*0.04+i,0xFFFDF8,col,sal);
                } else {
                    double hs=slen*0.42;
                    quad(sp.add(uv[1].scale(hs)),sp.add(uv[0].scale(hs)),sp.subtract(uv[1].scale(hs)),sp.subtract(uv[0].scale(hs)),col,sal);
                }
            }

            // 4. Far-end dimensional shatter bloom at s.end()
            var endPt=s.end();
            billboardBases(endPt,uv);
            double endR=(0.65+2.05*rf.open);
            int eal=(int)(225*rf.fade);
            haloRing(endPt,uv[0],uv[1],endR*0.72,endR*0.92,20,0x52E8C0,(int)(eal*0.82));
            haloRing(endPt,uv[0],uv[1],endR*0.48,endR*0.64,18,0x60C8FF,eal);
            diamondSpike(endPt,uv[0],uv[1],endR*1.25,0.16,animTick*0.06,0xFFFFFF,0x60D0FF,eal);
            for(int i=0;i<10;i++) {
                double a=i*Math.PI*2.0/10.0+rf.t*0.8;
                var d=radial(uv[0],uv[1],a);
                var p=radial(uv[0],uv[1],a+Math.PI*0.5);
                var tip=endPt.add(d.scale(endR*(1.12+0.28*(i%2))));
                var base=endPt.add(d.scale(endR*0.45));
                quad(base,endPt.add(d.scale(endR*0.72)).add(p.scale(0.11)),tip,endPt.add(d.scale(endR*0.72)).subtract(p.scale(0.11)),
                        i%2==0?0x56E4FF:0x9872FF,eal);
            }
        }
        Vec3 shell(Vec3 center,int ring,int segment){
            double angle=time*.25+(segment+.5*(ring%2))*Math.PI/5;
            double phi=(ring-2)*Math.PI/4;
            return center.add(Math.cos(angle)*Math.cos(phi),1.23*Math.sin(phi),Math.sin(angle)*Math.cos(phi));
        }
        void barrier(Vec3 center,int color){
            for(int j=0;j<4;j++) for(int i=0;i<10;i++){
                var a=shell(center,j,i);var b=shell(center,j,i+1);
                var c=shell(center,j+1,i+1);var d=shell(center,j+1,i);
                quad(a,b,c,d,color,18+(i+j)%2*12);
                line(a,b,.009,color,165);
                line(a,d,.009,color,155);
            }
        }
    }
}
