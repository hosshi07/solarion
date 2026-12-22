package dev.solarion;

import com.google.gson.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.Deserializers;
import net.minecraft.world.level.storage.loot.LootDataManager;
import java.util.Set;

// Base odds for a player kill without looting. Unsupported conditions remain unknown.
final class DropRates {
    private static class Codec {
        static final Gson INSTANCE = Deserializers.createLootTableSerializer().create();
    }

    static CompoundTag read(LootDataManager loot, ResourceLocation table, String id) {
        var rates = new CompoundTag();
        try {
            var json = Codec.INSTANCE.toJsonTree(loot.getLootTable(table)).getAsJsonObject();
            rates = parse(json);
        } catch (RuntimeException ex) {
            Solarion.LOGGER.debug("Conditional loot for {}",id,ex);
        }
        Encounters.crystalRates(id,rates);
        return rates;
    }

    static JsonArray array(JsonObject obj,String field) {
        return obj.has(field) ? obj.getAsJsonArray(field) : new JsonArray();
    }

    private static double conditions(JsonObject obj) {
        double chance = 1;
        for (var condition : array(obj,"conditions")) {
            var c = condition.getAsJsonObject();
            switch (c.get("condition").getAsString()) {
                case "minecraft:killed_by_player" -> {}
                case "minecraft:random_chance","minecraft:random_chance_with_looting" -> chance*=c.get("chance").getAsDouble();
                default -> { return Double.NaN; }
            }
        }
        return chance;
    }

    private static double count(JsonObject obj) {
        double chance = 1;
        for (var element : array(obj,"functions")) {
            var f = element.getAsJsonObject();
            switch (f.get("function").getAsString()) {
                case "minecraft:looting_enchant","minecraft:furnace_smelt" -> {}
                case "minecraft:set_count" -> {
                    if (f.has("conditions") && !array(f,"conditions").isEmpty()
                            || f.has("add") && f.get("add").getAsBoolean()) return Double.NaN;
                    var n = f.get("count");
                    if (n.isJsonPrimitive()) chance = n.getAsInt()>0 ? 1 : 0;
                    else {
                        var d = n.getAsJsonObject();
                        if (!"minecraft:uniform".equals(d.get("type").getAsString())) return Double.NaN;
                        int lo = d.get("min").getAsInt(), hi = d.get("max").getAsInt();
                        chance = lo>0 ? 1 : Math.max(0,hi)/(double)(hi-lo+1);
                    }
                }
                default -> { return Double.NaN; }
            }
        }
        return chance;
    }

    static CompoundTag parse(JsonObject table) {
        var result = new CompoundTag();
        var unknown = new java.util.HashSet<String>();
        for (var p : array(table,"pools")) {
            var pool = p.getAsJsonObject();
            var entries = array(pool,"entries");
            double total = 0;
            boolean supported = pool.get("rolls").isJsonPrimitive() && pool.get("rolls").getAsDouble()==1
                    && array(pool,"functions").isEmpty() && array(table,"functions").isEmpty();
            for (var item : entries) {
                var e = item.getAsJsonObject();
                if (!Set.of("minecraft:item","minecraft:empty").contains(e.get("type").getAsString())
                        || entries.size()>1 && !array(e,"conditions").isEmpty()) supported=false;
                total+=e.has("weight") ? e.get("weight").getAsDouble() : 1;
            }
            var poolOdds = new java.util.HashMap<String,Double>();
            for (var item : entries) {
                var e = item.getAsJsonObject();
                if (!e.has("name") || !"minecraft:item".equals(e.get("type").getAsString())) continue;
                String name = e.get("name").getAsString();
                double weight = e.has("weight") ? e.get("weight").getAsDouble() : 1;
                double chance = conditions(pool)*conditions(e)*count(e)*weight/total;
                if (!supported || !Double.isFinite(chance)) unknown.add(name);
                else poolOdds.merge(name,chance,Double::sum);
            }
            poolOdds.forEach((id,rate)->result.putDouble(id,1-(1-result.getDouble(id))*(1-rate)));
        }
        unknown.forEach(result::remove);
        return result;
    }
}
