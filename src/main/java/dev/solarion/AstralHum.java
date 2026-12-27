package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class AstralHum extends AbstractTickableSoundInstance {
    private final AstralPortal portal;

    private AstralHum(AstralPortal portal) {
        super(Content.sound("portal_warp"), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.portal=portal;
        x=portal.getX(); y=portal.getY()+.85; z=portal.getZ();
        looping=true;
        volume=.01f;
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if(event.getLevel().isClientSide() && event.getEntity() instanceof AstralPortal portal)
            Minecraft.getInstance().getSoundManager().play(new AstralHum(portal));
    }

    @Override public void tick() {
        if(portal.isRemoved() || portal.level()!=Minecraft.getInstance().level) { stop(); return; }
        pitch=1+.035f*(float)Math.sin(portal.tickCount*.061);
        volume+=(MagicConfig.EFFECT_VOLUME.get().floatValue()-volume)*.09f;
    }
}
