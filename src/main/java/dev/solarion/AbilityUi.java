package dev.solarion;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import net.minecraft.resources.ResourceLocation;

import java.io.Reader;
import java.util.Map;
import java.util.Objects;

/** Client resource. The keys identify items and abilities, never physical slot numbers. */
record AbilityUi(Layout layout, Map<ResourceLocation, Theme> items) {
    record Layout(int width, int cell, int selected, int gap, int iconPercent) {
        Layout {
            if (width < selected || width > 110 || cell < 18 || selected < cell || selected > 40
                    || gap < 0 || gap > 6 || iconPercent < 40 || iconPercent > 85)
                throw new IllegalArgumentException("Invalid ability HUD dimensions");
        }
        Window window(int total, int index) {
            int count = Math.min(total, 1 + (width-selected)/(cell+gap));
            int start = Math.min(total-count, Math.max(0, index-count/2));
            int span = selected+(count-1)*(cell+gap);
            return new Window(start, count, (width-span)/2);
        }
    }
    record Window(int first, int count, int inset) {}
    record Theme(int primary, int shadow, int light, int accent, int cooldown, int lowMana,
                 ResourceLocation motif, ResourceLocation selected, Map<String,ResourceLocation> icons) {
        Theme {
            Objects.requireNonNull(motif);
            Objects.requireNonNull(selected);
            icons = Map.copyOf(icons);
        }
    }
    AbilityUi {
        Objects.requireNonNull(layout);
        items = Map.copyOf(items);
    }

    static AbilityUi read(Reader in) {
        JsonDeserializer<ResourceLocation> path = (value,type,ctx) -> Objects.requireNonNull(ResourceLocation.tryParse(value.getAsString()));
        JsonDeserializer<Integer> number = (value,type,ctx) -> {
            if (value.getAsJsonPrimitive().isNumber()) return value.getAsInt();
            String hex = value.getAsString();
            if (!hex.matches("[0-9a-fA-F]{6}")) throw new IllegalArgumentException(hex);
            return 0xff000000 | Integer.parseInt(hex,16);
        };
        return new GsonBuilder().registerTypeAdapter(ResourceLocation.class,path)
                .registerTypeAdapter(int.class,number).create().fromJson(in,AbilityUi.class);
    }
}
