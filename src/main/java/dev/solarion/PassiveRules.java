package dev.solarion;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

record PassiveRules(List<Integer> costs, double criticalMultiplier, double lowHp, double jumpVelocity,
                    double rareChance, int treasureTicks, int auraTicks, int damageTicks, int rescanTicks,
                    List<String> treasures, Map<String,List<Integer>> values) {
    static final PassiveRules DATA = load();

    private static PassiveRules load() {
        try (var reader = new InputStreamReader(PassiveRules.class.getResourceAsStream("/solarion-passives.json"),
                StandardCharsets.UTF_8)) {
            var rules = new Gson().fromJson(reader,PassiveRules.class);
            if (rules.costs.size()!=3 || rules.costs.stream().anyMatch(i->i<=0)
                    || rules.treasureTicks < 1 || rules.auraTicks < 1 || rules.damageTicks < 1 || rules.rescanTicks < 1) throw new IllegalArgumentException("Passive settings");
            for (var node : Growth.Node.values()) {
                if (node.affinity != null) continue;
                var ranks = rules.values.get(node.name());
                if (ranks == null || ranks.size()!=3 || ranks.stream().anyMatch(i->i<0))
                    throw new IllegalArgumentException(node.id);
            }
            return rules;
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
}
