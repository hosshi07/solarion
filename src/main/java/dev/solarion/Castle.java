package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;
import java.util.*;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class Castle {
    static final ResourceLocation ID=Meadow.id("elisabeth_castle");
    static final ResourceKey<Level> KEY=ResourceKey.create(Registries.DIMENSION,ID);
    private static final String RETURN="solarion_castle_return";
    private static final TicketType<UUID> TICKET=TicketType.create("solarion_rift",UUID::compareTo);
    private static final Map<UUID,Passage> open=new HashMap<>();
    record Settings(int durationTicks,int cooldownTicks,int preloadRadius,double distance,double width,double height,
                    int slashTicks,int splitTicks,int shards,float openVolume,float enterVolume,float returnPitch,
                    int closeTicks,float loopVolume,float closeVolume,int fadeTicks,int loadTimeoutTicks,int safeRadius,String template,int[] origin,int[] arrival,float moonElevation,float arrivalPitch,int cloudPeriodTicks,double returnChance) {
        Settings {
            if(returnChance<0 || returnChance>1 || cloudPeriodTicks<1 || moonElevation<0 || moonElevation>90 || Math.abs(arrivalPitch)>90
                    || closeTicks<1 || loopVolume<0 || closeVolume<0 || returnPitch<=0 || slashTicks<1 || splitTicks<1 || shards<0 || shards>256 || openVolume<0 || enterVolume<0
                    || durationTicks<1 || cooldownTicks<0 || preloadRadius<0 || preloadRadius>8 || distance<=width/2
                    || width<=0 || height<=0 || fadeTicks<1 || loadTimeoutTicks<=fadeTicks || safeRadius<0 || safeRadius>16
                    || arrival.length!=3 || origin.length!=3) throw new IllegalArgumentException("Invalid castle settings");
        }
        BlockPos entrance(){return new BlockPos(arrival[0],arrival[1],arrival[2]);}
    }
    static final Settings CFG=FormDefinitions.read("/solarion-castle.json",Settings.class);
    enum Phase { OPEN, ENTER, ARRIVE, CLOSE, EXPIRE }
    record Signal(Phase phase,Vec3 position,float yaw,boolean back) {}
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Solarion.ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Solarion.ID);
    static final RegistryObject<Item> INVITATION=ITEMS.register("elisabeth_invitation",Invitation::new);
    static final RegistryObject<Block> MIRROR=BLOCKS.register("return_mirror",Mirror::new);
    static void register(IEventBus bus) {ITEMS.register(bus); BLOCKS.register(bus);}

    static final RegistryObject<Item> RETURN_SEAL=ITEMS.register("queens_return",()->new Item(new Item.Properties().rarity(Rarity.EPIC)){
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
            lines.add(Component.translatable("tooltip.solarion.queens_return"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(player instanceof ServerPlayer sp){
                if(!CastleMobs.CastleContents.rebuild(sp.serverLevel())){
                    player.displayClientMessage(Component.translatable("message.solarion.queen_locked"),true);
                    return InteractionResultHolder.fail(stack);
                }
                if(!player.getAbilities().instabuild) stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    });

    static final class Invitation extends Item {
        Invitation(){super(new Properties().stacksTo(1).rarity(Rarity.RARE));}
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.solarion.invitation"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            var stack=player.getItemInHand(hand);
            if(player instanceof ServerPlayer p && !begin(p,false)) return InteractionResultHolder.fail(stack);
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }

    static final class Mirror extends Block {
        Mirror(){super(Properties.copy(Blocks.BEDROCK).lightLevel(s->12));}
        @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
            if(level.dimension()!=KEY) return InteractionResult.PASS;
            if(player instanceof ServerPlayer p) begin(p,true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    // A trip remembers the point of use, not the later position at which the player entered the rift.
    record Point(ServerLevel level,Vec3 pos,float yaw,float pitch) {
        CompoundTag save(){
            var tag=new CompoundTag();
            tag.putString("level",level.dimension().location().toString());
            tag.putDouble("x",pos.x);tag.putDouble("y",pos.y);tag.putDouble("z",pos.z);
            tag.putFloat("yaw",yaw);tag.putFloat("pitch",pitch);
            return tag;
        }
        static Point home(ServerPlayer p) {
            return read(p,Solarion.persisted(p).getCompound(RETURN),KEY);
        }
        static Point read(ServerPlayer p,CompoundTag tag,ResourceKey<Level> excluded) {
            var id=ResourceLocation.tryParse(tag.getString("level"));
            var level=id==null?null:p.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            if(level==null || level.dimension()==excluded || !tag.contains("x")) {
                level=p.server.overworld();
                return new Point(level,Vec3.atBottomCenterOf(level.getSharedSpawnPos()),0,0);
            }
            return new Point(level,new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z")),
                    tag.getFloat("yaw"),tag.getFloat("pitch"));
        }
        boolean clear(ServerPlayer p,Vec3 at) {
            var box=p.getDimensions(p.getPose()).makeBoundingBox(at);
            return level.isInWorldBounds(BlockPos.containing(at)) && level.getWorldBorder().isWithinBounds(box)
                    && level.noCollision(p,box) && !level.getBlockState(BlockPos.containing(at)).is(Blocks.LAVA)
                    && level.getServer().getPlayerList().getPlayers().stream().noneMatch(other->other!=p && other.level()==level
                        && !other.isSpectator() && other.getBoundingBox().intersects(box));
        }
        Vec3 landing(ServerPlayer p) {
            if(clear(p,pos) && (level.dimension()!=KEY || !level.isEmptyBlock(BlockPos.containing(pos).below()))) return pos;
            if(level.dimension()==KEY) {
                // Newly teleported players can still be absent from the chunk's spatial index.
                for(int side:new int[]{1,-1,2,-2}) {
                    var nearby=pos.add(side,0,0);
                    if(clear(p,nearby) && !level.isEmptyBlock(BlockPos.containing(nearby).below())) return nearby;
                }
            }
            var center=BlockPos.containing(pos);
            for(var b:BlockPos.withinManhattan(center,CFG.safeRadius,CFG.safeRadius,CFG.safeRadius)) {
                var at=Vec3.atBottomCenterOf(b);
                if(level.getBlockState(b.below()).isFaceSturdy(level,b.below(),net.minecraft.core.Direction.UP) && clear(p,at)) return at;
            }
            return null;
        }
    }

    static final class Built extends SavedData {
        boolean ready;
        Built(){}
        Built(CompoundTag tag){ready=tag.getBoolean("built");}
        @Override public CompoundTag save(CompoundTag tag){tag.putBoolean("built",ready);return tag;}
        static boolean ensure(ServerLevel level) {
            var data=level.getDataStorage().computeIfAbsent(Built::new,Built::new,"solarion_castle");
            if(data.ready) return true;
            if(!place(level)) return false;
            data.ready=true;
            data.setDirty();
            return true;
        }
        static boolean place(ServerLevel level) {
            var template=level.getStructureManager().get(ResourceLocation.tryParse(CFG.template)).orElse(null);
            var start=new BlockPos(CFG.origin[0],CFG.origin[1],CFG.origin[2]);
            if(template==null || !template.placeInWorld(level,start,start,new StructurePlaceSettings().setIgnoreEntities(true),
                    level.random,Block.UPDATE_CLIENTS)) return false;

            return true;
        }
    }

    private static final class Passage {
        final Point from,to;
        final Vec3 center;
        final ChunkPos chunk;
        final boolean back;
        int age,enter=-1;
        Passage(Point from,Point to,Vec3 center) {
            this.from=from;this.to=to;this.center=center;
            back=from.level.dimension()==KEY;
            chunk=new ChunkPos(BlockPos.containing(to.pos));
        }
        void signal(ServerPlayer p,Phase phase) { PlayerSync.rift(p,new Signal(phase,center,from.yaw,back)); }
        void enter(ServerPlayer p){enter=age;signal(p,Phase.ENTER);}
        boolean inside(ServerPlayer p) {
            var d=p.position().subtract(center).yRot(from.yaw*net.minecraft.util.Mth.DEG_TO_RAD);
            return Math.abs(d.z)<p.getBbWidth() && Math.abs(d.x)<CFG.width/2 && d.y<CFG.height && d.y+p.getBbHeight()>0;
        }
        boolean loaded(){
            int r=CFG.preloadRadius;
            for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++)
                if(to.level.getChunkSource().getChunkNow(chunk.x+x,chunk.z+z)==null) return false;
            return true;
        }
    }

    static boolean begin(ServerPlayer p,boolean mirror) {
        if(p.level().dimension()==PocketSpace.KEY) return false;
        if(!p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping() || (!mirror && p.getCooldowns().isOnCooldown(INVITATION.get()))) return false;
        var current=open.get(p.getUUID());
        if(current!=null && current.enter>=0) return false;
        var from=new Point(p.serverLevel(),p.position(),p.getYRot(),p.getXRot());
        var level=p.server.getLevel(KEY);
        if(level==null) {fail(p);return false;}
        var to=from.level==level?Point.home(p):new Point(level,Vec3.atBottomCenterOf(CFG.entrance()).add(0,1/16d,0),0,CFG.arrivalPitch);
        if(from.level!=level) {
            var used=new HashSet<BlockPos>();
            for(var trip:open.values()) if(!trip.back) used.add(BlockPos.containing(trip.to.pos));
            for(int dx:new int[]{1,-1,2,-2}) {
                if(!used.contains(BlockPos.containing(to.pos))) break;
                to=new Point(level,Vec3.atBottomCenterOf(CFG.entrance().offset(dx,0,0)).add(0,1/16d,0),to.yaw,to.pitch);
            }
        }
        var pos=from.pos.add(Vec3.directionFromRotation(0,from.yaw).scale(CFG.distance));
        if(!mirror && (!from.level.noCollision(p,p.getDimensions(p.getPose()).makeBoundingBox(pos))
                || from.level.clip(new ClipContext(p.getEyePosition(),pos.add(0,1,0),ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)) {
            p.displayClientMessage(Component.translatable("message.solarion.rift_blocked"),true);
            return false;
        }
        close(p);
        var trip=new Passage(from,to,pos);
        open.put(p.getUUID(),trip);
        to.level.getChunkSource().addRegionTicket(TICKET,trip.chunk,CFG.preloadRadius,p.getUUID());
        if(mirror) trip.enter(p);
        else {
            var anna=Magic.guide(p);
            if(anna!=null && anna.lookingAt(p)) anna.placeNear(p);
            p.getCooldowns().addCooldown(INVITATION.get(),CFG.cooldownTicks);
            trip.signal(p,Phase.OPEN);
        }
        return true;
    }
    private static Passage remove(ServerPlayer p) {
        var trip=open.remove(p.getUUID());
        if(trip!=null) trip.to.level.getChunkSource().removeRegionTicket(TICKET,trip.chunk,CFG.preloadRadius,p.getUUID());
        return trip;
    }
    private static void close(ServerPlayer p) {
        var trip=remove(p);
        if(trip!=null) trip.signal(p,Phase.CLOSE);
    }
    private static void fail(ServerPlayer p) {
        close(p);
        p.displayClientMessage(Component.translatable("message.solarion.rift_failed"),true);
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        // Finish all movement packets before transferring players or checking occupied landing spots.
        if(event.phase!=TickEvent.Phase.END || open.isEmpty()) return;
        for(var p:event.getServer().getPlayerList().getPlayers()) advance(p);
    }
    private static void advance(ServerPlayer p) {
        var trip=open.get(p.getUUID());
        if(trip==null) return;
        if(!p.isAlive() || p.isSpectator() || p.isPassenger() || p.level()!=trip.from.level) {close(p);return;}
        trip.age++;
        if(trip.enter<0) {
            if(trip.age>=CFG.durationTicks) {remove(p);trip.signal(p,Phase.EXPIRE);return;}
            if(trip.inside(p)) trip.enter(p);
            return;
        }
        int elapsed=trip.age-trip.enter;
        if(elapsed>CFG.loadTimeoutTicks){fail(p);return;}
        if(elapsed<CFG.fadeTicks || !trip.loaded()) return;
        if(!trip.back && !Built.ensure(trip.to.level)) {fail(p);return;}
        var at=trip.to.landing(p);
        if(at==null) {fail(p);return;}
        remove(p);
        p.closeContainer();
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        if(!trip.back) Solarion.persisted(p).put(RETURN,trip.from.save());
        p.teleportTo(trip.to.level,at.x,at.y,at.z,trip.to.yaw,trip.to.pitch);
        p.connection.resetPosition();
        if(p.level()!=trip.to.level) {
            if(!trip.back) Solarion.persisted(p).remove(RETURN);
            trip.signal(p,Phase.CLOSE);
            return;
        }
        if(trip.back) Solarion.persisted(p).remove(RETURN);
        trip.signal(p,Phase.ARRIVE);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {if(e.getEntity() instanceof ServerPlayer p) remove(p);}
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            close(p);
            if(e.getFrom()==KEY && e.getTo()!=PocketSpace.KEY) Solarion.persisted(p).remove(RETURN);
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            close(p);
            if(p.level().dimension()!=KEY) Solarion.persisted(p).remove(RETURN);
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e){open.clear();}
}
