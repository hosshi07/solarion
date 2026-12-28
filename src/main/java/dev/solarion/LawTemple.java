package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.*;
import static dev.solarion.TempleRules.DATA;

final class LawTemple extends SavedData {
    private static final Map<String,RegistryObject<Block>> materials=new HashMap<>();
    private static final TicketType<ChunkPos> REGION=TicketType.create("solarion_temple",Comparator.comparingLong(ChunkPos::toLong));
    static void register(DeferredRegister<Block> blocks,DeferredRegister<Item> items){
        items.register("ascension_beacon",AscensionBeacon::new);
        for(String key:List.of("chalk_stone","chalk_ashlar","chalk_pillar","temple_floor","gold_trim",
                "carved_relief","tablet","sanctum_lantern","gate",
                "ivory","slate","azure","inlay","lumen","glass","skyglass")){
            materials.put(key,blocks.register("law_"+key,()->{
                var props=Block.Properties.copy(Blocks.BEDROCK).noLootTable();
                return switch(key){
                    case "glass","skyglass" -> new GlassBlock(props.noOcclusion());
                    case "lumen" -> new Block(props.lightLevel(s->15));
                    case "tablet" -> new Tablet(props.noOcclusion().lightLevel(s->9));
                    case "sanctum_lantern" -> new Block(props.noOcclusion().lightLevel(s->15));
                    case "gate","carved_relief" -> new Block(props.lightLevel(s->8));
                    default -> new Block(props);
                };
            }));
        }
    }
    static Block block(String key){return materials.get(key).get();}
    static LawTemple get(ServerLevel w){
        return w.getServer().overworld().getDataStorage().computeIfAbsent(LawTemple::new,
                ()->new LawTemple(new CompoundTag()),"solarion_law_temple");
    }
    BlockPos center,ground,entry,crystal;
    private List<BlockPos> seals=List.of(),gate=List.of();
    private int mask,attempt;
    long lastAmbient;
    final CompoundTag trials;
    List<BlockPos> seals(){return seals;}
    boolean cleared(int id){return (mask & 1<<id)!=0;}
    int wallRadius(){return gate.isEmpty()?0:gate.get(0).getZ()-center.getZ();}
    private BlockPos candidate;
    private long started;
    private final List<ChunkPos> tickets=new ArrayList<>();

    LawTemple(CompoundTag tag){
        trials=tag.getCompound("trials");
        attempt=tag.getInt("attempt");
        if(!tag.contains("center"))return;
        center=BlockPos.of(tag.getLong("center"));
        ground=BlockPos.of(tag.getLong("ground"));
        entry=BlockPos.of(tag.getLong("entry"));
        crystal=BlockPos.of(tag.getLong("crystal"));
        seals=Arrays.stream(tag.getLongArray("seals")).mapToObj(BlockPos::of).toList();
        gate=Arrays.stream(tag.getLongArray("gate")).mapToObj(BlockPos::of).toList();
        mask=tag.getInt("mask")&7;
    }
    @Override public CompoundTag save(CompoundTag t){
        t.put("trials",trials.copy());
        t.putInt("attempt",attempt);
        if(center!=null){
            t.putLong("center",center.asLong());
            t.putLong("ground",ground.asLong());
            t.putLong("entry",entry.asLong());
            t.putLong("crystal",crystal.asLong());
            t.putLongArray("seals",seals.stream().mapToLong(BlockPos::asLong).toArray());
            t.putLongArray("gate",gate.stream().mapToLong(BlockPos::asLong).toArray());
            t.putInt("mask",mask);
        }
        return t;
    }
    boolean contains(BlockPos pos){
        return center!=null && Math.abs(pos.getX()-center.getX())<=DATA.extent()
                && Math.abs(pos.getZ()-center.getZ())<=DATA.extent()
                && pos.getY()>=center.getY()-DATA.depth() && pos.getY()<=center.getY()+GreatSanctum.maxHeight();
    }
    boolean open(){return mask==7;}
    int count(){return Integer.bitCount(mask);}
    boolean failed(){return center==null && attempt>=DATA.attempts();}
    void retry(){if(failed()){attempt=0;setDirty();}}

