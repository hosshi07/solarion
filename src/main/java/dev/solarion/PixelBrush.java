package dev.solarion;

import net.minecraft.world.phys.Vec3;
import static dev.solarion.PixelLibrary.*;

/** Hard-edged quads in a single world-space batch. All distances are blocks. */
record PixelBrush(SpellVisuals.Mesh mesh,int[] palette,double alpha,PixelLibrary library) {
    private static final Vec3 UP=new Vec3(0,1,0),X=new Vec3(1,0,0),Z=new Vec3(0,0,1);
    private static final double TAU=Math.PI*2;
    private static Vec3 side(Vec3 axis){return axis.cross(Math.abs(axis.y)>.95?X:UP).normalize();}
    private int opacity(double amount){return (int)(255*Math.min(1,Math.max(0,amount*alpha)));}
    private void tile(Vec3 p,Vec3 u,Vec3 v,int color,double amount){
        mesh.quad(p.subtract(u).subtract(v),p.add(u).subtract(v),p.add(u).add(v),p.subtract(u).add(v),
                palette[color],opacity(amount));
    }
    void sprite(Vec3 p,String name,double size,double strength){
        var rows=library.sprites().get(name);
        var axis=mesh.eye().subtract(p).normalize();
        var u=side(axis);
        var v=u.cross(axis);
        double step=size/Math.max(rows.size(),rows.get(0).length());
        for(int j=0;j<rows.size();j++){
            String row=rows.get(j);
            for(int i=0;i<row.length();i++){
                char c=row.charAt(i);
                if(c=='.') continue;
                int a=i;
                while(i+1<row.length() && row.charAt(i+1)==c)i++;
                var center=p.add(u.scale((a+i+1-row.length())*.5*step)).add(v.scale(((rows.size()-1)*.5-j)*step));
                tile(center,u.scale((i-a+1)*step*.5),v.scale(step*.5),c-'0',strength);
            }
        }
    }
    private void box(Vec3 p,Vec3 u,Vec3 v,Vec3 w,int color,double opacity){
        for(int sign=-1;sign<=1;sign+=2) {
            tile(p.add(w.scale(sign)),u,v,color,opacity);
            tile(p.add(u.scale(sign)),v,w,color==0?1:color,opacity);
            tile(p.add(v.scale(sign)),u,w,sign>0?color:1,opacity);
        }
    }
    private void ring(Vec3 center,Vec3 u,Vec3 v,double r,int steps,double phase,boolean runes){
        double cell=TAU*r/steps;
        if(cell<=0) return;
        var dx=u.scale(cell*.51);var dy=v.scale(cell*.51);
        for(int i=0;i<steps;i++){
            double angle=TAU*i/steps;
            double a=Math.cos(angle),b=Math.sin(angle);
            var radial=u.scale(Math.rint(a*r/cell)*cell).add(v.scale(Math.rint(b*r/cell)*cell));
            tile(center.add(radial),dx,dy,i%4==0?2:0,.93);
            if(runes && i%4==0) {
                double rot=angle+Math.floor(phase*8)*TAU/32;
                var ray=u.scale(Math.cos(rot)).add(v.scale(Math.sin(rot)));
                var tangent=v.scale(Math.cos(rot)).subtract(u.scale(Math.sin(rot)));
                tile(center.add(ray.scale(.68*r)),dx,dy,3,1);
                tile(center.add(ray.scale(.68*r-cell)).add(tangent.scale(cell)),dx,dy,0,.88);
                tile(center.add(ray.scale(1.14*r)),dx.scale(.6),dy.scale(.6),2,.95);
            }
        }
    }
    private void tube(Vec3 from,Vec3 to,Vec3 u,Vec3 v,double r,int color,double amount){
        var a=u.scale(r);var b=v.scale(r);
        for(int i=-1;i<=1;i+=2){
            mesh.ribbon(from.add(a.scale(i)),to.add(a.scale(i)),b,palette[color],opacity(amount));
            mesh.ribbon(from.add(b.scale(i)),to.add(b.scale(i)),a,palette[color],opacity(amount));
        }
        tile(to,a,b,color,amount);
    }

