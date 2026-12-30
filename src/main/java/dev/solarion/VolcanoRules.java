package dev.solarion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Shared integer geometry for decoration and encounter anchors. All Y values denote floor blocks. */
record VolcanoRules(int originX,int originZ,int spacing,int radius,int foot,int floor,int drop,
                    int shaft,int width,int lavaRadius,int entryWidth,int arenaRadius,int rim,
                    int interval,int deckCount,int spawnAttempts,int activation,int verticalRange,
                    double speed,List<Layer> layers) {
    record Stats(double hp,double damage) {
        Stats {
            if(!(hp>0 && hp<=1024 && damage>0 && damage<=2048))
                throw new IllegalArgumentException("Invalid forge combat stats");
        }
    }
    record Layer(int count,Stats ordinary,Stats guardian) {}
    record Anchor(BlockPos floor,int layer,boolean boss) {
        boolean defeated(net.minecraft.nbt.CompoundTag entry){
            // Older worlds stored a time of automatic revival after a boss kill.
            return boss && (entry.getBoolean("defeated") || entry.contains("next") && !entry.contains("hp"));
        }
        boolean available(net.minecraft.nbt.CompoundTag entry,long now){
            return boss ? !defeated(entry) : entry.getLong("next")<=now;
        }
    }
    static final VolcanoRules DATA=FormDefinitions.read("/solarion-volcano-forge.json",VolcanoRules.class);
    VolcanoRules {
        if(radius<64 || radius>192 || spacing<radius*3 || spacing>1000000 ||
                Math.abs((long)originX)>29000000 || Math.abs((long)originZ)>29000000 ||
                foot<32 || floor<foot || floor>200 || drop<12 || drop>36 ||
                rim<4 || rim>24 || floor+3*drop+rim>310 || shaft<20 || shaft>radius/2 ||
                floor+3*drop-foot>radius-shaft || width<6 || width>shaft/2 ||
                lavaRadius<1 || lavaRadius>shaft-width-7 || entryWidth<5 || entryWidth>width ||
                entryWidth%2==0 || arenaRadius<lavaRadius+5 || arenaRadius>shaft-width-2 ||
                interval<1 || interval>200 || deckCount<0 || deckCount>lavaRadius || spawnAttempts<1 || spawnAttempts>128 ||
                activation<8 || activation>64 || verticalRange<3 || verticalRange>=drop/2 ||
                !(speed>0 && speed<1) || layers==null || layers.size()!=3)
            throw new IllegalArgumentException("Invalid volcano layout or combat ranges");
        layers=List.copyOf(layers);
        double hp=0,damage=0;
        for(var layer:layers){
            if(layer.count<1 || layer.count>12 || layer.guardian==null || layer.ordinary==null ||
                    layer.ordinary.hp<=hp || layer.ordinary.damage<=damage)
                throw new IllegalArgumentException("Forge enemies must get stronger down the spiral");
            hp=layer.ordinary.hp;
            damage=layer.ordinary.damage;
        }
    }

    record Works(int roomHalf,int depth,int height,int bridgeHalf,int flueHeight) {
        Works {
            if(roomHalf<6 || roomHalf>12 || depth<10 || depth>18 || height<7 || height>11
                    || bridgeHalf<1 || bridgeHalf>3 || flueHeight<3 || flueHeight>12)
                throw new IllegalArgumentException("Invalid forge workshop dimensions");
        }
    }
    static final Works WORKS=FormDefinitions.read("/solarion-volcano-works.json",Works.class);
    int entrance(){return floor+drop*3;}
    int summit(){return entrance()+rim;}
    BlockPos center(int x,int z){
        return new BlockPos(originX+spacing*Math.floorDiv(x-originX+spacing/2,spacing),floor,
                originZ+spacing*Math.floorDiv(z-originZ+spacing/2,spacing));
    }
    BlockPos gateway(int x,int z){
        int offset=shaft-width/2;
        var c=center(x-offset,z);
        return new BlockPos(c.getX()+offset,entrance()+1,c.getZ());
    }
    int ramp(int x){
        return entrance()-(Math.max(0,x-shaft)*(entrance()-foot))/(radius-shaft);
    }
    int path(int dx,int dz,int lap){
        double turn=Math.atan2(dz,dx)/(2*Math.PI);
        if(turn<0) turn++;
        // Level landings straddle the positive X seam of successive turns.
        double progress=Math.max(0,Math.min(1,(turn-.055)/.89));
        return entrance()-lap*drop-(int)Math.round(progress*drop);
    }
    BlockPos guardian(BlockPos center,int layer){
        return center.offset(layer==2?arenaRadius:shaft-width/2,(2-layer)*drop,0);
    }
    int gateZ(){return entryWidth/2+3;}
    List<Anchor> anchors(BlockPos center){
        var out=new ArrayList<Anchor>();
        int r=shaft-width/2;
        for(int i=0;i<3;i++){
            int count=layers.get(i).count;
            for(int j=1;j<=count;j++){
                double a=2*Math.PI*j/(count+1);
                int x=(int)Math.round(r*Math.cos(a)),z=(int)Math.round(r*Math.sin(a));
                out.add(new Anchor(center.offset(x,path(x,z,i)-floor,z),i,false));
            }
            out.add(new Anchor(guardian(center,i),i,true));
        }
        return List.copyOf(out);
    }

    // Keep the original pedestal positions and save keys even when adding deck encounters.
    List<Anchor> encounters(BlockPos center){
        var out=new ArrayList<>(anchors(center));
        for(int layer=0;layer<layers.size();layer++){
            for(int i=0;i<deckCount;i++)
                out.add(new Anchor(center.offset(i,(2-layer)*drop,0),layer,false));
        }
        return out;
    }

    boolean deck(Anchor a,BlockPos center){
        return !a.boss() && Math.abs(a.floor().getX()-center.getX())<lavaRadius
                && a.floor().getZ()==center.getZ();
    }

    BlockPos candidate(Anchor a,BlockPos center,net.minecraft.util.RandomSource random){
        boolean central=deck(a,center);
        if(central || a.boss() && random.nextBoolean()){
            int outer=shaft-width-1;
            int inner=lavaRadius+2;
            double radius=inner+random.nextDouble()*(outer-inner);
            double angle=(random.nextDouble()-.5)*(central?2*Math.PI:Math.PI/2);
            int y=(2-a.layer())*drop-(a.layer()<2?1:0);
            return center.offset((int)Math.round(radius*Math.cos(angle)),y,(int)Math.round(radius*Math.sin(angle)));
        }
        if(a.boss())return a.floor().offset(random.nextInt(entryWidth)-entryWidth/2,0,
                random.nextInt(entryWidth)-entryWidth/2);
        double angle=Math.atan2(a.floor().getZ()-center.getZ(),a.floor().getX()-center.getX());
        angle+=(random.nextDouble()-.5)*2*Math.PI/(layers.get(a.layer()).count()+1);
        int radius=shaft-width+1+random.nextInt(width-2);
        int x=(int)Math.round(radius*Math.cos(angle)),z=(int)Math.round(radius*Math.sin(angle));
        return center.offset(x,path(x,z,a.layer())-floor,z);
    }
}
