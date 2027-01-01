package dev.solarion;

import java.util.HashSet;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;

record SubModules(int lightKey,int boostKey,List<Spec> modules) {
    static final SubModules DATA=FormDefinitions.read("/solarion-submarine-attachments.json",SubModules.class);
    static final int TOGGLE=1<<8, DASH=1<<9;
    enum Kind { LIGHT, BOOST }

    record Spec(String item,Kind kind,int mana,double range,double halfAngle,double pitch,
                double multiplier,int duration,int cooldown,float mountX,float mountY,float mountZ,float scale) {
        Spec {
            if (item==null || item.isBlank() || kind==null || mana<0 || !(scale>0)
                    || kind==Kind.LIGHT && !(range>1 && range<=32 && halfAngle>0 && halfAngle<=45 && Math.abs(pitch)<=90)
                    || kind==Kind.BOOST && (!(multiplier>1 && multiplier<=8) || duration<=0 || cooldown<0))
                throw new IllegalArgumentException("Invalid submarine module "+item);
        }
        String id() { return "solarion:"+item; }
        double intensity(double distance,double cosine) {
            double cutoff=Math.cos(Math.toRadians(halfAngle));
            if (distance>=range || cosine<=cutoff) return 0;
            return Math.min(1,(cosine-cutoff)/(1-cutoff)*2)*Math.min(1,(1-distance/range)*3);
        }
    }

    SubModules {
        var names=new HashSet<String>();
        for (var spec:modules) if (!names.add(spec.item())) throw new IllegalArgumentException(spec.item());
        modules=List.copyOf(modules);
    }

    static void register(DeferredRegister<Item> items) {
        for (var spec:DATA.modules) items.register(spec.item(),()->new Part(spec));
    }

    Spec find(String id) {
        for (var spec:modules) if (spec.id().equals(id)) return spec;
        return null;
    }

    static final class Part extends Item {
        final Spec spec;
        Part(Spec spec) { super(new Properties().stacksTo(1)); this.spec=spec; }
        @Override public void appendHoverText(ItemStack stack,Level world,List<Component> lines,TooltipFlag flag) {
            var s=spec;
            lines.add(s.kind()==Kind.LIGHT
                    ? Component.translatable("submarine.solarion.lamp_info",s.range(),2*s.halfAngle(),s.mana())
                    : Component.translatable("submarine.solarion.dash_info",s.multiplier(),s.duration()/20.0,s.cooldown()/20.0,s.mana()));
            lines.add(Component.translatable("submarine.solarion.mount"));
        }
    }
}
