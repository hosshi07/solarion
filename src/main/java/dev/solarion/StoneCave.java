package dev.solarion;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;
import static dev.solarion.Cavern.CFG;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class StoneCave {
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Solarion.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Solarion.ID);
    private static final DeferredRegister<Feature<?>> FEATURES=DeferredRegister.create(ForgeRegistries.FEATURES,Solarion.ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Solarion.ID);
    private static final DeferredRegister<FluidType> KINDS=DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES,Solarion.ID);
    private static final DeferredRegister<Fluid> FLUIDS=DeferredRegister.create(ForgeRegistries.FLUIDS,Solarion.ID);

    static final RegistryObject<Block> SHALE=stone("pearl_shale",false), VEIN=stone("banded_shale",false), RUBBLE=stone("shale_scree",false);
    static final List<RegistryObject<Block>> GEMS=List.of(stone("pale_crystal",true),stone("azure_crystal",true),stone("violet_crystal",true));
    static final class Crystal extends GlassBlock {
        static final IntegerProperty TIP=IntegerProperty.create("tip",0,2);
        Crystal(Properties properties){
            super(properties);
            registerDefaultState(defaultBlockState().setValue(TIP,0));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
            builder.add(TIP);
        }
        @Override public boolean skipRendering(BlockState state,BlockState other,net.minecraft.core.Direction direction){
            return state.getValue(TIP)==0 && other.is(this) && other.getValue(TIP)==0;
        }
    }
    private static RegistryObject<Block> stone(String id,boolean crystal){
        var block=BLOCKS.register(id,()->crystal?new Crystal(BlockBehaviour.Properties.copy(Blocks.AMETHYST_BLOCK)
                .requiresCorrectToolForDrops().noOcclusion().emissiveRendering((state,view,pos)->true).lightLevel(s->CFG.crystalLight())):
                new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));
        ITEMS.register(id,()->new BlockItem(block.get(),new Item.Properties()));
        return block;
    }
    static final RegistryObject<FluidType> KIND=KINDS.register("aether",()->new FluidType(FluidType.Properties.create()
            .lightLevel(CFG.liquidLight()).canConvertToSource(false).density(1200).viscosity(1600)){
        @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer){
            consumer.accept(new IClientFluidTypeExtensions(){
                public ResourceLocation getStillTexture(){return Meadow.id("block/aether_still");}
                public ResourceLocation getFlowingTexture(){return Meadow.id("block/aether_flow");}
            });
        }
    });
    static final RegistryObject<ForgeFlowingFluid.Source> SOURCE=FLUIDS.register("aether",()->new ForgeFlowingFluid.Source(properties()));
    static final RegistryObject<ForgeFlowingFluid.Flowing> FLOW=FLUIDS.register("flowing_aether",()->new ForgeFlowingFluid.Flowing(properties()));
    static final RegistryObject<LiquidBlock> LIQUID=BLOCKS.register("aether",()->new LiquidBlock(SOURCE,
            BlockBehaviour.Properties.copy(Blocks.WATER).lightLevel(s->CFG.liquidLight())));
    static final RegistryObject<Item> BUCKET=ITEMS.register("aether_bucket",()->new BucketItem(SOURCE,new Item.Properties()
            .stacksTo(1).craftRemainder(Items.BUCKET)));
    static final RegistryObject<Item> BOTTLE=ITEMS.register("aether_bottle",()->new Item(new Item.Properties()));
    private static ForgeFlowingFluid.Properties properties(){
        return new ForgeFlowingFluid.Properties(KIND,SOURCE,FLOW).bucket(BUCKET).block(LIQUID);
    }

    @SubscribeEvent public static void bottle(PlayerInteractEvent.RightClickItem event){
        if(!event.getItemStack().is(Items.GLASS_BOTTLE)) return;
        var p=event.getEntity();
        var w=p.level();
        var hit=p.pick(p.getBlockReach(),1,true);
        if(!(hit instanceof net.minecraft.world.phys.BlockHitResult block) || hit.getType()!=HitResult.Type.BLOCK) return;
        BlockPos pos=block.getBlockPos();
        if(!w.getFluidState(pos).is(SOURCE.get()) || !w.mayInteract(p,pos) || !p.mayUseItemAt(pos,block.getDirection(),event.getItemStack())) return;
        if(!w.isClientSide && LIQUID.get().pickupBlock(w,pos,w.getBlockState(pos)).is(BUCKET.get())){
            p.setItemInHand(event.getHand(),ItemUtils.createFilledResult(event.getItemStack(),p,BOTTLE.get().getDefaultInstance()));
        }
        event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(w.isClientSide));
        event.setCanceled(true);
    }

    private static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES=
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES,Solarion.ID);
    static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> RESONANCE=
            PARTICLES.register("crystal_resonance",()->new net.minecraft.core.particles.SimpleParticleType(false));
    static final RegistryObject<EntityType<CrystalGolem>> GOLEM=TYPES.register("crystal_golem",()->
            EntityType.Builder.of(CrystalGolem::new,MobCategory.MONSTER).sized(3.2f,5.6f)
                    .clientTrackingRange(10).build(Meadow.id("crystal_golem").toString()));
    static final Map<String,RegistryObject<EntityType<Resident>>> MOBS=new LinkedHashMap<>();
    static void register(IEventBus bus){
        PARTICLES.register(bus);
        FEATURES.register("magic_stone_cave",Cavern::new);
        for(String id:List.of("mana_core","crystal_shell","pure_crystal","luminous_matrix","mana_concentrate"))
            ITEMS.register(id,()->new Item(new Item.Properties()));
        for(String element:List.of("nature","space","order","chaos")){
            for(String suffix:List.of("_essence","_prism")) ITEMS.register(element+suffix,()->new Item(new Item.Properties()));
            resident(element+"_elemental",false);
        }
        resident("shard_beetle",true);
        ITEMS.register("crystal_golem_spawn_egg",()->new ForgeSpawnEggItem(GOLEM,0x36284f,0xdb79ff,new Item.Properties()));
        BLOCKS.register(bus);ITEMS.register(bus);FEATURES.register(bus);TYPES.register(bus);KINDS.register(bus);FLUIDS.register(bus);
        bus.addListener(StoneCave::attributes);
        bus.addListener(StoneCave::placement);
    }

    private static void resident(String id,boolean beetle){
        var type=TYPES.register(id,()->EntityType.Builder.<Resident>of(Resident::new,MobCategory.MONSTER)
                .sized(beetle?1.1f:.8f,beetle?.85f:1.6f).build(Meadow.id(id).toString()));
        MOBS.put(id,type);
        ITEMS.register(id+"_spawn_egg",()->new ForgeSpawnEggItem(type,0x25336c,beetle?0xd18eff:0x74faff,new Item.Properties()));
    }
    private static void attributes(EntityAttributeCreationEvent event){
        event.put(GOLEM.get(),CrystalGolem.attributes());
        MOBS.forEach((id,type)->event.put(type.get(),Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH,id.equals("shard_beetle")?CFG.beastHealth():CFG.elementHealth())
                .add(Attributes.ATTACK_DAMAGE,CFG.damage()).add(Attributes.MOVEMENT_SPEED,CFG.speed()).build()));
    }
    private static void placement(SpawnPlacementRegisterEvent event){
        MOBS.values().forEach(type->event.register(type.get(),SpawnPlacements.Type.ON_GROUND,Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (kind,world,reason,pos,random)->world.getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL
                        && world.getBiome(pos).is(Cavern.KEY) && Mob.checkMobSpawnRules(kind,world,reason,pos,random),
                SpawnPlacementRegisterEvent.Operation.REPLACE));
    }
    static final class Resident extends Monster {
        Resident(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override protected void registerGoals(){
            goalSelector.addGoal(0,new FloatGoal(this));
            goalSelector.addGoal(1,new MeleeAttackGoal(this,1.1,false));
            goalSelector.addGoal(2,new WaterAvoidingRandomStrollGoal(this,1));
            goalSelector.addGoal(3,new LookAtPlayerGoal(this,Player.class,8));
            targetSelector.addGoal(1,new HurtByTargetGoal(this));
            targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
        }
    }
}
