package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

final class DeepPressure {
    enum State { OUTSIDE, EXPOSED, CABIN, WARD, CLEARED }
    record Rules(float damage,int interval,int protectionTicks,float fogStart,float fogEnd,
                 float red,float green,float blue) {
        Rules {
            if (!(damage>0 && interval>0 && protectionTicks>0 && fogStart>=0 && fogEnd>fogStart
                    && red>=0 && red<=1 && green>=0 && green<=1 && blue>=0 && blue<=1))
                throw new IllegalArgumentException("Invalid deep sea pressure settings");
        }
    }
    static final Rules DATA=FormDefinitions.read("/solarion-pressure.json",Rules.class);
    private static final String UNTIL="solarionTideWardUntil", EXPOSURE="solarionPressureTicks";
    private DeepPressure() {}

    static State resolve(boolean inside,boolean won,boolean aboard,long remaining) {
        if (!inside) return State.OUTSIDE;
        if (won) return State.CLEARED;
        if (aboard) return State.CABIN;
        return remaining>0 ? State.WARD : State.EXPOSED;
    }

    static void protect(ServerPlayer p) {
        p.getPersistentData().putLong(UNTIL,p.server.overworld().getGameTime()+DATA.protectionTicks());
    }

    static long remaining(ServerPlayer p) {
        return Math.max(0,p.getPersistentData().getLong(UNTIL)-p.server.overworld().getGameTime());
    }

    static State state(ServerPlayer p) {
        if (p.level().dimension()!=Level.OVERWORLD || p.isSpectator() || !p.isAlive()) return State.OUTSIDE;
        var city=DeepSeaCity.get(p.serverLevel());
        if (city.area()==null || !city.area().inside(p.blockPosition())) return State.OUTSIDE;
        return resolve(true,city.won(p.getUUID()),p.getVehicle() instanceof Submarine,remaining(p));
    }

    static boolean exposed(ServerPlayer p) { return state(p)==State.EXPOSED; }

    static boolean tick(ServerPlayer p) {
        var tag=p.getPersistentData();
        var current=state(p);
        boolean changed=tag.getInt("solarionPressureState")!=current.ordinal();
        if (changed) tag.putInt("solarionPressureState",current.ordinal());
        if (current!=State.EXPOSED) {
            tag.remove(EXPOSURE);
            return changed;
        }
        int elapsed=tag.getInt(EXPOSURE)+1;
        if (elapsed>=DATA.interval()) {
            elapsed=0;
            p.hurt(p.damageSources().magic(),DATA.damage());
        }
        tag.putInt(EXPOSURE,elapsed);
        return changed;
    }

    // Only the recipient's status travels with their existing map data.
    static void sync(ServerPlayer p,CompoundTag out) {
        var state=state(p);
        if (state==State.OUTSIDE) return;
        out.putString("pressure",state.name());
        if (state==State.WARD) out.putInt("wardSeconds",(int)((remaining(p)+19)/20));
        if (state==State.EXPOSED) {
            out.putFloat("fogStart",DATA.fogStart());
            out.putFloat("fogEnd",DATA.fogEnd());
            out.putFloat("fogR",DATA.red());
            out.putFloat("fogG",DATA.green());
            out.putFloat("fogB",DATA.blue());
        }
    }
}
