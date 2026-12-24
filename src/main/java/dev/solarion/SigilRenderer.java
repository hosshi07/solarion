package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.io.*;
import java.util.*;
import static dev.solarion.SigilArt.*;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class SigilRenderer {
    private record Show(SigilStart packet,SpellBook.Spell spell,Pattern pattern,ClientLevel level) {}
    private static final List<Show> shows=new ArrayList<>();
    private static Map<String,Pattern> patterns=Map.of();
    private static final org.joml.Matrix4f VIEW=new org.joml.Matrix4f();
    private static SigilArt art;

    static void reload(net.minecraft.server.packs.resources.ResourceManager manager) throws IOException {
        try(var reader=manager.openAsReader(Meadow.id("vfx/sigils.json"))){
            var next=SigilArt.read(reader);
            var compiled=new HashMap<String,Pattern>();
            for(String key:next.styles().keySet()) compiled.put(key,next.compile(key));
            art=next;
            patterns=Map.copyOf(compiled);
            shows.clear();
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){shows.clear();}

    static void start(SigilStart packet){
        var level=Minecraft.getInstance().level;
        if(art==null) {
            try {reload(Minecraft.getInstance().getResourceManager());}
            catch(IOException ex){throw new UncheckedIOException(ex);}
        }
        var pattern=patterns.get(packet.definition());
        if(level==null || pattern==null) return;
        for(var book:SpellBook.BOOKS.values()) for(var spell:book.skills()){
            if(packet.definition().equals(spell.circle())){
                shows.add(new Show(packet,spell,pattern,level));
                return;
            }
        }
    }

    private static double limit(double x){return Mth.clamp(x,0,1);}
    private static double ease(double x){return x*x*(3-2*x);}
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(shows.isEmpty()) return;
        // Preserve the world view before Forge switches stacks for the end-of-level event.
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES){
            VIEW.set(event.getPoseStack().last().pose());
            return;
        }
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null){shows.clear();return;}
        double now=(double)level.getGameTime()+event.getPartialTick();
        shows.removeIf(s->s.level!=level || now-s.packet.start()>=lifetime(s) || now<s.packet.start()-20);
        if(shows.isEmpty()) return;
        var camera=event.getCamera();
        var eye=camera.getPosition();
        shows.sort(Comparator.comparingDouble(s->s.packet.position().distanceToSqr(eye)));
        var tess=Tesselator.getInstance();
        var buffer=tess.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        // Camera-relative doubles preserve line spacing even far from the world origin.
        var mesh=new SpellVisuals.Mesh(buffer,VIEW,Vec3.ZERO,0);
        int count=0,symbols=0;
        double pixel=2*Math.tan(Math.toRadians(mc.options.fov().get()*.5))/mc.getWindow().getHeight();
        for(var show:shows){
            var p=show.packet;
            var s=show.spell;
            var style=show.pattern.style();
            double age=Math.max(0,now-p.start());
            var entity=level.getEntity(p.anchor());
            if(!(entity instanceof LivingEntity owner) || !owner.isAlive() || owner.isSpectator()) continue;
            boolean first=owner==camera.getEntity() && mc.options.getCameraType().isFirstPerson();
            float partial=event.getPartialTick();
            var origin=age<1?p.position():owner.getEyePosition(partial);
            if(origin.distanceToSqr(eye)>art.distance()*art.distance()) continue;
            float yaw=age<1?p.yaw():owner.getViewYRot(partial);
            float pitch=age<1?p.pitch():owner.getViewXRot(partial);
            var axis=Vec3.directionFromRotation(pitch,yaw);
            var right=Vec3.directionFromRotation(0,yaw+90);
            var down=axis.cross(right);
            for(int i=0;i<s.circles() && count<art.maxCircles();i++){
                double angle=TAU*(i+.5)/s.circles();
                var anchor=origin.add(right.scale(s.orbit()*Math.cos(angle))).add(down.scale(s.orbit()*Math.sin(angle)));
                if(level.clip(new ClipContext(origin,anchor,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner)).getType()!=HitResult.Type.MISS) continue;
                var center=anchor.subtract(eye).add(axis.scale(first?style.viewOffset():0));
                double distance=center.length();
                var parts=distance>art.simplifyAt()?show.pattern.far():show.pattern.near();
                var color=show.pattern.palette()[i%show.pattern.palette().length];
                double lock=style.assemble()+i*s.interval();
                double t=limit(age/lock);
                double fade=limit((lifetime(show)-age)/style.fade());
                double elapsed=age-i*s.interval();
                double pulse=elapsed<0?0:limit(1-(elapsed%(s.circles()*s.interval()))/style.pulse());
                double scale=s.radius()*style.scale()*(1-style.recoil()*pulse);
                double seed=((p.seed()>>>i)&15)*TAU/16;
                // Converge depth planes on the apparent center as they settle in first person.
                var depthAxis=first?axis.lerp(center.normalize(),ease(t)):axis;
                var brush=new Brush(mesh,center,right,down.scale(-1),depthAxis,scale,
                        art.minPixels()*pixel*distance,show.pattern.shadow(),color);
                for(var piece:parts){
                    var part=piece.part();
                    double progress=limit((t-part.at())/part.span());
                    if(progress<=0) continue;
                    double timeLeft=(1-t)*lock;
                    double spin=-Math.toRadians(part.spin())*timeLeft*(1-t)*.5;
                    int available=art.maxSymbols()-symbols;
                    symbols+=brush.draw(piece,progress,spin,seed,style,fade,pulse,available);
                }
                count++;
            }
        }
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static double lifetime(Show show){
        var s=show.spell;
        return ((long)s.circles()*s.shots()-1)*s.interval()+show.pattern.style().fade();
    }

    private record Brush(SpellVisuals.Mesh mesh,Vec3 center,Vec3 u,Vec3 v,Vec3 axis,
                         double radius,double minWidth,int shadow,int color){
        Vec3 transform(Point pt,Quaternionf q,double depth,double growth,Part part){
            var w=q.transform(new Vector3f((float)pt.x(),(float)pt.y(),(float)pt.z()));
            return center.add(u.scale(radius*(part.x()+w.x*growth)))
                    .add(v.scale(radius*(part.y()+w.y*growth))).add(axis.scale(radius*(depth+w.z*growth)));
        }
        int draw(Piece layer,double progress,double spin,double seed,Style style,double fade,double pulse,int available){
            var part=layer.part();
            double open=ease(progress);
            double remaining=1-open;
            float angle=(float)Math.toRadians(part.phase());
            var q=new Quaternionf();
            if(part.axis()!=null){
                var a=part.axis();
                q.rotateAxis((float)spin,(float)a[0],(float)a[1],(float)a[2]);
            }
            q.rotateX((float)Math.toRadians(part.tilt()*remaining));
            q.rotateZ(angle+(float)(seed*remaining*.32));
            double growth=.56+.44*open;
            double depth=layer.depth()*style.depth()*(.72+remaining);
            double opacity=fade*part.alpha()*limit(progress*6);
            double half=Math.max(minWidth,radius*part.width())*.5;
            int used=0;
            for(var stroke:layer.strokes()){
                if(stroke.symbol()>=available && stroke.symbol()>=0 || progress<=stroke.begin()) continue;
                used=Math.max(used,stroke.symbol()+1);
                var a=transform(stroke.a(),q,depth,growth,part);
                var b=transform(stroke.b(),q,depth,growth,part);
                if(progress<stroke.end()) b=a.lerp(b,(progress-stroke.begin())/(stroke.end()-stroke.begin()));
                var delta=b.subtract(a);
                if(delta.lengthSqr()<1e-12) continue;
                var normal=delta.cross(a).normalize().scale(half);
                var margin=delta.normalize().scale(half*.32);
                a=a.subtract(margin);
                b=b.add(margin);
                mesh.ribbon(a,b,normal.scale(style.outline()),shadow,(int)(opacity*155));
                mesh.ribbon(a,b,normal,color,(int)(opacity*255));
                if(stroke.highlight()) mesh.ribbon(a,b,normal.scale(.62),0xfff9ef,(int)(opacity*208));
            }
            if(part.type().equals("point")){
                var c=center.add(axis.scale(depth*radius));
                double r=radius*(.028+.06*pulse)*open;
                var x=u.scale(r);var y=v.scale(r);
                mesh.quad(c.add(x),c.add(y),c.subtract(x),c.subtract(y),0xffffff,(int)(opacity*255));
            }
            return used;
        }
    }
}
