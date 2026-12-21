package dev.solarion;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

record GuideData(List<Double> neutral, Map<String, List<Double>> resistances, List<String> bosses,
                 Map<String, String> tactics, Map<String, List<String>> additionalDrops, List<Recipe> recipes) {
    record Recipe(String item, Map<String, Integer> materials) {}
    static final GuideData DATA = load();

    private static GuideData load() {
        try (var reader = new InputStreamReader(GuideData.class.getResourceAsStream("/solarion-guide.json"),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, GuideData.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
