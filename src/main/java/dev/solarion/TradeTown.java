package dev.solarion;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Locate and prepare a new site only once. Saved merchant anchors stay fixed. */
@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class TradeTown extends SavedData {
    private static final TicketType<ChunkPos> TICKET=TicketType.create("solarion_trade",Comparator.comparingLong(ChunkPos::toLong));
    private final CompoundTag locations;
    private final List<ChunkPos> chunks=new ArrayList<>();
    private BlockPos candidate;
    private int attempt;
    private long started;
    TradeTown(CompoundTag data){locations=data.copy();}
    static TradeTown get(ServerLevel w){
        return w.getServer().overworld().getDataStorage().computeIfAbsent(TradeTown::new,
                ()->new TradeTown(new CompoundTag()),"solarion_trade_town");
    }
    @Override public CompoundTag save(CompoundTag out){return out.merge(locations);}
    public BlockPos center(){return locations.contains("center")?BlockPos.of(locations.getLong("center")):null;}
    public BlockPos merchant(String id){
        var positions=locations.getCompound("merchants");
        return positions.contains(id)?BlockPos.of(positions.getLong(id)):null;
    }
    // Preserve old X/Z anchors, but build each shop on the same plaza level.
    void alignFloor(){
        var positions=locations.getCompound("merchants");
        for(String role:positions.getAllKeys()){
            var pos=BlockPos.of(positions.getLong(role));
            positions.putLong(role,new BlockPos(pos.getX(),center().getY(),pos.getZ()).asLong());
        }
        setDirty();
    }
    public static BlockPos position(ServerLevel w,String id){return get(w).merchant(id);}
    public static boolean open(ServerPlayer player,String id){
        return TradeMenu.open(player,id);
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel w) || w.dimension()!=Level.OVERWORLD)return;
        var town=get(w);
        if(town.center()==null)town.find(w);
    }
    private boolean overlapsShrine(ServerLevel w){
        return AbandonedShrine.location(w).filter(site->ShrineSite.conflictsWithTown(site.center(),candidate)).isPresent();
    }
    private void find(ServerLevel w){
        var rules=TradeCatalog.DATA;
        int extra=TownQuarter.CFG.fallbackDistance()-rules.maxDistance();
        int limit=extra>0?rules.attempts()*2:rules.attempts();
        if(candidate==null && attempt>=limit)return;
        if(candidate==null){
            var spawn=w.getSharedSpawnPos();
            var random=new Random(w.getSeed()^0x5e114L);
            double angle=random.nextDouble()*Math.PI*2+attempt*2.399963229728653;
            // Vary the radius as well as the angle; a fixed ring can miss all nearby level sites.
            int distances=rules.maxDistance()-rules.minDistance()+1;
            int distance=rules.minDistance()+Math.floorMod(random.nextInt(distances)+attempt,distances);
            if(attempt>=rules.attempts()){
                // Keep the usual spawn range first. Only widen the search if every nearby site failed.
                distance=rules.maxDistance()+extra*(attempt-rules.attempts()+1)/rules.attempts();
            }
            candidate=spawn.offset((int)Math.round(Math.cos(angle)*distance),0,(int)Math.round(Math.sin(angle)*distance));
            attempt++;
            int dx=Math.max(rules.width()/2,TownTerrain.extent()),dz=Math.max(rules.depth()/2,TownTerrain.extent());
            if(overlapsShrine(w) || !w.getWorldBorder().isWithinBounds(candidate.offset(dx,0,dz))
                    || !w.getWorldBorder().isWithinBounds(candidate.offset(-dx,0,-dz))){candidate=null;return;}
            started=w.getGameTime();
            ChunkPos.rangeClosed(new ChunkPos(candidate.offset(-dx,0,-dz)),new ChunkPos(candidate.offset(dx,0,dz)))
                    .forEach(pos->{chunks.add(pos);w.getChunkSource().addRegionTicket(TICKET,pos,0,pos);});
        }
        boolean timeout=w.getGameTime()-started>rules.waitTicks();
        if(!timeout && chunks.stream().anyMatch(pos->w.getChunkSource().getChunkNow(pos.x,pos.z)==null))return;
        try{
            if(timeout || overlapsShrine(w))return;
            var center=TownTerrain.prepare(w,candidate);
            if(center==null)return;
            var positions=new CompoundTag();
            for(var m:rules.merchants())
                positions.putLong(m.id(),center.offset(m.x(),0,m.z()).asLong());
            locations.putLong("center",center.asLong());
            locations.putInt("width",rules.width());
            locations.putInt("depth",rules.depth());
            locations.put("merchants",positions);
            setDirty();
            Solarion.LOGGER.info("Trade town at {} merchants {}",center,positions);
        }finally{
            for(var pos:chunks)w.getChunkSource().removeRegionTicket(TICKET,pos,0,pos);
            chunks.clear();
            candidate=null;
            if(center()==null && attempt>=limit)Solarion.LOGGER.warn("No safe trade town site near spawn");
        }
    }
}
