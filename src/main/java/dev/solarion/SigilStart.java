package dev.solarion;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Anchor identifies the moving frame of reference. No per-tick circle geometry is sent. */
record SigilStart(String definition,long start,int anchor,Vec3 position,float yaw,float pitch,long seed) {
    static SigilStart of(ServerPlayer p,SpellBook.Spell s) {
        long time=p.level().getGameTime();
        return new SigilStart(s.circle(),time,p.getId(),p.getEyePosition(),p.getYRot(),p.getXRot(),
                p.getUUID().getLeastSignificantBits()^time);
    }
    void write(FriendlyByteBuf b) {
        b.writeUtf(definition);
        b.writeLong(start);
        b.writeVarInt(anchor);
        b.writeDouble(position.x).writeDouble(position.y).writeDouble(position.z);
        b.writeFloat(yaw).writeFloat(pitch).writeLong(seed);
    }
    static SigilStart read(FriendlyByteBuf b) {
        return new SigilStart(b.readUtf(),b.readLong(),b.readVarInt(),SpellCasting.Shape.point(b),
                b.readFloat(),b.readFloat(),b.readLong());
    }
}
