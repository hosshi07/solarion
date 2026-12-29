package dev.solarion;

import net.minecraft.resources.ResourceLocation;
import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.*;

/** Content registration is shared by both physical sides. Numeric suppliers are evaluated on the server. */
public final class FormDefinitions {
    record Gauge(int capacity,int cost,int interval,int charge,boolean heldOnly,String consumable,
                 String chargeAction,String refillAction) {
        Gauge {
            if(capacity<1 || cost<1 || cost>capacity || interval<1 || charge<0 || consumable==null)
                throw new IllegalArgumentException("Invalid form gauge");
            if(chargeAction==null) chargeAction="solarion:passive_charge";
            if(refillAction==null) refillAction="solarion:consumable_full";
        }
        Gauge(int capacity,int cost,int interval,int charge,boolean heldOnly,String consumable) {
            this(capacity,cost,interval,charge,heldOnly,consumable,null,null);
        }
    }
    record Theme(String motif,String atlas,int atlasWidth,int atlasHeight,int iconSize,
                 int edge,int selected,int base,int light,int text,int accent,int emblem,boolean supplies) {
        Theme {
            if(atlasWidth<1 || atlasHeight<1 || iconSize<1 || atlasWidth<iconSize || atlasHeight<iconSize)
                throw new IllegalArgumentException("Invalid form theme atlas");
        }
    }
    record Skill(String label,int icon,String action,PlayerData.Affinity affinity,
                 Supplier<FormConfig.Skill> base,Function<PlayerData,FormConfig.Skill> stats,String sound,int count,double speed,String summonType,double aimDegrees) {
        FormConfig.Skill effective(PlayerData data,boolean normal) {
            var value=stats.apply(data);
            double reach=BranchEffects.reach(data,affinity);
            return normal || reach<=1 ? value : new FormConfig.Skill(value.damage(),Math.min(128,value.range()*reach),value.mana(),value.delay());
        }
        Skill {
            Objects.requireNonNull(base);
            Objects.requireNonNull(stats);
            if(count<1 || count>32 || !Double.isFinite(speed) || speed<=0) throw new IllegalArgumentException("Invalid skill");
            if(summonType==null) summonType="solarion:form_companion";
            if(aimDegrees==0) aimDegrees=25;
            if(!Double.isFinite(aimDegrees)||aimDegrees<=0||aimDegrees>180) throw new IllegalArgumentException("Invalid aim angle");
        }
    }
    record Definition(String id,String label,String model,String texture,String aura,Supplier<Gauge> gauge,IntSupplier duration,
                      boolean removable,List<Skill> skills,Skill normal,Theme theme,List<Part> parts) {
        Definition {
            skills=List.copyOf(skills); parts=List.copyOf(parts);
            if(skills.isEmpty() || skills.size()>64 || ResourceLocation.tryParse(id)==null)
                throw new IllegalArgumentException("Invalid form definition");
            for(var skill:skills) FormBehaviors.action(skill.action());
            if(normal!=null) FormBehaviors.action(normal.action());
            for(var part:parts) FormBehaviors.part(part.id());
        }
    }
    record Part(String id,double value,double secondary,double tertiary,String skill) {
        Part {
            if(!Double.isFinite(value)||!Double.isFinite(secondary)||!Double.isFinite(tertiary))
                throw new IllegalArgumentException("Invalid part parameters");
        }
    }
    private static final Map<String,Definition> DEFINITIONS=new LinkedHashMap<>();
    static final String STAR="solarion:star_spirit";
    private static final Gson GSON=new Gson();

