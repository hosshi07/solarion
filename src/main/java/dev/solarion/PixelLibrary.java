package dev.solarion;

import com.google.gson.Gson;
import java.util.*;
import java.io.*;

record PixelLibrary(int limit,int particles,int models,int distance,double shakeScale,
                    Map<String,Palette> materials,Map<String,Grade> grades,
                    Map<String,List<String>> sprites,Map<String,List<Part>> meshes,
                    Map<String,List<Layer>> effects) {
    enum Shape { BOLT, BEAM, SLASH, CIRCLE, BARRIER, EXPLOSION, HEAL, AURA, HIT, MODEL, RING, CRACK, DUST }
    record Palette(String main,String shadow,String light,String accent,String sprite) {
        int[] colors(){return new int[]{rgb(main),rgb(shadow),rgb(light),rgb(accent)};}
        private static int rgb(String hex){
            if(hex.length()!=6) throw new IllegalArgumentException(hex);
            return Integer.parseInt(hex,16);
        }
    }
    record Grade(double size,double count,double core) {}
    // Cuboids in model-local sixteenths. Delayed parts allow petals to unfold independently.
    record Part(double x,double y,double z,double w,double h,double d,int color,int delay,double tilt) {}
    record Layer(String channel,Shape shape,String material,String grade,boolean tint,String sprite,
                 double size,int count,int life,int delay,double spread,double speed,double gravity,
                 int trail,String trailSprite,int shards,String sound,double shake,
                 int steps,double width,double curve,int echo,double rotation,
                 String model,int grow,int breakTicks,boolean follow,int cap,int range,String firstPerson,boolean feet,double particleSize) {
        boolean streamed(){return life==1 && ("BOLT".equals(channel) || "CIRCLES".equals(channel) || "LASER".equals(channel));}
        boolean accepts(String source){return channel==null || channel.equals(source);}
    }
    static PixelLibrary read(Reader reader){
        var lib=new Gson().fromJson(reader,PixelLibrary.class);
        if(lib.limit<=0 || lib.particles<=0 || lib.models<0 || lib.distance<=0 || lib.shakeScale<0)
            throw new IllegalArgumentException("Invalid pixel VFX limits");
        for(var p:lib.materials.values()){
            p.colors();
            Objects.requireNonNull(lib.sprites.get(p.sprite),p.sprite);
        }
        for(var sprite:lib.sprites.values()){
            if(sprite.isEmpty() || sprite.stream().anyMatch(s->s.length()!=sprite.get(0).length() || !s.matches("[.0123]+")))
                throw new IllegalArgumentException("Invalid pixel rows "+sprite);
        }
        for(var parts:lib.meshes.values()) for(var part:parts)
            if(part.color<0 || part.color>3 || part.w<=0 || part.h<=0 || part.d<=0)
                throw new IllegalArgumentException("Invalid cuboid "+part);
        for(var layers:lib.effects.values()) for(var l:layers){
            if(l.shape==null || !lib.materials.containsKey(l.material) || !lib.grades.containsKey(l.grade)
                    || l.life<=0 || l.delay<0 || l.size<=0 || l.count<0 || l.shards<0 || l.trail<0
                    || l.sprite!=null && !lib.sprites.containsKey(l.sprite)
                    || l.trailSprite!=null && !lib.sprites.containsKey(l.trailSprite)
                    || l.shape==Shape.MODEL && (!lib.meshes.containsKey(l.model) || l.cap<=0)
                    || l.shape==Shape.BEAM && !(l.width>0)
                    || l.shape==Shape.BOLT && l.sprite==null
                    || l.steps<0 || l.echo<0 || l.grow<0 || l.breakTicks<0)
                throw new IllegalArgumentException("Invalid pixel VFX layer "+l);
        }
        return lib;
    }
}
