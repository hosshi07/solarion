package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import static dev.solarion.PlayerSync.Route;

final class TownChart extends Item {
    record Chart(Route route,String structure){
        String key(){return route.name().toLowerCase(Locale.ROOT);}
        static final List<Chart> ALL=List.of(new Chart(Route.CHART_PETAL,"petal_vault"),
                new Chart(Route.CHART_FOREST,null),new Chart(Route.CHART_RUIN,"heretic_ruin"),
                new Chart(Route.CHART_CEMETERY,"heretic_cemetery"),new Chart(Route.CHART_SHRINE,null),
                new Chart(Route.CHART_ASTRAL,null),new Chart(Route.CHART_LIBRARY,null));
    }
    private final Chart chart;
    TownChart(Chart chart){super(new Properties().stacksTo(1));this.chart=chart;}
    static boolean known(ServerPlayer p,String item){
        return item.startsWith("solarion:chart_") && Navigation.state(p).getCompound("charts").getBoolean(item.substring("solarion:".length()));
    }
    Component shortName(){return Component.translatable("map.solarion."+chart.key());}
    @Override public void appendHoverText(ItemStack stack,Level world,List<Component> tip,TooltipFlag flags){
        tip.add(Component.translatable("map.solarion.chart_tip").withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player user,InteractionHand hand){
        var stack=user.getItemInHand(hand);
        if(user instanceof ServerPlayer p && p.isAlive() && !p.isSpectator()){
            if(chart.route()==Route.CHART_SHRINE && AbandonedShrine.searchFailed(p.server.overworld())){
                p.displayClientMessage(Component.translatable("map.solarion.no_shrine"),false);
                return InteractionResultHolder.fail(stack);
            }
            var a=Navigation.state(p);
            var known=a.getCompound("charts");
            if(known.getBoolean(chart.key())){
                p.displayClientMessage(Component.translatable("map.solarion.chart_known"),true);
                return InteractionResultHolder.fail(stack);
            }
            known.putBoolean(chart.key(),true);
            a.put("charts",known);
            if(!p.isCreative())stack.shrink(1);
            if(world.dimension()==Level.OVERWORLD)select(p,a,chart.route());
            else Navigation.send(p);
            p.displayClientMessage(Component.translatable("map.solarion.chart_added",
                    Component.translatable("map.solarion."+chart.key())),true);
        }
        return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
    }
    static void copy(CompoundTag a,CompoundTag out){
        out.put("charts",a.getCompound("charts").copy());
        for(var chart:Chart.ALL)if(a.contains(chart.key()))out.putLong(chart.key(),a.getLong(chart.key()));
    }
    static boolean select(ServerPlayer p,CompoundTag a,Route route){
        for(var chart:Chart.ALL)if(route==chart.route()){
            if(a.getCompound("charts").getBoolean(chart.key()) && p.level().dimension()==Level.OVERWORLD){
                if(route==Route.CHART_LIBRARY){
                    var rules=WorldLibraryRules.DATA;
                    var gate=rules.entrancePos(rules.center(p.getBlockX(),p.getBlockZ()));
                    if(!p.level().getWorldBorder().isWithinBounds(gate)){
                        p.displayClientMessage(Component.translatable("map.solarion.chart_failed"),false);
                        return true;
                    }
                    a.putLong(chart.key(),gate.asLong());
                }
                Navigation.toggle(a,route);
                a.putLong("chartOrigin",p.blockPosition().asLong());
                a.putInt("chartCursor",0);
                Navigation.send(p);
            }
            return true;
        }
        return false;
    }
    static void tick(ServerPlayer p,CompoundTag a){
        for(var chart:Chart.ALL)if(chart.route().name().equals(a.getString("route"))){
            var w=p.serverLevel();
            if(a.contains(chart.key())){
                var dest=BlockPos.of(a.getLong(chart.key()));
                boolean underground=chart.route()==Route.CHART_ASTRAL || chart.route()==Route.CHART_LIBRARY;
                if(Math.hypot(p.getX()-dest.getX()-.5,p.getZ()-dest.getZ()-.5)<=AtlasRules.DATA.arrival()
                        && (!underground || Math.abs(p.getY()-dest.getY())<=AtlasRules.DATA.arrival()))a.remove("route");
                return;
            }
            var origin=BlockPos.of(a.getLong("chartOrigin"));
            int cursor=a.getInt("chartCursor");
            var cfg=TownQuarter.CFG;
            for(int i=0;i<cfg.samples();i++){
                var delta=MeadowSearch.offset(cursor++);
                int radius=Math.max(Math.abs(delta.getX()),Math.abs(delta.getZ()));
                if(radius>cfg.searchRadius() || chart.structure()!=null && radius>cfg.structureRings()){
                    a.remove("route");
                    p.displayClientMessage(Component.translatable("map.solarion.chart_failed"),false);
                    return;
                }
                BlockPos found=null;
                if(chart.route()==Route.CHART_SHRINE){
                    found=AbandonedShrine.location(w).map(ShrineSite::center).orElse(null);
                    if(found==null){
                        if(AbandonedShrine.searchFailed(w)){
                            a.remove("route");
                            p.displayClientMessage(Component.translatable("map.solarion.no_shrine"),false);
                        }
                        return;
                    }
                }else if(chart.route()==Route.CHART_FOREST){
                    var pos=origin.offset(delta.multiply(AtlasRules.DATA.meadowStep())).atY(w.getSeaLevel());
                    var source=w.getChunkSource();
                    if(source.getGenerator().getBiomeSource().getNoiseBiome(pos.getX()>>2,pos.getY()>>2,pos.getZ()>>2,
                            source.randomState().sampler()).is(HereticForest.BIOME))found=pos;
                }else if(chart.route()==Route.CHART_ASTRAL){
                    int size=AstralCavern.SETTINGS.layout().cellSize();
                    var room=AstralCavern.room(w,Math.floorDiv(origin.getX(),size)+delta.getX(),Math.floorDiv(origin.getZ(),size)+delta.getZ());
                    if(room!=null)found=new BlockPos(room.cx(),room.cy()-2,room.cz());
                }else{
                    var key=Meadow.id(chart.structure());
                    var structure=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(key);
                    var set=w.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(key);
                    if(structure==null || set==null || !(set.placement() instanceof RandomSpreadStructurePlacement placement))continue;
                    int spacing=placement.spacing();
                    var chunk=placement.getPotentialStructureChunk(w.getSeed(),(origin.getX()>>4)+delta.getX()*spacing,
                            (origin.getZ()>>4)+delta.getZ()*spacing);
                    if(!w.getWorldBorder().isWithinBounds(chunk.getMiddleBlockPosition(0)))continue;
                    var check=w.structureManager().checkStructurePresence(chunk,structure,false);
                    if(check==StructureCheckResult.START_NOT_PRESENT)continue;
                    var start=w.getChunk(chunk.x,chunk.z,ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                    if(start==null || !start.isValid())break;
                    found=start.getBoundingBox().getCenter();
                }
                if(found!=null && w.getWorldBorder().isWithinBounds(found)){
                    a.putLong(chart.key(),found.asLong());
                    return;
                }
            }
            a.putInt("chartCursor",cursor);
            return;
        }
    }
}
