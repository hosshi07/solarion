package dev.solarion;

import com.google.gson.Gson;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Unified 4-affinity scaling helper (NATURE / SPACE / ORDER / CHAOS).
 * Raises power and range/radius, and reduces MP cost and cooldown based on the player's
 * affinity allocation. Resistance is intentionally NOT scaled here (independent multiplier
 * on enemies, equipment, and transformations).
 */
final class AffinityScaling {
    record Rules(double powerPerPoint, double rangePerPoint, double efficiencyPerPoint, double maxBonus) {
        Rules {
            if (!Double.isFinite(powerPerPoint) || powerPerPoint < 0
                    || !Double.isFinite(rangePerPoint) || rangePerPoint < 0
                    || !Double.isFinite(efficiencyPerPoint) || efficiencyPerPoint < 0
                    || !Double.isFinite(maxBonus) || maxBonus < 0)
                throw new IllegalArgumentException("Invalid solarion-affinity.json");
        }
    }

    static final Rules DATA = load();

    private AffinityScaling() {}

    static Rules load() {
        try (var in = new InputStreamReader(
                Objects.requireNonNull(AffinityScaling.class.getResourceAsStream("/solarion-affinity.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, Rules.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static int points(PlayerData data, PlayerData.Affinity affinity) {
        if (data == null || affinity == null) return 0;
        return Evolution.affinityBonus(data, affinity) + Math.max(0, switch (affinity) {
            case NATURE -> data.nature();
            case SPACE -> data.space();
            case ORDER -> data.order();
            case CHAOS -> data.chaos();
        });
    }

    static double power(PlayerData data, PlayerData.Affinity affinity) {
        return power(data, affinity, DATA);
    }

    static double power(PlayerData data, PlayerData.Affinity affinity, Rules rules) {
        return 1.0 + Math.min(rules.maxBonus(), points(data, affinity) * rules.powerPerPoint());
    }

    static double range(PlayerData data, PlayerData.Affinity affinity) {
        return range(data, affinity, DATA)*BranchEffects.reach(data,affinity);
    }

    static double range(PlayerData data, PlayerData.Affinity affinity, Rules rules) {
        return 1.0 + Math.min(rules.maxBonus(), points(data, affinity) * rules.rangePerPoint());
    }

    static double efficiency(PlayerData data, PlayerData.Affinity affinity) {
        return efficiency(data, affinity, DATA);
    }

    static double efficiency(PlayerData data, PlayerData.Affinity affinity, Rules rules) {
        return 1.0 + Math.min(rules.maxBonus(), points(data, affinity) * rules.efficiencyPerPoint());
    }

    static int mana(PlayerData data, PlayerData.Affinity affinity, int baseMana) {
        return mana(data, affinity, baseMana, DATA);
    }

    static int mana(PlayerData data, PlayerData.Affinity affinity, int baseMana, Rules rules) {
        return baseMana <= 0 ? 0 : (int) Math.ceil(baseMana / efficiency(data, affinity, rules));
    }

    static int cooldown(PlayerData data, PlayerData.Affinity affinity, int baseTicks) {
        return cooldown(data, affinity, baseTicks, DATA);
    }

    static int cooldown(PlayerData data, PlayerData.Affinity affinity, int baseTicks, Rules rules) {
        return baseTicks <= 0 ? 0 : Math.max(1, (int) Math.ceil(baseTicks / efficiency(data, affinity, rules)));
    }

    static MagicState.Price price(ServerPlayer player, PlayerData.Affinity affinity, int baseMana) {
        return MagicState.price(player, mana(Solarion.get(player), affinity, baseMana));
    }

    static int cooldownWithPassives(PlayerData data, PlayerData.Affinity affinity, int baseTicks) {
        return baseTicks <= 0 ? 0 : MagicState.delay(cooldown(data, affinity, baseTicks), data);
    }

    static float damage(ServerPlayer caster, LivingEntity target, PlayerData.Affinity affinity, double baseDamage) {
        if (baseDamage <= 0) return 0f;
        double factor = Encounters.factor(target, affinity);
        if (factor <= 0) return 0f;
        return damage(Solarion.get(caster),caster,affinity,baseDamage,factor,Passives.power(caster));
    }

    static float damage(PlayerData data,LivingEntity caster,PlayerData.Affinity affinity,double baseDamage,
                        double factor,double passive) {
        return (float)(baseDamage * power(data,affinity) * factor * passive * equipment(caster,affinity));
    }

    static double equipment(LivingEntity caster,PlayerData.Affinity affinity) {
        return affinity == PlayerData.Affinity.ORDER
                ? LawTempleContent.orderSetDamageMultiplier(caster)
                : CastleRewards.chaosSetDamageMultiplier(caster);
    }
}
