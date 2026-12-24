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

    void body(Layer l,Grade grade,Vec3 from,Vec3 to,double size,int steps,int age){
        double t=(age+1d)/l.life();
        var axis=to.subtract(from).normalize();
        if(axis.lengthSqr()<.01) axis=Z;
        var u=side(axis);var v=u.cross(axis);
        double phase=Math.floor(mesh.time()*8)/8;
        switch(l.shape()){
            case BOLT -> {
                mesh.ribbon(from,to,u.scale(size*.17),palette[1],opacity(.82));
                mesh.ribbon(from,to,v.scale(size*.1),palette[0],opacity(.95));
                sprite(to,l.sprite(),size,1);
            }
            case BEAM -> {
                tube(from,to,u,v,size,1,.28);
                tube(from,to,u,v,size*.76,0,.48);
                tube(from,to,u,v,size*grade.core(),2,.96);
                double length=from.distanceTo(to);
                for(double d=1+(phase%1)*l.width();d<length;d+=Math.max(l.width(),length/library.limit()))
                    ring(from.add(axis.scale(d)),u,v,size*1.45,steps,0,false);
            }
            case CIRCLE -> ring(from,u,v,size,steps,phase,true);
            case HIT -> {
                if(age==0) sprite(to,"cross",size*grade.core(),1);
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
