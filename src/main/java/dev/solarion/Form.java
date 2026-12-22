package dev.solarion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server thread only. The virtual slots never contain or move inventory stacks. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class Form {
    record View(UUID id, long end, int duration, long clawReady, long rayReady) {
        View cast(boolean ray, long ready) {
            return new View(id, end, duration, ray ? clawReady : ready, ray ? ready : rayReady);
        }
    }
    private static final Map<UUID, View> ACTIVE = new HashMap<>();

    static boolean active(Player player) {
        return player instanceof ServerPlayer && ACTIVE.containsKey(player.getUUID());
    }

    static void start(ServerPlayer player) {
        player.stopUsingItem();
        Content.play(player,"form");
        int duration = FormConfig.DURATION.get();
        update(player, new View(player.getUUID(), player.level().getGameTime() + duration, duration, 0, 0));
    }

    private static void update(ServerPlayer player, View state) {
        ACTIVE.put(player.getUUID(), state);
        PlayerSync.broadcast(player, state);
    }

    private static void end(Player player) {
        if (player instanceof ServerPlayer server && ACTIVE.remove(player.getUUID()) != null)
            PlayerSync.broadcast(server, new View(player.getUUID(), 0, 0, 0, 0));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        var p = event.player;
        if (event.phase == TickEvent.Phase.START && active(p)
                && (!p.isAlive() || p.isSpectator() || p.level().getGameTime() >= ACTIVE.get(p.getUUID()).end()))
            end(p);
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof Player target && active(target))
            PlayerSync.show(viewer, ACTIVE.get(target.getUUID()));
    }

    @SubscribeEvent
    public static void untrack(PlayerEvent.StopTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof Player target && active(target))
            PlayerSync.show(viewer, new View(target.getUUID(), 0, 0, 0, 0));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent e) { if (e.getEntity() instanceof Player p) end(p); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { end(e.getEntity()); }
    @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent e) { end(e.getEntity()); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { end(e.getEntity()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { ACTIVE.clear(); }

    @SubscribeEvent public static void attack(AttackEntityEvent e) { if (active(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void use(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof Player p && active(p)) e.setCanceled(true);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent e) {
        if (e.isCancelable() && active(e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent public static void mine(BlockEvent.BreakEvent e) {
        if (active(e.getPlayer())) e.setCanceled(true);
    }

    static void cast(ServerPlayer player, boolean ray) {
        if (player == null || !active(player) || !player.isAlive() || player.isSpectator()) return;
        var state = ACTIVE.get(player.getUUID());
        var level = player.serverLevel();
        long now = level.getGameTime();
        if (now >= state.end() || now < (ray ? state.rayReady() : state.clawReady())) return;
        var skill = FormConfig.skill(ray, Solarion.get(player));
        var magic = MagicState.get(player);
        var price = MagicState.price(player,skill.mana());
        if (magic.mana() < price.cost()) {
            player.displayClientMessage(Component.translatable("message.solarion.mana"), true);
            return;
        }
        Content.play(player,ray ? "ray" : "claw");
        update(player, state.cast(ray, now + skill.delay()));
        price.apply(player);
        magic.spendForm(price.cost()).commit(player);
        var start = player.getEyePosition();
        var end = player.pick(skill.range(), 1, false).getLocation();
        var bounds = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1);
        var hit = ProjectileUtil.getEntityHitResult(player, start, end, bounds,
                entity -> entity instanceof LivingEntity && entity.isAlive() && entity.isPickable()
                        && !entity.isSpectator() && (!(entity instanceof Player other) || player.canHarmPlayer(other)),
                start.distanceToSqr(end));
        if (hit != null) {
            end = hit.getLocation();
            var target = (LivingEntity) hit.getEntity();
            double factor = Encounters.factor(target, ray ? PlayerData.Affinity.ORDER : PlayerData.Affinity.NATURE);
            if (factor > 0) target.hurt(ray ? player.damageSources().indirectMagic(player, player)
                    : player.damageSources().playerAttack(player), (float) (skill.damage() * factor * Passives.power(player)));
        }
        if (ray) {
            var delta = end.subtract(start);
            int count = (int) Math.ceil(delta.length() * 2);
            for (int i = 2; i <= count; i++) {
                var pos = start.add(delta.scale((double) i / count));
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
            }
        } else {
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, end.x, end.y, end.z, 1, 0, 0, 0, 0);
        }
    }
}
