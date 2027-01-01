package dev.solarion;

import net.minecraft.world.phys.Vec3;

record SubmarineRules(double speed,double verticalSpeed,float turnDegrees,int storageRows,int airPerTick,
                      int inputTimeout,int diveKey,int cargoKey,int craftKey,double seatOffset,int exitRadius,int exitHeight) {
    static final SubmarineRules DATA=FormDefinitions.read("/solarion-submarine.json",SubmarineRules.class);
    static final int FORWARD=1, BACK=2, LEFT=4, RIGHT=8, RISE=16, DIVE=32, CARGO=64, CRAFT=128;
    SubmarineRules {
        if (!(speed>0 && speed<1 && verticalSpeed>0 && verticalSpeed<1 && turnDegrees>0 && turnDegrees<=90)
                || storageRows<1 || storageRows>6 || airPerTick<2 || inputTimeout<1
                || !(seatOffset>.3 && seatOffset<1) || exitRadius<2 || exitRadius>4 || exitHeight<0 || exitHeight>3)
            throw new IllegalArgumentException("Invalid submarine settings");
    }
    private static int axis(int keys,int positive,int negative) {
        return ((keys&positive)!=0?1:0)-((keys&negative)!=0?1:0);
    }
    float turn(int keys) { return axis(keys,RIGHT,LEFT)*turnDegrees; }
    Vec3 movement(int keys,float yaw) {
        double a=Math.toRadians(yaw), v=axis(keys,FORWARD,BACK)*speed;
        return new Vec3(-Math.sin(a)*v,axis(keys,RISE,DIVE)*verticalSpeed,Math.cos(a)*v);
    }
}
