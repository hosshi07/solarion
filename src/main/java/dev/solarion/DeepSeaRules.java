package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

record DeepSeaRules(int searchMin,int searchMax,int stride,int samplesPerTick,int attempts,
                    int checkColumns,int buildColumns,int budgetMicros,int waitTicks,int minDepth,int centerY,int cityRadius,int halfHeight,
                    int entranceOffset,int shaftWidth,int shaftLength,int flare,int bossOffset,int bossRadius,int passageRadius,
                    int floorDepth,int relief,int terraceBlend,int beaconSpacing) {
    static final DeepSeaRules DATA=FormDefinitions.read("/solarion-deep-sea.json",DeepSeaRules.class);
    DeepSeaRules {
        if (checkColumns<=0 || buildColumns<=0 || budgetMicros<=0 || stride<=0 || searchMin<0 || searchMax<=searchMin || searchMax<stride || samplesPerTick<=0
                || attempts<=0 || waitTicks<=0 || minDepth<=0 || halfHeight<1 || cityRadius<1
                || bossRadius<1 || bossOffset-bossRadius<=cityRadius || passageRadius<1
                || passageRadius>=Math.min(halfHeight,bossRadius) || floorDepth+relief>halfHeight
                || floorDepth<=relief || relief<1 || terraceBlend<1 || beaconSpacing<=0
                || shaftWidth<1 || shaftLength<1 || flare<0 || Math.abs(entranceOffset)+shaftWidth>cityRadius)
            throw new IllegalArgumentException("Invalid deep sea dimensions or search limits");
    }
    int extent() {
        return Math.max(cityRadius,Math.max(Math.abs(entranceOffset)+shaftWidth+flare,shaftLength+flare))+1;
    }
    Area at(BlockPos center) {
        return new Area(center,cityRadius,halfHeight,center.west(entranceOffset),center.east(bossOffset),bossRadius,passageRadius);
    }
    record Area(BlockPos center,int radius,int halfHeight,BlockPos entrance,BlockPos boss,int bossRadius,int passageRadius) {
        Area(BlockPos center,int radius,int halfHeight,BlockPos entrance,BlockPos boss,int bossRadius) {
            this(center,radius,halfHeight,entrance,boss,bossRadius,0);
        }
        private boolean contains(BlockPos anchor,int r,BlockPos pos) {
            double x=pos.getX()-anchor.getX(),z=pos.getZ()-anchor.getZ();
            return Math.abs(pos.getY()-center.getY())<=halfHeight && x*x+z*z<=r*r;
        }
        boolean city(BlockPos pos) { return contains(center,radius,pos); }
        boolean inside(BlockPos pos) {
            if(city(pos) || arena(pos)) return true;
            int y=pos.getY()-center.getY(),z=pos.getZ()-center.getZ();
            return passageRadius>0 && pos.getX()>=center.getX() && pos.getX()<=boss.getX()
                    && Math.abs(y)<=passageRadius && Math.abs(z)<=passageRadius
                    && y*y+z*z<=passageRadius*passageRadius;
        }
        boolean arena(BlockPos pos) { return contains(boss,bossRadius,pos); }
        CompoundTag save() {
            var t=new CompoundTag();
            t.putLong("center",center.asLong());
            t.putInt("radius",radius);
            t.putInt("height",halfHeight);
            t.putLong("entrance",entrance.asLong());
            t.putLong("boss",boss.asLong());
            t.putInt("bossRadius",bossRadius);
            t.putInt("passage",passageRadius);
            return t;
        }
        static Area load(CompoundTag t) {
            return new Area(BlockPos.of(t.getLong("center")),t.getInt("radius"),t.getInt("height"),
                    BlockPos.of(t.getLong("entrance")),BlockPos.of(t.getLong("boss")),t.getInt("bossRadius"),t.getInt("passage"));
        }
    }
}
