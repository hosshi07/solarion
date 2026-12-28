package dev.solarion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.ArrayList;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class Evolution {
    record Choice(int level, PlayerData.Affinity affinity) {}
    record Parts(boolean visible) {}
    record Look(UUID id, java.util.List<PlayerData.Affinity> layers, boolean visible) {}
    record Style(int bonus, String color, String title, int[][] parts) {
        Style {
            if (bonus < 0 || !color.matches("[0-9a-fA-F]{6}") || title.isBlank() ||
                    java.util.Arrays.stream(parts).anyMatch(box -> box.length != 6))
                throw new IllegalArgumentException("Invalid evolution style");
        }
        int rgb() { return Integer.parseInt(color, 16); }
    }
    private static final java.util.Map<PlayerData.Affinity, Style> STYLES = loadStyles();

    private static java.util.Map<PlayerData.Affinity, Style> loadStyles() {
        try (var in = new java.io.InputStreamReader(Evolution.class.getResourceAsStream("/solarion-evolution.json"),
                java.nio.charset.StandardCharsets.UTF_8)) {
            var json = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
            var result = new java.util.EnumMap<PlayerData.Affinity, Style>(PlayerData.Affinity.class);
            var gson = new com.google.gson.Gson();
            for (var a : PlayerData.Affinity.values())
                result.put(a, java.util.Objects.requireNonNull(gson.fromJson(json.get(a.name()), Style.class)));
            return java.util.Map.copyOf(result);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    static Style style(PlayerData.Affinity a) { return STYLES.get(a); }

    // History is the source of permanent points, including saves from before this bonus existed.
    static int affinityBonus(PlayerData data, PlayerData.Affinity a) {
        int count = 0;
        for (var step : data.evolutions()) if (step.affinity() == a) count++;
        return Math.multiplyExact(count, style(a).bonus());
    }

    static int next(PlayerData data, int interval) {
        int last = data.evolutions().stream().mapToInt(PlayerData.Evolution::level).max().orElse(0);
        return Math.addExact(last - last % interval, interval);
    }

    static PlayerData choose(PlayerData data, Choice choice, int interval) {
        if (choice.level() > data.level() || choice.level() != next(data, interval)) return data;
        var history = new ArrayList<>(data.evolutions());
        history.add(new PlayerData.Evolution(choice.level(), choice.affinity()));
        return new PlayerData(data.level(), data.experience(), data.points(), data.hp(), data.mp(),
                data.nature(), data.space(), data.order(), data.chaos(), data.passives(), history);
    }

    static void handle(ServerPlayer player, Choice choice) {
        if (Growth.allowed(player))
            Solarion.update(player, d -> choose(d, choice, GrowthConfig.EVOLUTION.get()));
    }

    static void toggle(ServerPlayer player, Parts parts) {
        if (!Growth.allowed(player) || Solarion.get(player).evolutions().isEmpty()) return;
        Solarion.persisted(player).putBoolean("solarion_hide_parts", !parts.visible());
        sync(player);
    }

    private static Look look(ServerPlayer player) {
        var history = Solarion.get(player).evolutions();
        if (history.isEmpty()) return null;
        return new Look(player.getUUID(), history.stream().map(PlayerData.Evolution::affinity).toList(),
                !Solarion.persisted(player).getBoolean("solarion_hide_parts"));
    }

    static void sync(ServerPlayer player) {
        var look = look(player);
        if (look != null) PlayerSync.look(player, look, true);
    }

    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer) {
            var look = look(target);
            if (look != null) PlayerSync.look(viewer, look, false);
        }
    }

    static long bonus(PlayerData data, boolean health) {
        long total = 0;
        for (var step : data.evolutions()) total += GrowthConfig.bonus(step.affinity(), health);
        return total;
    }
}
