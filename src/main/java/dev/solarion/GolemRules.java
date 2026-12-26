package dev.solarion;

record GolemRules(int kills,int omenTicks,int recoveryTicks,int spawnMin,int spawnMax,int searchHeight,int searchTries,
                  double health,double armor,double speed,double reach,
                  Attack slam,Attack eruption,SweepAttack sweep,ChargeAttack charge,
                  RewardSpec rewards,GauntletSpec gauntlet,
                  double vertical,double knockback) {
    static final GolemRules DATA=FormDefinitions.read("/solarion-golem.json",GolemRules.class);

    record Attack(int windup,double radius,float damage,int rest){
        Attack{
            if(windup<1 || radius<=0 || damage<=0 || rest<1) throw new IllegalArgumentException("Invalid golem attack");
        }
    }
    record SweepAttack(int windup,double radius,double arcDegrees,float damage,double knockback,int rest){
        SweepAttack{
            if(windup<1 || radius<=0 || arcDegrees<=0 || arcDegrees>360 || damage<=0 || knockback<0 || rest<1)
                throw new IllegalArgumentException("Invalid golem sweep attack");
        }
    }
    record ChargeAttack(int windup,int rushTicks,double minRange,double maxRange,double speed,
                        double hitWidth,float damage,double knockback,int rest){
        ChargeAttack{
            if(windup<1 || rushTicks<1 || minRange<0 || maxRange<=minRange || speed<=0
                    || hitWidth<=0 || damage<=0 || knockback<0 || rest<1)
                throw new IllegalArgumentException("Invalid golem charge attack");
        }
    }
    record RewardSpec(boolean participateByAttack,boolean participateByInjury,boolean boostRepeatCrystal,
                      int emeraldsMin,int emeraldsMax,double coreChance,double gauntletChance){
        RewardSpec{
            if(emeraldsMin<0 || emeraldsMax<emeraldsMin
                    || coreChance<0 || coreChance>1 || gauntletChance<0 || gauntletChance>1)
                throw new IllegalArgumentException("Invalid golem reward settings");
        }
    }
    record GauntletSpec(double damage,double speed,double reach,double sweepDegrees,double knockback,
                        double slamDamage,double slamRadius,double slamKnockback,int slamSlowTicks,
                        int mana,int cooldownTicks){
        GauntletSpec{
            if(damage<=0 || speed<=0 || reach<=0 || sweepDegrees<=0 || sweepDegrees>360 || knockback<0
                    || slamDamage<=0 || slamRadius<=0 || slamKnockback<0 || slamSlowTicks<0
                    || mana<0 || cooldownTicks<1)
                throw new IllegalArgumentException("Invalid golem gauntlet settings");
        }
    }
    GolemRules{
        if(kills<1 || omenTicks<1 || recoveryTicks<0 || spawnMin<3 || spawnMax<=spawnMin || spawnMax>reach ||
                searchHeight<1 || searchTries<1 || health<=0 || armor<0 || speed<=0 || reach<=0 || slam==null ||
                eruption==null || sweep==null || charge==null || rewards==null || gauntlet==null ||
                vertical<=0 || knockback<0) throw new IllegalArgumentException("Invalid golem settings");
    }
    int stage(int count){return count>=kills?3:count>=kills*.75?2:count>=kills*.5?1:0;}
    boolean within(Attack attack,double dx,double dy,double dz){
        return Math.abs(dy)<=vertical && dx*dx+dz*dz<=attack.radius*attack.radius;
    }
    boolean withinArc(double dx,double dy,double dz,double radius,double dirX,double dirZ,double arcDegrees){
        if(Math.abs(dy)>vertical) return false;
        double distSq=dx*dx+dz*dz;
        if(distSq>radius*radius) return false;
        if(distSq<1.6*1.6) return true;
        double dirLen=Math.hypot(dirX,dirZ);
        if(dirLen<1e-6) return true;
        double dist=Math.sqrt(distSq);
        double dot=(dx/dist)*(dirX/dirLen)+(dz/dist)*(dirZ/dirLen);
        return dot>=Math.cos(Math.toRadians(arcDegrees*0.5));
    }
}
