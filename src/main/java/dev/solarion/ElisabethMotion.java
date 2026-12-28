package dev.solarion;

import dev.solarion.CastleStage3.Elisabeth;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Local playback from vanilla entity state and the existing castle action channel. */
final class ElisabethMotion {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.elisabeth.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.elisabeth.walk");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("animation.elisabeth.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.elisabeth.death");

    // Return a clip for a migrated action. Unmapped attacks retain the original poses and props.
    static RawAnimation attack(int action) {
        return null;
    }

    static void register(Elisabeth queen, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(queen, "queen", 3, state -> {
            if (queen.isDeadOrDying()) return state.setAndContinue(DEATH);
            var attack = attack(queen.action());
            if (attack != null) return state.setAndContinue(attack);
            if (queen.hurtTime > 0) return state.setAndContinue(HURT);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
    }
}
