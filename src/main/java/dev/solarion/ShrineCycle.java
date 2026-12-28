package dev.solarion;

import net.minecraft.nbt.CompoundTag;

/** Single shared encounter. Each transition consumes its prerequisite exactly once. */
final class ShrineCycle {
    private int defeated;
    private boolean summoned,won;
    private long resetAt;
    private int round;
    ShrineCycle(CompoundTag t){
        defeated=t.getInt("defeated")&7;
        summoned=t.getBoolean("summoned");
        won=t.getBoolean("won");
        resetAt=t.getLong("resetAt");
        round=t.getInt("round");
    }
    void save(CompoundTag t){
        t.putInt("defeated",defeated);
        t.putBoolean("summoned",summoned);
        t.putBoolean("won",won);
        t.putLong("resetAt",resetAt);
        t.putInt("round",round);
    }
    int remaining(){return 3-Integer.bitCount(defeated);}
    boolean sealed(){return defeated!=7;}
    boolean pending(int index){return index>=0 && index<3 && (defeated & (1<<index))==0;}
    boolean defeat(int index){
        if(!pending(index))return false;
        defeated|=1<<index;
        return true;
    }
    boolean canSummon(){return !sealed() && !summoned;}
    boolean summon(){
        if(!canSummon())return false;
        summoned=true;
        return true;
    }
    boolean fighting(){return summoned && !won;}
    boolean victory(){
        if(!fighting())return false;
        won=true;
        return true;
    }
    boolean enter(){return won;}
    boolean available(){return won && resetAt==0;}
    int round(){return round;}
    boolean claim(int expected,long now){
        if(!available() || expected!=round)return false;
        resetAt=now+ShrineRules.DATA.revivalTicks();
        return true;
    }
    boolean reset(long now){
        if(resetAt==0 || now<resetAt)return false;
        round++;
        defeated=0;
        summoned=won=false;
        resetAt=0;
        return true;
    }
}
