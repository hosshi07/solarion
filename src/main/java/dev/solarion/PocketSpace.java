package dev.solarion;

import java.util.List;
import java.util.HashMap;
import java.util.Map;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class PocketSpace {
    static final ResourceKey<Level> KEY=ResourceKey.create(Registries.DIMENSION,Meadow.id("pocket_space"));
    private static final String RETURN="solarion_pocket_return";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Solarion.ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Solarion.ID);
    static final RegistryObject<Item> SPELL=ITEMS.register("pocket_key",Spell::new);
    static final RegistryObject<Block> WALL=BLOCKS.register("pocket_wall",()->new Boundary(8));
    static final RegistryObject<Block> SEAL=BLOCKS.register("pocket_seal",()->new Boundary(15));

    private static final DeferredRegister<RecipeSerializer<?>> RECIPES=
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS,Solarion.ID);
    private static final RegistryObject<ShapedRecipe.Serializer> KEY_RECIPE=
            RECIPES.register("pocket_key",()->new ShapedRecipe.Serializer(){
                @Override public ShapedRecipe fromJson(net.minecraft.resources.ResourceLocation id,com.google.gson.JsonObject json){
                    return new KeyRecipe(super.fromJson(id,json));
                }
                @Override public ShapedRecipe fromNetwork(net.minecraft.resources.ResourceLocation id,net.minecraft.network.FriendlyByteBuf buf){
                    return new KeyRecipe(super.fromNetwork(id,buf));
                }
            });

    static void register(IEventBus bus){ ITEMS.register(bus); BLOCKS.register(bus); RECIPES.register(bus); }

    // Vanilla shaped recipes also match a mirror image. Keep the two prisms on their own sides.
    private static final class KeyRecipe extends ShapedRecipe {
        KeyRecipe(ShapedRecipe recipe){
            super(recipe.getId(),recipe.getGroup(),recipe.category(),recipe.getWidth(),recipe.getHeight(),
                    recipe.getIngredients(),recipe.getResultItem(net.minecraft.core.RegistryAccess.EMPTY),recipe.showNotification());
        }
        @Override public RecipeSerializer<?> getSerializer(){return KEY_RECIPE.get();}
        @Override public boolean matches(CraftingContainer grid,Level level){
            if(grid.getWidth()!=getWidth() || grid.getHeight()!=getHeight()) return false;
            for(int i=0;i<getIngredients().size();i++)
                if(!getIngredients().get(i).test(grid.getItem(i))) return false;
            return true;
        }
    }

    static final class Spell extends Item {
        Spell(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC));}
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
            lines.add(Component.translatable("tooltip.solarion.pocket_key"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(player instanceof ServerPlayer p && !travel(p)) return InteractionResultHolder.fail(stack);
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }

    private static final class Boundary extends Block {
        Boundary(int light){super(Properties.copy(Blocks.BEDROCK).noLootTable().pushReaction(PushReaction.BLOCK)
                .lightLevel(s->light));}
        @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,
                                                InteractionHand hand,BlockHitResult hit){
            if(level.dimension()!=KEY || !player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
            if(player instanceof ServerPlayer p) travel(p);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    // Never move the original floor anchor. Older saves contain only Owners.
    static final class Rooms extends SavedData {
        private final CompoundTag owners;
        private final CompoundTag sizes;
        Rooms(){this(new CompoundTag());}
        Rooms(CompoundTag tag){owners=tag.getCompound("Owners");sizes=tag.getCompound("Sides");}
        int side(UUID id){return Math.max(BASE,sizes.getInt(id.toString()));}
        void remember(UUID id,int side){
            if(side>side(id)){sizes.putInt(id.toString(),side);setDirty();}
        }
        @Override public CompoundTag save(CompoundTag tag){
            tag.put("Owners",owners.copy());
            tag.put("Sides",sizes.copy());
            return tag;
        }
        static Rooms of(ServerLevel world){
            return world.getDataStorage().computeIfAbsent(Rooms::new,Rooms::new,"solarion_pocket_rooms");
        }
        BlockPos center(UUID owner){
            String key=owner.toString();
            if(!owners.contains(key)){
                int n=owners.size();
                // Place successive rooms on square shells, well beyond ordinary tracking distance.
                int edge=(int)Math.sqrt(n), offset=n-edge*edge;
                int x=offset<edge?offset:edge, z=offset<edge?edge:2*edge-offset;
                owners.putLong(key,new BlockPos(8+x*1024,64,8+z*1024).asLong());
                setDirty();
            }
            return BlockPos.of(owners.getLong(key));
        }
    }

    static final int BASE=3;
    record Room(BlockPos anchor,int side){
        static int requested(int affinity,int step,int height){
            return BASE+Math.min(Math.max(0,affinity)/step,height-BASE);
        }
        static BlockPos nearestAnchor(BlockPos pos){
            return new BlockPos(8+Math.floorDiv(pos.getX()-8+512,1024)*1024,64,
                    8+Math.floorDiv(pos.getZ()-8+512,1024)*1024);
        }
        int low(){return -(side-1)/2;}
        int high(){return side/2;}
        BlockPos seal(){return anchor.offset(0,1,low()-1);}
        boolean contains(BlockPos pos){
            int x=pos.getX()-anchor.getX(), z=pos.getZ()-anchor.getZ(), y=pos.getY()-anchor.getY();
            return x>=low() && x<=high() && z>=low() && z<=high() && y>=0 && y<side;
        }
        // Visit each boundary block once, even for large or multi-rank expansions.
        void boundary(java.util.function.Consumer<BlockPos> visit){
            int lo=low()-1,hi=high()+1;
            for(int i=lo;i<=hi;i++){
                for(int j=lo;j<=hi;j++){
                    visit.accept(anchor.offset(i,-1,j));
                    visit.accept(anchor.offset(i,side,j));
                }
                for(int y=0;y<side;y++){
                    visit.accept(anchor.offset(i,y,lo));
                    visit.accept(anchor.offset(i,y,hi));
                    if(i!=lo && i!=hi){
                        visit.accept(anchor.offset(lo,y,i));
                        visit.accept(anchor.offset(hi,y,i));
                    }
                }
            }
        }
    }

    private static Room prepare(ServerPlayer p,ServerLevel world,boolean repair){
        var rooms=Rooms.of(world);
        var id=p.getUUID();
        var anchor=rooms.center(id);
        int saved=rooms.side(id);
        int target=Room.requested(AffinityScaling.points(Solarion.get(p), PlayerData.Affinity.SPACE),MagicConfig.POCKET_STEP.get(),
                world.getMaxBuildHeight()-anchor.getY()-1);
        var room=new Room(anchor,Math.max(saved,target));
        if(!repair && saved==room.side()) return room;
        var seal=room.seal();
        // Enclose first, then open only obsolete shell blocks. Never copy or clear the interior.
        room.boundary(pos->{
            var block=pos.equals(seal)?SEAL.get():WALL.get();
            var state=world.getBlockState(pos);
            if(state.isAir() || (state.is(SEAL.get()) && block==WALL.get()))
                world.setBlock(pos,block.defaultBlockState(),Block.UPDATE_CLIENTS);
        });
        if(saved<room.side()){
            new Room(anchor,saved).boundary(pos->{
                if(!room.contains(pos)) return;
                var state=world.getBlockState(pos);
                if(state.is(WALL.get()) || state.is(SEAL.get()))
                    world.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            });
            rooms.remember(id,room.side());
        }
        return room;
    }

    private static Vec3 space(ServerPlayer p,ServerLevel world,Room room){
        for(var pos:BlockPos.withinManhattan(room.anchor(),room.high(),room.side()-2,room.high())){
            if(!room.contains(pos)) continue;
            if(!world.getBlockState(pos.below()).isFaceSturdy(world,pos.below(),Direction.UP)) continue;
            var feet=Vec3.atBottomCenterOf(pos);
            var box=p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(feet);
            if(world.noCollision(p,box) && !world.containsAnyLiquid(box) &&
                    !world.getBlockState(pos).is(Blocks.FIRE) && !world.getBlockState(pos).is(Blocks.SOUL_FIRE)) return feet;
        }
        return null;
    }

    private static boolean fail(ServerPlayer p,String reason){
        p.displayClientMessage(Component.translatable("message.solarion.pocket_"+reason),true);
        return false;
    }

    static final String FOLD="pocket_fold", UNFOLD="pocket_unfold";
    private record Cast(Castle.Point origin,int deadline) {}
    private static final Map<UUID,Cast> casts=new HashMap<>();

    private static boolean ready(ServerPlayer p){
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isSleeping() && !p.isChangingDimension();
    }

    private static void effect(ServerPlayer p,String phase,double gain){
        var level=p.serverLevel();
        long time=level.getGameTime();
        PlayerSync.startCircle(p,new SigilStart(phase,time,p.getId(),p.position(),0,0,
                time^p.getUUID().getLeastSignificantBits()));
        float volume=(float)(gain*MagicConfig.EFFECT_VOLUME.get());
        if(volume>0) level.playSound(null,p.blockPosition(),Content.sound(phase),
                net.minecraft.sounds.SoundSource.PLAYERS,volume,level.dimension()==KEY?.95f:1.04f);
    }

    static boolean travel(ServerPlayer p){
        if(!ready(p) || casts.containsKey(p.getUUID())) return false;
        var origin=new Castle.Point(p.serverLevel(),p.position(),p.getYRot(),p.getXRot());
        casts.put(p.getUUID(),new Cast(origin,p.server.getTickCount()+MagicConfig.POCKET_TICKS.get()));
        effect(p,FOLD,MagicConfig.POCKET_FOLD.get());
        return true;
    }

    @SubscribeEvent public static void finishCasts(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || casts.isEmpty()) return;
        var server=e.getServer();
        for(var id:List.copyOf(casts.keySet())){
            var p=server.getPlayerList().getPlayer(id);
            var cast=casts.get(id);
            if(cast==null) continue;
            if(p==null || !ready(p) || p.level()!=cast.origin.level()){
                casts.remove(id);
            }else if(server.getTickCount()>=cast.deadline){
                casts.remove(id);
                transfer(p,cast.origin);
            }
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p) growInside(p);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p) casts.remove(p.getUUID());
    }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p) casts.remove(p.getUUID());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){casts.clear();}

    private static boolean transfer(ServerPlayer p,Castle.Point origin){
        boolean leaving=p.level().dimension()==KEY;
        var data=Solarion.persisted(p);
        Castle.Point target;
        if(leaving){
            target=Castle.Point.read(p,data.getCompound(RETURN),KEY);
        }else{
            var world=p.server.getLevel(KEY);
            if(world==null) return fail(p,"missing");
            var center=Rooms.of(world).center(p.getUUID());
            if(!world.getWorldBorder().isWithinBounds(center)) return fail(p,"missing");
            var at=space(p,world,prepare(p,world,true));
            if(at==null) return fail(p,"full");
            target=new Castle.Point(world,at,180,0);
        }
        var at=leaving?target.landing(p):target.pos();
        if(at==null) return fail(p,"blocked");
        if(!leaving) data.put(RETURN,origin.save());
        p.closeContainer();
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        p.teleportTo(target.level(),at.x,at.y,at.z,target.yaw(),target.pitch());
        p.connection.resetPosition();
        if(p.level()!=target.level()){
            if(!leaving) data.remove(RETURN);
            return fail(p,"blocked");
        }
        effect(p,UNFOLD,MagicConfig.POCKET_UNFOLD.get());
        if(leaving) data.remove(RETURN);
        else p.displayClientMessage(Component.translatable("message.solarion.pocket_exit"),true);
        return true;
    }

    @SubscribeEvent public static void protect(BlockEvent.BreakEvent event){
        if(event.getPlayer().level().dimension()==KEY && (event.getState().is(WALL.get()) || event.getState().is(SEAL.get())))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(event.getLevel().dimension()!=KEY) return;
        var p=event.getEntity();
        // Empty-hand sneak exit remains available even if every wall is covered.
        if(p.isShiftKeyDown() && event.getHand()==InteractionHand.MAIN_HAND && event.getItemStack().isEmpty()){
            if(p instanceof ServerPlayer server) travel(server);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            event.setCanceled(true);
        }
    }

    static void growInside(ServerPlayer p){
        if(p.level().dimension()==KEY) prepare(p,p.serverLevel(),false);
    }

    @SubscribeEvent public static void contain(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.level().dimension()!=KEY
                || !p.isAlive() || p.isChangingDimension()) return;
        var rooms=Rooms.of(p.serverLevel());
        var room=new Room(rooms.center(p.getUUID()),rooms.side(p.getUUID()));
        if(room.contains(p.blockPosition())) return;
        var at=space(p,p.serverLevel(),prepare(p,p.serverLevel(),true));
        if(at==null){travel(p);return;}
        p.stopRiding();
        p.fallDistance=0;
        p.teleportTo(at.x,at.y,at.z);
    }
}

