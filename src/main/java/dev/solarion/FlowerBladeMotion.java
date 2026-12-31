package dev.solarion;

import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Shared animation names and display-context playback rules for solarion:red_flower_blade. */
final class FlowerBladeMotion {
    static final String CONTROLLER = "blade";
    static final String TRIG_SLASH = "slash";
    static final String TRIG_BIND = "bind";

    static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.red_flower_blade.idle");
    static final RawAnimation SLASH = RawAnimation.begin().thenPlay("animation.red_flower_blade.slash");
    static final RawAnimation BIND = RawAnimation.begin().thenPlay("animation.red_flower_blade.bind");

    /** Only held hand views allow slash/bind playback; GUI, ground, fixed frames, and stands stay strictly idle. */
    static boolean allowsActionAnim(ItemDisplayContext ctx, boolean onStand) {
        if (onStand || ctx == null) return false;
        return switch (ctx) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND,
                 THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> true;
            default -> false;
        };
    }
}
