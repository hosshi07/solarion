package dev.solarion;

/** Data-driven configuration for the 7 World Library Arsenal items. */
record WorldLibraryArsenalRules(StarChart starChart, Chain chain, Codex codex,
                                QuillRapier quillRapier, AstrolabeStaff astrolabeStaff,
                                Bookmark bookmark, WisdomInk wisdomInk) {
    record StarChart(double boltSpeed, int constellationMaxTargets, int constellationDelayTicks,
                     double constellationPull, double constellationBonusPerLink,
                     int turretDurationTicks, int turretFireIntervalTicks, double turretRange,
                     double blinkDistance, int afterimageDelayTicks, double afterimageRadius) {
        StarChart {
            if (boltSpeed <= 0 || constellationMaxTargets < 1 || constellationDelayTicks < 1
                    || turretDurationTicks < 10 || turretFireIntervalTicks < 2 || turretRange < 4
                    || blinkDistance < 2 || afterimageDelayTicks < 1 || afterimageRadius < 1)
                throw new IllegalArgumentException("Invalid starChart arsenal rules");
        }
    }

    record Chain(double lashSpeed, int bindMaxTargets, double bindRadius, int bindDurationTicks,
                 double bindPullStrength, int pressWindupTicks, double pressRadius,
                 double pressKnockback, double sweepRadius, double sweepKnockback) {
        Chain {
            if (lashSpeed <= 0 || bindMaxTargets < 1 || bindRadius < 1 || bindDurationTicks < 10
                    || pressWindupTicks < 4 || pressRadius < 1 || sweepRadius < 1)
                throw new IllegalArgumentException("Invalid chain arsenal rules");
        }
    }

    record Codex(double boltSpeed, int manaCircleDurationTicks, double manaCircleRadius,
                 int manaCircleIntervalTicks, int manaCircleGain, int echoCount,
                 int echoStaggerTicks, double echoSpeed, double echoResonanceBonus, double cleanseRadius) {
        Codex {
            if (boltSpeed <= 0 || manaCircleDurationTicks < 10 || manaCircleRadius < 1
                    || manaCircleIntervalTicks < 1 || manaCircleGain < 1 || echoCount < 1
                    || echoStaggerTicks < 1 || echoSpeed <= 0 || cleanseRadius < 1)
                throw new IllegalArgumentException("Invalid codex arsenal rules");
        }
    }

    record QuillRapier(double attackDamage, double attackSpeed, int markDurationTicks,
                       int markThreshold, double markBurstDamage, int lungeMana,
                       int lungeCooldownTicks, double lungeDamage, double lungeDistance) {
        QuillRapier {
            if (attackDamage <= 0 || markDurationTicks < 10 || markThreshold < 1
                    || markBurstDamage <= 0 || lungeMana < 0 || lungeCooldownTicks < 1
                    || lungeDamage <= 0 || lungeDistance < 1)
                throw new IllegalArgumentException("Invalid quillRapier arsenal rules");
        }
    }

    record AstrolabeStaff(double ringDamage, int ringCooldownTicks, double ringRange,
                          double ringSnapDamage, int ringDurationTicks, int beamMana,
                          int beamCooldownTicks, double beamDamage, double beamRange,
                          double beamWidth, int beamMinChargeTicks, int beamFullChargeTicks) {
        AstrolabeStaff {
            if (ringDamage <= 0 || ringCooldownTicks < 1 || ringRange < 4 || ringSnapDamage < 0
                    || ringDurationTicks < 4 || beamMana < 0 || beamCooldownTicks < 1
                    || beamDamage <= 0 || beamRange < 4 || beamWidth <= 0
                    || beamMinChargeTicks < 1 || beamFullChargeTicks < beamMinChargeTicks)
                throw new IllegalArgumentException("Invalid astrolabeStaff arsenal rules");
        }
    }

    record Bookmark(int mana, int cooldownTicks, double maxRange, int buffTicks) {
        Bookmark {
            if (mana < 0 || cooldownTicks < 1 || maxRange < 4 || buffTicks < 0)
                throw new IllegalArgumentException("Invalid bookmark arsenal rules");
        }
    }

    record WisdomInk(int durationTicks, int instantMana, double regenBonus,
                     double cooldownReduction, int maxStack) {
        WisdomInk {
            if (durationTicks < 20 || instantMana < 0 || regenBonus < 0
                    || cooldownReduction < 0 || cooldownReduction >= 0.9 || maxStack < 1 || maxStack > 64)
                throw new IllegalArgumentException("Invalid wisdomInk arsenal rules");
        }
    }

    static final WorldLibraryArsenalRules DATA =
            FormDefinitions.read("/solarion-world-library-arsenal.json", WorldLibraryArsenalRules.class);

    WorldLibraryArsenalRules {
        if (starChart == null || chain == null || codex == null || quillRapier == null
                || astrolabeStaff == null || bookmark == null || wisdomInk == null)
            throw new IllegalArgumentException("Missing section in solarion-world-library-arsenal.json");
    }
}
