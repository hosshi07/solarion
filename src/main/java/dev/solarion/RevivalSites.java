package dev.solarion;

import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;

final class RevivalSites {
    interface Check { boolean test(ServerLevel w, BlockPos pos, Revival.Seal seal); }
    record Adapter(Check check, BiPredicate<ServerPlayer,Revival.Seal> action) implements Revival.Site {
        public boolean ready(ServerLevel w, BlockPos pos, Revival.Seal seal) { return check.test(w,pos,seal); }
        public boolean reset(ServerPlayer p,Revival.Seal seal){ return action.test(p,seal); }
    }

    private static final Map<String,Revival.Site> SITES = Map.of(
        "castle",new Adapter((w,pos,s)->CastleMobs.CastleContents.canRestore(w),
                (p,s)->CastleMobs.CastleContents.rebuild(p.serverLevel())),
        "temple",new Adapter(TempleTrials::canRestore,TempleTrials::restoreBoss),
        "shrine",new Adapter((w,pos,s)->w.dimension()==Level.OVERWORLD && AbandonedShrine.enterable(w)
                && AbandonedShrine.location(w).filter(site->s.nearby(site.boss(),pos)).isPresent(),
                (p,s)->AbandonedShrine.restoreCycle(p.serverLevel())),
        "forge",new Adapter((w,pos,s)->VolcanoForge.revivalAnchor(w,pos,s)!=null,VolcanoForge::restoreBoss),
        "cavern",new Adapter((w,pos,s)->CrystalAwakening.canRestore(w,pos), (p,s)->CrystalAwakening.restoreBoss(p)),
        "astral",new Adapter((w,pos,s)->w.dimension()==Level.OVERWORLD && w.getBiome(pos).is(AstralCavern.BIOME),
                (p,s)->AstralEntities.ritual(p.serverLevel(),p,p.blockPosition())),
        "meadow",new Adapter((w,pos,s)->w.dimension()==Level.OVERWORLD,
                (p,s)->FlowerGuardian.summon(p.serverLevel(),p,p.blockPosition().relative(p.getDirection(),4)))
    );
    static Revival.Site get(String name){return java.util.Objects.requireNonNull(SITES.get(name),name);}
}
