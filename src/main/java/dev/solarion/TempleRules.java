package dev.solarion;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;

record TempleRules(int offsetX,int offsetZ,int height,int retryStride,int attempts,int chunkWait,
                   int spacing,int entryRadius,int outerRadius,int centerRadius,int depth,
                   int activationRadius,double speed,boolean consume,int hallRadius,int vaultHeight) {
    static final TempleRules DATA=load();
    TempleRules {
        if(hallRadius<12 || hallRadius>centerRadius-6 || Math.hypot(hallRadius,hallRadius)>centerRadius || vaultHeight<18 || vaultHeight>36
                || entryRadius<6 || outerRadius<6 || centerRadius<10 || depth<4 || depth>32
                || spacing<Math.max(entryRadius,outerRadius)+centerRadius+4 || extent(spacing,entryRadius,outerRadius)>80
                || activationRadius<extent(spacing,entryRadius,outerRadius) || activationRadius>128
                || speed<=0 || !Double.isFinite(speed) || speed>8 || attempts<1 || retryStride<=0 || chunkWait<1)
            throw new IllegalArgumentException("solarion-law-temple.json");
    }
    private static int extent(int spacing,int entry,int outer){return spacing+Math.max(entry,outer);}
    int extent(){return extent(spacing,entryRadius,outerRadius);}
    BlockPos candidate(BlockPos spawn,int index){
        return new BlockPos(spawn.getX()+offsetX+index*retryStride,height,spawn.getZ()+offsetZ);
    }
    boolean below(BlockPos center,double x,double y,double z){
        return y<center.getY()-depth && Math.hypot(x-center.getX()-.5,z-center.getZ()-.5)<=activationRadius;
    }
    private static TempleRules load(){
        try(var r=new InputStreamReader(TempleRules.class.getResourceAsStream("/solarion-law-temple.json"),StandardCharsets.UTF_8)){
            return new Gson().fromJson(r,TempleRules.class);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
}
