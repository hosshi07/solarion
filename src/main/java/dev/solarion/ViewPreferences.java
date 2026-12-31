package dev.solarion;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

/** Local display choices only. Never included in player or world data. */
final class ViewPreferences {
    enum Order { DEFAULT, NAME, REVERSE, UNREAD, PINNED, LEVEL, LOW_LEVEL, XP, MISSING, MATERIALS, AREA, BOSS }
    static final List<Order> ENEMIES=List.of(Order.DEFAULT,Order.NAME,Order.REVERSE,Order.UNREAD,
            Order.PINNED,Order.LEVEL,Order.LOW_LEVEL,Order.XP,Order.AREA,Order.BOSS);
    static final List<Order> RECIPES=List.of(Order.DEFAULT,Order.NAME,Order.REVERSE,Order.UNREAD,
            Order.PINNED,Order.MISSING,Order.MATERIALS,Order.AREA);
    static final List<Integer> SIZES=List.of(75,100,125,150,175);
    static final List<Integer> RANGES=List.of(50,75,100,150,200);
    private static final ForgeConfigSpec.Builder B=new ForgeConfigSpec.Builder();
    static final ForgeConfigSpec.BooleanValue GECKO_ELISABETH=B.define("geckoElisabeth",true);
    static final ForgeConfigSpec.BooleanValue GECKO_FLOWER_GUARDIAN=B.define("geckoFlowerGuardian",true);
    static final ForgeConfigSpec.BooleanValue GECKO_RED_FLOWER_BLADE=B.define("geckoRedFlowerBlade",true);
    static final ForgeConfigSpec.BooleanValue GECKO_NINE_TAILS=B.define("geckoNineTails",true);
    static final ForgeConfigSpec.EnumValue<Order> BESTIARY=B.defineEnum("bestiaryOrder",Order.DEFAULT,ENEMIES);
    static final ForgeConfigSpec.EnumValue<Order> CRAFT=B.defineEnum("recipeOrder",Order.DEFAULT,RECIPES);
    static final ForgeConfigSpec.ConfigValue<Integer> SIZE=B.defineInList("minimap.sizePercent",100,SIZES);
    static final ForgeConfigSpec.ConfigValue<Integer> RANGE=B.defineInList("minimap.rangePercent",100,RANGES);
    enum Feature {
        VISIBLE, BIOME, COORDS, NORTH, PINS, TRAVEL, BOSSES, PLAYERS, ROUTE;
        final ForgeConfigSpec.BooleanValue flag=B.define("minimap."+key(),!name().equals("COORDS"));
        String key(){return name().toLowerCase(java.util.Locale.ROOT);}
        boolean on(){return flag.get();}
    }
    static final List<Feature> FEATURES=List.of(Feature.values());
    static final ForgeConfigSpec SPEC=B.build();
    static void resetMap(){
        for(var f:FEATURES)f.flag.set(f.flag.getDefault());
        SIZE.set(SIZE.getDefault());
        RANGE.set(RANGE.getDefault());
    }
    static int side(int width,int height,int percent){
        int normal=Math.min(90,Math.min(width/5,height/4));
        return Math.min(Math.min(width/3,height*43/100),Math.round(normal*percent/100f));
    }
}
