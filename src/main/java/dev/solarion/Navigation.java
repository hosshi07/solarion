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
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if(event.getEntity() instanceof ServerPlayer p)
            recordDeath(state(p),p.level().dimension().location().toString(),p.blockPosition().asLong());
    }

    static void recordDeath(CompoundTag a,String dim,long pos) {
        if("DEATH".equals(a.getString("route"))) clearMarkerRoute(a);
        a.putString("deathDim",dim);
        a.putLong("death",pos);
    }

    static boolean reached(CompoundTag a,String dim,long pos) {
        if(!dim.equals(a.getString("deathDim")) || !a.contains("death") || a.getLong("death")!=pos) return false;
        if("DEATH".equals(a.getString("route"))) clearMarkerRoute(a);
        a.remove("deathDim");
        a.remove("death");
        return true;
    }

    static boolean pin(CompoundTag a,String dim,long pos,boolean add) {
        var all=a.getCompound("pins");
        var pins=all.getCompound(dim);
        String key=Long.toString(pos);
        if(add) {
            if(pins.size()>=DATA.maxPins()) return false;
            pins.putLong(key,pos);
        } else {
            pins.remove(key);
            a.getCompound("styles").getCompound(dim).remove(key);
            if(activePin(a,dim,pos)) clearMarkerRoute(a);
        }
        all.put(dim,pins);
        a.put("pins",all);
        return true;
    }

    static final int[] PALETTE={0xffffc855,0xffff657f,0xffff9149,0xff91ec72,0xff51ebcb,0xff60bbff,0xffbf90ff,0xffff94d8};

    private static boolean activePin(CompoundTag a,String dim,long pos) {
        return "PIN".equals(a.getString("route")) && dim.equals(a.getString("pinDim")) && pos==a.getLong("pin");
    }

    private static void clearMarkerRoute(CompoundTag a) {
        a.remove("route");
        a.remove("pinDim");
        a.remove("pin");
    }

    static boolean marker(CompoundTag a,PlayerSync.MapEdit change) {
        String dim=change.dimension().toString();
        long pos=change.pos();
        String key=Long.toString(pos);
        if(change.action()==PlayerSync.MapAction.GUIDE_DEATH) {
            if(!dim.equals(a.getString("deathDim")) || !a.contains("death") || a.getLong("death")!=pos) return false;
            boolean active="DEATH".equals(a.getString("route"));
            clearMarkerRoute(a);
            if(!active) a.putString("route","DEATH");
            return true;
        }
        if(!a.getCompound("pins").getCompound(dim).contains(key)) return false;
        if(change.action()==PlayerSync.MapAction.GUIDE_PIN) {
            boolean active=activePin(a,dim,pos);
            clearMarkerRoute(a);
            if(!active) {
                a.putString("route","PIN");
                a.putString("pinDim",dim);
                a.putLong("pin",pos);
            }
            return true;
        }
        if(change.action()!=PlayerSync.MapAction.STYLE || change.tint()<0 || change.tint()>=PALETTE.length
                || change.name().length()>DATA.pinNameLength()
                || change.name().chars().anyMatch(c->Character.isISOControl(c) || c==167)) return false;
        var all=a.getCompound("styles");
        var styles=all.getCompound(dim);
        var style=new CompoundTag();
        style.putString("name",change.name().strip());
        style.putInt("tint",change.tint());
        styles.put(key,style);
        all.put(dim,styles);
        a.put("styles",all);
        return true;
    }

    static void edit(ServerPlayer p,PlayerSync.MapEdit change) {
        if(p==null || !p.isAlive() || !p.level().dimension().location().equals(change.dimension())) return;
        var pos=BlockPos.of(change.pos());
        var dim=change.dimension().toString();
        var a=state(p);
        if(change.action()==PlayerSync.MapAction.REACHED) {
            // The client knows the HUD scale. Only accept its own nearby, current marker.
            if(Math.abs(p.getX()-pos.getX()-.5)>DATA.radius() || Math.abs(p.getZ()-pos.getZ()-.5)>DATA.radius()
                    || !reached(a,dim,change.pos())) return;
        } else if(change.action()==PlayerSync.MapAction.PIN || change.action()==PlayerSync.MapAction.UNPIN) {
            if(pos.getY()!=0 || !p.level().getWorldBorder().isWithinBounds(pos)) return;
            if(!pin(a,dim,change.pos(),change.action()==PlayerSync.MapAction.PIN)) {
                tell(p,"pins_full");
                return;
            }
        } else if(!marker(a,change)) return;
        send(p);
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
        if(event.getEntity() instanceof ServerPlayer p && event.getCrafting().getItem() instanceof AscensionBeacon){
            state(p).putBoolean("templeGoal",true);
            send(p);
        }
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
        var temple=LawTemple.get(world);
        temple.tick(world);
        for (var p:server.getPlayerList().getPlayers()) {
            AscensionBeacon.tick(p,temple);
            if (p.tickCount%DATA.syncTicks()!=0 || !p.isAlive()) continue;
            var state=state(p);
            if(activePin(state,p.level().dimension().location().toString(),state.getLong("pin"))) {
                var pos=BlockPos.of(state.getLong("pin"));
                if(Math.hypot(p.getX()-pos.getX()-.5,p.getZ()-pos.getZ()-.5)<=DATA.pinArrival())
                    clearMarkerRoute(state);
            }
            if (p.level()==world && !p.isSpectator()) {
                if(temple.entry!=null && temple.entry.closerToCenterThan(p.position(),DATA.arrival()))arriveTemple(p);
                welcome(p);
                volcano(p,state,temple);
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

    static boolean templeGoal(CompoundTag book,CompoundTag state){
        return book.getCompound("wins").getBoolean("solarion:crystal_golem")
                || state.getBoolean("templeGoal") || state.getBoolean("templeVisited");
    }
    private static void volcano(ServerPlayer p,CompoundTag a,LawTemple temple){
        if(!a.contains("volcano")){
            if(!book(p).getCompound("wins").getBoolean("solarion:archangel") &&
                    !temple.trials.getCompound("volcanoAccess").getBoolean(p.getStringUUID()))return;
            var gate=VolcanoRules.DATA.gateway(p.getBlockX(),p.getBlockZ());
            if(!p.level().getWorldBorder().isWithinBounds(gate))return;
            a.putLong("volcano",gate.asLong());
            if(!a.contains("route") || "TEMPLE".equals(a.getString("route")))a.putString("route","VOLCANO");
            tell(p,"volcano_revealed");
        }
        var gate=BlockPos.of(a.getLong("volcano"));
        if(gate.closerToCenterThan(p.position(),DATA.arrival())){
            if("VOLCANO".equals(a.getString("route")))clearMarkerRoute(a);
            // Older generated rims lack a waystone. Register the original landing without editing it.
            if(!a.contains("volcanoWarp") && p.level().getBlockState(gate.below()).is(Blocks.POLISHED_BLACKSTONE_BRICKS)
                    && p.level().getBlockState(gate).isAir() && p.level().getBlockState(gate.below(VolcanoRules.DATA.drop()+1))
                    .is(Blocks.CHISELED_POLISHED_BLACKSTONE)){
                a.putLong("volcanoWarp",gate.asLong());
                tell(p,"volcano_unlocked");
            }
        }
    }

    static void arriveTemple(ServerPlayer p){
        var a=state(p);
        if(!a.getBoolean("templeVisited"))tell(p,"temple_arrived");
        a.putBoolean("templeVisited",true);
        if("TEMPLE".equals(a.getString("route")))clearMarkerRoute(a);
    }
    static void send(ServerPlayer p) {
        var a=state(p);
        var out=new CompoundTag();
        String dim=p.level().dimension().location().toString();
        out.putString("dim",dim);
        if(dim.equals(a.getString("deathDim"))) out.putLong("death",a.getLong("death"));
        out.put("pins",a.getCompound("pins").getCompound(dim).copy());
        out.put("styles",a.getCompound("styles").getCompound(dim).copy());
        if(activePin(a,dim,a.getLong("pin"))) out.putLong("pin",a.getLong("pin"));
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
        if (p.level().dimension()!=PocketSpace.KEY && a.getBoolean("warp") && site.entrance()!=null)
            out.putLong("warp",CaveSite.crystal(site.entrance()).asLong());
        var peers=new CompoundTag();
        for (var other:p.serverLevel().players()) {
            if (other!=p && other.isAlive() && !other.isSpectator() && !other.isInvisibleTo(p)
                    && p.distanceTo(other)<=DATA.peerRange()) peers.putLong(other.getScoreboardName(),other.blockPosition().asLong());
        }
        out.put("peers",peers);
        if(p.level().dimension()!=PocketSpace.KEY) out.put("crystals",TravelCrystal.Directory.of(p.serverLevel()).list(p.getUUID()));
        var temple=LawTemple.get(p.serverLevel());
        if(templeGoal(book(p),a)){
            out.putBoolean("templeGoal",true);
            out.putBoolean("templeFailed",temple.failed());
            if(temple.ground!=null){
                out.putLong("temple",temple.ground.asLong());
                out.putBoolean("templeVisited",a.getBoolean("templeVisited"));
                out.putInt("seals",temple.count());
                for(int i=0;i<3;i++)out.putBoolean("law"+i,temple.cleared(i));
                out.putInt("lawKills",temple.trials.getInt("kills"));
                out.putInt("lawRunes",temple.trials.getInt("runes"));
                if(a.getBoolean("templeWarp") && p.level().dimension()!=PocketSpace.KEY)
                    out.putLong("templeWarp",temple.crystal.asLong());
            }
        }
        if(a.contains("volcano"))out.putLong("volcano",a.getLong("volcano"));
        if(a.contains("volcanoWarp") && p.level().dimension()==Level.OVERWORLD)
            out.putLong("volcanoWarp",a.getLong("volcanoWarp"));
        if(p.level().dimension()==Level.OVERWORLD){
            var player=Solarion.persisted(p);
            int cleared=ForgeProgress.stage(player);
            out.putInt("forgeStage",cleared);
            for(int i=0;i<cleared;i++){
                var base=ForgeProgress.arena(player,i);
                // Older saves recorded progress without the coordinates of the encounter.
                if(base==null && a.contains("volcanoWarp")){
                    var gate=BlockPos.of(a.getLong("volcanoWarp"));
                    base=VolcanoRules.DATA.guardian(VolcanoRules.DATA.center(gate.getX(),gate.getZ()),i);
                    ForgeProgress.checkpoint(player,i,base);
                }
                if(base==null)continue;
                var row=new CompoundTag();
                row.putLong("pos",base.asLong());
                row.putUUID("id",ForgeProgress.stopId(i));
                row.putString("translation","map.solarion.forge_arena_"+i);
                out.getCompound("crystals").put("forge"+i,row);
            }
        }
        AscensionBeacon.beams(p,out);
        PlayerSync.chart(p,out);
    }

    static void select(ServerPlayer p,PlayerSync.Route route) {
        if (p==null || !p.isAlive() || p.isSpectator()) return;
        if (route==PlayerSync.Route.WARP) { warp(p); return; }
        var a=state(p);
        if(route==PlayerSync.Route.VOLCANO_WARP){
            if(a.contains("volcanoWarp") && p.level().dimension()==Level.OVERWORLD && !p.isPassenger() && !p.isSleeping())
                warpTo(p,BlockPos.of(a.getLong("volcanoWarp")),false);
            return;
        }
        if(route==PlayerSync.Route.TEMPLE_WARP){
            var temple=LawTemple.get(p.serverLevel());
            if(a.getBoolean("templeWarp") && temple.crystal!=null && p.level().dimension()==Level.OVERWORLD
                    && !p.isPassenger() && !p.isSleeping())warpTo(p,temple.crystal,false);
            return;
        }
        if(route==PlayerSync.Route.VOLCANO){
            if(!a.contains("volcano"))return;
        }else if(route==PlayerSync.Route.TEMPLE){
            if(!templeGoal(book(p),a))return;
            LawTemple.get(p.serverLevel()).retry();
        } else if (route==PlayerSync.Route.CAVE) {
            if (!book(p).getBoolean("caveGoal")) return;
            CaveSite.get(p.server.overworld()).request(true);
        } else if (route==PlayerSync.Route.MEADOW) {
            if (a.getBoolean("meadowFailed")) {
                clearMarkerRoute(a);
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
        if (route==PlayerSync.Route.WARP || route==PlayerSync.Route.TEMPLE_WARP || route==PlayerSync.Route.VOLCANO_WARP) return;
        boolean active=route.name().equals(a.getString("route"));
        clearMarkerRoute(a);
        if(!active) a.putString("route",route.name());
    }

    static void unlock(ServerPlayer p,BlockPos pos) {
        if (p.isSpectator() || !p.isAlive() || p.level().dimension()!=Level.OVERWORLD) return;
        if(pos.equals(VolcanoRules.DATA.gateway(pos.getX(),pos.getZ()))){
            var a=state(p);
            if(!a.contains("volcano") || a.contains("volcanoWarp") && a.getLong("volcanoWarp")==pos.asLong())return;
            a.putLong("volcano",pos.asLong());
            a.putLong("volcanoWarp",pos.asLong());
            if("VOLCANO".equals(a.getString("route")))clearMarkerRoute(a);
            tell(p,"volcano_unlocked");
            send(p);
            return;
        }
        if(pos.equals(LawTemple.get(p.serverLevel()).crystal)){
            if(!state(p).getBoolean("templeWarp")){
                arriveTemple(p);
                state(p).putBoolean("templeWarp",true);
                tell(p,"temple_unlocked");
                send(p);
            }
            return;
        }
        if(state(p).getBoolean("warp"))return;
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
        warpTo(p,CaveSite.crystal(site),false);
    }

    static void warpTo(ServerPlayer p,BlockPos crystal,boolean custom) {
        warpTo(p,crystal,custom,false);
    }
    static boolean visitForge(ServerPlayer p,TravelCrystal.Visit request){
        if(p.level().dimension()!=Level.OVERWORLD)return false;
        for(int layer=0;layer<3;layer++){
            if(!ForgeProgress.stopId(layer).equals(request.id()))continue;
            if(request.pos().equals(ForgeProgress.arena(Solarion.persisted(p),layer)))
                warpTo(p,request.pos(),false,true);
            return true;
        }
        return false;
    }
    private static void warpTo(ServerPlayer p,BlockPos crystal,boolean custom,boolean arena) {
        if(p.level().dimension()==PocketSpace.KEY || AscensionBeacon.active(p)) return;
        var a=state(p);
        var w=p.serverLevel();
        long now=w.getGameTime();
        if (now<a.getLong("ready")) { tell(p,"cooldown"); return; }
        if (now<a.getLong("combat") || !nearbyBosses(p).isEmpty() || !w.getEntities(Meadow.GUARDIAN.get(),boss->boss.isAlive() && boss.tracking(p)).isEmpty()) {
            tell(p,"combat"); return;
        }
        var magic=MagicState.get(p);
        if (magic.mana()<DATA.warpMana()) { tell(p,"mana"); return; }
        if(arena){
            if(!w.getWorldBorder().isWithinBounds(crystal) || !VolcanoForge.pedestal(w,crystal)){
                tell(p,"unsafe");return;
            }
            crystal=VolcanoForge.landing(w,crystal);
            if(crystal==null){tell(p,"unsafe");return;}
        }
        boolean volcano=arena || !custom && a.contains("volcanoWarp") && a.getLong("volcanoWarp")==crystal.asLong();
        if (!w.getWorldBorder().isWithinBounds(crystal) || !arena && !(w.getBlockState(crystal).is(custom?Meadow.TRAVEL.get():Meadow.WARP.get())
                || volcano && w.getBlockState(crystal.below()).is(Blocks.POLISHED_BLACKSTONE_BRICKS))
                || custom && !w.getBlockState(crystal).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)) {
            tell(p,"unsafe"); return;
        }
        boolean temple=!custom && crystal.equals(LawTemple.get(w).crystal);
        for (var pos:BlockPos.spiralAround(crystal,arena?0:DATA.landingRadius(),net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.EAST)) {
            var floor=w.getBlockState(pos.below());
            if(custom) {
                if(!floor.isFaceSturdy(w,pos.below(),net.minecraft.core.Direction.UP)
                        || !floor.getFluidState().isEmpty() || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS)
                        || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE) || floor.is(Blocks.POWDER_SNOW)) continue;
            } else if(volcano){
                // Arena landing() already verified the pedestal and landing surface.
                if(!arena && !floor.is(VolcanoBlocks.BRICK.get()) && !floor.is(Blocks.POLISHED_BLACKSTONE_BRICKS))continue;
            } else if(temple){
                if(!floor.is(LawTemple.block("temple_floor")) && !floor.is(LawTemple.block("gold_trim")))continue;
            } else if(!floor.is(Blocks.STONE_BRICKS) && !floor.is(Blocks.MOSSY_STONE_BRICKS)) continue;
            if (!w.getBlockState(pos).isAir() || !w.getBlockState(pos.above()).isAir()) continue;
            var to=Vec3.atBottomCenterOf(pos);
            var box=p.getBoundingBox().move(to.subtract(p.position()));
            if (!w.getWorldBorder().isWithinBounds(box) || !w.noCollision(p,box)) continue;
            p.teleportTo(w,to.x,to.y,to.z,volcano?0:180,0);
            p.fallDistance=0;
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked=true;
            if (DATA.warpMana()>0) magic.spendForm(DATA.warpMana()).commit(p);
            a.putLong("ready",now+DATA.cooldown());
            tell(p,arena?"forge_arrived":volcano?"volcano_arrived":temple?"temple_arrived":custom?"travelled":"warped");
            return;
        }
        tell(p,"unsafe");
    }
}
