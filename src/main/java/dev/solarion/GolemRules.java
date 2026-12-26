package dev.solarion;

record GolemRules(int kills,int omenTicks,int recoveryTicks,int spawnMin,int spawnMax,int searchHeight,int searchTries,
                  double health,double armor,double speed,double reach,Attack slam,Attack eruption,double vertical,double knockback) {
    static final GolemRules DATA=FormDefinitions.read("/solarion-golem.json",GolemRules.class);

    record Attack(int windup,double radius,float damage,int rest){
        Attack{
            if(windup<1 || radius<=0 || damage<=0 || rest<1) throw new IllegalArgumentException("Invalid golem attack");
        }
    }
    GolemRules{
        if(kills<1 || omenTicks<1 || recoveryTicks<0 || spawnMin<3 || spawnMax<=spawnMin || spawnMax>reach ||
                searchHeight<1 || searchTries<1 || health<=0 || armor<0 || speed<=0 || reach<=0 || slam==null ||
                eruption==null || vertical<=0 || knockback<0) throw new IllegalArgumentException("Invalid golem settings");
    }
    int stage(int count){return count>=kills?3:count>=kills*.75?2:count>=kills*.5?1:0;}
    boolean within(Attack attack,double dx,double dy,double dz){
        return Math.abs(dy)<=vertical && dx*dx+dz*dz<=attack.radius*attack.radius;
    }
}
