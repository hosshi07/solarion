package dev.solarion;

import java.util.*;
import net.minecraft.world.item.Item;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/** Text, acquisition hints and effect semantics. Combat values belong to the original ability definitions. */
final class AbilityCatalog {
    record Entry(String role,String hint,List<Basic> skills) {}
    record Basic(String name,String control,PlayerData.Affinity affinity,Double power,Integer mana,Integer cooldown,
                 Double range,Double area,Integer duration,Float attackSpeed) {}
    record Detail(String description,String target,String effect,String metric) {}
    record Data(Map<String,Entry> items,Map<String,Detail> abilities) {}

    private static final Set<String> METRICS=Set.of(
            "attack","heal","ward","volley","pillar","area","slash","multi","sigil","summon",
            "call","illusion","sea","rain","mist","blast","buff");

    static final Data DATA=FormDefinitions.read("/solarion-ability-info.json",Data.class);
    private AbilityCatalog() {}

    static Entry entry(Item item) {
        var id=ForgeRegistries.ITEMS.getKey(item);
        return id==null?null:DATA.items().get(id.toString());
    }

    static List<String> skills(Item item,Entry entry) {
        var keys=new ArrayList<String>();
        var summon=CastleRewards.Summoner.of(item);
        if(summon!=null)keys.add(summon.label());
        else if(item instanceof Katana blade){
            var rules=blade.rules;
            keys.addAll(List.of(rules.drawKey(),rules.normalKey(),rules.flashKey()));
        }else if(item instanceof FormItem token){
            var form=token.definition();
            if(form.normal()!=null)keys.add(form.normal().label());
            for(var skill:form.skills())keys.add(skill.label());
        }else if(item instanceof SpellUser wand){
            if(wand.book().normal()!=null)keys.add(spellKey(wand.book().normal()));
            for(var spell:wand.book().skills())keys.add(spellKey(spell));
        }else if(item instanceof ButterflyWand){
            for(var ability:Ability.values())keys.add("ability.solarion."+ability.id());
        }else if(entry!=null && entry.skills()!=null){
            for(var skill:entry.skills())keys.add(skill.name());
        }
        return keys;
    }

    static String spellKey(SpellBook.Spell spell){return "ability.solarion."+spell.id();}

    static List<String> missing(String name,Detail detail,java.util.function.Predicate<String> translated) {
        var fields=new ArrayList<String>();
        if(name==null || name.isBlank() || !translated.test(name))fields.add("name");
        if(detail==null){
            fields.addAll(List.of("description","target","effect","metric"));
            return fields;
        }
        var keys=new String[]{detail.description(),detail.target(),detail.effect()};
        String[] labels={"description","target","effect"};
        for(int i=0;i<keys.length;i++)if(keys[i]==null || keys[i].isBlank() || !translated.test(keys[i]))fields.add(labels[i]);
        if(detail.metric()==null || !METRICS.contains(detail.metric()))fields.add("metric");
        return fields;
    }

    static List<String> missingBasic(Basic b,java.util.function.Predicate<String> translated) {
        var fields=new ArrayList<String>();
        if(b.control()==null || !translated.test(b.control()))fields.add("control");
        if(b.affinity()==null && b.attackSpeed()==null)fields.add("affinity");
        if(b.power()==null)fields.add("power");
        if(b.mana()==null)fields.add("mana");
        if(b.cooldown()==null)fields.add("cooldown");
        if(b.range()==null)fields.add("range");
        if(b.area()==null)fields.add("area");
        if(b.duration()==null)fields.add("duration");
        return fields;
    }

    static void validate(java.util.function.Predicate<String> translated) {
        for(var id:DATA.items().keySet()){
            var e=DATA.items().get(id);
            var key=ResourceLocation.tryParse(id);
            var item=key==null?null:ForgeRegistries.ITEMS.getValue(key);
            if(item==null || item==net.minecraft.world.item.Items.AIR)Solarion.LOGGER.warn("Ability info: unknown item {}",id);
            if(e==null || e.hint()==null || !translated.test(e.hint()) || e.role()==null || !translated.test(e.role()))
                Solarion.LOGGER.warn("Ability info {}: missing role or source hint",id);
        }
        for(var item:ForgeRegistries.ITEMS.getValues()){
            var entry=entry(item);
            var keys=skills(item,entry);
            if(entry==null && keys.isEmpty())continue;
            var id=ForgeRegistries.ITEMS.getKey(item);
            if(entry==null)Solarion.LOGGER.warn("Ability info {}: missing role and source hint",id);
            if(keys.isEmpty())Solarion.LOGGER.warn("Ability info {}: missing skills",id);
            if(entry!=null && entry.skills()!=null)for(var b:entry.skills()){
                var missing=missingBasic(b,translated);
                if(!missing.isEmpty()) Solarion.LOGGER.warn("Ability info {} {}: missing {}",id,b.name(),missing);
            }
            for(var key:keys){
                var absent=missing(key,DATA.abilities().get(key),translated);
                if(!absent.isEmpty())Solarion.LOGGER.warn("Ability info {} {}: missing {}",id,key,absent);
            }
        }
    }
}
