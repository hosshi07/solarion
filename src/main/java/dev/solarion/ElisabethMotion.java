package dev.solarion;

import dev.solarion.CastleStage3.Elisabeth;
import java.util.Map;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.state.BoneSnapshot;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Local playback from vanilla entity state and the existing castle action channel. */
final class ElisabethMotion {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.elisabeth.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.elisabeth.walk");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("animation.elisabeth.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.elisabeth.death");
    private static final RawAnimation ATTACK_MELEE = RawAnimation.begin().thenPlayAndHold("animation.elisabeth.attack_melee");
    private static final RawAnimation ATTACK_CAST = RawAnimation.begin().thenPlayAndHold("animation.elisabeth.attack_cast");
    private static final RawAnimation ATTACK_AREA = RawAnimation.begin().thenPlayAndHold("animation.elisabeth.attack_area");

    // Return a clip for a migrated action. Unmapped attacks retain the original poses and props.
    static RawAnimation attack(int action) {
        return switch (action) {
            case Elisabeth.ACTION_BLOOD_ORB -> ATTACK_MELEE;
            case Elisabeth.ACTION_VAMPIRE_SWORD -> ATTACK_CAST;
            case Elisabeth.ACTION_BLOOD_SEA, Elisabeth.ACTION_APOCALYPSE_DEPLOY -> ATTACK_AREA;
            default -> null;
        };
    }

    // Clip landmarks from elisabeth_geckolib_art.py, in GeckoLib ticks (20 per second).
    // These are offsets into the supplied art, never durations for the server.
    private static final int CLAW_STRIKE = 6, CLAW_END = 14;
    private static final int CAST_GATE = 16, CAST_RELEASE = 20, CAST_LAST = 48, CAST_END = 63;
    private static final int SLAM = 19, AREA_END = 36;

    private static double segment(double t, int from, int to, int start, int end) {
        if (to <= from) return end;
        return start + (end - start) * Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    static double clipTick(int action, double t, int duration, CastleMobsRules.ElisabethSpec cfg) {
        return switch (action) {
            // No separate claw damage exists. The swipe releases the existing projectile.
            case Elisabeth.ACTION_BLOOD_ORB -> t <= CLAW_STRIKE ? t
                    : segment(t, CLAW_STRIKE, duration, CLAW_STRIKE, CLAW_END);
            case Elisabeth.ACTION_VAMPIRE_SWORD -> {
                int gate = cfg.vampireSwordWindupTicks();
                int first = gate + cfg.vampireSwordDeployDelayTicks();
                int last = first + (cfg.vampireSwordCount() - 1) * cfg.vampireSwordCircleIntervalTicks();
                if (t <= gate) yield segment(t, 0, gate, 0, CAST_GATE);
                if (t <= first) yield segment(t, gate, first, CAST_GATE, CAST_RELEASE);
                if (t < last) yield segment(t, first, last, CAST_RELEASE, CAST_LAST);
                yield segment(t, last, duration, last == first ? CAST_RELEASE : CAST_LAST, CAST_END);
            }
            case Elisabeth.ACTION_BLOOD_SEA -> {
                int spawn = cfg.bloodSeaWindupTicks();
                yield t <= spawn ? segment(t, 0, spawn, 0, SLAM)
                        : segment(t, spawn, duration, SLAM, AREA_END);
            }
            // The sustained rain pose takes over at the end of deployment.
            case Elisabeth.ACTION_APOCALYPSE_DEPLOY -> segment(t, 0, duration, 0, SLAM);
            default -> throw new IllegalArgumentException("Unmapped Elisabeth action " + action);
        };
    }

    // Player spells release immediately or use the shorter player gate delay.
    static double playerTick(int action, double t, int duration) {
        return switch (action) {
            case Elisabeth.ACTION_BLOOD_ORB -> segment(t, 0, duration, CLAW_STRIKE, CLAW_END);
            case Elisabeth.ACTION_BLOOD_SEA -> segment(t, 0, duration, SLAM, AREA_END);
            case Elisabeth.ACTION_VAMPIRE_SWORD -> t <= QueensRoseForm.GATE_DELAY
                    ? segment(t, 0, QueensRoseForm.GATE_DELAY, 0, CAST_RELEASE)
                    : segment(t, QueensRoseForm.GATE_DELAY, duration, CAST_RELEASE, CAST_END);
            case Elisabeth.ACTION_APOCALYPSE_DEPLOY -> segment(t, 0, duration, 0, AREA_END);
            default -> -1;
        };
    }

    static <T extends net.minecraft.world.entity.Mob & CastleStage3.ElisabethVisualMob> void register(T queen, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new QueenController<>(queen));
    }

    private static final class QueenController<T extends net.minecraft.world.entity.Mob & CastleStage3.ElisabethVisualMob> extends AnimationController<T> {
        private double attackTick = -1;

        QueenController(T queen) {
            super(queen, "queen", 3, state -> {
                if (queen.isDeadOrDying()) return state.setAndContinue(DEATH);
                // Receiving damage does not cancel a live server attack.
                var clip = attack(queen.action());
                if (clip != null) return state.setAndContinue(clip);
                if (queen.hurtTime > 0) return state.setAndContinue(HURT);
                return state.setAndContinue(state.isMoving() ? WALK : IDLE);
            });
        }

        @Override public void process(CoreGeoModel<T> model, AnimationState<T> state,
                                      Map<String, CoreGeoBone> bones, Map<String, BoneSnapshot> snapshots,
                                      double tick, boolean crashOnMissingBone) {
            var queen = state.getAnimatable();
            int action = queen.action();
            attackTick = queen.isDeadOrDying() || attack(action) == null ? -1 :
                    queen.playerImage() ? playerTick(action, queen.actionTicks() + state.getPartialTick(), queen.actionDuration()) :
                    clipTick(action, queen.actionTicks() + state.getPartialTick(), queen.actionDuration(),
                            CastleMobsRules.DATA.elisabeth());
            // Blend only at the very beginning. Joining mid-attack must skip the windup.
            transitionLength(queen.isDeadOrDying() ? 0 : attackTick < 0 ? 3 : queen.actionTicks() == 0 ? 1 : 0);
            super.process(model, state, bones, snapshots, tick, crashOnMissingBone);
        }

        @Override protected double adjustTick(double tick) {
            // Keep GeckoLib's reset bookkeeping for subsequent idle/walk/hurt clips.
            double local = super.adjustTick(tick);
            // The transition must poll the new clip at local zero before seeking.
            return attackTick < 0 || justStartedTransition ? local : attackTick;
        }
    }
}
