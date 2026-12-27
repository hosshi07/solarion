package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import java.util.*;

/** The navigator and the generation workers use the same seed grid. No cross-chunk writes. */
final class Cavern extends Feature<NoneFeatureConfiguration> {
    record Rules(int spacing,int legacySpacing,int radius,int floor,int height,int landing,int poolRadius,int spire,double clusterRate,
                 double elementHealth,double beastHealth,double damage,double speed,int fogDistance,int liquidLight,int crystalLight) {
        Rules {
            if(legacySpacing%16!=0 || legacySpacing<radius*3 || spacing%16!=0 || spacing<radius*3 || radius<72 || floor< -55 || floor+height>42 ||
                    landing<floor+18 || landing>floor+height-20 || spire>=height-10 || poolRadius<4 ||
                    clusterRate<0 || clusterRate>1) throw new IllegalArgumentException("Invalid cavern geometry");
        }
    }
    static final Rules CFG=FormDefinitions.read("/solarion-cavern.json",Rules.class);
    static final ResourceKey<Biome> KEY=ResourceKey.create(Registries.BIOME,Meadow.id("magic_stone_cave"));
    Cavern(){super(NoneFeatureConfiguration.CODEC);}

    static BlockPos center(long seed,int s,int gx,int gz){
        var random=new Random(seed ^ gx*341873128712L ^ gz*132897987541L);
        int jitter=(s/2-CFG.radius()-16)/16;
        return new BlockPos(gx*s+s/2+8+(random.nextInt(jitter*2+1)-jitter)*16,0,
                gz*s+s/2+8+(random.nextInt(jitter*2+1)-jitter)*16);
    }

    static List<BlockPos> sites(long seed,int s,BlockPos spawn,int min,int max){
        var out=new ArrayList<BlockPos>();
        for(int x=Math.floorDiv(spawn.getX()-max,s);x<=Math.floorDiv(spawn.getX()+max,s);x++)
            for(int z=Math.floorDiv(spawn.getZ()-max,s);z<=Math.floorDiv(spawn.getZ()+max,s);z++){
                var center=center(seed,s,x,z).south(CFG.radius()*2/3/16*16);
                for(int dx:new int[]{0,-16,16,-32,32}){
                    var p=center.offset(dx,0,0);
                    double dist=Math.hypot(p.getX()-spawn.getX(),p.getZ()-spawn.getZ());
                    if(dist>=min && dist<=max) out.add(p);
                }
            }
        out.sort(Comparator.comparingDouble(p->p.distSqr(spawn)));
        return out;
    }

    private static double sq(double x){return x*x;}
    private static double distance(int x,int z,double phase){
        return Math.sqrt(sq(x)+sq(z*1.06))+3*Math.sin(x*.13+phase)+2*Math.cos(z*.19-phase);
    }
    private static double pool(int x,int z){
        return Math.min(Math.hypot((x+21)*.74,z-10),Math.min(Math.hypot(x-27,(z+15)*.75),Math.hypot(x+9,z+46)));
    }

