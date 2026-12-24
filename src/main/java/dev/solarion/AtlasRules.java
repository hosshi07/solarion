package dev.solarion;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;

record AtlasRules(int radius,int maxPins,int pinNameLength,int pinArrival,int refreshTicks,int samples,int peerRange,int syncTicks,int bossRange,
                  int arrival,int warpMana,int cooldown,int combatTicks,int searchMin,int searchMax,
                  int attempts,int chunkWait,int landingRadius,int crystalBlueLight,int crystalGoldLight,int meadowRange,int meadowStep,int meadowSamples) {
    static final AtlasRules DATA=load();

    AtlasRules {
        if (pinNameLength<1 || pinNameLength>128 || pinArrival<1 || maxPins<1 || maxPins>1024 || radius<8 || radius>256 || refreshTicks<1 || samples<1 || samples>65536 || peerRange<1 ||
                syncTicks<1 || bossRange<1 || arrival<1 || warpMana<0 || cooldown<0 || combatTicks<0 ||
                searchMin<0 || searchMax<=searchMin || attempts<1 || chunkWait<1 || landingRadius<1 || landingRadius>7
                || crystalBlueLight<0 || crystalBlueLight>15 || crystalGoldLight<0 || crystalGoldLight>15
                || meadowRange<1 || meadowRange>16384 || meadowStep<4 || meadowSamples<1 || meadowSamples>4096)
            throw new IllegalArgumentException("Invalid solarion-atlas.json");
    }

    static AtlasRules load() {
        try (var reader=new InputStreamReader(AtlasRules.class.getResourceAsStream("/solarion-atlas.json"),StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader,AtlasRules.class);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
