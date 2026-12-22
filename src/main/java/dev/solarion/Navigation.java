package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.UUID;
import static dev.solarion.AtlasRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class Navigation {

    private static CompoundTag book(ServerPlayer p) { return Guide.book(Solarion.persisted(p)); }
    private static CompoundTag state(ServerPlayer p) {
        var data=Solarion.persisted(p);
        if (!data.contains("atlas")) data.put("atlas",new CompoundTag());
        var state=data.getCompound("atlas");
        if (!state.hasUUID("id")) state.putUUID("id",UUID.randomUUID());
        return state;
    }
    private static void tell(ServerPlayer p,String key) {
        p.displayClientMessage(Component.translatable("map.solarion."+key),true);
    }

    static boolean revealCave(CompoundTag book) {
        if (book.getBoolean("caveGoal")) return false;
        book.putBoolean("caveGoal",true);
        return true;
    }

    static void usePetal(ServerPlayer p) {
        boolean added=revealCave(book(p));
        CaveSite.get(p.server.overworld()).request(true);
        tell(p,added?"revealed":"known");
        send(p);
    }

    @SubscribeEvent public static void craftedGuide(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getCrafting().is(Meadow.PETAL.get())
                && !book(player).getBoolean("caveGoal")) {
            usePetal(player);
        }
    }

    static void welcome(ServerPlayer p) {
        if (p.isSpectator()) return;
        var a=state(p);
        a.remove("bosses"); // Retire old static boss pins, including defeated guardians.
        if (a.getBoolean("intro")) return;
        a.putBoolean("intro",true);
        if (book(p).getBoolean("caveGoal") || a.contains("route") || a.getBoolean("warp")) return;
        a.putString("route","MEADOW");
        Guide.say(p,"find_meadow");
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        var server=e.getServer();
        var world=server.overworld();
        var site=CaveSite.get(world);
        site.tick(world);
        for (var p:server.getPlayerList().getPlayers()) {
            if (p.tickCount%DATA.syncTicks()!=0 || !p.isAlive()) continue;
            var state=state(p);
            if (p.level()==world && !p.isSpectator()) {
                welcome(p);
                MeadowSearch.update(p,state);
            }
            if (book(p).getBoolean("caveGoal")) {
                site.request(false);
                if (p.level()==world && site.entrance()!=null && !state.getBoolean("arrived")
                        && site.entrance().closerToCenterThan(p.position(),DATA.arrival())) {
                    state.putBoolean("arrived",true);
                    if ("CAVE".equals(state.getString("route"))) state.remove("route");
                    tell(p,"arrived");
                }
            }
            if (p.level()==world && !p.isSpectator()) {
                var structure=world.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Meadow.id("petal_vault"));
                if (structure!=null) {
                    var vault=world.structureManager().getStructureAt(p.blockPosition(),structure);
                    if (vault.isValid()) state.putLong("vault",vault.getBoundingBox().getCenter().asLong());
                }
            }
            send(p);
        }
    }

    private static java.util.List<LivingEntity> nearbyBosses(ServerPlayer p) {
        return p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(DATA.bossRange()),
                m->m.isAlive() && Survey.boss(m) && p.distanceTo(m)<=DATA.bossRange());
    }

    private static void send(ServerPlayer p) {
        var a=state(p);
        var out=new CompoundTag();
        String dim=p.level().dimension().location().toString();
        out.putString("dim",dim);
        out.putUUID("id",a.getUUID("id"));
        out.putString("route",a.getString("route"));
        var bosses=new CompoundTag();
        for (var boss:nearbyBosses(p)) {
            var marker=new CompoundTag();
            marker.putString("name",boss.getType().getDescriptionId());
            marker.putLong("pos",boss.blockPosition().asLong());
            bosses.put(boss.getStringUUID(),marker);
        }
        out.put("bosses",bosses);
        if (a.contains("meadow")) out.putLong("meadow",a.getLong("meadow"));
        out.putBoolean("meadowFound",a.getBoolean("meadowFound"));
        out.putBoolean("meadowFailed",a.getBoolean("meadowFailed"));
        var site=CaveSite.get(p.server.overworld());
        out.putBoolean("failed",site.failed());
        if (a.contains("vault")) out.putLong("vault",a.getLong("vault"));
        if (book(p).getBoolean("caveGoal")) {
            out.putBoolean("goal",true);
            out.putBoolean("arrived",a.getBoolean("arrived"));
            if (site.entrance()!=null) out.putLong("cave",site.entrance().asLong());
        }
        if (a.getBoolean("warp") && site.entrance()!=null)
            out.putLong("warp",CaveSite.crystal(site.entrance()).asLong());
        var peers=new CompoundTag();
        for (var other:p.serverLevel().players()) {
            if (other!=p && other.isAlive() && !other.isSpectator() && !other.isInvisibleTo(p)
                    && p.distanceTo(other)<=DATA.peerRange()) peers.putLong(other.getScoreboardName(),other.blockPosition().asLong());
        }
        out.put("peers",peers);
        PlayerSync.chart(p,out);
    }

    static void select(ServerPlayer p,PlayerSync.Route route) {
        if (p==null || !p.isAlive() || p.isSpectator()) return;
        if (route==PlayerSync.Route.WARP) { warp(p); return; }
        var a=state(p);
        if (route==PlayerSync.Route.CAVE) {
            if (!book(p).getBoolean("caveGoal")) return;
            CaveSite.get(p.server.overworld()).request(true);
        } else if (route==PlayerSync.Route.MEADOW) {
            if (a.getBoolean("meadowFailed")) {
                MeadowSearch.restart(p,a);
                a.putString("route","MEADOW");
                send(p);
                return;
            }
        } else if (!a.contains("vault")) return;
        toggle(a,route);
        send(p);
    }

    static void toggle(CompoundTag a,PlayerSync.Route route) {
        if (route==PlayerSync.Route.WARP) return;
        if (route.name().equals(a.getString("route"))) a.remove("route");
        else a.putString("route",route.name());
    }

    static void unlock(ServerPlayer p,BlockPos pos) {
        if (p.isSpectator() || !p.isAlive() || p.level().dimension()!=Level.OVERWORLD || state(p).getBoolean("warp")) return;
        var site=CaveSite.get(p.serverLevel());
        if (site.entrance()==null || !CaveSite.crystal(site.entrance()).equals(pos)) return;
        state(p).putBoolean("warp",true);
        tell(p,"unlocked");
        send(p);
    }

    @SubscribeEvent public static void combat(LivingDamageEvent event) {
        if (event.getAmount()<=0 || !(event.getSource().getEntity() instanceof LivingEntity source)) return;
        if (source instanceof ServerPlayer p) record(p);
        if (event.getEntity() instanceof ServerPlayer p) record(p);
    }
    private static void record(ServerPlayer p) {
        state(p).putLong("combat",p.level().getGameTime()+DATA.combatTicks());
    }

    private static void warp(ServerPlayer p) {
        var a=state(p);
        var w=p.server.overworld();
        if (!a.getBoolean("warp") || p.level()!=w || p.isPassenger() || p.isSleeping()) return;
        var site=CaveSite.get(w).entrance();
        if (site==null) return;
        long now=w.getGameTime();
        if (now<a.getLong("ready")) { tell(p,"cooldown"); return; }
        if (now<a.getLong("combat") || !nearbyBosses(p).isEmpty() || !w.getEntities(Meadow.GUARDIAN.get(),boss->boss.isAlive() && boss.tracking(p)).isEmpty()) {
            tell(p,"combat"); return;
        }
        var magic=MagicState.get(p);
        if (magic.mana()<DATA.warpMana()) { tell(p,"mana"); return; }
        var crystal=CaveSite.crystal(site);
        if (!w.getWorldBorder().isWithinBounds(crystal) || !w.getBlockState(crystal).is(Meadow.WARP.get())) {
            tell(p,"unsafe"); return;
        }
        for (var pos:BlockPos.spiralAround(crystal,DATA.landingRadius(),net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.EAST)) {
            if (!w.getBlockState(pos.below()).is(Blocks.STONE_BRICKS) && !w.getBlockState(pos.below()).is(Blocks.MOSSY_STONE_BRICKS)) continue;
            if (!w.getBlockState(pos).isAir() || !w.getBlockState(pos.above()).isAir()) continue;
            var to=Vec3.atBottomCenterOf(pos);
            var box=p.getBoundingBox().move(to.subtract(p.position()));
            if (!w.getWorldBorder().isWithinBounds(box) || !w.noCollision(p,box)) continue;
            p.teleportTo(w,to.x,to.y,to.z,180,0);
            p.fallDistance=0;
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked=true;
            if (DATA.warpMana()>0) magic.spendForm(DATA.warpMana()).commit(p);
            a.putLong("ready",now+DATA.cooldown());
            tell(p,"warped");
            return;
        }
        tell(p,"unsafe");
    }
}
