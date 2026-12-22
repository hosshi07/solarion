package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import static dev.solarion.AtlasRules.DATA;

/** Sample the biome source outward from the first position without loading distant chunks. */
final class MeadowSearch {
    static void restart(ServerPlayer p,CompoundTag a) {
        a.remove("meadowFailed");
        a.remove("cursor");
        a.putLong("origin",p.serverLevel()==p.server.overworld()?p.blockPosition().asLong():
                p.server.overworld().getSharedSpawnPos().asLong());
    }

    static BlockPos offset(int index) {
        if (index==0) return BlockPos.ZERO;
        int r=(int)Math.ceil((Math.sqrt(index+1)-1)/2);
        int side=2*r, k=index-(side-1)*(side-1);
        return switch(k/side) {
            case 0 -> new BlockPos(-r+k,0,-r);
            case 1 -> new BlockPos(r,0,-r+k-side);
            case 2 -> new BlockPos(r-k+2*side,0,r);
            default -> new BlockPos(-r,0,r-k+3*side);
        };
    }

    static void update(ServerPlayer p,CompoundTag a) {
        var w=p.serverLevel();
        if (!a.getBoolean("meadowFound") && w.getBiome(p.blockPosition()).is(Meadow.BIOME)) {
            a.putLong("meadow",p.blockPosition().asLong());
            a.putBoolean("meadowFound",true);
            a.remove("meadowFailed");
            if ("MEADOW".equals(a.getString("route"))) {
                a.remove("route");
                Guide.say(p,"found_meadow");
            }
        }
        if (!"MEADOW".equals(a.getString("route")) || a.contains("meadow") || a.getBoolean("meadowFailed")) return;
        if (!a.contains("origin")) restart(p,a);
        var origin=BlockPos.of(a.getLong("origin"));
        var source=w.getChunkSource();
        var generator=source.getGenerator();
        var sampler=source.randomState().sampler();
        int cursor=a.getInt("cursor");
        for (int n=0;n<DATA.meadowSamples();n++) {
            var delta=offset(cursor++).multiply(DATA.meadowStep());
            if (Math.max(Math.abs(delta.getX()),Math.abs(delta.getZ()))>DATA.meadowRange()) {
                a.putBoolean("meadowFailed",true);
                break;
            }
            var pos=origin.offset(delta);
            if (!w.getWorldBorder().isWithinBounds(pos)) continue;
            int x=pos.getX(),z=pos.getZ();
            if (!generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(w.getSeaLevel()),
                    QuartPos.fromBlock(z),sampler).is(Meadow.BIOME)) continue;
            int y=generator.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,w,source.randomState());
            var surface=new BlockPos(x,y,z);
            if (!w.getBiome(surface).is(Meadow.BIOME)) continue;
            a.putLong("meadow",surface.asLong());
            break;
        }
        a.putInt("cursor",cursor);
    }
}
