package dev.solarion;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Map;

final class Content {
    private static final Map<String, RegistryObject<SoundEvent>> sounds = new HashMap<>();

    static void register(IEventBus bus) {
        var events = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Solarion.ID);
        for (String name : "arrow heal scan form claw ray sprout briar vesper guardian roots vines pollen shatter pulse wand_release wand_impact pollen_bloom blade_sweep blade_hit blade_briar rift_open rift_enter rift_loop rift_close bench_start bench_flow bench_finish pocket_fold pocket_unfold pocket_drift portal_bloom portal_warp".split(" "))
            sounds.put(name,events.register(name,()->SoundEvent.createVariableRangeEvent(Meadow.id(name))));
        events.register(bus);
        CreativeCatalog.register(bus);
    }

    static SoundEvent sound(String id) { return sounds.get(id).get(); }

    static void play(Entity source, String id) {
        source.level().playSound(null,source.getX(),source.getY(),source.getZ(),sound(id),
                source.getSoundSource(),MagicConfig.EFFECT_VOLUME.get().floatValue(),1);
    }

    static void playAt(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.Vec3 pos, String id) {
        level.playSound(null,pos.x,pos.y,pos.z,sound(id),net.minecraft.sounds.SoundSource.PLAYERS,
                MagicConfig.EFFECT_VOLUME.get().floatValue(),1);
    }
}
