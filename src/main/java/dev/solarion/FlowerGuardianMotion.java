package dev.solarion;

import java.util.Map;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.state.BoneSnapshot;

/** Local playback driven strictly by vanilla state and FlowerGuardian display-only synched data. */
final class FlowerGuardianMotion {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.flower_guardian.idle");
    private static final RawAnimation ATTACK_ROOTS = RawAnimation.begin().thenPlayAndHold("animation.flower_guardian.attack_roots");
    private static final RawAnimation ATTACK_VINES = RawAnimation.begin().thenPlayAndHold("animation.flower_guardian.attack_vines");
    private static final RawAnimation ATTACK_POLLEN = RawAnimation.begin().thenPlayAndHold("animation.flower_guardian.attack_pollen");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.flower_guardian.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.flower_guardian.death");

    // Authored clip landmarks from tools/flower_guardian_geckolib_art.py (20 ticks/sec).
    static final double STRIKE_TICK = 32.0;
    static final double CLIP_TICKS = 50.0;
    static final double HURT_TICKS = 9.0;
    static final double DEATH_TICKS = 28.0;

    static RawAnimation attackClip(int motionAttack) {
        return switch (motionAttack) {
            case 1 -> ATTACK_ROOTS;
            case 2 -> ATTACK_VINES;
            case 3 -> ATTACK_POLLEN;
            default -> null;
        };
    }

    /** Maps live server elapsed ticks linearly so impact lands at exact STRIKE_TICK regardless of JSON tuning. */
    static double clipTick(double elapsedTicks, int windupTicks, int totalTicks) {
        double windup = Math.max(1.0, windupTicks);
        double total = Math.max(windup + 1.0, totalTicks);
        double clamped = Math.max(0.0, Math.min(total, elapsedTicks));
        if (clamped <= windup) {
            return STRIKE_TICK * (clamped / windup);
        }
        return STRIKE_TICK + (CLIP_TICKS - STRIKE_TICK) * ((clamped - windup) / (total - windup));
    }

    static void register(FlowerGuardian guardian, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new GuardianController(guardian));
    }

    private static final class GuardianController extends AnimationController<FlowerGuardian> {
        private double seekTick = -1;
        private int activeAction;
        private int lastHurtTime;

        GuardianController(FlowerGuardian guardian) {
            super(guardian, "guardian", 4, state -> {
                if (guardian.isDeadOrDying()) return state.setAndContinue(DEATH);
                // Receiving damage must not interrupt an active server-side attack.
                var clip = attackClip(guardian.motionAttack());
                if (clip != null) return state.setAndContinue(clip);
                if (guardian.hurtTime > 0) return state.setAndContinue(HURT);
                return state.setAndContinue(IDLE);
            });
        }

        @Override public void process(CoreGeoModel<FlowerGuardian> model, AnimationState<FlowerGuardian> state,
                                      Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots,
                                      double tick, boolean crashOnMissingBone) {
            var guardian = state.getAnimatable();
            int action = guardian.isDeadOrDying() ? 0 : guardian.motionAttack();
            var clip = attackClip(action);
            if (clip != null) {
                double elapsed = guardian.motionTick() + state.getPartialTick();
                seekTick = clipTick(elapsed, guardian.motionWindup(), guardian.motionDuration());
                if (activeAction != action) {
                    // Skip windup blend when joining or entering render distance mid-attack.
                    transitionLength(guardian.motionTick() > 0 ? 0 : 2);
                    forceAnimationReset();
                    activeAction = action;
                }
            } else {
                seekTick = -1;
                activeAction = 0;
                if (guardian.isDeadOrDying()) {
                    transitionLength(0);
                } else if (guardian.hurtTime > 0) {
                    if (guardian.hurtTime > lastHurtTime) forceAnimationReset();
                    transitionLength(1);
                } else {
                    transitionLength(5);
                }
            }
            lastHurtTime = guardian.hurtTime;
            super.process(model, state, bones, snapshots, tick, crashOnMissingBone);
        }

        @Override protected double adjustTick(double tick) {
            double local = super.adjustTick(tick);
            return seekTick < 0 || justStartedTransition ? local : seekTick;
        }
    }
}
