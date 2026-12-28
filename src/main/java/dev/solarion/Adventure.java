package dev.solarion;

record Adventure(int discovery,double ringRadius,double ringHeight,int barrierView,
                 int shrineRadius,int shrineDepth,int shrineHeight,int entranceRadius,
                 int xpKnee,double xpSlope,int ordinaryMax,int bossMax){
    static final Adventure DATA=FormDefinitions.read("/solarion-adventure.json",Adventure.class);
    Adventure {
        if(discovery<=0 || ringRadius<=0 || ringHeight<=0 || barrierView<1 || shrineRadius<=0 ||
           shrineDepth<=0 || shrineHeight<=0 || entranceRadius<=0 || xpKnee<0 || !(xpSlope>0 && xpSlope<=1)
           || ordinaryMax<1 || bossMax<ordinaryMax)throw new IllegalArgumentException("Invalid adventure settings");
    }
    int reward(int base,boolean boss){
        int scaled=base<=xpKnee?base:xpKnee+(int)Math.round((base-xpKnee)*xpSlope);
        return Math.min(scaled,boss?bossMax:ordinaryMax);
    }
}
