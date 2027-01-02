package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;
import java.util.UUID;

final class TravelCrystal extends Block implements EntityBlock {
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,Solarion.ID);
    static final RegistryObject<BlockEntityType<Gem>> TYPE=TYPES.register("travel_crystal",
            ()->BlockEntityType.Builder.of(Gem::new,Meadow.TRAVEL.get()).build(null));
    static void register(IEventBus bus) { TYPES.register(bus); }
    private static final VoxelShape BASE=box(1,0,1,15,3,15);
    private static final VoxelShape OUTLINE=Shapes.or(BASE,box(4,3,4,12,16,12));

    TravelCrystal() {
        super(Properties.copy(Blocks.AMETHYST_BLOCK).requiresCorrectToolForDrops().noOcclusion()
                .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(BlockStateProperties.LIT)?AtlasRules.DATA.crystalGoldLight():AtlasRules.DATA.crystalBlueLight()));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return OUTLINE;}
    @Override public VoxelShape getCollisionShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return BASE;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Gem(pos,state);}
    static final class Gem extends BlockEntity {
        // Only valid while this particular placement is loaded and awaiting a name.
        final UUID session=UUID.randomUUID();
        Gem(BlockPos pos,BlockState s){super(TYPE.get(),pos,s);}
    }

    // Keep the directory separate from loaded chunks so the map never loads distant terrain.
    static final class Directory extends SavedData {
        final CompoundTag entries;
        Directory(){this(new CompoundTag());}
        Directory(CompoundTag tag){entries=tag.getCompound("entries");}
        @Override public CompoundTag save(CompoundTag tag){tag.put("entries",entries.copy());return tag;}
        static Directory of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Directory::new,Directory::new,"solarion_travel_crystals");
        }
        CompoundTag get(long pos){return entries.getCompound(Long.toString(pos));}
        boolean name(long pos,String name) {
            name=name.strip();
            if(name.isEmpty() || name.length()>AtlasRules.DATA.pinNameLength()
                    || name.chars().anyMatch(c->Character.isISOControl(c) || c==167)
                    || entries.contains(Long.toString(pos))) return false;
            var entry=new CompoundTag();
            entry.putString("name",name);
            entry.putUUID("id",UUID.randomUUID());
            entry.putLong("pos",pos);
            entry.put("players",new CompoundTag());
            entries.put(Long.toString(pos),entry);
            setDirty();
            return true;
        }
        boolean register(long pos,UUID player) {
            var entry=get(pos);
            if(entry.isEmpty() || entry.getCompound("players").contains(player.toString())) return false;
            entry.getCompound("players").putBoolean(player.toString(),true);
            setDirty();
            return true;
        }
        void discover(ServerPlayer p){
            for(String key:entries.getAllKeys()){
                long packed=entries.getCompound(key).getLong("pos");
                var at=BlockPos.of(packed);
                if(at.closerToCenterThan(p.position(),Adventure.DATA.discovery()) && p.level().hasChunkAt(at)
                        && p.level().getBlockState(at).is(Meadow.TRAVEL.get()) && register(packed,p.getUUID()))
                    p.displayClientMessage(Component.translatable("map.solarion.registered"),true);
            }
        }
        void remove(long pos){entries.remove(Long.toString(pos));setDirty();}
        CompoundTag list(UUID player) {return list(player,false);}
        CompoundTag list(UUID player,boolean all) {
            var result=new CompoundTag();
            for(String key:entries.getAllKeys()) {
                var entry=entries.getCompound(key);
                if(!all && !entry.getCompound("players").getBoolean(player.toString())) continue;
                var row=new CompoundTag();
                row.putString("name",entry.getString("name"));
                row.putLong("pos",entry.getLong("pos"));
                row.putUUID("id",entry.getUUID("id"));
                result.put(key,row);
            }
            return result;
        }
    }

    @Override public InteractionResult use(BlockState s,Level level,BlockPos pos,Player user,InteractionHand hand,BlockHitResult hit) {
        if(user instanceof ServerPlayer p && !p.isSpectator() && level.getBlockEntity(pos) instanceof Gem gem) {
            if(!s.getValue(BlockStateProperties.LIT)) PlayerSync.prompt(p,new Prompt(pos,gem.session));
            else {
                boolean added=Directory.of(p.serverLevel()).register(pos.asLong(),p.getUUID());
                p.displayClientMessage(Component.translatable(added?"map.solarion.registered":"map.solarion.already"),true);
                Navigation.send(p);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    record Prompt(BlockPos pos,UUID session) {}
    record Name(BlockPos pos,UUID session,String name) {}
    record Visit(BlockPos pos,UUID id) {}

    static void name(ServerPlayer p,Name request) {
        if(p==null || !p.isAlive() || p.isSpectator()) return;
        var level=p.serverLevel();
        var pos=request.pos();
        if(!level.hasChunkAt(pos) || !p.canReach(pos,0) || !level.mayInteract(p,pos)
                || !(level.getBlockEntity(pos) instanceof Gem gem) || !gem.session.equals(request.session())
                || gem.getBlockState().getValue(BlockStateProperties.LIT)) return;
        var directory=Directory.of(level);
        if(!directory.name(pos.asLong(),request.name())) return;
        if(!level.setBlockAndUpdate(pos,gem.getBlockState().setValue(BlockStateProperties.LIT,true))) {
            directory.remove(pos.asLong());
            return;
        }
        p.displayClientMessage(Component.translatable("map.solarion.named"),true);
    }
    static void visit(ServerPlayer p,Visit request) {
        if(p==null || !p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping()) return;
        if(Navigation.visitForge(p,request))return;
        var entry=Directory.of(p.serverLevel()).get(request.pos().asLong());
        if(!entry.hasUUID("id") || !entry.getUUID("id").equals(request.id())
                || !DebugAccess.mapping(p) && !entry.getCompound("players").getBoolean(p.getStringUUID())) return;
        Navigation.warpTo(p,request.pos(),true);
    }
    @Override public void onRemove(BlockState old,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(!next.is(this) && level instanceof ServerLevel world) {
            Directory.of(world).remove(pos.asLong());
            for(var p:world.players()) Navigation.send(p);
        }
        super.onRemove(old,level,pos,next,moving);
    }
}
