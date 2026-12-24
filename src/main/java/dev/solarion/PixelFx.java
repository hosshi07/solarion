package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.*;
import java.util.*;
import static dev.solarion.PixelLibrary.*;

/** Client-only effects. Locations and contact flags arrive from the authoritative cast. */
@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class PixelFx {
    private static PixelLibrary library;
    private static final List<Effect> active=new ArrayList<>();
    // Keep only the latest streamed geometry per owner between network ticks.
    private static final Set<Effect> current=Collections.newSetFromMap(new IdentityHashMap<>());
    private static ClientLevel world;
    private static final Vec3 UP=new Vec3(0,1,0), EAST=new Vec3(1,0,0);

    @Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Assets {
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event){
            event.registerReloadListener((ResourceManagerReloadListener) manager->{
                try(var reader=manager.openAsReader(Meadow.id("vfx/pixel.json"))){
                    library=PixelLibrary.read(reader);
                    SigilRenderer.reload(manager);
                    clear();
                }catch(IOException ex){throw new UncheckedIOException(ex);}
            });
        }
    }
    static void clear(){active.clear();current.clear();world=null;}
    static boolean empty(){return active.isEmpty();}
    static boolean has(String key){return library!=null && key!=null && library.effects().containsKey(key);}

    private record Effect(Entity owner,Vec3 base,Vec3 from,Vec3 to,Layer layer,int[] palette,long born,int seed) {
        boolean expired(long now){
            long lifetime=Math.max(layer.life()+layer.echo(),layer.trail());
            if(current.contains(this)) lifetime=Math.max(lifetime,4);
            return now-born>=lifetime || layer.follow() && owner.isRemoved();
        }
    }
    private static void prune(ClientLevel level){
        if(level!=world){clear();world=level;}
        if(level!=null) {
            long now=level.getGameTime();
            active.removeIf(e->{
                if(!e.expired(now)) return false;
                current.remove(e);
                return true;
            });
        }
    }
    static void receive(SpellCasting.Frame frame){
        var mc=Minecraft.getInstance();
        var owner=mc.level.getEntity(frame.owner());
        if(owner==null) return;
        current.removeIf(e->e.owner==owner);
        prune(mc.level);
        for(var s:frame.shapes()){
            if(!has(s.visual())) continue;
            Vec3 start=s.start(),end=s.end();
            if(s.kind()==SpellBook.Kind.CIRCLES && owner==mc.player && mc.options.getCameraType().isFirstPerson()){
                var shift=end.subtract(start).normalize().scale(2.15);
                start=start.add(shift);end=end.add(shift);
            } else if(s.kind()==SpellBook.Kind.LASER || s.kind()==SpellBook.Kind.BOLT && start.distanceToSqr(owner.getEyePosition())<.01){
                if(s.kind()==SpellBook.Kind.LASER && owner==mc.player && mc.options.getCameraType().isFirstPerson())
                    start=start.lerp(end,Math.min(.45,.95/Math.max(.01,start.distanceTo(end))));
                var hand=Vec3.directionFromRotation(0,owner.getYRot()+90);
                start=start.add(hand.scale(owner instanceof LivingEntity living && living.getMainArm()==HumanoidArm.LEFT?-.35:.35)).add(0,-.24,0);
            }
            emit(owner,s.visual(),s.kind().name(),start,end,s.color());
            if(s.impact()) emit(owner,s.visual(),"HIT",end,end,s.color());
        }
    }
    /** Single trigger for melee, area effects or models. The caller supplies world coordinates. */
    static void play(Entity owner,String effect,Vec3 from,Vec3 to){
        if(!has(effect) || !(owner.level() instanceof ClientLevel level)) return;
        prune(level);
        emit(owner,effect,"ONCE",from,to,0);
    }
    private static void emit(Entity owner,String effect,String channel,Vec3 from,Vec3 to,int tint){
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for(var l:library.effects().get(effect)){
            if(!l.accepts(channel) || active.size()>=library.limit()) continue;
            double range=l.range()>0?l.range():library.distance();
            if(Vec3.atLowerCornerOf(owner.blockPosition()).distanceToSqr(camera)>range*range
                    && from.distanceToSqr(camera)>range*range && to.distanceToSqr(camera)>range*range) continue;
            if(l.shape()==Shape.MODEL && (active.stream().filter(e->e.layer.shape()==Shape.MODEL).count()>=library.models()
                    || active.stream().filter(e->Objects.equals(e.layer.model(),l.model())).count()>=l.cap())) continue;
            var colors=library.materials().get(l.material()).colors();
            if(l.tint() && tint!=0) colors[0]=tint;
            var origin=l.feet()?owner.position().add(0,.03,0):from;
            var instance=new Effect(owner,owner.position(),origin,l.feet()?origin.add(UP):to,l,colors,
                    world.getGameTime()+l.delay(),Objects.hash(origin,world.getGameTime(),owner.getId()));
            active.add(instance);
            if(l.streamed()) current.add(instance);
            if(l.sound()!=null) {
                var sound=net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS.getValue(ResourceLocation.tryParse(l.sound()));
                if(sound!=null) world.playLocalSound(to.x,to.y,to.z,sound,net.minecraft.sounds.SoundSource.PLAYERS,1,1,false);
            }
        }
    }

    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles event){
        var mc=Minecraft.getInstance();
        if(world==null || world!=mc.level || mc.player==null || event.getCamera().getEntity()!=mc.player) return;
        double strength=0;
        for(var e:active) if(e.owner==mc.player && e.layer.shake()>0){
            long age=world.getGameTime()-e.born;
            if(age>=0 && age<e.layer.life()) strength=Math.max(strength,e.layer.shake()*(1-age/(double)e.layer.life()));
        }
        if(strength>0) event.setPitch(event.getPitch()+(float)(strength*library.shakeScale()*Math.sin(world.getGameTime()*2.4)));
    }

    static void render(SpellVisuals.Mesh mesh,float partial){
        var mc=Minecraft.getInstance();
        prune(mc.level);
        int remaining=library.particles();
        for(var e:active){
            var l=e.layer;
            int age=(int)(world.getGameTime()-e.born);
            if(age<0) continue;
            boolean first=e.owner==mc.player && mc.options.getCameraType().isFirstPerson();
            if(first && "hide".equals(l.firstPerson())) continue;
            var move=l.follow()?e.owner.getPosition(partial).subtract(e.base):Vec3.ZERO;
            var from=e.from.add(move);
            var to=e.to.add(move);
            double range=l.range()>0?l.range():library.distance();
            if(from.distanceToSqr(mesh.eye())>range*range && to.distanceToSqr(mesh.eye())>range*range) continue;
            var brush=new PixelBrush(mesh,e.palette,first && "fade".equals(l.firstPerson())?.28:1,library);
            var grade=library.grades().get(l.grade());
            double size=l.size()*grade.size();
            int steps=l.steps()>0?l.steps():24;
            if(l.streamed()) {
                if(current.contains(e)) brush.body(l,grade,from,to,size,steps,0);
            } else if(age<l.life()) brush.body(l,grade,from,to,size,steps,age);
            if(l.echo()>0 && age>=l.echo() && age-l.echo()<l.life())
                new PixelBrush(mesh,e.palette,brush.alpha()*.28,library).body(l,grade,from,to,size,steps,age-l.echo());
            int n=Math.min(remaining,(int)Math.round((l.count()+l.shards())*grade.count()));
            int life=l.trail()>0?l.trail():l.life();
            if(age>=life || n==0 || l.particleSize()<=0) continue;
            remaining-=n;
            var random=new Random(e.seed);
            String sprite=l.sprite()==null?library.materials().get(l.material()).sprite():l.sprite();
            double t=age/(double)life;
            for(int i=0;i<n;i++){
                double angle=random.nextDouble()*Math.PI*2;
                double radius=l.spread()*(.2+random.nextDouble()*.8)*(l.shape()==Shape.AURA?1:t);
                double y=l.speed()*t*(.5+random.nextDouble())-l.gravity()*t*t;
                var origin=switch(l.shape()){
                    case BOLT,BEAM -> from.lerp(to,random.nextDouble());
                    case HIT -> to;
                    default -> from;
                };
                var pos=origin.add(radius*Math.cos(angle),y,radius*Math.sin(angle));
                brush.sprite(pos,l.trailSprite()!=null?l.trailSprite():sprite,
                        l.particleSize()*(1-.65*t),1-t);
            }
        }
    }
}
