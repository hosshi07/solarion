package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.solarion.UnderwaterRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class Underwater {
    @SubscribeEvent public static void drops(LivingDropsEvent event) {
        var mob=event.getEntity();
        if (!(mob.level() instanceof ServerLevel world) || world.dimension()!=Level.OVERWORLD
                || !event.isRecentlyHit() || !mob.isInWater()
                || !DATA.sources().contains(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()).toString())) return;
        var site=DeepSeaCity.get(world);
        if (mob.getUUID().equals(site.boss()) || !DATA.nearby(site.area(),mob.blockPosition(),world.getSeaLevel())
                || mob.getRandom().nextDouble()>=DATA.chance()) return;
        var material=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(DATA.drop()));
        if (material!=null && material!=Items.AIR)
            event.getDrops().add(new ItemEntity(world,mob.getX(),mob.getY(),mob.getZ(),new ItemStack(material,DATA.amount())));
    }

    static final class Elixir extends Item {
        Elixir() { super(new Properties().stacksTo(16)); }
        @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
        @Override public int getUseDuration(ItemStack stack) { return DATA.drinkTicks(); }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            return ItemUtils.startUsingInstantly(level,player,hand);
        }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity user) {
            if (!(user instanceof ServerPlayer p)) return stack;
            for (var effect:DATA.effects()) {
                var type=ForgeRegistries.MOB_EFFECTS.getValue(ResourceLocation.parse(effect.id()));
                if (type!=null) p.addEffect(new MobEffectInstance(type,effect.ticks(),effect.amplifier(),false,false,true));
            }
            DeepPressure.protect(p);
            if (p.getAbilities().instabuild) return stack;
            stack.shrink(1);
            var bottle=new ItemStack(Items.GLASS_BOTTLE);
            if (stack.isEmpty()) return bottle;
            p.getInventory().placeItemBackInInventory(bottle);
            return stack;
        }
        @Override public void appendHoverText(ItemStack stack,Level world,List<Component> lines,TooltipFlag flags) {
            lines.add(Component.translatable("pressure.solarion.tip",DeepPressure.DATA.protectionTicks()/20.0)
                    .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
            for (var effect:DATA.effects()) {
                var type=ForgeRegistries.MOB_EFFECTS.getValue(ResourceLocation.parse(effect.id()));
                if (type!=null) lines.add(Component.translatable("underwater.solarion.duration",type.getDisplayName(),
                        effect.ticks()/20.0).withStyle(net.minecraft.ChatFormatting.AQUA));
            }
        }
    }

    static final class TideArmor extends ArmorItem {
        private final Multimap<Attribute,AttributeModifier> stats;
        TideArmor(Type type) {
            super(ArmorMaterials.IRON,type,new Properties());
            var result=ImmutableMultimap.<Attribute,AttributeModifier>builder()
                    .putAll(super.getDefaultAttributeModifiers(getEquipmentSlot()));
            switch(type) {
                case HELMET -> result.put(Attributes.ATTACK_DAMAGE,bonus("strike",DATA.attack(),false));
                case CHESTPLATE -> result.put(Attributes.MAX_HEALTH,bonus("vitality",DATA.health(),false));
                case LEGGINGS -> result.put(Attributes.KNOCKBACK_RESISTANCE,bonus("anchor",DATA.knockback(),false));
                case BOOTS -> result.put(Attributes.MOVEMENT_SPEED,bonus("stride",DATA.speed(),true))
                        .put(ForgeMod.SWIM_SPEED.get(),new AttributeModifier(UUID.fromString("0a2237df-4ae3-4e33-90ed-2157ff668faa"),
                                "Tide fins",DATA.swimBonus(),AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            stats=result.build();
        }
        private static AttributeModifier bonus(String key,double amount,boolean percent) {
            String name="solarion:tide_"+key;
            return new AttributeModifier(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    name,amount,percent?AttributeModifier.Operation.MULTIPLY_TOTAL:AttributeModifier.Operation.ADDITION);
        }
        @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,String type) {
            return "solarion:textures/models/armor/tide_layer_"+(slot==EquipmentSlot.LEGS?2:1)+".png";
        }
        @Override public Multimap<Attribute,AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot==getEquipmentSlot()?stats:super.getDefaultAttributeModifiers(slot);
        }
    }

    static Item blade() {
        // SwordItem adds the tier bonus on top of the player's base attributes.
        var tier=Tiers.DIAMOND;
        return new SwordItem(tier,UnderwaterRules.bladeDamage()-1-(int)tier.getAttackDamageBonus(),
                UnderwaterRules.blade().attackSpeed()-4,new Item.Properties());
    }

    // Only insert a complete set, never spill individual rewards into the shared world.
    private static boolean deliver(ServerPlayer p,List<String> ids) {
        var inv=p.getInventory();
        var items=ids.stream().map(id->ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id))).toList();
        if (items.stream().anyMatch(i->i==null || i==Items.AIR)
                || inv.items.stream().filter(ItemStack::isEmpty).count()<items.size()) return false;
        for (var item:items) inv.setItem(inv.getFreeSlot(),new ItemStack(item));
        inv.setChanged();
        p.displayClientMessage(Component.translatable("underwater.solarion.reward"),false);
        return true;
    }

    static void rewards(ServerPlayer p,DeepSeaCity city) {
        if (!city.won(p.getUUID())) return;
        if (!city.claimed(p.getUUID())) city.claim(p.getUUID(),()->deliver(p,DATA.first()));
        else if (!city.completeLegacySet(p.getUUID(),()->deliver(p,DATA.legacyArmor())) && !DATA.rematch().isEmpty()) city.claimRematch(p.getUUID(),()->deliver(p,DATA.rematch()));
    }
}
