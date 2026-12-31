package dev.solarion;

import java.util.Map;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.state.BoneSnapshot;

/** Shared GeckoLib motion controller for Nine-Tailed Fox boss, clone, ally, and player form. */
final class ShrineNineTailsMotion {
    interface FoxVisual extends GeoEntity {
        int foxAction();
        int foxActionElapsed();
        int foxActionDuration();
        boolean isSpectralFox();
        float foxRenderScale();
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.shrine_nine_tails.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.shrine_nine_tails.walk");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.shrine_nine_tails.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.shrine_nine_tails.death");
    private static final RawAnimation ATTACK_FOXFIRE = RawAnimation.begin().thenPlayAndHold("animation.shrine_nine_tails.attack_foxfire");
    private static final RawAnimation ATTACK_CLONES = RawAnimation.begin().thenPlayAndHold("animation.shrine_nine_tails.attack_clones");
    private static final RawAnimation ATTACK_ILLUSION = RawAnimation.begin().thenPlayAndHold("animation.shrine_nine_tails.attack_illusion");
    private static final RawAnimation ATTACK_TAIL_SWEEP = RawAnimation.begin().thenPlayAndHold("animation.shrine_nine_tails.attack_tail_sweep");

    // Authored clip lengths from tools/shrine_nine_tails_geckolib_art.py (20 ticks/sec).
    static final double FOXFIRE_TICKS = 20.0;
    static final double CLONES_TICKS = 24.0;
    static final double ILLUSION_TICKS = 22.0;
    static final double TAIL_SWEEP_TICKS = 24.0;

    static RawAnimation attackClip(int action) {
        return switch (action) {
            case 1 -> ATTACK_FOXFIRE;
            case 2 -> ATTACK_CLONES;
            case 3 -> ATTACK_ILLUSION;
            case 4 -> ATTACK_TAIL_SWEEP;
            default -> null;
        };
    }

    static double clipLengthTicks(int action) {
        return switch (action) {
            case 1 -> FOXFIRE_TICKS;
            case 2 -> CLONES_TICKS;
            case 3 -> ILLUSION_TICKS;
            case 4 -> TAIL_SWEEP_TICKS;
            default -> 0.0;
        };
    }

    /** Scales server action elapsed ticks linearly into the authored clip range for mid-join seeking. */
    static double clipTick(int action, double elapsedTicks, int durationTicks) {
        double length = clipLengthTicks(action);
        if (length <= 0.0) return 0.0;
        double dur = Math.max(1.0, durationTicks);
        double frac = Math.max(0.0, Math.min(1.0, elapsedTicks / dur));
        return length * frac;
    }

    static <T extends Mob & FoxVisual> void register(T fox, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new FoxController<>(fox));
    }

    private static final class FoxController<T extends Mob & FoxVisual> extends AnimationController<T> {
        private double seekTick = -1;
        private int activeAction;
        private int lastHurtTime;

        FoxController(T fox) {
            super(fox, "fox", 4, state -> {
                if (fox.isDeadOrDying()) return state.setAndContinue(DEATH);
                // Receiving damage must not interrupt an active server-side attack.
                var clip = attackClip(fox.foxAction());
                if (clip != null) return state.setAndContinue(clip);
                if (fox.hurtTime > 0) return state.setAndContinue(HURT);
                return state.setAndContinue(state.isMoving() ? WALK : IDLE);
            });
        }

        @Override public void process(CoreGeoModel<T> model, AnimationState<T> state,
                                      Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots,
                                      double tick, boolean crashOnMissingBone) {
            var fox = state.getAnimatable();
            int action = fox.isDeadOrDying() ? 0 : fox.foxAction();
            var clip = attackClip(action);
            if (clip != null) {
                int elapsed = fox.foxActionElapsed();
                seekTick = clipTick(action, elapsed + state.getPartialTick(), fox.foxActionDuration());
                if (activeAction != action) {
                    transitionLength(elapsed > 0 ? 0 : 2);
                    forceAnimationReset();
                    activeAction = action;
                }
            } else {
                seekTick = -1;
                activeAction = 0;
                if (fox.isDeadOrDying()) {
                    transitionLength(0);
                } else if (fox.hurtTime > 0) {
                    if (fox.hurtTime > lastHurtTime) forceAnimationReset();
                    transitionLength(1);
                } else {
                    transitionLength(4);
                }
            }
            lastHurtTime = fox.hurtTime;
            super.process(model, state, bones, snapshots, tick, crashOnMissingBone);
        }

        @Override protected double adjustTick(double tick) {
            double local = super.adjustTick(tick);
            return seekTick < 0 || justStartedTransition ? local : seekTick;
        }
    }
}
