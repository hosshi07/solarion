package dev.solarion;

import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static dev.solarion.PlayerData.Affinity.*;
import static org.junit.Assert.*;

public class PlayerDataTest {
    private static final PlayerData SAMPLE = new PlayerData(30, 5_000_000_000L, 2, 3, 4, 5, 6, 7, 8,
            Map.of("test:a", 2, "test:b", 1), List.of(new PlayerData.Evolution(10, ORDER),
            new PlayerData.Evolution(20, CHAOS), new PlayerData.Evolution(30, ORDER)));

    @Test
    public void networkRoundTrip() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeNbt(SAMPLE.save());
            assertEquals(SAMPLE, PlayerData.load(buffer.readNbt()));
        } finally {
            buffer.release();
        }
    }

    @Test
    public void initializeOncePerPlayer() {
        var first = new CompoundTag();
        first.putString("other", "untouched");
        var second = new CompoundTag();
        var fresh = new PlayerData(1, 0, 0, 0, 0, 0, 0, 0, 0, Map.of(), List.of());
        Solarion.readOrCreate(first, () -> SAMPLE);
        assertEquals(fresh, Solarion.readOrCreate(second, () -> fresh));
        assertEquals(SAMPLE, Solarion.readOrCreate(first.copy(), () -> fresh));
        assertEquals("untouched", first.getString("other"));
    }

    @Test
    public void rejectUnknownVersionWithoutReplacingIt() {
        var persisted = new CompoundTag();
        var data = SAMPLE.save();
        data.putInt("version", 999);
        persisted.put(Solarion.ID, data);
        var before = persisted.copy();
        assertThrows(IllegalArgumentException.class, () -> Solarion.readOrCreate(persisted, () -> SAMPLE));
        assertEquals(before, persisted);
    }
}
