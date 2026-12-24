package dev.solarion;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import static org.junit.Assert.*;

public class TravelCrystalTest {
    @Test public void registrationIsPersonalAndExpiresOnRemoval(){
        var d=new TravelCrystal.Directory();
        var a=UUID.randomUUID();
        var b=UUID.randomUUID();
        assertFalse(d.register(42,a));
        assertFalse(d.name(42,"   "));
        assertFalse(d.name(42,"§a"));
        assertFalse(d.name(42,"x".repeat(AtlasRules.DATA.pinNameLength()+1)));
        assertTrue(d.name(42," 丘 "));
        assertFalse(d.name(42,"城"));
        assertTrue(d.list(a).isEmpty());
        assertTrue(d.register(42,a));
        assertFalse(d.register(42,a));
        assertTrue(d.list(b).isEmpty());
        assertTrue(d.register(42,b));
        var old=d.get(42).getUUID("id");
        d=new TravelCrystal.Directory(d.save(new CompoundTag()));
        assertEquals("丘",d.list(a).getCompound("42").getString("name"));
        assertEquals(old,d.list(b).getCompound("42").getUUID("id"));
        assertFalse(d.list(a).getCompound("42").contains("players"));
        d.remove(42);
        assertTrue(d.name(42,"城"));
        assertNotEquals(old,d.get(42).getUUID("id"));
        assertTrue(d.list(a).isEmpty());
        assertTrue(d.list(b).isEmpty());
    }
}
