package dev.solarion;

import java.util.EnumMap;
import net.minecraftforge.common.ForgeConfigSpec;

final class PadConfig {
    // GLFW button indices, followed by the two triggers. Back selects the second bank.
    static final int BANK=17, BACK=6, EXTRA=BANK*2;
    static final java.util.List<String> PADDLES=java.util.List.of("L4","R4","L5","R5");
    static int paddleBit(int index){return 1<<(BANK+index);}
    static boolean matches(int key,int mask,boolean view){
        if(key>=EXTRA)return (mask&paddleBit(key-EXTRA))!=0;
        return view==(key>=BANK) && (mask&(1<<(key%BANK)))!=0;
    }
    enum Action {
        JUMP(0), CROUCH(1), CRAFT(2), INVENTORY(3), LEFT(4), RIGHT(5), PAUSE(7),
        SPRINT(9), RESEARCH(10), GUIDE(11), NEXT(12), DROP(13), PREVIOUS(14), USE(15), ATTACK(16),
        MAP(BANK+3), FORM_REFILL(BANK+2), FORM_END(BANK+1), CHAT(BANK+11),
        CAMERA(BANK+5), SWAP(BANK+4), LIST(BANK+12);
        final int initial;
        Action(int code){initial=code;}
        String id(){return name().toLowerCase(java.util.Locale.ROOT);}
    }

    private static final ForgeConfigSpec.Builder B=new ForgeConfigSpec.Builder();
    static final ForgeConfigSpec.BooleanValue ENABLED=B.define("enabled",true), ICONS=B.define("icons",true),
            INVERT=B.define("invertY",false);
    static final ForgeConfigSpec.IntValue DEAD=B.defineInRange("deadzonePercent",18,5,50),
            LOOK=B.defineInRange("lookSpeed",100,25,250), CURSOR=B.defineInRange("cursorSpeed",100,25,250);
    static final EnumMap<Action,ForgeConfigSpec.IntValue> KEYS=new EnumMap<>(Action.class);
    static final ForgeConfigSpec SPEC;
    static {
        B.push("buttons");
        for(Action a:Action.values())KEYS.put(a,B.defineInRange(a.id(),a.initial,0,EXTRA+PADDLES.size()-1));
        B.pop();
        SPEC=B.build();
    }

    static void assign(Action action,int code){
        int old=KEYS.get(action).get();
        for(var other:KEYS.values())if(other.get()==code)other.set(old);
        KEYS.get(action).set(code);
    }
}
