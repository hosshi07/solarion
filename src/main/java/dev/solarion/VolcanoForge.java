package dev.solarion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.*;
import org.joml.Vector3f;
import static dev.solarion.VolcanoRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class VolcanoForge extends SavedData {
    private static final DeferredRegister<Feature<?>> FEATURES=DeferredRegister.create(ForgeRegistries.FEATURES,Solarion.ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Solarion.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Solarion.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Solarion.ID);

    private static RegistryObject<SoundEvent> sound(String name){
        return SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Solarion.ID,name)));
    }
    static final RegistryObject<SoundEvent> SFX_WEAPON_LAUNCH=sound("volcano_weapon_launch");
    static final RegistryObject<SoundEvent> SFX_HAMMER_SMASH=sound("volcano_hammer_smash");
    static final RegistryObject<SoundEvent> SFX_BEAST_ROAR=sound("volcano_beast_roar");
    static final RegistryObject<SoundEvent> SFX_ARSENAL_UNLEASH=sound("volcano_arsenal_unleash");

    static final List<RegistryObject<EntityType<Body>>> TYPES_BY_LAYER=List.of(
            mob("forge_upper",0.95f,2.05f),mob("forge_middle",1.30f,2.65f),mob("forge_deep",1.65f,3.60f),
            mob("forge_guardian_one",2.15f,2.35f),mob("forge_guardian_two",1.60f,4.15f),mob("furnace_heart",2.60f,4.75f));

    static final RegistryObject<EntityType<VolcanoWeaponEntity>> VOLCANO_WEAPON=TYPES.register("volcano_weapon",
            ()->EntityType.Builder.<VolcanoWeaponEntity>of(VolcanoWeaponEntity::new,MobCategory.MISC)
                    .sized(1.1f,1.1f).clientTrackingRange(10).updateInterval(1).fireImmune().noSave()
                    .build("solarion:volcano_weapon"));

    static final RegistryObject<EntityType<VolcanoHazardEntity>> VOLCANO_HAZARD=TYPES.register("volcano_hazard",
            ()->EntityType.Builder.<VolcanoHazardEntity>of(VolcanoHazardEntity::new,MobCategory.MISC)
                    .sized(0.8f,0.8f).clientTrackingRange(10).updateInterval(1).fireImmune().noSave()
                    .build("solarion:volcano_hazard"));

    // Action IDs synced to VolcanoClient for bespoke animations
    static final int ACT_NONE=VolcanoAttackRules.ACT_NONE;
    static final int ACT_UPPER_TOSS=VolcanoAttackRules.ACT_UPPER_TOSS, ACT_UPPER_SWEEP=VolcanoAttackRules.ACT_UPPER_SWEEP;
    static final int ACT_MID_SLAM=VolcanoAttackRules.ACT_MID_SLAM, ACT_MID_FAN=VolcanoAttackRules.ACT_MID_FAN;
    static final int ACT_DEEP_WAVE=VolcanoAttackRules.ACT_DEEP_WAVE, ACT_DEEP_SPIN=VolcanoAttackRules.ACT_DEEP_SPIN, ACT_DEEP_THRUST=VolcanoAttackRules.ACT_DEEP_THRUST;
    static final int ACT_BEAST_CHARGE=VolcanoAttackRules.ACT_BEAST_CHARGE, ACT_BEAST_BREATH=VolcanoAttackRules.ACT_BEAST_BREATH, ACT_BEAST_STOMP=VolcanoAttackRules.ACT_BEAST_STOMP;
    static final int ACT_SMITH_ANVIL=VolcanoAttackRules.ACT_SMITH_ANVIL, ACT_SMITH_WAVE=VolcanoAttackRules.ACT_SMITH_WAVE, ACT_SMITH_NOVA=VolcanoAttackRules.ACT_SMITH_NOVA;
    static final int ACT_HEART_SPEAR=VolcanoAttackRules.ACT_HEART_SPEAR, ACT_HEART_HAMMER=VolcanoAttackRules.ACT_HEART_HAMMER, ACT_HEART_SCISSOR=VolcanoAttackRules.ACT_HEART_SCISSOR, ACT_HEART_TEMPEST=VolcanoAttackRules.ACT_HEART_TEMPEST;

    /** Pure deterministic rotation so every tier uses all distinct moves even at 100% HP. */
    static int selectAction(int tier,int cycle,boolean enraged){
        return VolcanoAttackRules.selectAction(tier,cycle,enraged);
    }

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
        ITEMS.register("forge_upper_spawn_egg",()->new ForgeSpawnEggItem(TYPES_BY_LAYER.get(0),0x2B2524,0xE8722C,new Item.Properties()));
        ITEMS.register("forge_middle_spawn_egg",()->new ForgeSpawnEggItem(TYPES_BY_LAYER.get(1),0x38201E,0xFF9B3E,new Item.Properties()));
        ITEMS.register("forge_deep_spawn_egg",()->new ForgeSpawnEggItem(TYPES_BY_LAYER.get(2),0x1C1A24,0xFF5428,new Item.Properties()));
        ITEMS.register("forge_guardian_one_spawn_egg",()->new ForgeSpawnEggItem(TYPES_BY_LAYER.get(3),0x2E1410,0xFFB840,new Item.Properties()));
        ITEMS.register("forge_guardian_two_spawn_egg",()->new ForgeSpawnEggItem(TYPES_BY_LAYER.get(4),0x1B2834,0x68E4E0,new Item.Properties()));
        ITEMS.register("furnace_heart_spawn_egg",()->new ForgeSpawnEggItem(TYPES_BY_LAYER.get(5),0x2A0E14,0xFFF2AE,new Item.Properties()));
        TYPES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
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
        var center=DATA.center(base.getX(),base.getZ());
        int radius=DATA.deck(a,center)?DATA.shaft():DATA.activation();
        return p.isAlive() && !p.isSpectator() && p.level().dimension()==Level.OVERWORLD
                && Math.abs(p.getY()-base.getY()-1)<=DATA.verticalRange()
                && base.closerToCenterThan(p.position(),radius)
                && ForgeProgress.canEnter(Solarion.persisted(p),a.layer());
    }

    static boolean pedestal(ServerLevel w,BlockPos pos){
        return (w.getBlockState(pos).is(VolcanoBlocks.PEDESTAL.get()) ||
                w.getBlockState(pos).is(Blocks.CHISELED_POLISHED_BLACKSTONE))
                && w.getBlockState(pos.below()).is(Blocks.SHROOMLIGHT);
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
            if(w.getDifficulty()!=Difficulty.PEACEFUL)return false;
            body.discardDeployedWeapons();
            body.discard();
            return true;
        });
        if(w.getDifficulty()==Difficulty.PEACEFUL)return;
        var visited=new HashSet<BlockPos>();
        for(var p:w.players()){
            if(!p.isAlive() || p.isSpectator())continue;
            var c=DATA.center(p.getBlockX(),p.getBlockZ());
            if(Math.hypot(p.getX()-c.getX(),p.getZ()-c.getZ())>DATA.shaft()+DATA.activation() || !visited.add(c))continue;
            for(var a:DATA.encounters(c)){
                if(state.active.containsKey(a.floor()) || w.players().stream().noneMatch(user->eligible(user,a)))continue;
                state.spawn(w,a,false);
            }
        }
    }

    static VolcanoRules.Anchor revivalAnchor(ServerLevel w,BlockPos pos,Revival.Seal seal){
        if(w.dimension()!=Level.OVERWORLD)return null;
        var state=get(w);
        for(var a:DATA.anchors(DATA.center(pos.getX(),pos.getZ()))){
            if(!a.boss() || !TYPES_BY_LAYER.get(a.layer()+3).getId().toString().equals(seal.boss())
                    || !seal.nearby(pos,a.floor()) || state.active.containsKey(a.floor()))continue;
            var entry=state.records.getCompound(key(a));
            if(a.defeated(entry))return a;
        }
        return null;
    }
    static boolean restoreBoss(ServerPlayer p,Revival.Seal seal){
        var w=p.serverLevel();
        var a=revivalAnchor(w,p.blockPosition(),seal);
        if(a==null || !eligible(p,a))return false;
        var state=get(w);
        if(w.getDifficulty()==Difficulty.PEACEFUL)return false;
        return state.spawn(w,a,true);
    }

    private boolean spawn(ServerLevel w,VolcanoRules.Anchor a,boolean revival){
        var pos=a.floor();
        var entry=records.getCompound(key(a));
        if(revival ? !a.defeated(entry) : !a.available(entry,w.getGameTime()))return false;
        var center=DATA.center(pos.getX(),pos.getZ());
        boolean deck=DATA.deck(a,center);
        var marker=deck?DATA.guardian(center,a.layer()):pos;
        if(!w.hasChunkAt(marker) || !pedestal(w,marker))return false;

        var body=TYPES_BY_LAYER.get(a.layer()+(a.boss()?3:0)).get().create(w);
        if(body==null)return false;
        body.anchor=a;
        if(entry.getFloat("hp")>0)body.setHealth(entry.getFloat("hp"));
        body.setPersistenceRequired();
        for(int attempt=0;attempt<=DATA.spawnAttempts();attempt++){
            // Pre-deck volcanos can still use the original marked landings.
            var floor=attempt==DATA.spawnAttempts()?marker:DATA.candidate(a,center,w.random);
            if(!canPlace(w,body,floor))continue;
            if(!w.addFreshEntity(body))return false;
            active.put(pos,body);
            if(revival){
                records.remove(key(a));
                setDirty();
            }
            return true;
        }
        return false;
    }

    private static boolean canPlace(ServerLevel w,Body body,BlockPos floor){
        int pad=(int)Math.ceil(body.getBbWidth()/2);
        if(!w.hasChunksAt(floor.offset(-pad,0,-pad),floor.offset(pad,0,pad)))return false;
        var block=w.getBlockState(floor);
        if(!(block.is(VolcanoBlocks.BRICK.get()) || block.is(VolcanoBlocks.GRATE.get())
                || block.is(VolcanoBlocks.GLASS.get()) || block.is(VolcanoBlocks.CORE.get())
                || block.is(VolcanoBlocks.BASALT.get()) || block.is(VolcanoBlocks.SCORIA.get())
                || block.is(Blocks.POLISHED_BLACKSTONE_BRICKS) || block.is(Blocks.BLACKSTONE)
                || pedestal(w,floor)))return false;
        body.moveTo(floor.getX()+.5,floor.getY()+1,floor.getZ()+.5,w.random.nextFloat()*360,0);
        var box=body.getBoundingBox();
        for(var p:BlockPos.betweenClosed(BlockPos.containing(box.minX,floor.getY(),box.minZ),
                BlockPos.containing(box.maxX,floor.getY(),box.maxZ))){
            var support=w.getBlockState(p);
            if(!support.isFaceSturdy(w,p,net.minecraft.core.Direction.UP) || support.is(Blocks.MAGMA_BLOCK)
                    || !support.getFluidState().isEmpty())return false;
        }
        return w.noCollision(body) && !w.containsAnyLiquid(box)
                && w.getEntitiesOfClass(LivingEntity.class,box,LivingEntity::isAlive).isEmpty();
    }

    private static boolean inCombatRange(ServerPlayer player,Body body){
        return eligible(player,body.anchor) || player.isAlive() && !player.isSpectator()
                && player.level()==body.level() && Math.abs(player.getY()-body.getY())<=DATA.verticalRange()
                && player.distanceToSqr(body)<=DATA.activation()*DATA.activation()
                && ForgeProgress.canEnter(Solarion.persisted(player),body.anchor.layer());
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void hit(LivingDamageEvent event){
        if(!(event.getEntity() instanceof Body b) || b.anchor==null || !b.anchor.boss() ||
                !(b.level() instanceof ServerLevel w) || event.getAmount()<=0)return;
        var a=b.anchor;
        var p=attacker(event.getSource());
        if(p==null || !inCombatRange(p,b)){ event.setCanceled(true);return; }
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
        if(!(event.getEntity() instanceof Body b) || !(b.level() instanceof ServerLevel w))return;
        b.discardDeployedWeapons();
        if(b.anchor==null)return;
        var state=get(w);
        var a=b.anchor;
        if(state.active.get(a.floor())!=b)return;
        var entry=state.records.getCompound(key(a));
        if(a.boss() && attacker(event.getSource())!=null){
            for(var p:w.players()){
                if(!inCombatRange(p,b) || !entry.getBoolean(p.getStringUUID()))continue;
                var player=Solarion.persisted(p);
                if(ForgeProgress.complete(player,a.layer())){
                    ForgeGear.reward(p,a.layer());
                    p.displayClientMessage(Component.translatable("message.solarion.forge_stage_"+(a.layer()+1)),true);
                }else if(a.layer()==2 && w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)){
                    p.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(
                            ForgeGear.TROPHIES.get(2).get(),ForgingRules.DATA.repeatCore()));
                }
                ForgeProgress.checkpoint(player,a.layer(),a.floor());
                Navigation.send(p);
            }
        }else if(!a.boss() && attacker(event.getSource())!=null && w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)){
            var drops=ForgingRules.DATA;
            if(a.layer()==0)b.spawnAtLocation(new net.minecraft.world.item.ItemStack(ForgeGear.TROPHIES.get(0).get(),drops.fangDrop()));
            if(w.random.nextDouble()<drops.catalystDrop())b.spawnAtLocation(ForgeGear.CATALYST.get());
            b.spawnAtLocation(new net.minecraft.world.item.ItemStack(ForgeGear.SHARD.get(),ForgingRules.DATA.battles().get(a.layer()).shards()));
        }
        var cooldown=new CompoundTag();
        if(a.boss())cooldown.putBoolean("defeated",true);
        else cooldown.putLong("next",w.getGameTime()+ForgingRules.DATA.battles().get(a.layer()).respawn());
        state.records.put(key(a),cooldown);
        state.setDirty();
    }

    private static List<LivingEntity> targetsInBox(ServerLevel w,Body owner,AABB box){
        return w.getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive() && !e.isSpectator() && owner.canAttack(e));
    }

    // -----------------------------------------------------------------------
    // 1. VOLCANO FORGE MOB BODY — All 6 tiers with bespoke attack kits
    // -----------------------------------------------------------------------
    static final class Body extends Monster {
        private static final EntityDataAccessor<Integer> ACTION_ID=SynchedEntityData.defineId(Body.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_TICKS=SynchedEntityData.defineId(Body.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTION_MAX=SynchedEntityData.defineId(Body.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Boolean> ENRAGED=SynchedEntityData.defineId(Body.class,EntityDataSerializers.BOOLEAN);
        private static final EntityDataAccessor<Integer> DEPLOYED_MASK=SynchedEntityData.defineId(Body.class,EntityDataSerializers.INT);

        private VolcanoRules.Anchor anchor;
        private int actionCd=18;
        private int actionCycle=0;
        private Vec3 lockedDir=new Vec3(0,0,1);
        private Vec3 lockedPos=Vec3.ZERO;
        private final List<Vec3> strikes=new ArrayList<>();
        private final Set<UUID> dashHit=new HashSet<>();
        private final List<VolcanoWeaponEntity> deployedWeapons=new ArrayList<>();

        Body(EntityType<? extends Body> type,Level w){super(type,w);}

        @Override protected void defineSynchedData(){
            super.defineSynchedData();
            entityData.define(ACTION_ID,ACT_NONE);
            entityData.define(ACTION_TICKS,0);
            entityData.define(ACTION_MAX,1);
            entityData.define(ENRAGED,false);
            entityData.define(DEPLOYED_MASK,0);
        }

        int actionId(){return entityData.get(ACTION_ID);}
        int actionTicks(){return entityData.get(ACTION_TICKS);}
        int actionMax(){return Math.max(1,entityData.get(ACTION_MAX));}
        boolean isEnraged(){return entityData.get(ENRAGED);}
        int deployedMask(){return entityData.get(DEPLOYED_MASK);}

        int tier(){
            var t=getType();
            for(int i=0;i<TYPES_BY_LAYER.size();i++)if(TYPES_BY_LAYER.get(i).get()==t)return i;
            return 0;
        }

        private float baseDmg(){
            return (float)getAttributeValue(Attributes.ATTACK_DAMAGE);
        }

        private void startAction(int id,int duration,int cooldown){
            entityData.set(ACTION_ID,id);
            entityData.set(ACTION_MAX,Math.max(1,duration));
            entityData.set(ACTION_TICKS,duration);
            actionCd=cooldown;
        }

        private void clearAction(){
            entityData.set(ACTION_ID,ACT_NONE);
            entityData.set(ACTION_TICKS,0);
            entityData.set(ACTION_MAX,1);
            strikes.clear();
            dashHit.clear();
        }

        void setWeaponDeployed(int slot,boolean deployed){
            int mask=deployedMask();
            int bit=1<<slot;
            int next=deployed?(mask|bit):(mask&~bit);
            if(next!=mask)entityData.set(DEPLOYED_MASK,next);
        }

        void discardDeployedWeapons(){
            for(var w:deployedWeapons)if(!w.isRemoved())w.discard();
            deployedWeapons.clear();
            entityData.set(DEPLOYED_MASK,0);
        }

        private void trackWeapon(VolcanoWeaponEntity w,int slot){
            deployedWeapons.removeIf(Entity::isRemoved);
            deployedWeapons.add(w);
            setWeaponDeployed(slot,true);
        }

        private void spawnHazard(ServerLevel w,int kind,int variant,Vec3 pos,Vec3 vel,Vec3 target,
                                 float dmg,float radius,int windup,int life){
            var hz=VOLCANO_HAZARD.get().create(w);
            if(hz==null)return;
            hz.setup(getUUID(),kind,variant,vel,target,dmg,radius,windup,life);
            hz.moveTo(pos.x,pos.y,pos.z,getYRot(),0f);
            w.addFreshEntity(hz);
        }

        private void spawnWeapon(ServerLevel w,int slot,int mode,Vec3 start,Vec3 target,Vec3 flank,
                                 float dmg,float radius,int windup,int activeTicks,double speed){
            var wp=VOLCANO_WEAPON.get().create(w);
            if(wp==null)return;
            wp.setup(this,slot,mode,start,target,flank,dmg,radius,windup,activeTicks,speed);
            wp.moveTo(start.x,start.y,start.z,getYRot(),0f);
            if(w.addFreshEntity(wp))trackWeapon(wp,slot);
        }

        private void tickCombat(ServerLevel w){
            int t=tier();
            deployedWeapons.removeIf(Entity::isRemoved);
            // Check Phase 2 enrage for Guardians & Furnace Heart
            if(t>=3 && !isEnraged()){
                var battle=ForgingRules.DATA.battles().get(t-3);
                if(getHealth()<=getMaxHealth()*battle.health()){
                    entityData.set(ENRAGED,true);
                    actionCd=0;
                    w.playSound(null,blockPosition(),t==3?SFX_BEAST_ROAR.get():
                            (t==5?SFX_ARSENAL_UNLEASH.get():SoundEvents.ANVIL_LAND),
                            SoundSource.HOSTILE,1.4f,t==4?0.65f:0.85f);
                    w.sendParticles(t==4?ParticleTypes.SOUL_FIRE_FLAME:ParticleTypes.LAVA,
                            getX(),getY()+getBbHeight()*0.5,getZ(),28,1.2,1.0,1.2,0.18);
                }
            }
            if(actionId()>ACT_NONE){
                int rem=actionTicks()-1;
                entityData.set(ACTION_TICKS,Math.max(0,rem));
                tickActiveAction(w,t,actionId(),rem,actionMax());
                if(rem<=0)clearAction();
                return;
            }
            if(actionCd>0){actionCd--;return;}
            LivingEntity target=getTarget();
            if(target==null || !target.isAlive() || !canAttack(target) || !hasLineOfSight(target))return;

            double dist=distanceTo(target);
            Vec3 toT=target.position().subtract(position());
            Vec3 hDir=new Vec3(toT.x,0,toT.z);
            if(hDir.lengthSqr()>1e-6)hDir=hDir.normalize();else hDir=getLookAngle().multiply(1,0,1).normalize();
            lockedDir=hDir;
            lockedPos=target.position();
            getLookControl().setLookAt(target,40f,40f);

            switch(t){
                case 0 -> startUpper(w,dist);
                case 1 -> startMiddle(w,dist);
                case 2 -> startDeep(w,dist);
                case 3 -> startBeast(w,dist);
                case 4 -> startSmith(w,target,dist);
                default -> startFurnaceHeart(w,target,dist);
            }
        }

        private void releaseWeaponSlots(int slotMask){
            deployedWeapons.removeIf(wp->{
                if(wp.isRemoved())return true;
                if((slotMask&(1<<wp.slot()))!=0){
                    wp.discard();
                    return true;
                }
                return false;
            });
        }

        // ---- Tier 0: Ash Forge Soldier (forge_upper) ----
        private void startUpper(ServerLevel w,double dist){
            var cfg=VolcanoAttackRules.DATA.upper();
            int pick=selectAction(0,actionCycle++,isEnraged());
            if(pick==ACT_UPPER_TOSS){
                startAction(ACT_UPPER_TOSS,cfg.tossWindup(),cfg.tossCooldown());
                w.playSound(null,blockPosition(),SoundEvents.FIRECHARGE_USE,SoundSource.HOSTILE,0.85f,1.05f);
            }else{
                startAction(ACT_UPPER_SWEEP,cfg.sweepWindup(),cfg.sweepCooldown());
                w.playSound(null,blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.HOSTILE,0.95f,0.85f);
            }
        }

        // ---- Tier 1: Molten Warhammer Heavy (forge_middle) ----
        private void startMiddle(ServerLevel w,double dist){
            var cfg=VolcanoAttackRules.DATA.middle();
            int pick=selectAction(1,actionCycle++,isEnraged());
            if(pick==ACT_MID_SLAM){
                startAction(ACT_MID_SLAM,cfg.slamWindup(),cfg.slamCooldown());
                w.playSound(null,blockPosition(),SoundEvents.ANVIL_PLACE,SoundSource.HOSTILE,0.9f,0.7f);
            }else{
                startAction(ACT_MID_FAN,cfg.fanWindup(),cfg.fanCooldown());
                w.playSound(null,blockPosition(),SoundEvents.BLAZE_SHOOT,SoundSource.HOSTILE,1.0f,0.82f);
            }
        }

        // ---- Tier 2: Deep Hellfire Juggernaut (forge_deep) ----
        private void startDeep(ServerLevel w,double dist){
            var cfg=VolcanoAttackRules.DATA.deep();
            int pick=selectAction(2,actionCycle++,isEnraged());
            if(pick==ACT_DEEP_WAVE){
                startAction(ACT_DEEP_WAVE,cfg.waveWindup(),cfg.waveCooldown());
                w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,0.9f,0.95f);
            }else if(pick==ACT_DEEP_SPIN){
                startAction(ACT_DEEP_SPIN,cfg.spinWindup(),cfg.spinCooldown());
                w.playSound(null,blockPosition(),SoundEvents.FIRECHARGE_USE,SoundSource.HOSTILE,1.1f,0.62f);
            }else{
                dashHit.clear();
                startAction(ACT_DEEP_THRUST,cfg.thrustWindup()+cfg.thrustDashTicks(),cfg.thrustCooldown());
                w.playSound(null,blockPosition(),SFX_WEAPON_LAUNCH.get(),SoundSource.HOSTILE,1.05f,0.85f);
            }
        }

        // ---- Tier 3: First Guardian — Magma Beast (forge_guardian_one) ----
        private void startBeast(ServerLevel w,double dist){
            var cfg=VolcanoAttackRules.DATA.guardianOne();
            var rule=ForgingRules.DATA.battles().get(0);
            boolean p2=isEnraged();
            int pick=selectAction(3,actionCycle++,p2);
            if(pick==ACT_BEAST_CHARGE){
                dashHit.clear();
                if(dist<3.6)setDeltaMovement(-lockedDir.x*0.42,0.16,-lockedDir.z*0.42);
                int total=cfg.chargeWindup()+cfg.chargeDashTicks();
                startAction(ACT_BEAST_CHARGE,total,p2?(int)(cfg.chargeCooldown()*0.75):cfg.chargeCooldown());
                w.playSound(null,blockPosition(),SFX_BEAST_ROAR.get(),SoundSource.HOSTILE,1.45f,0.95f);
            }else if(pick==ACT_BEAST_BREATH){
                int total=cfg.breathWindup()+cfg.breathActiveTicks();
                startAction(ACT_BEAST_BREATH,total,p2?(int)(cfg.breathCooldown()*0.78):cfg.breathCooldown());
                w.playSound(null,blockPosition(),SFX_BEAST_ROAR.get(),SoundSource.HOSTILE,1.25f,0.75f);
            }else{
                strikes.clear();
                strikes.add(position());
                if(p2)strikes.add(lockedPos);
                int wind=p2?rule.fastWindup():rule.windup();
                int delay=Math.max(wind+18,Math.min(48,p2?rule.fastDelay():rule.delay()));
                startAction(ACT_BEAST_STOMP,wind,delay-wind);
                w.playSound(null,blockPosition(),SoundEvents.RAVAGER_ROAR,SoundSource.HOSTILE,1.2f,0.7f);
            }
        }

        // ---- Tier 4: Second Guardian — Ancient Blacksmith Spirit (forge_guardian_two) ----
        private void startSmith(ServerLevel w,LivingEntity target,double dist){
            var cfg=VolcanoAttackRules.DATA.guardianTwo();
            var rule=ForgingRules.DATA.battles().get(1);
            boolean p2=isEnraged();
            int pick=selectAction(4,actionCycle++,p2);
            if(pick==ACT_SMITH_ANVIL){
                var axis=lockedDir.scale(rule.radius()*1.75);
                var pts=new ArrayList<Vec3>();
                pts.add(lockedPos);
                pts.add(lockedPos.subtract(axis));
                pts.add(lockedPos.add(axis));
                if(p2){
                    var side=axis.yRot((float)Math.PI/2);
                    pts.add(lockedPos.add(side));
                    pts.add(lockedPos.subtract(side));
                }
                int wind=p2?rule.fastWindup():rule.windup();
                int delay=Math.max(wind+20,Math.min(50,p2?rule.fastDelay():rule.delay()));
                for(var pt:pts){
                    spawnHazard(w,VolcanoHazardEntity.KIND_SOUL_ANVIL_RING,1,pt,Vec3.ZERO,pt,
                            rule.damage(),(float)rule.radius(),wind,wind+14);
                }
                startAction(ACT_SMITH_ANVIL,wind,delay-wind);
                w.playSound(null,blockPosition(),SoundEvents.ANVIL_LAND,SoundSource.HOSTILE,1.2f,1.25f);
            }else if(pick==ACT_SMITH_WAVE){
                startAction(ACT_SMITH_WAVE,cfg.waveWindup(),p2?(int)(cfg.waveCooldown()*0.78):cfg.waveCooldown());
                w.playSound(null,blockPosition(),SFX_WEAPON_LAUNCH.get(),SoundSource.HOSTILE,1.1f,1.15f);
            }else{
                startAction(ACT_SMITH_NOVA,cfg.novaWindup(),p2?(int)(cfg.novaCooldown()*0.78):cfg.novaCooldown());
                w.playSound(null,blockPosition(),SoundEvents.BEACON_ACTIVATE,SoundSource.HOSTILE,1.15f,1.35f);
            }
        }

        // ---- Tier 5: Grand Boss — Furnace Heart (4 Floating Forged Weapons!) ----
        private void startFurnaceHeart(ServerLevel w,LivingEntity target,double dist){
            var cfg=VolcanoAttackRules.DATA.furnaceHeart();
            boolean p2=isEnraged();
            int pick=selectAction(5,actionCycle++,p2);
            Vec3 chest=position().add(0,2.4,0);
            Vec3 tCenter=target.getBoundingBox().getCenter();
            if(pick==ACT_HEART_TEMPEST){
                discardDeployedWeapons();
                int total=cfg.tempestWindup()+cfg.tempestActiveTicks();
                startAction(ACT_HEART_TEMPEST,total,cfg.tempestCooldown());
                w.playSound(null,blockPosition(),SFX_ARSENAL_UNLEASH.get(),SoundSource.HOSTILE,2.0f,1.0f);
                float dmg=baseDmg()*(float)cfg.tempestDamageMult();
                for(int slot=0;slot<4;slot++){
                    spawnWeapon(w,slot,VolcanoWeaponEntity.MODE_ORBIT_SWEEP,chest,target.position(),
                            new Vec3(cfg.tempestMaxRadius(),slot,0),dmg,2.2f,cfg.tempestWindup(),cfg.tempestActiveTicks(),0.0);
                }
            }else if(pick==ACT_HEART_SPEAR){
                // Move 1: Molten Spear Barrage (weapon_4 rockets; Phase 2 adds weapon_1 staggered lance!)
                releaseWeaponSlots(p2?0b1001:0b1000);
                int wind=p2?cfg.spearFastWindup():cfg.spearWindup();
                startAction(ACT_HEART_SPEAR,wind+8,p2?(int)(cfg.spearCooldown()*0.76):cfg.spearCooldown());
                Vec3 side=lockedDir.yRot((float)Math.PI/2);
                Vec3 start4=chest.add(side.scale(2.8)).add(0,0.6,0);
                spawnWeapon(w,3,VolcanoWeaponEntity.MODE_SPEAR_LANCE,start4,tCenter,Vec3.ZERO,
                        baseDmg()*(float)cfg.spearDamageMult(),1.55f,wind,26,cfg.spearSpeed());
                if(p2){
                    Vec3 start1=chest.subtract(side.scale(2.8)).add(0,0.8,0);
                    spawnWeapon(w,0,VolcanoWeaponEntity.MODE_SPEAR_LANCE,start1,tCenter,Vec3.ZERO,
                            baseDmg()*(float)(cfg.spearDamageMult()*0.95),1.55f,wind+9,26,cfg.spearSpeed()*1.05);
                }
                w.playSound(null,blockPosition(),SFX_WEAPON_LAUNCH.get(),SoundSource.HOSTILE,1.45f,1.0f);
            }else if(pick==ACT_HEART_HAMMER){
                // Move 2: Anvil Hammer Meteor (weapon_3 soars above target and crashes down!)
                releaseWeaponSlots(0b0100);
                int wind=p2?cfg.hammerFastWindup():cfg.hammerWindup();
                startAction(ACT_HEART_HAMMER,wind+14,p2?(int)(cfg.hammerCooldown()*0.78):cfg.hammerCooldown());
                var rule=ForgingRules.DATA.battles().get(2);
                Vec3 dropTop=target.position().add(0,cfg.hammerDropHeight(),0);
                spawnWeapon(w,2,VolcanoWeaponEntity.MODE_HAMMER_DROP,dropTop,target.position(),Vec3.ZERO,
                        Math.max(rule.damage(),baseDmg()*(float)cfg.hammerDamageMult()),(float)rule.radius()+0.6f,
                        wind,18,0.0);
                w.playSound(null,blockPosition(),SoundEvents.ANVIL_PLACE,SoundSource.HOSTILE,1.4f,0.65f);
            }else{
                // Move 3: Twin Greatsword Scissor Cross (weapon_1 & weapon_2 flank left/right & cross!)
                releaseWeaponSlots(0b0011);
                int wind=p2?cfg.scissorFastWindup():cfg.scissorWindup();
                startAction(ACT_HEART_SCISSOR,wind+12,p2?(int)(cfg.scissorCooldown()*0.78):cfg.scissorCooldown());
                Vec3 side=lockedDir.yRot((float)Math.PI/2);
                Vec3 pL=tCenter.add(side.scale(cfg.scissorFlankDist())).add(0,0.4,0);
                Vec3 pR=tCenter.subtract(side.scale(cfg.scissorFlankDist())).add(0,0.4,0);
                float dmg=baseDmg()*(float)cfg.scissorDamageMult();
                spawnWeapon(w,0,VolcanoWeaponEntity.MODE_SWORD_SCISSOR,pL,tCenter,pR,dmg,1.9f,wind,14,0.0);
                spawnWeapon(w,1,VolcanoWeaponEntity.MODE_SWORD_SCISSOR,pR,tCenter,pL,dmg,1.9f,wind,14,0.0);
                w.playSound(null,blockPosition(),SFX_WEAPON_LAUNCH.get(),SoundSource.HOSTILE,1.45f,0.78f);
            }
        }

        private void tickActiveAction(ServerLevel w,int t,int act,int rem,int max){
            int elapsed=max-rem;
            switch(t){
                case 0 -> {
                    var cfg=VolcanoAttackRules.DATA.upper();
                    getNavigation().stop();
                    if(act==ACT_UPPER_TOSS && rem==0){
                        Vec3 from=getEyePosition().add(lockedDir.scale(0.6));
                        Vec3 vel=lockedDir.scale(cfg.tossSpeed()).add(0,0.22,0);
                        spawnHazard(w,VolcanoHazardEntity.KIND_EMBER_BOLT,0,from,vel,lockedPos,
                                baseDmg()*(float)cfg.tossDamageMult(),0.95f,0,40);
                        w.playSound(null,blockPosition(),SoundEvents.BLAZE_SHOOT,SoundSource.HOSTILE,0.9f,1.2f);
                    }else if(act==ACT_UPPER_SWEEP && rem==0){
                        swing(InteractionHand.MAIN_HAND);
                        w.sendParticles(ParticleTypes.FLAME,getX()+lockedDir.x*1.8,getY()+1.1,getZ()+lockedDir.z*1.8,16,1.1,0.4,1.1,0.06);
                        w.sendParticles(ParticleTypes.SMOKE,getX()+lockedDir.x*1.8,getY()+1.1,getZ()+lockedDir.z*1.8,10,0.9,0.4,0.9,0.04);
                        for(var p:targetsInBox(w,this,getBoundingBox().inflate(cfg.sweepRadius()))){
                            Vec3 d=p.position().subtract(position());
                            if(d.horizontalDistance()<=cfg.sweepRadius() && d.multiply(1,0,1).normalize().dot(lockedDir)>0.2){
                                p.hurt(damageSources().mobAttack(this),baseDmg()*(float)cfg.sweepDamageMult());
                                p.setSecondsOnFire(2);
                            }
                        }
                    }
                }
                case 1 -> {
                    var cfg=VolcanoAttackRules.DATA.middle();
                    getNavigation().stop();
                    if(act==ACT_MID_SLAM){
                        if(rem%4==0){
                            Vec3 c=position().add(lockedDir.scale(1.8));
                            for(int i=0;i<16;i++){
                                double a=i*Math.PI/8;
                                w.sendParticles(ParticleTypes.FLAME,c.x+Math.cos(a)*cfg.slamRadius(),c.y+0.15,c.z+Math.sin(a)*cfg.slamRadius(),1,0,0,0,0);
                            }
                        }
                        if(rem==0){
                            swing(InteractionHand.MAIN_HAND);
                            Vec3 c=position().add(lockedDir.scale(1.8));
                            w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,1.0f,1.2f);
                            w.sendParticles(ParticleTypes.LAVA,c.x,c.y+0.5,c.z,14,cfg.slamRadius()*0.4,0.3,cfg.slamRadius()*0.4,0.12);
                            for(var p:targetsInBox(w,this,new AABB(c,c).inflate(cfg.slamRadius(),2.5,cfg.slamRadius()))){
                                if(p.position().subtract(c).horizontalDistance()<=cfg.slamRadius()){
                                    p.hurt(damageSources().mobAttack(this),baseDmg()*(float)cfg.slamDamageMult());
                                    p.push(lockedDir.x*0.75,0.35,lockedDir.z*0.75);
                                }
                            }
                        }
                    }else if(act==ACT_MID_FAN && rem==0){
                        Vec3 from=getEyePosition().add(lockedDir.scale(0.8));
                        int cnt=cfg.fanCount();
                        for(int i=0;i<cnt;i++){
                            float ang=(float)Math.toRadians(-cfg.fanSpreadDeg()*0.5+cfg.fanSpreadDeg()*i/Math.max(1,cnt-1));
                            Vec3 d=lockedDir.yRot(ang);
                            spawnHazard(w,VolcanoHazardEntity.KIND_EMBER_BOLT,0,from,d.scale(cfg.fanSpeed()).add(0,0.20,0),
                                    lockedPos,baseDmg()*(float)cfg.fanDamageMult(),0.9f,0,42);
                        }
                    }
                }
                case 2 -> {
                    var cfg=VolcanoAttackRules.DATA.deep();
                    getNavigation().stop();
                    if(act==ACT_DEEP_WAVE && rem==0){
                        swing(InteractionHand.MAIN_HAND);
                        w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,1.15f,0.95f);
                        int life=(int)Math.ceil(cfg.waveRange()/cfg.waveSpeed());
                        spawnHazard(w,VolcanoHazardEntity.KIND_MAGMA_WAVE,0,position().add(lockedDir.scale(1.4)),
                                lockedDir.scale(cfg.waveSpeed()),lockedPos,
                                baseDmg()*(float)cfg.waveDamageMult(),1.9f,0,life);
                    }else if(act==ACT_DEEP_SPIN && rem==0){
                        swing(InteractionHand.MAIN_HAND);
                        w.playSound(null,blockPosition(),SoundEvents.GENERIC_EXPLODE,SoundSource.HOSTILE,1.0f,1.05f);
                        w.sendParticles(ParticleTypes.LAVA,getX(),getY()+1.2,getZ(),22,cfg.spinRadius()*0.45,0.5,cfg.spinRadius()*0.45,0.16);
                        for(int i=0;i<24;i++){
                            double a=i*Math.PI/12;
                            w.sendParticles(ParticleTypes.FLAME,getX()+Math.cos(a)*cfg.spinRadius(),getY()+1.0,
                                    getZ()+Math.sin(a)*cfg.spinRadius(),1,0,0.08,0,0.05);
                        }
                        for(var p:targetsInBox(w,this,getBoundingBox().inflate(cfg.spinRadius()))){
                            Vec3 d=p.position().subtract(position());
                            if(d.horizontalDistance()<=cfg.spinRadius()){
                                p.hurt(damageSources().mobAttack(this),baseDmg()*(float)cfg.spinDamageMult());
                                p.setSecondsOnFire(3);
                                Vec3 n=d.multiply(1,0,1).normalize();
                                p.push(n.x*0.95,0.32,n.z*0.95);
                            }
                        }
                    }else if(act==ACT_DEEP_THRUST){
                        if(elapsed<cfg.thrustWindup()){
                            if(rem%3==0)w.sendParticles(ParticleTypes.FLAME,getX(),getY()+1.1,getZ(),4,0.5,0.5,0.5,0.04);
                        }else{
                            setDeltaMovement(lockedDir.x*cfg.thrustSpeed(),getDeltaMovement().y,lockedDir.z*cfg.thrustSpeed());
                            w.sendParticles(ParticleTypes.LAVA,getX()+lockedDir.x*1.2,getY()+1.2,getZ()+lockedDir.z*1.2,4,0.35,0.35,0.35,0.06);
                            for(var p:targetsInBox(w,this,getBoundingBox().inflate(1.25))){
                                if(dashHit.add(p.getUUID())){
                                    p.hurt(damageSources().mobAttack(this),baseDmg()*(float)cfg.thrustDamageMult());
                                    p.setSecondsOnFire(3);
                                    p.push(lockedDir.x*1.1,0.35,lockedDir.z*1.1);
                                }
                            }
                            if(rem==0){
                                swing(InteractionHand.MAIN_HAND);
                                w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,1.0f,1.1f);
                            }
                        }
                    }
                }
                case 3 -> {
                    var cfg=VolcanoAttackRules.DATA.guardianOne();
                    var rule=ForgingRules.DATA.battles().get(0);
                    if(act==ACT_BEAST_CHARGE){
                        if(elapsed<cfg.chargeWindup()){
                            getNavigation().stop();
                            if(rem%4==0)w.sendParticles(ParticleTypes.LAVA,getX(),getY()+0.4,getZ(),4,0.8,0.2,0.8,0.05);
                        }else{
                            setDeltaMovement(lockedDir.x*cfg.chargeSpeed(),getDeltaMovement().y,lockedDir.z*cfg.chargeSpeed());
                            w.sendParticles(ParticleTypes.FLAME,getX(),getY()+0.5,getZ(),6,0.7,0.3,0.7,0.04);
                            for(var p:targetsInBox(w,this,getBoundingBox().inflate(0.95))){
                                if(dashHit.add(p.getUUID())){
                                    p.hurt(damageSources().mobAttack(this),baseDmg()*(float)cfg.chargeDamageMult());
                                    p.setSecondsOnFire(3);
                                    p.push(lockedDir.x*1.2,0.45,lockedDir.z*1.2);
                                }
                            }
                        }
                    }else if(act==ACT_BEAST_BREATH){
                        getNavigation().stop();
                        if(elapsed>=cfg.breathWindup()){
                            Vec3 mouth=getEyePosition().add(lockedDir.scale(1.3)).add(0,-0.25,0);
                            double cosLim=Math.cos(Math.toRadians(cfg.breathHalfAngleDeg()));
                            for(int i=0;i<7;i++){
                                Vec3 spray=lockedDir.yRot((float)((random.nextDouble()-0.5)*Math.toRadians(cfg.breathHalfAngleDeg()*1.6)));
                                w.sendParticles(i%3==0?ParticleTypes.LAVA:ParticleTypes.FLAME,mouth.x,mouth.y,mouth.z,
                                        1,spray.x*0.35,(random.nextDouble()-0.3)*0.12,spray.z*0.35,0.28);
                            }
                            if(elapsed%4==0){
                                for(var p:targetsInBox(w,this,getBoundingBox().inflate(cfg.breathRange()))){
                                    Vec3 d=p.position().subtract(position());
                                    double hLen=d.horizontalDistance();
                                    if(hLen<=cfg.breathRange() && hLen>0.1 && d.multiply(1,0,1).normalize().dot(lockedDir)>=cosLim){
                                        p.hurt(damageSources().mobAttack(this),baseDmg()*(float)cfg.breathTickDamageMult());
                                        p.setSecondsOnFire(3);
                                    }
                                }
                            }
                        }
                    }else if(act==ACT_BEAST_STOMP){
                        getNavigation().stop();
                        if(rem%4==0 || rem==1){
                            for(var c:strikes){
                                for(int i=0;i<24;i++){
                                    double a=i*Math.PI/12;
                                    w.sendParticles(ParticleTypes.FLAME,c.x+Math.cos(a)*rule.radius(),c.y+0.16,c.z+Math.sin(a)*rule.radius(),
                                            1,0,rem==0?0.6:0,0,rem==0?0.07:0);
                                }
                            }
                        }
                        if(rem==0){
                            swing(InteractionHand.MAIN_HAND);
                            w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,1.4f,0.75f);
                            for(var p:targetsInBox(w,this,new AABB(position(),position()).inflate(24))){
                                for(var c:strikes){
                                    var delta=p.position().subtract(c);
                                    if(Math.abs(delta.y)<=rule.radius() && delta.horizontalDistanceSqr()<=rule.radius()*rule.radius()){
                                        p.hurt(damageSources().mobAttack(this),rule.damage());
                                        p.setSecondsOnFire(3);
                                        break;
                                    }
                                }
                            }
                            float[] waveAngles=isEnraged()?new float[]{-52f,-26f,0f,26f,52f}:new float[]{-28f,0f,28f};
                            for(float ang:waveAngles){
                                Vec3 d=lockedDir.yRot((float)Math.toRadians(ang));
                                spawnHazard(w,VolcanoHazardEntity.KIND_MAGMA_WAVE,0,position().add(d.scale(1.8)),
                                        d.scale(0.68),lockedPos,rule.damage()*0.8f,1.8f,0,18);
                            }
                            strikes.clear();
                        }
                    }
                }
                case 4 -> {
                    var cfg=VolcanoAttackRules.DATA.guardianTwo();
                    getNavigation().stop();
                    if(act==ACT_SMITH_WAVE && rem==0){
                        swing(InteractionHand.MAIN_HAND);
                        w.playSound(null,blockPosition(),SoundEvents.SOUL_ESCAPE,SoundSource.HOSTILE,1.3f,0.85f);
                        int cnt=cfg.waveCount();
                        for(int i=0;i<cnt;i++){
                            float ang=(float)Math.toRadians(-cfg.waveSpreadDeg()*0.5+cfg.waveSpreadDeg()*i/Math.max(1,cnt-1));
                            Vec3 d=lockedDir.yRot(ang);
                            spawnHazard(w,VolcanoHazardEntity.KIND_MAGMA_WAVE,1,position().add(d.scale(1.6)),
                                    d.scale(0.75),lockedPos,baseDmg()*(float)cfg.waveDamageMult(),1.8f,0,(int)Math.ceil(cfg.waveRange()/0.75));
                        }
                    }else if(act==ACT_SMITH_NOVA && rem==0){
                        swing(InteractionHand.MAIN_HAND);
                        w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,1.2f,1.3f);
                        for(int i=0;i<32;i++){
                            double a=i*Math.PI/16;
                            w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX()+Math.cos(a)*cfg.novaRadius()*0.5,getY()+1.1,
                                    getZ()+Math.sin(a)*cfg.novaRadius()*0.5,1,Math.cos(a)*0.3,0.05,Math.sin(a)*0.3,0.2);
                        }
                        for(var p:targetsInBox(w,this,getBoundingBox().inflate(cfg.novaRadius()))){
                            Vec3 d=p.position().subtract(position());
                            if(d.horizontalDistance()<=cfg.novaRadius()){
                                p.hurt(damageSources().mobAttack(this),baseDmg()*(float)cfg.novaDamageMult());
                                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,50,0));
                                Vec3 n=d.multiply(1,0,1).normalize();
                                p.push(n.x*1.1,0.35,n.z*1.1);
                            }
                        }
                        // Emit 4 outward soul ember bolts + graceful backstep glide away from melee pressure
                        Vec3 from=getEyePosition().add(0,-0.3,0);
                        for(int i=0;i<4;i++){
                            Vec3 d=lockedDir.yRot(i*Mth.HALF_PI+0.39f);
                            spawnHazard(w,VolcanoHazardEntity.KIND_EMBER_BOLT,1,from,d.scale(0.72).add(0,0.14,0),
                                    lockedPos,baseDmg()*0.65f,0.95f,0,34);
                        }
                        setDeltaMovement(-lockedDir.x*0.72,0.22,-lockedDir.z*0.72);
                    }
                }
                default -> {
                    // Furnace Heart weapons run autonomously via VolcanoWeaponEntity; Tempest finale fires 4 (or 8 in P2) magma waves!
                    getNavigation().stop();
                    if(act==ACT_HEART_TEMPEST && rem==0){
                        var cfg=VolcanoAttackRules.DATA.furnaceHeart();
                        w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,1.8f,0.72f);
                        int waves=isEnraged()?8:4;
                        for(int i=0;i<waves;i++){
                            Vec3 d=new Vec3(1,0,0).yRot(i*Mth.TWO_PI/waves+(isEnraged()?0.39f:0f));
                            spawnHazard(w,VolcanoHazardEntity.KIND_MAGMA_WAVE,0,position().add(d.scale(2.4)),
                                    d.scale(0.82),position(),baseDmg()*(float)cfg.tempestWaveDamageMult(),2.2f,0,22);
                        }
                    }
                }
            }
        }

        @Override public boolean doHurtTarget(Entity target){
            return actionId()==ACT_NONE && super.doHurtTarget(target);
        }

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
            if(DebugItems.hostile(this,target))return true;
            return super.canAttack(target) && (anchor==null || (target instanceof ServerPlayer p && inCombatRange(p,this)));
        }
        @Override public boolean hurt(DamageSource source,float damage){
            if(anchor!=null && anchor.boss() && !DebugItems.hostile(this,source.getEntity())){
                var p=attacker(source);
                if(p==null || !inCombatRange(p,this))return false;
            }
            return super.hurt(source,damage);
        }
        @Override public void tick(){
            super.tick();
            if(!isAlive() || level().isClientSide)return;
            tickCombat((ServerLevel)level());
        }
    }

    // -----------------------------------------------------------------------
    // 2. FLOATING FORGED WEAPON ENTITY — Furnace Heart's 4 live combat weapons!
    // -----------------------------------------------------------------------
    static final class VolcanoWeaponEntity extends Entity {
        static final int MODE_SPEAR_LANCE=0;
        static final int MODE_HAMMER_DROP=1;
        static final int MODE_SWORD_SCISSOR=2;
        static final int MODE_ORBIT_SWEEP=3;
        static final int MODE_PLAYER_ARMS_RAIN=4;

        static final DustParticleOptions MAGMA_DUST=new DustParticleOptions(new Vector3f(1.0f,0.44f,0.12f),1.4f);
        static final DustParticleOptions WHITE_HOT_DUST=new DustParticleOptions(new Vector3f(1.0f,0.92f,0.62f),1.3f);

        private static final EntityDataAccessor<Integer> OWNER_ID=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> SLOT=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> MODE=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> TARGET_ID=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> WINDUP=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> ACTIVE=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> RADIUS=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> SX=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> SY=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> SZ=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> TX=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> TY=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> TZ=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> FX=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> FY=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> FZ=SynchedEntityData.defineId(VolcanoWeaponEntity.class,EntityDataSerializers.FLOAT);

        private UUID ownerUuid;
        private float damage=18f;
        private double speed=1.5;
        private int fireSeconds=4;
        private Vec3 flightDir=null;
        private double traveled=0.0;
        private boolean impacted=false;
        private boolean shakeSent=false;
        private final Set<UUID> hitOnce=new HashSet<>();
        private final Map<UUID,Integer> orbitHitTick=new HashMap<>();

        VolcanoWeaponEntity(EntityType<? extends VolcanoWeaponEntity> type,Level level){
            super(type,level);
            this.noPhysics=true;
            this.noCulling=true;
        }

        void setup(Body owner,int slot,int mode,Vec3 start,Vec3 target,Vec3 flank,
                   float dmg,float radius,int windup,int activeTicks,double speed){
            this.ownerUuid=owner.getUUID();
            this.damage=dmg;
            this.speed=speed;
            entityData.set(OWNER_ID,owner.getId());
            entityData.set(SLOT,Mth.clamp(slot,0,3));
            entityData.set(MODE,mode);
            entityData.set(TARGET_ID,-1);
            entityData.set(AGE,0);
            entityData.set(WINDUP,Math.max(1,windup));
            entityData.set(ACTIVE,Math.max(1,activeTicks));
            entityData.set(RADIUS,radius);
            entityData.set(SX,(float)start.x);entityData.set(SY,(float)start.y);entityData.set(SZ,(float)start.z);
            entityData.set(TX,(float)target.x);entityData.set(TY,(float)target.y);entityData.set(TZ,(float)target.z);
            entityData.set(FX,(float)flank.x);entityData.set(FY,(float)flank.y);entityData.set(FZ,(float)flank.z);
        }

        private boolean coreRain;
        void setupPlayerArmsRain(ServerPlayer owner,int slot,int targetId,Vec3 start,Vec3 aimPos,
                                 float dmg,float radius,int windup,int activeTicks,double speed,int fireSeconds){
            this.ownerUuid=owner.getUUID();
            this.damage=dmg;
            this.speed=speed;
            this.fireSeconds=fireSeconds;
            this.coreRain=ForgeGear.core(ForgeGear.wand(owner));
            this.flightDir=null;
            this.traveled=0.0;
            Vec3 dir=aimPos.subtract(start);
            if(dir.lengthSqr()<1e-5)dir=owner.getLookAngle();
            if(dir.lengthSqr()<1e-5)dir=new Vec3(0,0,1);else dir=dir.normalize();
            entityData.set(OWNER_ID,owner.getId());
            entityData.set(SLOT,Math.floorMod(slot,4));
            entityData.set(MODE,MODE_PLAYER_ARMS_RAIN);
            entityData.set(TARGET_ID,targetId);
            entityData.set(AGE,0);
            entityData.set(WINDUP,Math.max(1,windup));
            entityData.set(ACTIVE,Math.max(1,activeTicks));
            entityData.set(RADIUS,radius);
            entityData.set(SX,(float)start.x);entityData.set(SY,(float)start.y);entityData.set(SZ,(float)start.z);
            entityData.set(TX,(float)aimPos.x);entityData.set(TY,(float)aimPos.y);entityData.set(TZ,(float)aimPos.z);
            entityData.set(FX,(float)dir.x);entityData.set(FY,(float)dir.y);entityData.set(FZ,(float)dir.z);
        }

        int ownerEntityId(){return entityData.get(OWNER_ID);}
        int slot(){return entityData.get(SLOT);}
        int mode(){return entityData.get(MODE);}
        int targetId(){return entityData.get(TARGET_ID);}
        int ageTicks(){return entityData.get(AGE);}
        int windupTicks(){return Math.max(1,entityData.get(WINDUP));}
        int activeTicks(){return Math.max(1,entityData.get(ACTIVE));}
        float hitRadius(){return entityData.get(RADIUS);}
        Vec3 startPos(){return new Vec3(entityData.get(SX),entityData.get(SY),entityData.get(SZ));}
        Vec3 targetPos(){return new Vec3(entityData.get(TX),entityData.get(TY),entityData.get(TZ));}
        Vec3 flankPos(){return new Vec3(entityData.get(FX),entityData.get(FY),entityData.get(FZ));}

        @Override protected void defineSynchedData(){
            entityData.define(OWNER_ID,-1);entityData.define(SLOT,0);entityData.define(MODE,0);entityData.define(TARGET_ID,-1);
            entityData.define(AGE,0);entityData.define(WINDUP,20);entityData.define(ACTIVE,16);entityData.define(RADIUS,2.0f);
            entityData.define(SX,0f);entityData.define(SY,0f);entityData.define(SZ,0f);
            entityData.define(TX,0f);entityData.define(TY,0f);entityData.define(TZ,0f);
            entityData.define(FX,0f);entityData.define(FY,0f);entityData.define(FZ,0f);
        }

        @Override public AABB getBoundingBoxForCulling(){return super.getBoundingBoxForCulling().inflate(10.0);}
        @Override public boolean isPickable(){return false;}
        @Override public boolean shouldRenderAtSqrDistance(double distSqr){return distSqr<96.0*96.0;}

        @Override public void remove(RemovalReason reason){
            super.remove(reason);
            if(!level().isClientSide && mode()!=MODE_PLAYER_ARMS_RAIN && level().getEntity(ownerEntityId()) instanceof Body owner){
                owner.setWeaponDeployed(slot(),false);
            }
        }

        @Override public void tick(){
            super.tick();
            if(level().isClientSide){clientTick();return;}
            if(!(level() instanceof ServerLevel w))return;
            if(mode()==MODE_PLAYER_ARMS_RAIN){tickPlayerArmsRain(w);return;}
            Body owner=w.getEntity(ownerEntityId()) instanceof Body b?b:null;
            if(owner==null || !owner.isAlive()){discard();return;}
            int age=ageTicks()+1;
            entityData.set(AGE,age);
            int wind=windupTicks(), act=activeTicks();

            switch(mode()){
                case MODE_SPEAR_LANCE -> {
                    Vec3 st=startPos(), tgt=targetPos();
                    Vec3 dir=tgt.subtract(st);
                    if(dir.lengthSqr()<1e-5)dir=new Vec3(0,0,1);else dir=dir.normalize();
                    if(age<=wind){
                        setPos(st.x,st.y,st.z);
                        if(age==wind)w.playSound(null,blockPosition(),SFX_WEAPON_LAUNCH.get(),SoundSource.HOSTILE,1.6f,1.25f);
                    }else{
                        double d=(age-wind)*speed;
                        Vec3 p=st.add(dir.scale(d));
                        setPos(p.x,p.y,p.z);
                        w.sendParticles(MAGMA_DUST,p.x,p.y,p.z,4,0.2,0.2,0.2,0.02);
                        for(var pl:targetsInBox(w,owner,new AABB(p,p).inflate(hitRadius()))){
                            if(hitOnce.add(pl.getUUID())){
                                pl.hurt(owner.damageSources().mobAttack(owner),damage);
                                pl.setSecondsOnFire(3);
                                pl.push(dir.x*0.95,0.25,dir.z*0.95);
                            }
                        }
                        BlockPos bp=BlockPos.containing(p);
                        if(age>=wind+act || (!w.getBlockState(bp).getCollisionShape(w,bp).isEmpty() && d>3.0)){
                            w.sendParticles(ParticleTypes.LAVA,p.x,p.y,p.z,12,0.5,0.5,0.5,0.12);
                            discard();
                        }
                    }
                }
                case MODE_HAMMER_DROP -> {
                    Vec3 st=startPos(), tgt=targetPos();
                    if(age<=wind){
                        float hover=(float)(Math.sin(age*0.25)*0.35);
                        setPos(st.x,st.y+hover,st.z);
                    }else if(age<=wind+6){
                        float u=(age-wind)/6.0f;
                        double y=Mth.lerp(u*u,st.y,tgt.y+0.8);
                        setPos(tgt.x,y,tgt.z);
                        if(age==wind+6 && !impacted){
                            impacted=true;
                            w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,2.0f,0.78f);
                            w.sendParticles(ParticleTypes.EXPLOSION_EMITTER,tgt.x,tgt.y+0.5,tgt.z,2,0.6,0.3,0.6,0.0);
                            w.sendParticles(ParticleTypes.LAVA,tgt.x,tgt.y+0.6,tgt.z,28,hitRadius()*0.5,0.4,hitRadius()*0.5,0.18);
                            for(var pl:targetsInBox(w,owner,new AABB(tgt,tgt).inflate(hitRadius(),3.0,hitRadius()))){
                                Vec3 delta=pl.position().subtract(tgt);
                                if(delta.horizontalDistance()<=hitRadius()){
                                    pl.hurt(owner.damageSources().mobAttack(owner),damage);
                                    pl.setSecondsOnFire(4);
                                    Vec3 n=delta.multiply(1,0,1);
                                    if(n.lengthSqr()>1e-4)n=n.normalize();
                                    pl.push(n.x*1.25,0.65,n.z*1.25);
                                }
                            }
                            if(owner.isEnraged()){
                                for(int i=0;i<4;i++){
                                    Vec3 d=new Vec3(1,0,0).yRot(i*Mth.HALF_PI);
                                    owner.spawnHazard(w,VolcanoHazardEntity.KIND_MAGMA_WAVE,0,tgt.add(d.scale(1.6)),
                                            d.scale(0.76),tgt,damage*0.72f,1.9f,0,18);
                                }
                            }
                        }
                    }else if(age>=wind+act){
                        discard();
                    }
                }
                case MODE_SWORD_SCISSOR -> {
                    Vec3 st=startPos(), end=flankPos();
                    if(age<=wind){
                        setPos(st.x,st.y+Math.sin(age*0.25)*0.25,st.z);
                        if(age==wind)w.playSound(null,blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.HOSTILE,1.6f,0.62f);
                    }else{
                        float u=Mth.clamp((age-wind)/(float)act,0f,1f);
                        // Arc sharply inward right through target center then out the far flank!
                        Vec3 mid=targetPos().add(0,0.2,0);
                        Vec3 inv=st.scale((1-u)*(1-u)).add(mid.scale(2*(1-u)*u)).add(end.scale(u*u));
                        setPos(inv.x,inv.y,inv.z);
                        w.sendParticles(WHITE_HOT_DUST,inv.x,inv.y,inv.z,3,0.25,0.25,0.25,0.03);
                        for(var pl:targetsInBox(w,owner,new AABB(inv,inv).inflate(hitRadius()))){
                            if(hitOnce.add(pl.getUUID())){
                                pl.hurt(owner.damageSources().mobAttack(owner),damage);
                                pl.setSecondsOnFire(3);
                                Vec3 push=end.subtract(st).normalize();
                                pl.push(push.x*0.9,0.28,push.z*0.9);
                            }
                        }
                        if(u>=1f)discard();
                    }
                }
                default -> { // MODE_ORBIT_SWEEP — 4-weapon blazing tempest wheel!
                    Vec3 c=owner.position().add(0,2.2,0);
                    float maxR=(float)flankPos().x;
                    int slotIdx=slot();
                    if(age<=wind){
                        float u=age/(float)wind;
                        double r=Mth.lerp(u,2.4,4.2);
                        double a=slotIdx*Mth.HALF_PI+age*0.09;
                        setPos(c.x+Math.cos(a)*r,c.y+Math.sin(a*2.0)*0.3,c.z+Math.sin(a)*r);
                    }else{
                        float u=Mth.clamp((age-wind)/(float)act,0f,1f);
                        double r=2.8+Math.sin(u*Math.PI)*(maxR-2.8);
                        double a=slotIdx*Mth.HALF_PI+wind*0.09+(age-wind)*0.22;
                        Vec3 p=new Vec3(c.x+Math.cos(a)*r,c.y-0.5+Math.sin(u*Math.PI)*0.4,c.z+Math.sin(a)*r);
                        setPos(p.x,p.y,p.z);
                        w.sendParticles(MAGMA_DUST,p.x,p.y,p.z,2,0.2,0.2,0.2,0.02);
                        for(var pl:targetsInBox(w,owner,new AABB(p,p).inflate(hitRadius()))){
                            if(age-orbitHitTick.getOrDefault(pl.getUUID(),-99)>=12){
                                orbitHitTick.put(pl.getUUID(),age);
                                pl.hurt(owner.damageSources().mobAttack(owner),damage);
                                pl.setSecondsOnFire(3);
                                Vec3 out=pl.position().subtract(c).multiply(1,0,1).normalize();
                                pl.push(out.x*0.9,0.28,out.z*0.9);
                            }
                        }
                        if(u>=1f)discard();
                    }
                }
            }
        }

        private void tickPlayerArmsRain(ServerLevel w){
            ServerPlayer owner=ownerUuid!=null?w.getServer().getPlayerList().getPlayer(ownerUuid):null;
            if(owner==null || !owner.isAlive() || owner.level()!=w){discard();return;}
            int age=ageTicks()+1;
            entityData.set(AGE,age);
            int wind=windupTicks(), act=activeTicks();
            int tid=targetId();
            LivingEntity target=tid>=0 && w.getEntity(tid) instanceof LivingEntity le && le.isAlive()?le:null;
            Vec3 aim=target!=null?target.position().add(0,target.getBbHeight()*0.55,0):targetPos();
            if(target!=null){
                entityData.set(TX,(float)aim.x);entityData.set(TY,(float)aim.y);entityData.set(TZ,(float)aim.z);
            }
            if(age<=wind){
                Vec3 st=startPos();
                double bob=Math.sin(age*0.45+slot())*0.12;
                setPos(st.x,st.y+bob,st.z);
                Vec3 dir=aim.subtract(st);
                if(dir.lengthSqr()>1e-4){
                    dir=dir.normalize();
                    entityData.set(FX,(float)dir.x);entityData.set(FY,(float)dir.y);entityData.set(FZ,(float)dir.z);
                }
                if(age==wind){
                    w.playSound(null,blockPosition(),SFX_WEAPON_LAUNCH.get(),SoundSource.PLAYERS,0.65f,1.25f+slot()*0.06f);
                }
                return;
            }
            Vec3 cur=position();
            Vec3 dir=target!=null?aim.subtract(cur):(flightDir!=null?flightDir:aim.subtract(startPos()));
            if(dir.lengthSqr()<1e-5)dir=flankPos();
            if(dir.lengthSqr()<1e-5)dir=new Vec3(0,0,1);else dir=dir.normalize();
            flightDir=dir;
            entityData.set(FX,(float)dir.x);entityData.set(FY,(float)dir.y);entityData.set(FZ,(float)dir.z);
            Vec3 next=cur.add(dir.scale(speed));
            traveled+=speed;
            setPos(next.x,next.y,next.z);
            float r=hitRadius();
            var hits=w.getEntitiesOfClass(LivingEntity.class,
                    new AABB(next,next).inflate(r),
                    e->BranchRuntime.enemy(owner,e));
            if(!hits.isEmpty()){
                hits.sort(Comparator.comparingDouble(e->e.distanceToSqr(next)));
                LivingEntity victim=hits.get(0);
                // Explicitly clear invulnerability frames so multiple Arms Rain blades can multi-hit!
                victim.invulnerableTime=0;
                float dealt=AffinityScaling.damage(owner,victim,PlayerData.Affinity.NATURE,damage);
                victim.hurt(owner.damageSources().indirectMagic(owner,owner),dealt);
                victim.setSecondsOnFire(fireSeconds);
                Vec3 hp=victim.position().add(0,victim.getBbHeight()*0.5,0);
                if(coreRain)FurnaceCore.flash(owner,hp,"core_guard");
                w.sendParticles(ParticleTypes.LAVA,hp.x,hp.y,hp.z,4,0.2,0.2,0.2,0.08);
                w.playSound(null,hp.x,hp.y,hp.z,SoundEvents.FIRECHARGE_USE,SoundSource.PLAYERS,0.55f,1.2f);
                discard();
                return;
            }
            BlockPos bp=BlockPos.containing(next);
            if(age>=wind+act || (traveled>1.2 && !w.getBlockState(bp).getCollisionShape(w,bp).isEmpty())){
                if(coreRain)FurnaceCore.flash(owner,next,"core_guard");
                discard();
            }
        }

        private void clientTick(){
            int age=ageTicks();
            int wind=windupTicks();
            if(mode()==MODE_HAMMER_DROP && age>=wind+6 && !shakeSent){
                shakeSent=true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->CastleStage3Client.triggerCameraShake(position(),1.8f));
            }else if(mode()==MODE_ORBIT_SWEEP && slot()==0 && age>=wind+activeTicks()-1 && !shakeSent){
                shakeSent=true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->CastleStage3Client.triggerCameraShake(position(),2.3f));
            }
            if(age%2==0 && age>wind){
                level().addParticle(ParticleTypes.FLAME,getX(),getY(),getZ(),0,0.03,0);
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag){}
        @Override protected void addAdditionalSaveData(CompoundTag tag){}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    }

    // -----------------------------------------------------------------------
    // 3. VOLCANO HAZARD ENTITY — Ember Bolts, Magma/Soul Waves, Soul Anvil Drops
    // -----------------------------------------------------------------------
    static final class VolcanoHazardEntity extends Entity {
        static final int KIND_EMBER_BOLT=0;
        static final int KIND_MAGMA_WAVE=1;
        static final int KIND_SOUL_ANVIL_RING=2;
        static final int KIND_PLAYER_ERUPTION=3;

        private static final EntityDataAccessor<Integer> KIND=SynchedEntityData.defineId(VolcanoHazardEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> VARIANT=SynchedEntityData.defineId(VolcanoHazardEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(VolcanoHazardEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> WINDUP=SynchedEntityData.defineId(VolcanoHazardEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Integer> LIFE=SynchedEntityData.defineId(VolcanoHazardEntity.class,EntityDataSerializers.INT);
        private static final EntityDataAccessor<Float> RADIUS=SynchedEntityData.defineId(VolcanoHazardEntity.class,EntityDataSerializers.FLOAT);

        private UUID ownerUuid;
        private Vec3 vel=Vec3.ZERO;
        private float damage=10f;
        private int hitInterval=12;
        private int fireSeconds=4;
        private boolean impacted=false;
        private final Set<UUID> hitOnce=new HashSet<>();

        VolcanoHazardEntity(EntityType<? extends VolcanoHazardEntity> type,Level level){
            super(type,level);
            this.noPhysics=true;
            this.noCulling=true;
        }

        void setup(UUID ownerUuid,int kind,int variant,Vec3 vel,Vec3 target,float dmg,float radius,int windup,int life){
            this.ownerUuid=ownerUuid;
            this.vel=vel;
            this.damage=dmg;
            entityData.set(KIND,kind);
            entityData.set(VARIANT,variant);
            entityData.set(AGE,0);
            entityData.set(WINDUP,windup);
            entityData.set(LIFE,Math.max(2,life));
            entityData.set(RADIUS,radius);
        }

        void setupPlayerEruption(UUID ownerUuid,float dmg,float radius,int windup,int life,int hitInterval,int fireSeconds){
            this.ownerUuid=ownerUuid;
            this.vel=Vec3.ZERO;
            this.damage=dmg;
            this.hitInterval=Math.max(1,hitInterval);
            this.fireSeconds=Math.max(1,fireSeconds);
            entityData.set(KIND,KIND_PLAYER_ERUPTION);
            entityData.set(VARIANT,0);
            entityData.set(AGE,0);
            entityData.set(WINDUP,Math.max(0,windup));
            entityData.set(LIFE,Math.max(2,life));
            entityData.set(RADIUS,radius);
        }

        int kind(){return entityData.get(KIND);}
        int variant(){return entityData.get(VARIANT);}
        int ageTicks(){return entityData.get(AGE);}
        int windupTicks(){return entityData.get(WINDUP);}
        int lifeTicks(){return Math.max(2,entityData.get(LIFE));}
        float hitRadius(){return entityData.get(RADIUS);}

        @Override protected void defineSynchedData(){
            entityData.define(KIND,0);entityData.define(VARIANT,0);entityData.define(AGE,0);
            entityData.define(WINDUP,0);entityData.define(LIFE,24);entityData.define(RADIUS,1.2f);
        }

        @Override public AABB getBoundingBoxForCulling(){return super.getBoundingBoxForCulling().inflate(4.0);}
        @Override public boolean isPickable(){return false;}
        @Override public boolean shouldRenderAtSqrDistance(double distSqr){return distSqr<80.0*80.0;}

        @Override public void tick(){
            super.tick();
            if(level().isClientSide){
                if(kind()==KIND_EMBER_BOLT){
                    level().addParticle(ParticleTypes.FLAME,getX(),getY(),getZ(),0,0.02,0);
                }else if(kind()==KIND_MAGMA_WAVE && tickCount%2==0){
                    level().addParticle(variant()==1?ParticleTypes.SOUL_FIRE_FLAME:ParticleTypes.LAVA,
                            getX(),getY()+0.35,getZ(),0,0.08,0);
                }else if(kind()==KIND_PLAYER_ERUPTION && ageTicks()>=windupTicks() && tickCount%4==0){
                    double ox=(level().random.nextDouble()-0.5)*hitRadius()*1.1;
                    double oz=(level().random.nextDouble()-0.5)*hitRadius()*1.1;
                    level().addParticle(ParticleTypes.FLAME,getX()+ox,getY()+0.25,getZ()+oz,0,0.18,0);
                }
                return;
            }
            if(!(level() instanceof ServerLevel w))return;
            int age=ageTicks()+1;
            entityData.set(AGE,age);
            if(kind()==KIND_PLAYER_ERUPTION){
                int wind=windupTicks();
                if(age>=wind && (age-wind)%hitInterval==0){
                    ServerPlayer owner=ownerUuid!=null?w.getServer().getPlayerList().getPlayer(ownerUuid):null;
                    if(owner!=null && owner.isAlive() && owner.level()==w){
                        float r=hitRadius();
                        var box=new AABB(getX()-r,getY()-0.6,getZ()-r,getX()+r,getY()+3.6,getZ()+r);
                        for(var e:w.getEntitiesOfClass(LivingEntity.class,box,t->BranchRuntime.enemy(owner,t))){
                            double dx=e.getX()-getX(),dz=e.getZ()-getZ();
                            if(dx*dx+dz*dz<=r*r){
                                float hitDmg=AffinityScaling.damage(owner,e,PlayerData.Affinity.NATURE,damage);
                                e.hurt(owner.damageSources().indirectMagic(owner,owner),hitDmg);
                                e.setSecondsOnFire(fireSeconds);
                            }
                        }
                    }
                }
                if(age>=lifeTicks())discard();
                return;
            }
            Body owner=ownerUuid!=null && w.getEntity(ownerUuid) instanceof Body b?b:null;

            if(kind()==KIND_EMBER_BOLT){
                vel=vel.add(0,-0.032,0);
                Vec3 next=position().add(vel);
                setPos(next.x,next.y,next.z);
                if(owner!=null){
                    for(var pl:targetsInBox(w,owner,new AABB(next,next).inflate(hitRadius()))){
                        pl.hurt(owner.damageSources().mobAttack(owner),damage);
                        pl.setSecondsOnFire(2);
                        w.sendParticles(ParticleTypes.FLAME,next.x,next.y,next.z,10,0.3,0.3,0.3,0.08);
                        discard();
                        return;
                    }
                }
                BlockPos bp=BlockPos.containing(next);
                if(age>=lifeTicks() || !w.getBlockState(bp).getCollisionShape(w,bp).isEmpty()){
                    w.sendParticles(variant()==1?ParticleTypes.SOUL_FIRE_FLAME:ParticleTypes.LAVA,next.x,next.y,next.z,6,0.25,0.25,0.25,0.08);
                    discard();
                }
            }else if(kind()==KIND_MAGMA_WAVE){
                Vec3 next=position().add(vel);
                setPos(next.x,next.y,next.z);
                if(owner!=null){
                    for(var pl:targetsInBox(w,owner,new AABB(next,next).inflate(hitRadius(),2.4,hitRadius()))){
                        if(hitOnce.add(pl.getUUID())){
                            pl.hurt(owner.damageSources().mobAttack(owner),damage);
                            if(variant()==1)pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,45,0));
                            else pl.setSecondsOnFire(3);
                            Vec3 n=vel.multiply(1,0,1);
                            if(n.lengthSqr()>1e-4)n=n.normalize();
                            pl.push(n.x*0.75,0.35,n.z*0.75);
                        }
                    }
                }
                if(age>=lifeTicks())discard();
            }else{
                // KIND_SOUL_ANVIL_RING
                int wind=windupTicks();
                if(age>=wind && !impacted){
                    impacted=true;
                    w.playSound(null,blockPosition(),SFX_HAMMER_SMASH.get(),SoundSource.HOSTILE,1.1f,1.2f);
                    w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX(),getY()+0.4,getZ(),22,hitRadius()*0.4,0.35,hitRadius()*0.4,0.12);
                    if(owner!=null){
                        for(var pl:targetsInBox(w,owner,new AABB(position(),position()).inflate(hitRadius(),2.8,hitRadius()))){
                            if(pl.position().subtract(position()).horizontalDistance()<=hitRadius()){
                                pl.hurt(owner.damageSources().mobAttack(owner),damage);
                                pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,50,0));
                            }
                        }
                    }
                }
                if(age>=lifeTicks())discard();
            }
        }

        @Override protected void readAdditionalSaveData(CompoundTag tag){}
        @Override protected void addAdditionalSaveData(CompoundTag tag){}
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    }
}