    private void taperFace(Vec3 a0,Vec3 a1,Vec3 b1,Vec3 b0,int color,int al0,int al1){
        mesh.point(a0,color,al0);mesh.point(a1,color,al0);mesh.point(b1,color,al1);mesh.point(b0,color,al1);
    }
    private void taperTube(Vec3 from,Vec3 to,Vec3 u,Vec3 v,double r0,double r1,int color,double alpha0,double alpha1){
        int al0=opacity(alpha0),al1=opacity(alpha1),col=palette[color];
        var au=u.scale(r0);var av=v.scale(r0);
        var bu=u.scale(r1);var bv=v.scale(r1);
        taperFace(from.add(au).add(av),from.add(au).subtract(av),to.add(bu).subtract(bv),to.add(bu).add(bv),col,al0,al1);
        taperFace(from.subtract(au).subtract(av),from.subtract(au).add(av),to.subtract(bu).add(bv),to.subtract(bu).subtract(bv),col,al0,al1);
        taperFace(from.subtract(au).add(av),from.add(au).add(av),to.add(bu).add(bv),to.subtract(bu).add(bv),col,al0,al1);
        taperFace(from.add(au).subtract(av),from.subtract(au).subtract(av),to.subtract(bu).subtract(bv),to.add(bu).subtract(bv),col,al0,al1);
    }
    private void pulseRing(Vec3 center,Vec3 u,Vec3 v,double r,int segs,double spin,int color,double amount){
        double cell=Math.max(0.032,TAU*r/segs*0.42);
        var dx=u.scale(cell);var dy=v.scale(cell);
        for(int i=0;i<segs;i++){
            double ang=spin+TAU*i/segs;
            var radial=u.scale(Math.cos(ang)*r).add(v.scale(Math.sin(ang)*r));
            tile(center.add(radial),dx,dy,color,i%2==0?amount:amount*0.72);
        }
    }
    private void drawBeamSegment(Vec3 a,Vec3 b,Vec3 u,Vec3 v,double r0,double r1,double a0,double a1,double coreRatio){
        taperTube(a,b,u,v,r0,r1,1,a0*0.38,a1*0.38);
        taperTube(a,b,u,v,r0*0.78,r1*0.78,0,a0*0.78,a1*0.78);
        taperTube(a,b,u,v,r0*0.44,r1*0.44,3,a0*0.82,a1*0.82);
        taperTube(a,b,u,v,r0*coreRatio,r1*coreRatio,2,a0*0.90,a1*0.90);
    }

