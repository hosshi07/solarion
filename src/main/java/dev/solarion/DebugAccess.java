package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameType;
import org.jetbrains.annotations.Nullable;

/** Session overlays only. Never save the displayed build or the map permissions. */
final class DebugAccess extends Item {
    enum Mode { MAX, AFFINITY, WARP }
    private final Mode mode;
    private static final Map<ServerPlayer,DebugBuild> builds=new IdentityHashMap<>();
    private static final Map<ServerPlayer,CompoundTag> maps=new IdentityHashMap<>();

    DebugAccess(Mode mode){
        super(new Properties().stacksTo(1));
        this.mode=mode;
    }
    @Override public void appendHoverText(ItemStack stack,@Nullable Level level,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable(getDescriptionId()+".tip"));
    }
    private static boolean permitted(Player player,Mode mode){
        if(!player.isAlive() || player.isSpectator())return false;
        if(player.isCreative())return true;
        if(mode==Mode.AFFINITY)return false;
        return player instanceof ServerPlayer server
                ? server.gameMode.getGameModeForPlayer()==GameType.SURVIVAL : player.mayBuild();
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(!permitted(player,mode))return InteractionResultHolder.fail(stack);
        if(player instanceof ServerPlayer p){
            if(mode==Mode.WARP)toggleMap(p);
            else {
                int old=builds.containsKey(p)?builds.get(p).stage():0;
                int stage=mode==Mode.MAX ? (old==DebugBuild.MAX?0:DebugBuild.MAX) : Math.max(0,old)+1;
                if(p.isShiftKeyDown() || stage>BranchRules.DATA.affinity().size())stage=0;
                if(stage==0)builds.remove(p);else builds.put(p,DebugBuild.create(stage,Solarion.base(p),GrowthConfig.rules()));
                refresh(p);
                message(p,stage==0?"build_off":stage==DebugBuild.MAX?"max_on":"stage",stage,BranchRules.DATA.affinity().size());
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    private static void message(ServerPlayer p,String key,Object... args){
        p.displayClientMessage(Component.translatable("debug.solarion."+key,args),true);
    }
    static boolean building(ServerPlayer p){
        var build=builds.get(p);
        return build!=null && permitted(p,build.stage()==DebugBuild.MAX?Mode.MAX:Mode.AFFINITY);
    }
    static PlayerData display(ServerPlayer p,PlayerData base){
        if(!building(p))return base;
        var build=builds.get(p);
        if(!build.base().equals(base)){
            build=DebugBuild.create(build.stage(),base,GrowthConfig.rules());
            builds.put(p,build);
        }
        return build.view();
    }
    private static void refresh(ServerPlayer p){
        var data=Solarion.get(p);
        Growth.applyHealth(p,data);
        Passives.refresh(p,data);
        MagicState.get(p).commit(p);
        PlayerSync.send(p,data);
        var anna=Magic.guide(p);
        if(anna!=null)anna.refresh(data);
    }

    static boolean mapping(ServerPlayer p){return maps.containsKey(p) && permitted(p,Mode.WARP);}
    static CompoundTag destinations(ServerPlayer p){
        var state=Navigation.state(p);
        if(!mapping(p) || p.level().dimension()!=Level.OVERWORLD)return state;
        var copy=state.copy();
        copy.merge(maps.get(p));
        return copy;
    }
    private static void toggleMap(ServerPlayer p){
        if(maps.remove(p)!=null || p.isShiftKeyDown())message(p,"map_off");
        else {
            var w=p.server.overworld();
            var pos=p.level()==w?p.blockPosition():w.getSharedSpawnPos();
            var a=Navigation.state(p);
            var map=new CompoundTag();
            for(var key:List.of("warp","templeWarp","townWarp","seaWarp"))map.putBoolean(key,true);
            var library=WorldLibraryRules.DATA;
            if(!a.contains("libraryWarp"))map.putLong("libraryWarp",library.entrancePos(library.center(pos.getX(),pos.getZ())).asLong());
            if(!a.contains("volcanoWarp"))map.putLong("volcanoWarp",a.contains("volcano")?a.getLong("volcano"):
                    VolcanoRules.DATA.gateway(pos.getX(),pos.getZ()).asLong());
            maps.put(p,map);
            CaveSite.get(w).request(true);
            LawTemple.get(w).retry();
            var sea=DeepSeaCity.get(w);
            if(sea.failed())sea.retry();
            message(p,"map_on");
        }
        Navigation.send(p);
    }
    static BlockPos arena(CompoundTag state,int layer){
        var gate=BlockPos.of(state.getLong("volcanoWarp"));
        var rules=VolcanoRules.DATA;
        return rules.guardian(rules.center(gate.getX(),gate.getZ()),layer);
    }
    static void tick(){
        // Dropping an affinity preview on a mode change must leave the compass active.
        for(var p:List.copyOf(builds.keySet()))if(!building(p)){
            builds.remove(p);
            refresh(p);
        }
        for(var p:List.copyOf(maps.keySet()))if(!mapping(p)){
            maps.remove(p);
            Navigation.send(p);
        }
    }
    static void clear(ServerPlayer p,boolean sync){
        if(builds.remove(p)!=null && sync)refresh(p);
        if(maps.remove(p)!=null && sync)Navigation.send(p);
    }
    static void stop(){builds.clear();maps.clear();}
}
