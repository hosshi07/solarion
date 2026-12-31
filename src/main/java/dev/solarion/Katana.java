package dev.solarion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID)
class Katana extends Item {
    enum Outcome { MOVING, STRUCK, CANCELLED }
    interface Flash {
        Outcome advance(ServerPlayer p);
    }
    interface Style {
        void draw(ServerPlayer p);
        void cut(ServerPlayer p);
        void stance(ServerPlayer p, int stage);
        void charged(ServerPlayer p, int stage);
        Flash flash(ServerPlayer p, Katana blade, ItemStack stack, KatanaRules.Stage stage);
        void sheathe(ServerPlayer p);
    }
    final KatanaRules rules;
    private final Style style;
    private final Multimap<Attribute,AttributeModifier> attributes;

    Katana(KatanaRules rules, Style style) {
        super(new Properties().stacksTo(1));
        this.rules = rules;
        this.style = style;
        attributes = ImmutableMultimap.of(
            Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Blade damage",
                rules.normal() - WeaponTooltip.PLAYER_ATTACK, AttributeModifier.Operation.ADDITION),
            Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Blade speed",
                rules.speed() - Attributes.ATTACK_SPEED.getDefaultValue(), AttributeModifier.Operation.ADDITION));
    }
    @Override public Multimap<Attribute,AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? attributes : super.getDefaultAttributeModifiers(slot);
    }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean isBookEnchantable(ItemStack stack, ItemStack book) { return false; }
    @Override public int getUseDuration(ItemStack stack) { return Integer.MAX_VALUE; }

    // Transient, per wielder. Never persist a stance in an item, container or save.
    private static final WeakHashMap<ServerPlayer,State> states = new WeakHashMap<>();
    private static final class State {
        final ItemStack stack;
        int lastAttack, since, stage;
        boolean drawn, finishing;
        Flash flash;
        State(ItemStack stack) { this.stack = stack; }
    }
    record Visual(int player, boolean drawn, int stage) {
        // Positive values are charge levels, zero is idle, -1 is a rejected use.
        // Include elapsed ticks for viewers who start tracking mid-animation.
        static Visual finish(int player,int elapsed) { return new Visual(player,true,-2-elapsed); }
        boolean finishing() { return stage<=-2; }
        int elapsed() { return -2-stage; }
    }
    private static Visual visual(ServerPlayer p, State state) {
        if (state!=null && state.finishing) return Visual.finish(p.getId(),p.tickCount-state.lastAttack);
        // During a charge the drawn bit marks the transition from winding up to advancing.
        boolean drawn=state!=null && (state.stage==0 ? state.drawn : state.flash!=null);
        return new Visual(p.getId(), drawn, state == null ? 0 : state.stage);
    }
    private static State state(ServerPlayer p) {
        var s = states.get(p);
        if (s == null || s.stack != p.getMainHandItem()) {
            s = new State(p.getMainHandItem());
            states.put(p, s);
        }
        return s;
    }
    private static void reset(ServerPlayer p) {
        if (states.remove(p) != null) PlayerSync.blade(p, visual(p,null));
    }
    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) states.remove(p);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer p && event.getEntity() instanceof ServerPlayer viewer
                && states.containsKey(p)) PlayerSync.bladeTo(viewer,visual(p,states.get(p)));
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var player = event.player;
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof Katana) player.setSprinting(false);
        if (!(player instanceof ServerPlayer p)) return;
        var s = states.get(p);
        if (s == null) return;
        if (!p.isAlive() || p.isSpectator() || s.stack != p.getMainHandItem()
                || !(s.stack.getItem() instanceof Katana blade)) {
            reset(p);
        } else if (s.flash != null) {
            if (p.isPassenger()) { reset(p); return; }
            var result=s.flash.advance(p);
            if (result==Outcome.CANCELLED) { reset(p); return; }
            if (result==Outcome.STRUCK) {
                s.flash=null;
                s.drawn=true;
                s.finishing=true;
                s.lastAttack=p.tickCount;
                s.stage=0;
                PlayerSync.blade(p,visual(p,s));
            }
        } else if (s.stage > 0) {
            if (!p.isUsingItem() || p.getUseItem() != s.stack) reset(p);
        } else if (p.tickCount - s.lastAttack >= (s.finishing ? blade.rules.finish().duration() : blade.rules.sheatheTicks())) {
            blade.style.sheathe(p);
            reset(p);
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void melee(LivingHurtEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer p)
                || event.getSource() instanceof ForgeGear.SkillHit
                || !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                || !(p.getMainHandItem().getItem() instanceof Katana blade)) return;
        var s = state(p);
        if (s.stage > 0) { event.setCanceled(true); return; }
        // Vanilla timing and critical scaling are retained. ForgeGear applies attack upgrades once.
        if (!s.drawn) event.setAmount((float)(event.getAmount() * blade.rules.draw() / blade.rules.normal()));
        blade.swing(p,s);
    }
    @Override public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity instanceof ServerPlayer p && p.getMainHandItem() == stack && !p.isUsingItem())
            swing(p,state(p));
        return false;
    }
    private void swing(ServerPlayer p, State s) {
        if (s.stage > 0 || (s.drawn && s.lastAttack == p.tickCount)) return;
        if (s.finishing) {
            s.finishing=false;
            PlayerSync.blade(p,visual(p,s));
        }
        if (s.drawn) style.cut(p);
        else {
            s.drawn = true;
            style.draw(p);
            PlayerSync.blade(p,visual(p,s));
        }
        s.lastAttack = p.tickCount;
    }

    MagicState.Price price(PlayerData data, int credit, ItemStack stack, KatanaRules.Stage stage) {
        return AbilityNumbers.price(data,credit,stack,rules.affinity(),stage.mana());
    }
    int cooldown(PlayerData data, ItemStack stack) {
        return AbilityNumbers.cooldown(data,stack,rules.affinity(),rules.cooldown());
    }
    double distance(ItemStack stack, KatanaRules.Stage stage) {
        return stage.distance() * ForgeGear.reach(stack);
    }
    double power(ItemStack stack, KatanaRules.Stage stage) {
        return stage.power() * ForgeGear.power(stack);
    }
    private int charge(ServerPlayer p, int elapsed) {
        var data = Solarion.get(p);
        int credit = MagicState.credit(p);
        return rules.charge(elapsed,MagicState.get(p).mana(),a -> price(data,credit,p.getMainHandItem(),a).cost());
    }
    private void reject(ServerPlayer p, String key) {
        PlayerSync.bladeTo(p,new Visual(p.getId(),states.containsKey(p) && states.get(p).drawn,-1));
        p.displayClientMessage(Component.translatable(key),true);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS,0.55f,0.7f);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer p) {
            var current=states.get(p);
            if (current!=null && current.flash!=null) return InteractionResultHolder.fail(stack);
            if (p.isPassenger() || p.getCooldowns().isOnCooldown(this) || charge(p,0) == 0) {
                reject(p,p.isPassenger() ? "katana.solarion.mounted" : p.getCooldowns().isOnCooldown(this)
                        ? "katana.solarion.cooldown" : "message.solarion.mana");
                return InteractionResultHolder.fail(stack);
            }
            var s = state(p);
            s.finishing=false;
            s.since = p.tickCount;
            s.stage = 1;
            style.charged(p,1);
            PlayerSync.blade(p,visual(p,s));
        }
        player.setSprinting(false);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof ServerPlayer p)) return;
        var s = states.get(p);
        if (s == null || s.stack != stack || p.getMainHandItem() != stack) { p.stopUsingItem(); return; }
        int stage = charge(p,p.tickCount - s.since);
        if (stage == 0) {
            reject(p,"message.solarion.mana");
            p.stopUsingItem();
            reset(p);
            return;
        }
        if (stage != s.stage) {
            s.stage = stage;
            style.charged(p,stage);
            PlayerSync.blade(p,visual(p,s));
        }
        style.stance(p,stage);
    }
    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof ServerPlayer p)) return;
        var s = states.get(p);
        if (s == null || s.flash != null || s.stage == 0 || s.stack != stack || p.getMainHandItem() != stack
                || !p.isAlive() || p.isSpectator() || p.isPassenger() || p.getCooldowns().isOnCooldown(this)) return;
        int n = Math.min(s.stage,charge(p,p.tickCount - s.since));
        if (n == 0) { reject(p,"message.solarion.mana"); reset(p); return; }
        var stage = rules.stages().get(n-1);
        var data = Solarion.get(p);
        if (!DebugItems.unlimited(p)) {
            var price = price(data,MagicState.credit(p),stack,stage);
            price.apply(p);
            MagicState.get(p).spendForm(price.cost()).commit(p);
            p.getCooldowns().addCooldown(this,cooldown(data,stack));
        }
        // The blade stays seated until contact or the end of travel.
        s.drawn = false;
        s.flash = style.flash(p,this,stack,stage);
        PlayerSync.blade(p,visual(p,s));
    }
}