    // Load the footprint asynchronously. No edits until the entire air volume is verified.
    void tick(ServerLevel w){
        if(center!=null){
            TempleTrials.tick(w,this);
            return;
        }
        if(failed())return;
        var chunks=w.getChunkSource();
        int r=DATA.extent();
        if(candidate==null){
            if(w.players().isEmpty())return;
            candidate=DATA.candidate(w.getSharedSpawnPos(),attempt);
            if(w.getWorldBorder().getDistanceToBorder(candidate.getX(),candidate.getZ())<=r+1
                    || candidate.getY()+GreatSanctum.maxHeight()>=w.getMaxBuildHeight()
                    || candidate.getY()-DATA.depth()<=w.getMinBuildHeight()){
                finish(w);return;
            }
            started=w.getGameTime();
            ChunkPos.rangeClosed(new ChunkPos(candidate.offset(-r,0,-r)),new ChunkPos(candidate.offset(r,0,r)))
                    .forEach(pos->{tickets.add(pos);chunks.addRegionTicket(REGION,pos,0,pos);});
            return;
        }
        if(w.getGameTime()-started>DATA.chunkWait()){finish(w);return;}
        for(var pos:tickets)if(chunks.getChunkNow(pos.x,pos.z)==null)return;
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            int y=w.getHeight(Heightmap.Types.WORLD_SURFACE,candidate.getX()+x,candidate.getZ()+z);
            if(y>candidate.getY()-DATA.depth()-2){finish(w);return;}
        }
        var target=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,candidate);
        if(target.getY()<=w.getMinBuildHeight() || !w.getFluidState(target.below()).isEmpty()){
            finish(w);return;
        }
        var layout=new TempleLayout(candidate);
        if(layout.blocks.keySet().stream().anyMatch(pos->w.isOutsideBuildHeight(pos) || !w.isEmptyBlock(pos) || w.getBlockEntity(pos)!=null)){
            finish(w);return;
        }
        layout.blocks.forEach((pos,block)->w.setBlock(pos,block.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
        center=candidate;
        entry=layout.entry.above();
        crystal=layout.crystal;
        ground=target;
        seals=layout.seals;
        gate=layout.gate;
        finish(w);
    }
    private void finish(ServerLevel w){
        for(var pos:tickets)w.getChunkSource().removeRegionTicket(REGION,pos,0,pos);
        tickets.clear();
        candidate=null;
        if(center==null)attempt++;
        setDirty();
    }
    static void message(ServerPlayer p,String key,Object... args){
        p.displayClientMessage(Component.translatable("map.solarion."+key,args),true);
    }
    void release(ServerPlayer p,BlockPos pos){
        var w=p.serverLevel();
        int id=seals.indexOf(pos);
        if(id<0 || w.dimension()!=Level.OVERWORLD || !p.isAlive() || p.isSpectator()
                || !pos.closerToCenterThan(p.position(),6)
                || !w.getBlockState(pos).is(block("tablet")))return;
        if(!cleared(id)){
            TempleTrials.hint(p,this,id);
            return;
        }
        message(p,open()?"temple_open":"temple_seals",count());
    }
    void complete(ServerLevel w,int id){
        var pos=seals.get(id);
        if(!cleared(id)){
            mask|=1<<id;
            setDirty();
            w.sendParticles(ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,32,.4,.8,.4,.06);
            if(open())for(var door:gate)if(w.getBlockState(door).is(block("gate")))w.removeBlock(door,false);
            for(var player:w.players()){
                Navigation.send(player);
                if(player.distanceToSqr(pos.getX(),pos.getY(),pos.getZ())<Math.pow(LawTempleContent.CFG.spawner().activeRange(),2))
                    message(player,open()?"temple_open":"temple_seals",count());
            }
        }
    }
    private static final class Tablet extends Block {
        Tablet(Properties props){super(props);}
        @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            if(player instanceof ServerPlayer p)get(p.serverLevel()).release(p,pos);
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
    }
}
