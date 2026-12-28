package dev.solarion;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.*;

/** Entry points for the Forge 1.20.1 stack/count hooks. */
public final class EmeraldCounts {
    public static final int LIMIT=9999;
    public static int limit(int vanilla,ItemStack stack){
        return vanilla==64 && stack.is(Items.EMERALD)?LIMIT:vanilla;
    }
    public static int bundleDivisor(int limit){return limit==LIMIT?64:limit;}
    public static void save(CompoundTag tag,String key,int count){
        if(count>127 && "minecraft:emerald".equals(tag.getString("id")))tag.putInt(key,count);
        else tag.putByte(key,(byte)count);
    }
    public static int load(CompoundTag tag,String key){
        return "minecraft:emerald".equals(tag.getString("id"))?tag.getInt(key):tag.getByte(key);
    }
    public static ByteBuf write(FriendlyByteBuf buf,int count,ItemStack stack){
        if(count<=127 || !stack.is(Items.EMERALD))return buf.writeByte(count);
        buf.writeByte(-128);
        return buf.writeVarInt(count);
    }
    public static int read(FriendlyByteBuf buf,Item item){
        int n=buf.readByte();
        if(n!=-128 || item!=Items.EMERALD)return n;
        int count=buf.readVarInt();
        if(count<=127 || count>LIMIT)throw new io.netty.handler.codec.DecoderException("Invalid emerald stack count");
        return count;
    }
}