    private static int cluster(int x,int z,int height){
        return Math.max(prism(x,z,4.8,height),Math.max(prism(x-5,z+2,2.8,height*2/3),
                prism(x+4,z-3,3.1,height/2)));
    }
    private static int prism(int x,int z,double radius,int height){
        double d=Math.max(Math.max(Math.abs(x),Math.abs(z)),(Math.abs(x)+Math.abs(z))*.72)/radius;
        return d>1?0:height-(int)(d*height*.28);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var world=ctx.level();
        if(world.getLevel().dimension()!=Level.OVERWORLD || world.getMinBuildHeight()>CFG.floor()-5) return false;
        var origin=ctx.origin();
        int sx=origin.getX()&~15, sz=origin.getZ()&~15;
        int s=CaveSite.spacing(world.getLevel()),r=CFG.radius();
        var c=center(world.getSeed(),s,Math.floorDiv(sx,s),Math.floorDiv(sz,s));
        if(Math.hypot(sx+8-c.getX(),sz+8-c.getZ())>r+22) return false;
        var chunk=world.getChunk(origin);
        var biome=world.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(KEY);
        double phase=((world.getSeed()^c.getX()*31L^c.getZ()*17L)&1023)*.01;
        int mirror=Math.cos(phase)>0?1:-1;
        var pos=new BlockPos.MutableBlockPos();
        var random=ctx.random();
        int base=CFG.floor();
        for(int i=0;i<16;i++) for(int j=0;j<16;j++){
            int x=(sx+i-c.getX())*mirror, z=sz+j-c.getZ();
            double d=distance(x,z,phase);
            if(d>r+3) continue;
            double edge=Math.sqrt(Math.max(0,1-sq(d/r)));
            double noise=Math.sin(x*.12+phase)+Math.cos(z*.16)+Math.sin((x-z)*.22);
            double pool=pool(x,z)+noise;
            int floor=base+(int)(5+noise*1.6+22*(1-edge))+ (int)Math.floor(Math.sin(z*.09)*1.8)*2;
            int roof=base+CFG.height()-(int)(30*(1-edge)+noise*1.8);
            int water=base+4;
            if(pool<CFG.poolRadius()+4) floor=water+Math.min(2,(int)Math.floor((pool-CFG.poolRadius())*.55));
            boolean wet=floor<water && pool<CFG.poolRadius();
            double pillar=Math.min(Math.hypot(x+43,z+17),Math.hypot(x-45,z-18));
            // Clusters of faceted prisms: a long shaft under a sharply tapering tip.
            int high=Math.max(cluster(x-5,z+7,CFG.spire()),cluster(x+32,z-28,CFG.spire()*3/4));
            if(high==0 && random.nextDouble()<CFG.clusterRate()) high=1+random.nextInt(4);
            int hanging=random.nextDouble()<CFG.clusterRate()?2+random.nextInt(7):0;
            int purity=pool<CFG.poolRadius()+3?2:noise>1 || z< -22?1:0;
            int wall=(int)(6+5*Math.sin(z*.5+phase)+4*Math.cos(x*.6));
            for(int y=Math.min(floor,roof)-4;y<=Math.max(floor,roof)+4;y++){
                pos.set(sx+i,y,sz+j);
                var old=chunk.getBlockState(pos);
                if(old.hasBlockEntity() || old.is(Blocks.BEDROCK)) continue;
                double taper=Math.abs((y-base)*2.0/CFG.height()-1);
                var block=StoneCave.SHALE.get();
                if(y<=floor || y>=roof || d>=r || pillar<2.5+8*taper*taper+noise*.7){
                    if((y+Math.floorDiv(x+z,7))%7==0 || random.nextInt(9)==0) block=StoneCave.VEIN.get();
                    else if(y==floor && random.nextInt(4)==0) block=StoneCave.RUBBLE.get();
                }else if(wet && y<=water) block=StoneCave.LIQUID.get();
                else if(y<=floor+high || y>=roof-hanging ||
                        (d>r-wall && Math.abs(y-base-30-wall/2)<2 && wall>8))
                    block=StoneCave.GEMS.get(high>6 && y>floor+high-4?0:purity).get();
                else block=Blocks.CAVE_AIR;
                var next=block.defaultBlockState();
                if(block instanceof StoneCave.Crystal){
                    if(high>0 && high<=4 && y==floor+high) next=next.setValue(StoneCave.Crystal.TIP,1);
                    else if(hanging>0 && y==roof-hanging) next=next.setValue(StoneCave.Crystal.TIP,2);
                }
                if(old!=next) chunk.setBlockState(pos,next,false);
            }
        }
        for(int sy=Math.floorDiv(base,16);sy<=Math.floorDiv(base+CFG.height(),16);sy++){
            var section=chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
            var original=section.getBiomes();
            section.fillBiomesFromNoise((qx,qy,qz,sampler)->{
                int y=qy*4;
                return y>=base && y<=base+CFG.height() && distance((qx*4-c.getX())*mirror,qz*4-c.getZ(),phase)<r
                        ? biome : original.get(qx&3,qy&3,qz&3);
            },world.getLevel().getChunkSource().randomState().sampler(),sx>>2,sy*4,sz>>2);
        }
        return true;
    }
}
