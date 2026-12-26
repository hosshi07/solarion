package dev.solarion;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

final class BenchHum extends AbstractTickableSoundInstance {
    private static final WeakHashMap<MagicBench.Station,WeakReference<BenchHum>> ACTIVE=new WeakHashMap<>();
    private final MagicBench.Station station;

    private BenchHum(MagicBench.Station station){
        super(Content.sound("bench_flow"),SoundSource.BLOCKS,SoundInstance.createUnseededRandom());
        this.station=station;
        var pos=station.getBlockPos().getCenter();
        x=pos.x; y=pos.y+.75; z=pos.z;
        looping=true;
        tick();
    }

    static void update(MagicBench.Station station){
        if(station.fraction(0)<0 || !nearby(station)) return;
        var entry=ACTIVE.get(station);
        var sound=entry==null?null:entry.get();
        var manager=Minecraft.getInstance().getSoundManager();
        if(sound!=null && !sound.isStopped() && manager.isActive(sound)) return;
        if(MagicConfig.BENCH_FLOW.get()*MagicConfig.EFFECT_VOLUME.get()<=0
                || Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.BLOCKS)<=0
                || Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER)<=0) return;
        sound=new BenchHum(station);
        ACTIVE.put(station,new WeakReference<>(sound));
        manager.play(sound);
    }

    private static boolean nearby(MagicBench.Station station){
        var mc=Minecraft.getInstance();
        return mc.level==station.getLevel() && mc.player!=null &&
                station.getBlockPos().closerToCenterThan(mc.player.position(),Math.min(16,MagicConfig.BENCH_RANGE.get()));
    }

    @Override public void tick(){
        float f=station.fraction(0);
        if(station.isRemoved() || !nearby(station) || f<0){
            volume*=.5f;
            if(volume<.008f) stop();
            return;
        }
        pitch=.88f+.32f*f;
        float gain=(float)(MagicConfig.EFFECT_VOLUME.get()*MagicConfig.BENCH_FLOW.get());
        volume+=(gain*(.64f+.36f*f)-volume)*.24f;
    }
}

