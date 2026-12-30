package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class MagicBench extends Block implements EntityBlock {
    static final String ID="magic_workbench";
    static final BenchRules RULES=BenchRules.DATA;
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,Solarion.ID);
    private static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,Solarion.ID);
    static final RegistryObject<BlockEntityType<Station>> TYPE=TYPES.register(ID,
            ()->BlockEntityType.Builder.of(Station::new,Meadow.BENCH.get()).build(null));
    static final RegistryObject<MenuType<BenchMenu>> MENU=MENUS.register(ID,
            ()->new MenuType<>(BenchMenu::new,FeatureFlags.DEFAULT_FLAGS));

    static void register(IEventBus bus){ TYPES.register(bus); MENUS.register(bus); }
    MagicBench(){super(Properties.copy(Blocks.ENCHANTING_TABLE).strength(3f).noOcclusion()
            .pushReaction(PushReaction.BLOCK).lightLevel(s->6));}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Station(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        if(type!=TYPE.get()) return null;
        if(level.isClientSide) return (world,pos,s,be)->BenchHum.update((Station)be);
        return (world,pos,s,be)->{
            var station=(Station)be;
            station.advance();
            station.syncDisplay();
        };
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(p instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof Station bench)
            sp.openMenu(new SimpleMenuProvider((id,inv,player)->new BenchMenu(id,inv,bench),getName()));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved){
        if(!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof Station bench)
            Containers.dropContents(level,pos,bench.items);
        super.onRemove(state,level,pos,next,moved);
    }

    static String id(ItemStack stack){
        return stack.isEmpty()?null:ForgeRegistries.ITEMS.getKey(stack.getItem()).toString();
    }
    enum Status { INPUT, OPTION, UNKNOWN, FULL, ENERGY, RUNNING }
    static final class Station extends BlockEntity {
        final SimpleContainer items=new SimpleContainer(4);
        // Display stacks and processing timing are transient. Never save client effects.
        private final ItemStack[] display={ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY};
        private boolean displayDirty;
        private long started;
        private int cycle;
        long finishedAt=Long.MIN_VALUE;
        float fraction(float partial){
            if(cycle==0 || level==null) return -1;
            float elapsed=level.getGameTime()-started+partial;
            return elapsed>=cycle ? -1 : Math.max(0,elapsed/cycle);
        }
        int fuel,progress,duration;
        Status status=Status.INPUT;
        private String active="",batchInput="";
        Station(BlockPos pos,BlockState state){
            super(TYPE.get(),pos,state);
            items.addListener(c->{
                displayDirty=true;
                if(!batchInput.equals(id(items.getItem(1)))) batchInput="";
                setChanged();
            });
        }
        ItemStack displayed(int slot){return display[slot-1];}

        private void syncDisplay(){
            long now=level.getGameTime();
            boolean complete=status==Status.RUNNING && progress==0;
            int length=status==Status.RUNNING && !complete ? duration : 0;
            long start=length==0 ? 0 : now-progress;
            boolean changed=complete || cycle!=length || started!=start;
            if(!displayDirty && !changed) return;
            if(complete){
                finishedAt=now;
                sound("bench_finish",MagicConfig.BENCH_FINISH.get());
            }else if(length>0 && progress==1 && finishedAt!=now-1){
                sound("bench_start",MagicConfig.BENCH_START.get());
            }
            cycle=length;
            started=start;
            displayDirty=false;
            for(int i=1;i<=3;i++){
                var stack=items.getItem(i);
                if(ItemStack.isSameItemSameTags(stack,displayed(i))) continue;
                display[i-1]=stack.copyWithCount(1);
                changed=true;
            }
            if(changed) level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }

        private void sound(String id,double gain){
            float volume=(float)(gain*MagicConfig.EFFECT_VOLUME.get());
            if(volume>0) level.playSound(null,worldPosition.above(),Content.sound(id),
                    net.minecraft.sounds.SoundSource.BLOCKS,volume,1);
        }

        @Override public CompoundTag getUpdateTag(){
            var tag=new CompoundTag();
            tag.putInt("Cycle",cycle);
            tag.putLong("Started",started);
            tag.putLong("LastCraft",finishedAt);
            for(int i=1;i<=3;i++){
                var stack=items.getItem(i);
                if(!stack.isEmpty()) tag.put("Display"+i,stack.copyWithCount(1).save(new CompoundTag()));
            }
            return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){
            return ClientboundBlockEntityDataPacket.create(this);
        }
        private long lastCraft=Long.MIN_VALUE;
        @Override public void handleUpdateTag(CompoundTag tag){
            cycle=tag==null?0:tag.getInt("Cycle");
            started=tag==null?0:tag.getLong("Started");
            lastCraft=tag==null?Long.MIN_VALUE:tag.getLong("LastCraft");
            for(int i=1;i<=3;i++) display[i-1]=tag!=null && tag.contains("Display"+i)
                    ? ItemStack.of(tag.getCompound("Display"+i)) : ItemStack.EMPTY;
        }
        @Override public void onDataPacket(Connection connection,ClientboundBlockEntityDataPacket packet){
            long previous=lastCraft;
            handleUpdateTag(packet.getTag());
            if(level!=null && previous!=lastCraft && lastCraft!=Long.MIN_VALUE) finishedAt=level.getGameTime();
        }
        @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(){
            return new net.minecraft.world.phys.AABB(worldPosition).expandTowards(0,1,0);
        }

        @Override protected void saveAdditional(CompoundTag tag){
            super.saveAdditional(tag);
            for(int i=0;i<4;i++) tag.put("Slot"+i,items.getItem(i).save(new CompoundTag()));
            tag.putInt("Fuel",fuel);
            tag.putInt("Progress",progress);
            tag.putString("Active",active);
            tag.putString("Batch",batchInput);
        }
        @Override public void load(CompoundTag tag){
            super.load(tag);
            for(int i=0;i<4;i++) items.setItem(i,ItemStack.of(tag.getCompound("Slot"+i)));
            fuel=tag.getInt("Fuel");
            progress=tag.getInt("Progress");
            active=tag.getString("Active");
            batchInput=tag.getString("Batch");
        }
        void advance(){
            if(level==null || level.isClientSide || isRemoved()) return;
            var source=items.getItem(0);
            if(!source.isEmpty()){
                int amount=RULES.fuels().getOrDefault(id(source),0);
                if(amount>0 && fuel+amount<=RULES.capacity()){
                    fuel+=amount;
                    items.removeItem(0,1);
                }
            }
            String input=id(items.getItem(1)), option=id(items.getItem(2));
            if(input==null){ batchInput=""; reset(Status.INPUT); return; }
            var recipe=RULES.match(input,option);
            if(option==null && (batchInput.equals(input) || recipe==null &&
                    RULES.recipes().stream().anyMatch(r->r.input().equals(input)))){
                reset(Status.OPTION);
                return;
            }
            if(recipe==null){reset(Status.UNKNOWN);return;}
            var product=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(recipe.output()));
            if(product==null || product==Items.AIR){reset(Status.UNKNOWN);return;}
            if(!active.equals(recipe.key())){
                active=recipe.key();
                progress=0;
                setChanged();
            }
            duration=recipe.ticks();
            if(option!=null) batchInput=input;
            var out=items.getItem(3);
            int amount=recipe.outputCount();
            if(!out.isEmpty() && (!out.is(product) || out.hasTag() || out.getCount()+amount>out.getMaxStackSize())){
                status=Status.FULL;
                return;
            }
            if(fuel<recipe.energy()){status=Status.ENERGY;return;}
            status=Status.RUNNING;
            setChanged();
            if(++progress<duration) return;
            // Inventory and energy commit together, once per block tick, never per open menu.
            fuel-=recipe.energy();
            progress=0;
            var consumed=items.removeItem(1,1);
            if(option!=null) items.removeItem(2,1);
            if(out.isEmpty()){
                var result=new ItemStack(product,amount);
                if("nova".equals(recipe.type()) && consumed.hasTag()) result.setTag(consumed.getTag().copy());
                items.setItem(3,result);
            }else out.grow(amount);
        }
        private void reset(Status reason){
            status=reason;
            if(!active.isEmpty() || progress!=0){
                active="";
                duration=progress=0;
                setChanged();
            }
        }
    }
}
