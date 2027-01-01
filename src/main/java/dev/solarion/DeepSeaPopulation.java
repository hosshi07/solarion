package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import dev.solarion.DeepSeaEntities.DeepSeaAquaticMob;
import static dev.solarion.DeepSeaEntities.*;
import static dev.solarion.DeepSeaMobRules.DATA;

final class DeepSeaPopulation {
    private record Species(String key,EntityType<? extends DeepSeaAquaticMob> type,int depth,int min,int max) {}

    static void tick(ServerLevel w,DeepSeaRules.Area area) {
        var cfg=DATA.population();
        if(w.getGameTime()%cfg.interval()!=0 || w.getDifficulty()==Difficulty.PEACEFUL
                || !w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || w.players().stream().noneMatch(p->!p.isSpectator() && p.isAlive() && area.city(p.blockPosition()))) return;
        var center=area.center();
        int r=area.radius(),h=area.halfHeight();
        var mobs=w.getEntitiesOfClass(DeepSeaAquaticMob.class,new AABB(center).inflate(r,h,r));
        if(mobs.size()>=cfg.limit()) return;
        var squid=DATA.squid();
        var shark=DATA.shark();
        var angler=DATA.angler();
        var jelly=DATA.jellyfish();
        var iso=DATA.isopod();
        var species=new Species[]{
            new Species("squid",DEEP_SEA_SQUID.get(),squid.minWaterDepth(),squid.groupMin(),squid.groupMax()),
            new Species("shark",DEEP_SEA_SHARK.get(),shark.minWaterDepth(),shark.groupMin(),shark.groupMax()),
            new Species("angler",DEEP_SEA_ANGLER.get(),angler.minWaterDepth(),angler.groupMin(),angler.groupMax()),
            new Species("jellyfish",DEEP_SEA_JELLYFISH.get(),jelly.minWaterDepth(),jelly.groupMin(),jelly.groupMax()),
            new Species("isopod",DEEP_SEA_ISOPOD.get(),iso.minWaterDepth(),iso.groupMin(),iso.groupMax())
        };
        int total=mobs.size();
        for(var s:species) {
            if(s.depth()<1 || s.depth()>2*h+1) continue;
            int count=(int)mobs.stream().filter(m->m.getType()==s.type()).count();
            int remaining=Math.min(cfg.caps().getOrDefault(s.key(),0)-count,
                    w.random.nextIntBetweenInclusive(s.min(),s.max()));
            for(int i=0;i<cfg.attempts() && remaining>0 && total<cfg.limit();i++) {
                int x=w.random.nextIntBetweenInclusive(-r,r),z=w.random.nextIntBetweenInclusive(-r,r);
                int y=s.type()==DEEP_SEA_ISOPOD.get()?-h:w.random.nextIntBetweenInclusive(-h,h-s.depth()+1);
                var pos=center.offset(x,y,z);
                if(!w.hasChunksAt(pos.offset(-2,0,-2),pos.offset(2,0,2))) continue;
                if(s.type()==DEEP_SEA_ISOPOD.get()) {
                    while(pos.getY()<center.getY()+h && !w.getBlockState(pos).is(Blocks.WATER)) pos=pos.above();
                    if(!w.getBlockState(pos.below()).isFaceSturdy(w,pos.below(),net.minecraft.core.Direction.UP)) continue;
                }
                if(!allowed(area,pos) || w.getNearestPlayer(pos.getX()+.5,pos.getY(),pos.getZ()+.5,
                        cfg.safeDistance(),false)!=null) continue;
                var box=s.type().getDimensions().makeBoundingBox(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
                if(!w.noCollision(box) || !w.getEntities(null,box).isEmpty()) continue;
                boolean clear=true;
                for(var cell:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),
                        BlockPos.containing(box.maxX,pos.getY()+s.depth()-1,box.maxZ))) {
                    if(!allowed(area,cell) || !w.getBlockState(cell).is(Blocks.WATER)) { clear=false; break; }
                }
                if(!clear) continue;
                var mob=s.type().create(w);
                if(mob==null) continue;
                mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,w.random.nextFloat()*360,0);
                if(w.addFreshEntity(mob)) { total++; remaining--; }
            }
        }
    }

    static boolean allowed(DeepSeaRules.Area area,BlockPos p) {
        return area.city(p) && !area.arena(p)
                && Math.abs(p.getZ()-area.center().getZ())>DATA.population().channelHalfWidth()
                && DeepSeaArchitecture.outsideShaft(p.getX()-area.entrance().getX(),
                        p.getZ()-area.entrance().getZ(),DeepSeaRules.DATA);
    }
}
