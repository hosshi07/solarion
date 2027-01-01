package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import static dev.solarion.MagicConfig.CAPACITY;

/** Separate from stage 0 MP allocations. Absent on old saves until first login. */
record MagicState(boolean guided, int mana, Ability selected, long arrowReady, long healReady) {
    private static final String KEY = "solarion_magic";

    static MagicState load(CompoundTag root, int capacity) {
        if (!root.contains(KEY)) return new MagicState(false, capacity, Ability.LIGHT_ARROW, 0, 0);
        var tag = root.getCompound(KEY);
        return new MagicState(tag.getBoolean("guided"), Math.max(0, Math.min(capacity, tag.getInt("mana"))),
                Ability.POLLEN_HEAL.name().equals(tag.getString("selected")) ? Ability.POLLEN_HEAL : Ability.LIGHT_ARROW,
                tag.getLong("arrowReady"), tag.getLong("healReady"));
    }

    void save(CompoundTag root) {
        var tag = new CompoundTag();
        tag.putBoolean("guided", guided);
        tag.putInt("mana", mana);
        tag.putString("selected", selected.name());
        tag.putLong("arrowReady", arrowReady);
        tag.putLong("healReady", healReady);
        root.put(KEY, tag);
    }

    static int capacity(ServerPlayer player) {
        return DebugItems.unlimited(player) ? MagicConfig.DEBUG_MP.get() : ordinaryCapacity(player);
    }

    private static int ordinaryCapacity(ServerPlayer player) {
        var data = Solarion.get(player);
        long bonus = (long) data.mp() * GrowthConfig.MP.get() + Evolution.bonus(data, false) + (long)ForgeGear.worn(player,"mp");
        return (int) Math.min(Integer.MAX_VALUE, CAPACITY.get() + bonus);
    }

    static MagicState get(ServerPlayer player) {
        var state=load(Solarion.persisted(player), ordinaryCapacity(player));
        return DebugItems.unlimited(player) ? new MagicState(state.guided,MagicConfig.DEBUG_MP.get(),state.selected,0,0) : state;
    }

    void commit(ServerPlayer player) {
        if(DebugItems.unlimited(player)){
            // Never store the temporary capacity or an out-of-bounds mana value.
            new MagicState(guided,Math.min(MagicConfig.DEBUG_MP.get(),ordinaryCapacity(player)),selected,0,0).save(Solarion.persisted(player));
            PlayerSync.sendMagic(player,new Display(selected,MagicConfig.DEBUG_MP.get(),MagicConfig.DEBUG_MP.get(),0,0,credit(player)));
            return;
        }
        // All sources of mana gain (including potions, equipment and kill effects) pass here.
        var next=this;
        if (DeepPressure.exposed(player)) {
            int previous=get(player).mana();
            if (mana>previous) next=new MagicState(guided,previous,selected,arrowReady,healReady);
        }
        next.save(Solarion.persisted(player));
        PlayerSync.sendMagic(player, new Display(selected, next.mana, capacity(player), arrowReady, healReady, credit(player)));
    }

    MagicState start() {
        return new MagicState(true, mana, selected, arrowReady, healReady);
    }

    MagicState cycle(boolean previous) {
        return new MagicState(guided, mana, selected.cycle(previous), arrowReady, healReady);
    }

    MagicState recharge(int amount, int capacity) {
        return new MagicState(guided, (int) Math.min(capacity, (long) mana + amount), selected, arrowReady, healReady);
    }

    boolean coolingDown(long now) {
        return now < (selected == Ability.LIGHT_ARROW ? arrowReady : healReady);
    }

    MagicState spendForm(int cost) {
        if (cost < 0 || mana < cost) throw new IllegalStateException("Invalid form cost");
        return new MagicState(guided, mana - cost, selected, arrowReady, healReady);
    }

    MagicState spend(long now, int cost, int delay) {
        if (!guided || mana < cost || coolingDown(now)) throw new IllegalStateException("Invalid cast");
        return new MagicState(true, mana - cost, selected,
                selected == Ability.LIGHT_ARROW ? now + delay : arrowReady,
                selected == Ability.POLLEN_HEAL ? now + delay : healReady);
    }

    private static final String CREDIT = "solarion_mp_credit";
    static int credit(ServerPlayer player) { return Solarion.persisted(player).getInt(CREDIT); }

    record Price(int cost, int remainder) {
        void apply(ServerPlayer player) { Solarion.persisted(player).putInt(CREDIT,remainder); }
    }

    static Price price(int base, int percent, int credit) {
        long savings = (long)base*Math.min(100,percent)+credit;
        return new Price(base-(int)(savings/100),(int)(savings%100));
    }

    static Price price(ServerPlayer player, int base) {
        return price(base,Solarion.get(player),credit(player));
    }

    static Price price(int base,PlayerData data,int credit) {
        return price(base,Growth.Node.ECONOMY.value(data),credit);
    }

    static int delay(int base, PlayerData data) {
        return Math.max(1,(int)Math.round(base*(1-Growth.Node.HASTE.fraction(data))));
    }

    MagicState onSwitch(ServerPlayer player) {
        var tag = Solarion.persisted(player);
        String flag = "solarion_swift_"+selected;
        if (!tag.getBoolean(flag)) return this;
        tag.remove(flag);
        long now = player.level().getGameTime();
        if (!coolingDown(now)) return this;
        boolean arrow = selected==Ability.LIGHT_ARROW;
        long left = (arrow ? arrowReady : healReady)-now;
        long ready = now+Math.round(left*(1-Growth.Node.SWIFT.fraction(Solarion.get(player))));
        return new MagicState(guided,mana,selected,arrow ? ready : arrowReady,arrow ? healReady : ready);
    }

    record Display(Ability selected, int mana, int capacity, long arrowReady, long healReady, int credit) {
        Display(Ability selected, int mana, int capacity, long arrowReady, long healReady) {
            this(selected,mana,capacity,arrowReady,healReady,0);
        }
        int cost(int base, PlayerData data) {
            return price(base,data,credit).cost();
        }
        long ready(Ability ability) {
            return ability == Ability.LIGHT_ARROW ? arrowReady : healReady;
        }
    }
}
