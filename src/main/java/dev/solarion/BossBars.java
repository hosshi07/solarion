package dev.solarion;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** The theme keys double as scan registrations, independent of progression and rewards. */
record BossBars(int width,int height,int top,int range,int maxBars,boolean prioritizeMark,
                int appearTicks,int holdTicks,int drainTicks,float lowHealth,int pulseTicks,float glowAlpha,
                Map<ResourceLocation,Theme> themes) {
    record Theme(ResourceLocation frame,ResourceLocation ends,ResourceLocation center,ResourceLocation fill,
                 ResourceLocation glow,int name,int number,int trail,int warning) {}
    static final BossBars DATA=load();

    private static BossBars load(){
        JsonDeserializer<ResourceLocation> resource=(json,type,ctx)->{
            String path=json.getAsString();
            return path.contains(":") ? ResourceLocation.tryParse(path)
                    : ResourceLocation.fromNamespaceAndPath("solarion","textures/gui/boss/"+path+".png");
        };
        JsonDeserializer<Integer> color=(json,type,ctx)->json.getAsJsonPrimitive().isNumber()?json.getAsInt()
                :0xff000000|Integer.parseInt(json.getAsString(),16);
        try(var input=new InputStreamReader(BossBars.class.getResourceAsStream("/solarion-boss-bars.json"),StandardCharsets.UTF_8)){
            return new GsonBuilder().registerTypeAdapter(ResourceLocation.class,resource)
                    .registerTypeAdapter(int.class,color).create().fromJson(input,BossBars.class);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }

    static Theme theme(LivingEntity entity){
        return DATA.themes.get(EntityType.getKey(entity.getType()));
    }
    static float trail(float before,float health,float elapsed,int hold,int drain){
        if(drain<=0 || before<=health) return health;
        float t=Math.max(0,Math.min(1,(elapsed-hold)/drain));
        return before+(health-before)*t;
    }
}
