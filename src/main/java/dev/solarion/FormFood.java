package dev.solarion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** Temporarily substitute vanilla full food. Saves always serialize the untouched original. */
final class FormFood extends FoodData {
    private final FoodData original;

    FormFood(Player player) {
        original=player.getFoodData();
        replace(player,this);
    }

    private static void replace(Player player,FoodData food) {
        ObfuscationReflectionHelper.setPrivateValue(Player.class,player,food,"f_36097_");
    }

    void restore(Player player) {
        if(player.getFoodData()==this) replace(player,original);
    }

    @Override public void tick(Player player) {}
    @Override public void addExhaustion(float value) {}
    @Override public void setExhaustion(float value) {}
    @Override public void setFoodLevel(int value) {}
    @Override public void setSaturation(float value) {}
    @Override public void eat(int amount,float saturation) {}
    @Override public void addAdditionalSaveData(CompoundTag tag) {original.addAdditionalSaveData(tag);}
}
