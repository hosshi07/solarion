package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;
import static dev.solarion.VolcanoRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class VolcanoForge extends SavedData {
    private static final DeferredRegister<Feature<?>> FEATURES=DeferredRegister.create(ForgeRegistries.FEATURES,Solarion.ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Solarion.ID);
    static final List<RegistryObject<EntityType<Body>>> TYPES_BY_LAYER=List.of(
            mob("forge_upper",0.95f,2.05f),mob("forge_middle",1.30f,2.65f),mob("forge_deep",1.65f,3.60f),
            mob("forge_guardian_one",2.15f,2.35f),mob("forge_guardian_two",1.60f,4.15f),mob("furnace_heart",2.60f,4.75f));

    private static RegistryObject<EntityType<Body>> mob(String name,float width,float height){
        return TYPES.register(name,()->EntityType.Builder.of(Body::new,MobCategory.MONSTER)
                .fireImmune().noSave().noSummon().sized(width,height).build("solarion:"+name));
    }
    static void register(IEventBus bus){
        VolcanoBlocks.register(bus);
        ForgeGear.register(bus);
        EquipmentUpgrades.accessWhen(p->ForgeProgress.stage(Solarion.persisted(p))==3);
        FEATURES.register("volcano_forge",VolcanoFeature::new);
        FEATURES.register(bus);
        TYPES.register(bus);
        bus.addListener(VolcanoForge::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent e){
        for(int i=0;i<TYPES_BY_LAYER.size();i++){
            var layer=DATA.layers().get(i%3);
            var stats=i<3?layer.ordinary():layer.guardian();
            e.put(TYPES_BY_LAYER.get(i).get(),Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH,stats.hp()).add(Attributes.ATTACK_DAMAGE,stats.damage())
                    .add(Attributes.MOVEMENT_SPEED,DATA.speed()).add(Attributes.FOLLOW_RANGE,DATA.activation()).build());
        }
    }

    // The anchor is the sole owner of combat state. Loaded bodies are transient so a chunk
    // reload cannot duplicate a guardian or strand its UUID in another chunk.
    private final CompoundTag records;
    private final Map<BlockPos,Body> active=new HashMap<>();
    private VolcanoForge(CompoundTag tag){ records=tag.getCompound("encounters"); }
    @Override public CompoundTag save(CompoundTag tag){
        tag.put("encounters",records);
        return tag;
    }
    private static VolcanoForge get(ServerLevel w){
        return w.getDataStorage().computeIfAbsent(VolcanoForge::new,()->new VolcanoForge(new CompoundTag()),"solarion_volcano");
    }
    private static String key(VolcanoRules.Anchor a){return Long.toString(a.floor().asLong());}
    private static boolean eligible(ServerPlayer p,VolcanoRules.Anchor a){
        var base=a.floor();
        return p.isAlive() && !p.isSpectator() && p.level().dimension()==Level.OVERWORLD
                && Math.abs(p.getY()-base.getY()-1)<=DATA.verticalRange()
                && base.closerToCenterThan(p.position(),DATA.activation())
                && ForgeProgress.canEnter(Solarion.persisted(p),a.layer());
    }

    static boolean pedestal(ServerLevel w,BlockPos pos){
        return (w.getBlockState(pos).is(VolcanoBlocks.PEDESTAL.get()) ||
                w.getBlockState(pos).is(Blocks.CHISELED_POLISHED_BLACKSTONE))
                && w.getBlockState(pos.below()).is(Blocks.SHROOMLIGHT);
    }

    // Covers flight, broken floors, teleports and volcanoes generated before the gates existed.
    @SubscribeEvent public static void guard(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
                || !p.isAlive() || p.isSpectator() || p.level().dimension()!=Level.OVERWORLD
                || p.getY()<DATA.floor()-1 || p.getY()>=DATA.entrance()-DATA.drop())return;
        var c=DATA.center(p.getBlockX(),p.getBlockZ());
        if(Math.hypot(p.getX()-c.getX()-.5,p.getZ()-c.getZ()-.5)>DATA.shaft()+VolcanoRules.WORKS.depth()+1)return;
        int layer=ForgeProgress.stage(Solarion.persisted(p));
        if(layer>=2)return;
        var base=DATA.guardian(c,layer);
        var w=p.serverLevel();
        if(p.getY()>=base.getY() || !w.hasChunkAt(base) || !pedestal(w,base))return;
        var safe=landing(w,base);
        if(safe==null)safe=DATA.gateway(c.getX(),c.getZ()).above();
        p.stopRiding();
        p.teleportTo(safe.getX()+.5,safe.getY(),safe.getZ()+.5);
        p.setDeltaMovement(0,0,0);
        p.hurtMarked=true;
        p.fallDistance=0;
        p.displayClientMessage(Component.translatable("message.solarion.forge_locked_"+layer),true);
    }

    static BlockPos landing(ServerLevel w,BlockPos base){
        for(var pos:BlockPos.spiralAround(base.offset(0,1,-DATA.entryWidth()/2),DATA.entryWidth()/2,
                net.minecraft.core.Direction.WEST,net.minecraft.core.Direction.NORTH)){
            var floor=w.getBlockState(pos.below());
            if((floor.is(VolcanoBlocks.BRICK.get()) || floor.is(VolcanoBlocks.GRATE.get())
                    || floor.is(Blocks.POLISHED_BLACKSTONE_BRICKS) || floor.is(Blocks.BLACKSTONE)
                    || floor.is(VolcanoBlocks.PEDESTAL.get()) || floor.is(Blocks.CHISELED_POLISHED_BLACKSTONE))
                    && w.getBlockState(pos).isAir() && w.getBlockState(pos.above()).isAir())
                return pos.immutable();
        }
        return null;
    }

    @SubscribeEvent public static void freshChunk(net.minecraftforge.event.level.ChunkEvent.Load event){
        if(event.isNewChunk() && event.getLevel() instanceof ServerLevel w && w.dimension()==Level.OVERWORLD)
            VolcanoFeature.clearCanopy(event.getChunk());
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel w) ||
                w.dimension()!=Level.OVERWORLD || w.getGameTime()%DATA.interval()!=0)return;
        var state=get(w);
        state.active.values().removeIf(body->{
            if(body.isRemoved())return true;
            if(!body.isAlive())return false;
            if(w.getDifficulty()!=Difficulty.PEACEFUL && w.players().stream().anyMatch(p->eligible(p,body.anchor)))return false;
            body.discard();
            return true;
        });
        if(w.getDifficulty()==Difficulty.PEACEFUL)return;
        var visited=new HashSet<BlockPos>();
        for(var p:w.players()){
            if(!p.isAlive() || p.isSpectator())continue;
            var c=DATA.center(p.getBlockX(),p.getBlockZ());
            if(Math.hypot(p.getX()-c.getX(),p.getZ()-c.getZ())>DATA.shaft()+DATA.activation() || !visited.add(c))continue;
            for(var a:DATA.anchors(c)){
                if(state.active.containsKey(a.floor()) || w.players().stream().noneMatch(user->eligible(user,a)))continue;
                state.spawn(w,a);
            }
        }
    }

    private void spawn(ServerLevel w,VolcanoRules.Anchor a){
        var pos=a.floor();
        if(!w.hasChunkAt(pos) || !pedestal(w,pos))return;
        var entry=records.getCompound(key(a));
        if(entry.getLong("next")>w.getGameTime())return;
        var body=TYPES_BY_LAYER.get(a.layer()+(a.boss()?3:0)).get().create(w);
        if(body==null)return;
        body.anchor=a;
        body.moveTo(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,0,0);
        if(!w.noCollision(body))return;
        if(entry.getFloat("hp")>0)body.setHealth(entry.getFloat("hp"));
        body.setPersistenceRequired();
        if(w.addFreshEntity(body))active.put(pos,body);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void hit(LivingDamageEvent event){
        if(!(event.getEntity() instanceof Body b) || b.anchor==null || !b.anchor.boss() ||
                !(b.level() instanceof ServerLevel w) || event.getAmount()<=0)return;
        var a=b.anchor;
        var p=attacker(event.getSource());
        if(p==null || !eligible(p,a)){ event.setCanceled(true);return; }
        var state=get(w);
        var entry=state.records.getCompound(key(a));
        entry.putBoolean(p.getStringUUID(),true);
        entry.putFloat("hp",Math.max(0,b.getHealth()-Math.max(0,event.getAmount()-b.getAbsorptionAmount())));
        state.records.put(key(a),entry);
        state.setDirty();
    }

    private static ServerPlayer attacker(DamageSource source){
        var owner=source.getEntity();
        if(owner instanceof ServerPlayer p)return p;
        return owner instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer p?p:null;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Body b) || b.anchor==null || !(b.level() instanceof ServerLevel w))return;
        var state=get(w);
        var a=b.anchor;
        if(state.active.get(a.floor())!=b)return;
        var entry=state.records.getCompound(key(a));
        if(a.boss() && attacker(event.getSource())!=null){
            for(var p:w.players()){
                if(!eligible(p,a) || !entry.getBoolean(p.getStringUUID()))continue;
                var player=Solarion.persisted(p);
                if(ForgeProgress.complete(player,a.layer())){
                    ForgeGear.reward(p,a.layer());
                    p.displayClientMessage(Component.translatable("message.solarion.forge_stage_"+(a.layer()+1)),true);
                }
                ForgeProgress.checkpoint(player,a.layer(),a.floor());
                Navigation.send(p);
            }
        }else if(!a.boss() && attacker(event.getSource())!=null && w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)){
            b.spawnAtLocation(new net.minecraft.world.item.ItemStack(ForgeGear.SHARD.get(),ForgingRules.DATA.battles().get(a.layer()).shards()));
        }
        var cooldown=new CompoundTag();
        cooldown.putLong("next",w.getGameTime()+(a.boss()?DATA.respawnTicks():ForgingRules.DATA.battles().get(a.layer()).respawn()));
        state.records.put(key(a),cooldown);
        state.setDirty();
    }

    static final class Body extends Monster {
        private VolcanoRules.Anchor anchor;
        private final List<net.minecraft.world.phys.Vec3> strikes=new ArrayList<>();
        private int nextCast,remaining;
        private boolean enraged;

        private void special(ServerLevel w){
            var rule=ForgingRules.DATA.battles().get(anchor.layer());
            if(!enraged && getHealth()<=getMaxHealth()*rule.health()){
                enraged=true;
                nextCast=0;
                w.playSound(null,blockPosition(),net.minecraft.sounds.SoundEvents.ANVIL_LAND,
                        net.minecraft.sounds.SoundSource.HOSTILE,.8f,.65f);
            }
            if(remaining==0){
                if(!(getTarget() instanceof ServerPlayer target) || !canAttack(target) || !hasLineOfSight(target)
                        || --nextCast>0)return;
                var targetPos=target.position();
                switch(anchor.layer()){
                    case 0 -> {
                        strikes.add(position());
                        if(enraged)strikes.add(targetPos);
                    }
                    case 1 -> {
                        // A row of hammer blows, crossing the locked target in phase two.
                        var axis=targetPos.subtract(position()).multiply(1,0,1).normalize().scale(rule.radius()*1.6);
                        strikes.add(targetPos);
                        strikes.add(targetPos.subtract(axis));
                        strikes.add(targetPos.add(axis));
                        if(enraged){
                            var side=axis.yRot((float)Math.PI/2);
                            strikes.add(targetPos.add(side));
                            strikes.add(targetPos.subtract(side));
                        }
                    }
                    case 2 -> {
                        for(var player:w.players())if(canAttack(player) && hasLineOfSight(player))strikes.add(player.position());
                        if(enraged)strikes.add(position());
                    }
                }
                remaining=enraged?rule.fastWindup():rule.windup();
                nextCast=(enraged?rule.fastDelay():rule.delay())-remaining;
                w.playSound(null,blockPosition(),net.minecraft.sounds.SoundEvents.FIRECHARGE_USE,
                        net.minecraft.sounds.SoundSource.HOSTILE,1,.7f);
            }
            getNavigation().stop();
            boolean impact=--remaining==0;
            if(remaining%4==0 || remaining==1){
                for(var center:strikes){
                    for(int i=0;i<24;i++){
                        double angle=i*Math.PI/12;
                        w.sendParticles(anchor.layer()==1?net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME:
                                net.minecraft.core.particles.ParticleTypes.FLAME,
                                center.x+Math.cos(angle)*rule.radius(),center.y+.16,center.z+Math.sin(angle)*rule.radius(),
                                1,0,impact?.6:0,0,impact?.07:0);
                    }
                }
            }
            if(!impact)return;
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            w.playSound(null,blockPosition(),net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,
                    net.minecraft.sounds.SoundSource.HOSTILE,.9f,1.3f);
            for(var player:w.players()){
                if(!canAttack(player) || !hasLineOfSight(player))continue;
                for(var center:strikes){
                    var delta=player.position().subtract(center);
                    if(Math.abs(delta.y)<=rule.radius() && delta.horizontalDistanceSqr()<=rule.radius()*rule.radius()){
                        player.hurt(damageSources().mobAttack(this),rule.damage());
                        break;
                    }
                }
            }
            strikes.clear();
        }
        @Override public boolean doHurtTarget(Entity target){
            return remaining==0 && super.doHurtTarget(target);
        }
        Body(EntityType<? extends Body> type,Level w){super(type,w);}
        @Override protected float getStandingEyeHeight(Pose pose,EntityDimensions size){
            var type=getType();
            if(type==TYPES_BY_LAYER.get(0).get())return 1.60f;
            if(type==TYPES_BY_LAYER.get(1).get())return 2.00f;
            if(type==TYPES_BY_LAYER.get(2).get())return 2.65f;
            if(type==TYPES_BY_LAYER.get(3).get())return 1.50f;
            if(type==TYPES_BY_LAYER.get(4).get())return 2.75f;
            if(type==TYPES_BY_LAYER.get(5).get())return 2.65f;
            return super.getStandingEyeHeight(pose,size);
        }
        @Override protected void registerGoals(){
            goalSelector.addGoal(1,new MeleeAttackGoal(this,1,true));
            targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
        }
        @Override public boolean canAttack(LivingEntity target){
            return super.canAttack(target) && target instanceof ServerPlayer p && anchor!=null && eligible(p,anchor);
        }
        @Override public boolean hurt(DamageSource source,float damage){
            if(anchor!=null && anchor.boss()){
                var p=attacker(source);
                if(p==null || !eligible(p,anchor))return false;
            }
            return super.hurt(source,damage);
        }
        @Override public void tick(){
            super.tick();
            if(anchor==null || !isAlive() || level().isClientSide)return;
            var base=anchor.floor();
            if(Math.abs(getY()-base.getY()-1)>DATA.verticalRange() ||
                    !base.closerToCenterThan(position(),DATA.leash())){
                strikes.clear();
                remaining=0;
                getNavigation().stop();
                teleportTo(base.getX()+.5,base.getY()+1,base.getZ()+.5);
                setDeltaMovement(0,0,0);
                fallDistance=0;
            }else if(anchor.boss())special((ServerLevel)level());
        }
    }
}