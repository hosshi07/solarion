package dev.solarion;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

record KatanaRules(double normal, double draw, double speed, int sheatheTicks,
                   PlayerData.Affinity affinity, int cooldown, double radius, double standOff, float dashFovBoost, float chargeReveal, Finish finish, List<Stage> stages,
                   String drawKey, String normalKey, String flashKey) {
    record Finish(int drawTicks, int cutTicks, int turnTicks, int alignTicks, int slideTicks) {
        Finish {
            if (drawTicks<1 || cutTicks<1 || turnTicks<1 || alignTicks<1 || slideTicks<1)
                throw new IllegalArgumentException("Invalid iai animation duration");
        }
        int duration() { return drawTicks+cutTicks+turnTicks+alignTicks+slideTicks; }
        private static float ease(float t) {
            t=Math.max(0,Math.min(1,t));
            return t*t*(3-2*t);
        }
        // Keep the blade clear until its tip has been aligned with the scabbard.
        float extension(float age) {
            if (age<drawTicks) return ease(age/drawTicks);
            float back=age-drawTicks-cutTicks-turnTicks;
            if (back<alignTicks) return 1-(1-SEATED_TIP)*ease(back/alignTicks);
            return SEATED_TIP*(1-ease((back-alignTicks)/slideTicks));
        }
        float sweep(float age) {
            float cut=age-drawTicks;
            return cut<cutTicks ? ease(cut/cutTicks) : 1-ease((cut-cutTicks)/turnTicks);
        }
        float wrist(float age) {
            float turn=age-drawTicks-cutTicks;
            return turn<turnTicks ? ease(turn/turnTicks) : 1-ease((turn-turnTicks)/alignTicks);
        }
        static final float SEATED_TIP=.54f;
    }

    record Stage(int ticks, double distance, int dashTicks, double power, int mana) {
        Stage {
            if (dashTicks<1) throw new IllegalArgumentException("Invalid dash duration");
        }
        double fraction(int tick) {
            double t=Math.min(1,Math.max(0,tick)/(double)dashTicks);
            // Slight acceleration and braking. Preserve useful speed at both ends.
            return t + t*(1-t)*(t-.5);
        }
    }
    static final KatanaRules IRON = FormDefinitions.read("/solarion-iron-katana.json", KatanaRules.class);

    int charge(int elapsed, int available, java.util.function.ToIntFunction<Stage> cost) {
        int n = 0;
        for (var stage : stages) {
            if (elapsed < stage.ticks || available < cost.applyAsInt(stage)) break;
            n++;
        }
        return n;
    }

    // Reserve space along the approach vector, not around the sides of the target.
    static double approach(AABB body, Vec3 dir, double step, double gap, AABB target) {
        double probe=step+gap;
        double contact=limit(body,dir,probe,target);
        return contact<probe ? Math.max(0,contact-gap) : step;
    }

    static Vec3 closestPoint(Vec3 origin,AABB box) {
        return new Vec3(Math.max(box.minX,Math.min(box.maxX,origin.x)),
                Math.max(box.minY,Math.min(box.maxY,origin.y)),
                Math.max(box.minZ,Math.min(box.maxZ,origin.z)));
    }

    // Sweep the player's entire footprint continuously, including narrow collision shapes.
    static double limit(AABB body, Vec3 direction, double distance, AABB obstacle) {
        if (body.maxY <= obstacle.minY || body.minY >= obstacle.maxY) return distance;
        double near = Double.NEGATIVE_INFINITY, far = Double.POSITIVE_INFINITY;
        for (var axis : List.of(net.minecraft.core.Direction.Axis.X, net.minecraft.core.Direction.Axis.Z)) {
            double v = direction.get(axis);
            double lo = obstacle.min(axis) - body.max(axis), hi = obstacle.max(axis) - body.min(axis);
            if (Math.abs(v) < 1e-9) {
                if (lo >= 0 || hi <= 0) return distance;
                continue;
            }
            double a = lo / v, b = hi / v;
            near = Math.max(near, Math.min(a,b));
            far = Math.min(far, Math.max(a,b));
        }
        if (far <= 0 || far <= near) return distance;
        if (near < 0 && -near >= far) return distance; // already touching and moving away
        return Math.min(distance, Math.max(0, near - 1e-5));
    }
}
