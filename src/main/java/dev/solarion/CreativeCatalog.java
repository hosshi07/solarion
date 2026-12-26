package dev.solarion;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class CreativeCatalog {
    record Section(String id,String icon,List<String> items) {}
    static List<Section> load(){
        try(var reader=new InputStreamReader(CreativeCatalog.class.getResourceAsStream("/solarion-creative.json"),StandardCharsets.UTF_8)){
            return List.of(new Gson().fromJson(reader,Section[].class));
        }catch(IOException e){ throw new UncheckedIOException(e); }
    }

    static void register(IEventBus bus){
        var tabs=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,Solarion.ID);
        var sections=load();
        var assigned=new HashSet<String>();
        for(var section:sections) for(var id:section.items())
            if(!assigned.add(id)) throw new IllegalArgumentException("Duplicate creative item "+id);

        for(int i=0;i<sections.size();i++){
            var section=sections.get(i);
            var previous=i==0?null:Meadow.id(sections.get(i-1).id());
            tabs.register(section.id(),()->{
                var builder=CreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.solarion."+section.id()))
                        .icon(()->ForgeRegistries.ITEMS.getValue(Meadow.id(section.icon())).getDefaultInstance())
                        .displayItems((params,out)->{
                            for(var id:section.items()){
                                var key=Meadow.id(id);
                                if(ForgeRegistries.ITEMS.containsKey(key)) out.accept(ForgeRegistries.ITEMS.getValue(key));
                            }
                            // New registrations remain available before a hand-sorted position is assigned.
                            ForgeRegistries.ITEMS.getKeys().stream()
                                    .filter(key->Solarion.ID.equals(key.getNamespace()) && !assigned.contains(key.getPath()))
                                    .sorted().map(ForgeRegistries.ITEMS::getValue)
                                    .filter(item->fallback(item).equals(section.id())).forEach(out::accept);
                        });
                if(previous!=null) builder.withTabsBefore(previous);
                return builder.build();
            });
        }
        tabs.register(bus);
    }

    private static String fallback(Item item){
        if(item instanceof SpawnEggItem) return "testing";
        if(item instanceof BlockItem) return "building";
        if(item instanceof ArmorItem || item instanceof FormItem) return "equipment";
        if(item instanceof SwordItem || item instanceof SpellWand || item instanceof BowItem) return "solarion";
        return "exploration";
    }
}
