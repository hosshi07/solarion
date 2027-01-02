package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class Wards {
    static final String KEY="solarionWard";
    private static final List<String> STRUCTURES=List.of("petal_vault","heretic_ruin","heretic_cemetery");

    static boolean protect(ServerLevel w,BlockPos at){
        if(w.dimension()!=Level.OVERWORLD)return false;
        var cfg=Adventure.DATA;
        if(LawTemple.get(w).contains(at))return true;
        var shrine=AbandonedShrine.location(w).orElse(null);
        if(shrine!=null && near(at,shrine.center(),cfg.shrineRadius(),cfg.shrineDepth(),cfg.shrineHeight()))return true;
        var town=TradeTown.get(w).center();
        if(town!=null && near(at,town,TownQuarter.CFG.radius(),
                TradeCatalog.DATA.relief(),cfg.shrineHeight()))return true;
        var v=VolcanoRules.DATA;
        var center=v.center(at.getX(),at.getZ());
        if(at.getY()>=v.foot()-1 && at.getY()<=v.summit()+VolcanoRules.WORKS.flueHeight()
                && Math.hypot(at.getX()-center.getX(),at.getZ()-center.getZ())<=v.radius())return true;
        var cave=CaveSite.get(w).entrance();
        if(cave!=null && near(at,cave,cfg.entranceRadius(),cave.getY()-Cavern.CFG.floor(),cfg.shrineHeight()))return true;
        if(at.getY()>=Cavern.CFG.floor()-4 && at.getY()<=Cavern.CFG.floor()+Cavern.CFG.height()+4
                && AstralCavern.isInsideMagicStoneCave(w,at.getX(),at.getZ()))return true;
        if(w.getBiome(at).is(AstralCavern.BIOME))return true;
        var registry=w.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for(String id:STRUCTURES){
            var structure=registry.get(Meadow.id(id));
            if(structure!=null && w.structureManager().getStructureAt(at,structure).isValid())return true;
        }
        return false;
    }
    private static boolean near(BlockPos at,BlockPos c,int r,int below,int above){
        return Math.abs(at.getX()-c.getX())<=r && Math.abs(at.getZ()-c.getZ())<=r
                && at.getY()>=c.getY()-below && at.getY()<=c.getY()+above;
    }

    static AABB zone(ServerPlayer p,Vec3 point){
        if(p.isSpectator() || p.level().dimension()!=Level.OVERWORLD)return null;
        var w=p.serverLevel();
        var site=LawTemple.get(w);
        var at=BlockPos.containing(point);
        int view=AtlasRules.DATA.bossRange();
        if(!p.isCreative() && site.center!=null && !site.open() && site.wallRadius()>0
                && near(at,site.center,site.wallRadius()+view,view,GreatSanctum.maxHeight()+view)){
            int r=site.wallRadius()+1;
            var c=site.center;
            return new AABB(c.offset(-r,0,-r),c.offset(r+1,GreatSanctum.maxHeight()+1,r+1));
        }
        var shrine=AbandonedShrine.location(w).orElse(null);
        if(shrine!=null && !AbandonedShrine.enterable(w) && near(at,shrine.hall(),view,view,view)){
            int r=ShrineRules.DATA.hallRadius();
            var h=shrine.hall();
            return new AABB(h.offset(-r,0,-r).atY(Math.min(h.getY(),shrine.chest().getY())-1),
                    h.offset(r+1,0,r+1).atY(Math.max(h.getY(),shrine.chest().getY())+ShrineRules.DATA.hallHeight()));
        }
        var v=VolcanoRules.DATA;
        var c=v.center(at.getX(),at.getZ());
        int r=v.shaft()+VolcanoRules.WORKS.depth()+1;
        if(!near(at,c,r+view,view,v.summit()-v.floor()+view))return null;
        int stage=ForgeProgress.stage(Solarion.persisted(p));
        if(stage>=2 || DebugAccess.mapping(p))return null;
        var base=v.guardian(c,stage);
        if(!w.hasChunkAt(base) || !VolcanoForge.pedestal(w,base))return null;
        return new AABB(c.offset(-r,-1,-r),c.offset(r+1,base.getY()-c.getY(),r+1));
    }

    static void sync(ServerPlayer p,CompoundTag out){
        var area=zone(p,p.position());
        if(area!=null){
            var data=new CompoundTag();
            data.putLong("min",BlockPos.containing(area.minX,area.minY,area.minZ).asLong());
            data.putLong("max",BlockPos.containing(area.maxX,area.maxY,area.maxZ).asLong());
            out.put(KEY,data);
        }
    }
    static AABB client(Player player){
        var data=player.getPersistentData().getCompound(KEY);
        return data.contains("min")?new AABB(BlockPos.of(data.getLong("min")),BlockPos.of(data.getLong("max"))):null;
    }
    public static List<VoxelShape> collisions(Player p,AABB body,Vec3 step,List<VoxelShape> shapes){
        if(p.isSpectator())return shapes;
        var wall=p instanceof ServerPlayer sp?zone(sp,p.position()):client(p);
        if(wall==null || !wall.intersects(body.expandTowards(step)) || wall.intersects(body))return shapes;
        var result=new ArrayList<>(shapes);
        result.add(Shapes.create(wall));
        return result;
    }
    static boolean locked(ServerPlayer p,Vec3 at){
        var box=zone(p,at);
        return box!=null && box.contains(at);
    }
    @SubscribeEvent public static void teleport(EntityTeleportEvent e){
        if(e.getEntity() instanceof ServerPlayer p && locked(p,new Vec3(e.getTargetX(),e.getTargetY(),e.getTargetZ())))e.setCanceled(true);
    }
    static boolean crosses(AABB box,Vec3 from,Vec3 to){
        return box!=null && (box.contains(from)!=box.contains(to) || !box.contains(from) && box.clip(from,to).isPresent());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void attack(LivingAttackEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w) || w.dimension()!=Level.OVERWORLD)return;
        Entity source=e.getSource().getEntity();
        if(source instanceof OwnableEntity pet && pet.getOwner()!=null)source=pet.getOwner();
        if(source==null)return;
        ServerPlayer p=source instanceof ServerPlayer attacker?attacker:e.getEntity() instanceof ServerPlayer victim?victim:null;
        if(p==null)return;
        var from=source.getEyePosition();
        var to=e.getEntity().getEyePosition();
        if(crosses(zone(p,p.position()),from,to) || locked(p,to) || locked(p,from))e.setCanceled(true);
    }
    // Custom biome spawners also add mobs directly, bypassing vanilla placement checks.
    @SubscribeEvent public static void joined(EntityJoinLevelEvent e){
        if(!e.loadedFromDisk() && e.getLevel() instanceof ServerLevel w && w.dimension()==Level.OVERWORLD
                && e.getEntity() instanceof Mob mob && !(mob instanceof LawTempleEntities.LawAngelMob)
                && !(mob instanceof OwnableEntity) && !mob.hasCustomName() && !mob.isPersistenceRequired()
                && LawTemple.get(w).contains(mob.blockPosition()))e.setCanceled(true);
    }
    @SubscribeEvent public static void spawn(MobSpawnEvent.PositionCheck e){
        if(e.getLevel() instanceof ServerLevel w && w.dimension()==Level.OVERWORLD
                && !(e.getEntity() instanceof LawTempleEntities.LawAngelMob)
                && LawTemple.get(w).contains(e.getEntity().blockPosition()))e.setResult(Event.Result.DENY);
    }
}
