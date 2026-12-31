package dev.solarion;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

record SpellBook(Spell normal,List<Spell> skills) {
    enum Kind { BOLT, CIRCLES, LASER, BARRIER, NEBULA, RIFT }
    record Spell(String id,String visual,String circle,Kind kind,int glyph,PlayerData.Affinity affinity,int mana,int cooldown,
                 float damage,double range,double width,double speed,boolean homing,double cone,double turn,
                 int circles,int shots,int interval,double orbit,double radius,boolean repeat,List<String> colors,
                 int duration,boolean pierce,float hp,List<String> types,List<String> exclude,boolean overflow,boolean replace,int windup) {
        Spell {
            // Keep the original Galaxia balance file authoritative for Dark Nebula.
            if(kind==Kind.NEBULA) {
                var g=AstralWeaponsRules.DATA.galaxia();
                damage=(float)g.skillDamage();
                mana=g.mana();
                cooldown=g.cooldownTicks();
                radius=g.baseHypernovaRadius();
                duration=g.absorbTicks();
            }
            if(id==null || !id.matches("[a-z0-9_]+") || kind==null || affinity==null || mana<0 || cooldown<=0 || windup<0
                    || glyph<0 || glyph>=5 || colors==null || colors.isEmpty()
                    || colors.stream().anyMatch(c->!c.matches("[0-9a-fA-F]{6}")))
                throw new IllegalArgumentException("Invalid spell "+id);
            if(kind!=Kind.BARRIER && kind!=Kind.NEBULA && (damage<=0 || range<=0 || width<=0)
                    || (kind==Kind.CIRCLES || kind==Kind.BOLT) && (speed<=0 || homing && (cone<=0 || cone>180 || turn<=0 || turn>1))
                    || kind==Kind.CIRCLES && (circles<=0 || shots<=0 || interval<=0 || orbit<0 || radius<=0)
                    || kind==Kind.RIFT && (duration<=0 || radius<=0)
                    || kind==Kind.LASER && (duration<=0 || interval<=0)
                    || kind==Kind.BARRIER && (duration<=0 || hp<=0 || types==null || exclude==null))
                throw new IllegalArgumentException("Invalid parameters for "+id);
        }
        int color(int index){return Integer.parseInt(colors.get(index%colors.size()),16);}
        boolean shields(String type){return !exclude.contains(type) && (types.contains("*") || types.contains(type));}
        float remainingDamage(float available,float incoming){return overflow?Math.max(0,incoming-available):0;}
        boolean firing(int age){return age%interval==0 && age/interval<(long)circles*shots;}
    }
    SpellBook {
        if(skills==null || skills.isEmpty()) throw new IllegalArgumentException("Missing wand skills");
        var ids=new HashSet<String>();
        if(normal!=null) ids.add(normal.id);
        for(var s:skills) if(!ids.add(s.id)) throw new IllegalArgumentException("Duplicate spell "+s.id);
    }
    Spell slot(int index){return skills.get(Math.floorMod(index,skills.size()));}
    static final Map<String,SpellBook> BOOKS=load();
    private static Map<String,SpellBook> load(){
        try(var in=new InputStreamReader(Objects.requireNonNull(SpellBook.class.getResourceAsStream("/solarion-spells.json")),StandardCharsets.UTF_8)){
            return new Gson().fromJson(in,new TypeToken<Map<String,SpellBook>>(){}.getType());
        } catch(IOException e){throw new UncheckedIOException(e);}
    }
}