    /** JSON content schema. Legacy configuration can supply numbers without replacing the definition. */
    record SkillSpec(String label,int icon,String action,PlayerData.Affinity affinity,double damage,double range,
                     int mana,int delay,String sound,int count,double speed,String summonType,double aimDegrees,
                     double powerPerPoint,double rangePerPoint,double efficiencyPerPoint,double maxBonus) {
        Skill build(Map<String,Function<PlayerData,FormConfig.Skill>> overrides) {
            return build(overrides,Map.of());
        }
        Skill build(Map<String,Function<PlayerData,FormConfig.Skill>> overrides,Map<String,Supplier<FormConfig.Skill>> bases) {
            if(!Double.isFinite(damage)||damage<0 || !Double.isFinite(range)||range<=0||range>128||mana<0||delay<1)
                throw new IllegalArgumentException("Invalid form skill numbers");
            if(!Double.isFinite(powerPerPoint)||powerPerPoint<0 || !Double.isFinite(rangePerPoint)||rangePerPoint<0
                    || !Double.isFinite(efficiencyPerPoint)||efficiencyPerPoint<0 || !Double.isFinite(maxBonus)||maxBonus<0)
                throw new IllegalArgumentException("Invalid affinity scaling");
            return new Skill(label,icon,action,affinity,bases.getOrDefault(label,
                    ()->new FormConfig.Skill(damage,range,mana,delay)),overrides.getOrDefault(label,data->{
                int points=AffinityScaling.points(data, affinity);
                var scaled=new FormConfig.Skill(damage,range,mana,delay)
                        .scale(points,powerPerPoint,rangePerPoint,efficiencyPerPoint,maxBonus);
                return new FormConfig.Skill(scaled.damage()*(1+Growth.Node.POWER.fraction(data)),
                        Math.min(128,scaled.range()),scaled.mana(),MagicState.delay(scaled.delay(),data));
            }),sound,count,speed,summonType,aimDegrees);
        }
    }
    record Spec(String id,String label,String model,String texture,String aura,Gauge gauge,int duration,
                boolean removable,List<SkillSpec> skills,SkillSpec normal,Theme theme,List<Part> parts) {}

    static Definition registerData(Spec spec,Supplier<Gauge> gauge,IntSupplier duration,
                                   Map<String,Function<PlayerData,FormConfig.Skill>> overrides,
                                   Map<String,Supplier<FormConfig.Skill>> bases) {
        var definition=new Definition(spec.id(),spec.label(),spec.model(),spec.texture(),spec.aura(),gauge,duration,
                spec.removable(),spec.skills().stream().map(s->s.build(overrides,bases)).toList(),
                spec.normal()==null?null:spec.normal().build(overrides,bases),spec.theme(),spec.parts());
        register(definition);
        return definition;
    }
    static Definition registerData(Spec spec) {
        return registerData(spec,spec::gauge,spec::duration,Map.of(),Map.of());
    }
    static <T> T read(String path,Class<T> type) {
        try(var stream=FormDefinitions.class.getResourceAsStream(path);
            var reader=new InputStreamReader(Objects.requireNonNull(stream,path),StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader,type);
        } catch(java.io.IOException e) {throw new java.io.UncheckedIOException(e);}
    }

    static void register(Definition definition) {
        if(DEFINITIONS.putIfAbsent(definition.id(),definition)!=null)
            throw new IllegalArgumentException("Duplicate form "+definition.id());
    }
    static Definition get(String id) {
        var definition=DEFINITIONS.get(id);
        if(definition==null) throw new IllegalArgumentException("Unknown form "+id);
        return definition;
    }

    static void registerBuiltins() {
        FormBehaviors.registerBuiltins();
        var star=read("/solarion-star-form.json",Spec.class);
        registerData(star,
                ()->new Gauge(FormConfig.CAPACITY.get(),FormConfig.cost(),FormConfig.INTERVAL.get(),
                        FormConfig.CHARGE.get(),FormConfig.HELD.get(),""),
                ()->FormConfig.DURATION.get(),Map.of("form.solarion.claw",data->FormConfig.skill(false,data),
                        "form.solarion.ray",data->FormConfig.skill(true,data)),
                Map.of("form.solarion.claw",()->FormConfig.base(false),"form.solarion.ray",()->FormConfig.base(true)));
        for(var spec:read("/solarion-form-test-definitions.json",Spec[].class))
            registerData(spec);
    }

    static int wrap(int selected,int delta,int count) { return Math.floorMod(selected+delta,count); }
    static int firstVisible(int selected,int visible,int count) {
        return Math.max(0,Math.min(count-visible,selected-visible/2));
    }
}