    void body(Layer l,Grade grade,Vec3 from,Vec3 to,double size,int steps,int age){
        double t=(age+1d)/l.life();
        var delta=to.subtract(from);
        double len=delta.length();
        var axis=len<.001?Z:delta.scale(1.0/len);
        var u=side(axis);var v=u.cross(axis);
        double phase=Math.floor(mesh.time()*8)/8;
        switch(l.shape()){
            case BOLT -> {
                mesh.ribbon(from,to,u.scale(size*.17),palette[1],opacity(.82));
                mesh.ribbon(from,to,v.scale(size*.1),palette[0],opacity(.95));
                sprite(to,l.sprite(),size,1);
            }
            case BEAM -> {
                if(len<.05) return;
                boolean nearCam=from.distanceToSqr(mesh.eye())<3.6;
                double pulse=1.0+0.05*Math.sin(mesh.time()*4.0);
                double rMid=size*pulse;
                double coreRatio=Math.min(0.22,grade.core()*0.34);
                double headLen=Math.min(nearCam?2.4:1.35,len*0.32);
                double tailLen=Math.min(1.1,len*0.24);
                double rStart=size*(nearCam?0.22:0.32);
                double rEnd=size*0.34;
                double nearAlpha=nearCam?0.36:0.78;
                Vec3 pHead=from.add(axis.scale(headLen));
                Vec3 pTail=to.subtract(axis.scale(tailLen));
                if(headLen+tailLen>=len){
                    Vec3 mid=from.lerp(to,0.5);
                    drawBeamSegment(from,mid,u,v,rStart,rMid,nearAlpha,1.0,coreRatio);
                    drawBeamSegment(mid,to,u,v,rMid,rEnd,1.0,0.85,coreRatio);
                } else {
                    drawBeamSegment(from,pHead,u,v,rStart,rMid,nearAlpha,1.0,coreRatio);
                    drawBeamSegment(pHead,pTail,u,v,rMid,rMid,1.0,1.0,coreRatio);
                    drawBeamSegment(pTail,to,u,v,rMid,rEnd,1.0,0.85,coreRatio);
                }
                // Compact energy pulse rings scrolling from muzzle toward target
                double spacing=Math.max(1.2,l.width());
                int ringSegs=Math.max(10,Math.min(14,steps));
                double ringOffset=(mesh.time()*3.2)%spacing;
                for(double d=Math.max(0.55,ringOffset);d<len-0.45;d+=spacing){
                    double fade=d<headLen?nearAlpha+(1.0-nearAlpha)*(d/headLen):1.0;
                    int ringCol=((int)Math.floor(d/spacing))%2==0?3:0;
                    pulseRing(from.add(axis.scale(d)),u,v,rMid*1.04,ringSegs,mesh.time()*1.5+d,ringCol,0.78*fade);
                }
                // Two counter-winding flowing pixel streaks orbiting the beam
                double dashStep=2.2;
                double dashLen=0.75;
                double dashScroll=(mesh.time()*3.2)%dashStep;
                for(int strand=0;strand<2;strand++){
                    double dir=strand==0?1.0:-1.0;
                    int sCol=strand==0?0:3;
                    for(double d=dashScroll+strand*(dashStep*0.5);d<len-0.35;d+=dashStep){
                        double d1=Math.min(len-0.2,d+dashLen);
                        if(d1-d<0.15) continue;
                        double fade=d<headLen?nearAlpha+(1.0-nearAlpha)*(d/headLen):1.0;
                        double a0=dir*(d*0.9-mesh.time()*2.6)+strand*Math.PI;
                        double a1=dir*(d1*0.9-mesh.time()*2.6)+strand*Math.PI;
                        double orbit=rMid*0.90;
                        Vec3 s0=from.add(axis.scale(d)).add(u.scale(Math.cos(a0)*orbit)).add(v.scale(Math.sin(a0)*orbit));
                        Vec3 s1=from.add(axis.scale(d1)).add(u.scale(Math.cos(a1)*orbit)).add(v.scale(Math.sin(a1)*orbit));
                        Vec3 perp=s1.subtract(s0).cross(mesh.eye().subtract(s0));
                        double pLen=perp.length();
                        if(pLen>1e-4) mesh.ribbon(s0,s1,perp.scale(size*0.18/pLen),palette[sCol],opacity(0.86*fade));
                    }
                }
                // Small muzzle glow & orbiting ember tiles at origin
                sprite(from,"cross",size*(nearCam?1.1:1.9),nearCam?0.55:0.92);
                double chip=Math.max(0.03,size*0.24);
                for(int i=0;i<2;i++){
                    double a=mesh.time()*4.5+i*Math.PI;
                    var ep=from.add(u.scale(Math.cos(a)*rMid*1.15)).add(v.scale(Math.sin(a)*rMid*1.15));
                    tile(ep,u.scale(chip),v.scale(chip),i==0?0:3,nearCam?0.55:0.85);
                }
            }
            case CIRCLE -> ring(from,u,v,size,steps,phase,true);
            case HIT -> {
                if(age==0) sprite(to,"cross",size*Math.max(0.75,grade.core()),0.95);
                ring(to,u,v,size*t,steps,0,false);
            }
            case EXPLOSION,RING -> ring(from,X,Z,size*Math.ceil(t*steps)/steps,steps,0,false);
            case CRACK -> {
                for(int j=0;j<l.count();j++) {
                    double angle=j*TAU/l.count();
                    for(int i=1;i<=steps*t;i++){
                        double a=angle+.14*Math.sin(i*1.7+j);
                        double half=size/steps*.62;
                        var p=from.add(Math.rint(Math.cos(a)*i)*size/steps,0,Math.rint(Math.sin(a)*i)*size/steps);
                        tile(p,X.scale(half),Z.scale(half),i%3==0?2:0,1-t*.6);
                    }
                }
            }
            case SLASH -> {
                var across=u.scale(Math.cos(l.rotation())).add(v.scale(Math.sin(l.rotation())));
                var up=axis.cross(across);
                double pixel=size*2/steps;
                for(int i=0;i<=steps;i++){
                    double x=i*2d/steps-1;
                    double h=Math.sqrt(Math.max(0,1-x*x));
                    var p=from.add(across.scale(x*size)).add(up.scale(Math.rint(h*l.curve()*steps)*pixel+t*l.speed()));
                    for(int row=0;row<=Math.ceil(h*l.width()/pixel);row++)
                        tile(p.subtract(up.scale(row*pixel)),across.scale(pixel*.51),up.scale(pixel*.51),
                                row==0?2:row==1?3:0,1-t*.65);
                }
            }
            case BARRIER -> {
                for(int i=0;i<steps;i++){
                    double a=TAU*i/steps,b=TAU*(i+1)/steps;
                    var left=from.add(Math.cos(a)*size,0,Math.sin(a)*size);
                    var right=from.add(Math.cos(b)*size,0,Math.sin(b)*size);
                    var height=UP.scale(size*2);
                    mesh.quad(left,right,right.add(height),left.add(height),palette[0],opacity(.14));
                    for(int k=0;k<steps;k++) tile(left.add(height.scale(k/(double)steps)),X.scale(size/steps),UP.scale(size/steps),3,.75);
                }
            }
            case MODEL -> {
                double collapse=l.breakTicks()>0?Math.min(1,(l.life()-age)/(double)l.breakTicks()):1;
                for(var part:library.meshes().get(l.model())) {
                    if(age<part.delay())continue;
                    double growth=l.grow()==0?1:Math.min(1,(age-part.delay()+1d)/l.grow());
                    double scale=size*growth/16;
                    float rotation=(float)(age*l.rotation());
                    var p=from.add(new Vec3(part.x(),part.y(),part.z()).yRot(rotation).scale(scale*(2-collapse)));
                    float tilt=(float)(part.tilt()*growth);
                    box(p,X.zRot(tilt).yRot(rotation).scale(part.w()*scale*collapse/2),
                            UP.zRot(tilt).yRot(rotation).scale(part.h()*scale*collapse/2),
                            Z.yRot(rotation).scale(part.d()*scale*collapse/2),part.color(),collapse);
                }
            }
            case HEAL,AURA,DUST -> { /* Sprite motion is batched by PixelFx. */ }
        }
    }
}
