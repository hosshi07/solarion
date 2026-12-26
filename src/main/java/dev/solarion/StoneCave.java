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
    static final RegistryObject<Item> RADIANT_VIOLET_CORE=ITEMS.register("radiant_violet_core",RadiantVioletCoreItem::new);
    static final RegistryObject<Item> CRYSTAL_GOLEM_GAUNTLET=ITEMS.register("crystal_golem_gauntlet",CrystalGolemGauntletItem::new);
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
        private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> CAST_TICKS =
                net.minecraft.network.syncher.SynchedEntityData.defineId(Resident.class,
                        net.minecraft.network.syncher.EntityDataSerializers.INT);
        private static final net.minecraft.core.particles.DustParticleOptions[] MOTIF_DUST = {
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.95f, 0.14f, 0.30f), 0.95f), // 0: Chaos
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.42f, 0.85f, 1.00f), 0.95f), // 1: Space
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.36f, 0.95f, 0.44f), 0.95f), // 2: Nature
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1.00f, 0.88f, 0.34f), 0.95f)  // 3: Order
        };

        private int orbCooldown = 40;
        private int cachedElemIdx = -2;

        Resident(EntityType<? extends Monster> type, Level level) {
            super(type, level);
            this.orbCooldown = 40 + this.random.nextInt(40);
        }

        int elementIndex() {
            if (cachedElemIdx == -2) {
                var key = EntityType.getKey(getType());
                String path = key != null ? key.getPath() : "";
                cachedElemIdx = switch (path) {
                    case "chaos_elemental" -> 0;
                    case "space_elemental" -> 1;
                    case "nature_elemental" -> 2;
                    case "order_elemental" -> 3;
                    default -> -1;
                };
            }
            return cachedElemIdx;
        }

        int castTicks() {
            return entityData.get(CAST_TICKS);
        }

        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(CAST_TICKS, 0);
        }

        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, false));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override protected void customServerAiStep() {
            super.customServerAiStep();
            int elem = elementIndex();
            if (elem < 0) return;

            int ct = castTicks();
            if (ct > 0) {
                ct--;
                entityData.set(CAST_TICKS, ct);
                var target = getTarget();
                if (target != null && target.isAlive()) {
                    getLookControl().setLookAt(target, 30f, 30f);
                    if (ct == 5 && level() instanceof net.minecraft.server.level.ServerLevel sl) {
                        var start = getEyePosition().add(0, -0.15, 0);
                        var aim = target.getBoundingBox().getCenter().subtract(start);
                        if (aim.lengthSqr() > 1e-4) {
                            CastleProjectile.fire(sl, this, CastleProjectile.KIND_ARCANE_ORB, elem,
                                    start, aim.normalize(), (float) Math.max(4.0, CFG.damage() * 0.9),
                                    1.05, 55, 0, false);
                            sl.playSound(null, start.x, start.y, start.z,
                                    CastleMobs.sound("arcane_tome_cast"),
                                    net.minecraft.sounds.SoundSource.HOSTILE, 0.72f, 0.92f + elem * 0.08f);
                        }
                    }
                }
                return;
            }

            if (orbCooldown > 0) {
                orbCooldown--;
                return;
            }
            var target = getTarget();
            if (target != null && target.isAlive() && hasLineOfSight(target)) {
                double distSq = distanceToSqr(target);
                if (distSq >= 3.5 * 3.5 && distSq <= 18.0 * 18.0) {
                    entityData.set(CAST_TICKS, 14);
                    orbCooldown = 75 + random.nextInt(36);
                }
            }
        }

        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                int elem = elementIndex();
                if (elem >= 0 && tickCount % 5 == 0) {
                    double px = getX() + (random.nextDouble() - 0.5) * 0.95;
                    double py = getY() + 0.35 + random.nextDouble() * 1.15;
                    double pz = getZ() + (random.nextDouble() - 0.5) * 0.95;
                    level().addParticle(MOTIF_DUST[elem], px, py, pz, 0, 0.025, 0);
                    if (random.nextFloat() < 0.32f) {
                        var extra = switch (elem) {
                            case 2 -> net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR;
                            case 1 -> net.minecraft.core.particles.ParticleTypes.PORTAL;
                            case 3 -> net.minecraft.core.particles.ParticleTypes.END_ROD;
                            default -> net.minecraft.core.particles.ParticleTypes.SMOKE;
                        };
                        level().addParticle(extra, px, py, pz, 0, 0.02, 0);
                    }
                }
            }
        }
    }

    static final class RadiantVioletCoreItem extends Item {
        RadiantVioletCoreItem() {
            super(new Properties().rarity(Rarity.RARE));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<net.minecraft.network.chat.Component> lines, TooltipFlag flag) {
            lines.add(net.minecraft.network.chat.Component.translatable("tooltip.solarion.radiant_violet_core"));
        }
    }

    static final class CrystalGolemGauntletItem extends Item implements DebugItems.AbilityItem {
        private final com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
                net.minecraft.world.entity.ai.attributes.AttributeModifier> modifiers;

        CrystalGolemGauntletItem() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            var cfg = GolemRules.DATA.gauntlet();
            double baseAttack = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            modifiers = com.google.common.collect.ImmutableMultimap.of(
                    Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            BASE_ATTACK_DAMAGE_UUID, "Crystal golem gauntlet damage",
                            cfg.damage() - baseAttack, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION),
                    Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            BASE_ATTACK_SPEED_UUID, "Crystal golem gauntlet speed",
                            cfg.speed() - Attributes.ATTACK_SPEED.getDefaultValue(),
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
        }

        @Override public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
                net.minecraft.world.entity.ai.attributes.AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
        }

        @Override public void initializeClient(Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
            CastleRewards.wireHandClient(consumer);
        }

        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return net.minecraft.world.InteractionResultHolder.fail(stack);
            if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer caster
                    && level instanceof net.minecraft.server.level.ServerLevel server) {
                if (!caster.isAlive() || caster.isSpectator() || Form.active(caster)) {
                    return net.minecraft.world.InteractionResultHolder.fail(stack);
                }
                var cfg = GolemRules.DATA.gauntlet();
                var data = Solarion.get(caster);
                var magic = MagicState.get(caster);
                var price = AffinityScaling.price(caster, PlayerData.Affinity.SPACE, cfg.mana());
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.solarion.mana"), true);
                    return net.minecraft.world.InteractionResultHolder.fail(stack);
                }
                var forward = net.minecraft.world.phys.Vec3.directionFromRotation(0, caster.getYRot()).normalize();
                var center = caster.position().add(forward.scale(2.4));
                double radius = cfg.slamRadius() * AffinityScaling.range(data, PlayerData.Affinity.SPACE);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class,
                        new net.minecraft.world.phys.AABB(center.x - radius, center.y - 2.0, center.z - radius,
                                center.x + radius, center.y + 3.0, center.z + radius),
                        e -> FormBehaviors.validTarget(caster, e))) {
                    var delta = target.position().subtract(center);
                    if (delta.horizontalDistanceSqr() > radius * radius) continue;
                    float dmg = AffinityScaling.damage(caster, target, PlayerData.Affinity.SPACE, cfg.slamDamage());
                    if (dmg > 0f && target.hurt(caster.damageSources().playerAttack(caster), dmg)) {
                        var push = delta.multiply(1, 0, 1);
                        var dir = push.lengthSqr() > 1e-4 ? push.normalize() : forward;
                        target.knockback(cfg.slamKnockback(), -dir.x, -dir.z);
                        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.42, 0));
                        if (cfg.slamSlowTicks() > 0) {
                            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, cfg.slamSlowTicks(), 1));
                        }
                    }
                }
                server.sendParticles(RESONANCE.get(), center.x, center.y + 0.35, center.z, 0, radius * 0.55, 0, 1, 1);
                server.sendParticles(RESONANCE.get(), center.x, center.y + 0.3, center.z, 0, radius, 0.4, 1, 1);
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH, center.x, center.y + 1.0, center.z, 1, 0, 0, 0, 0);
                server.playSound(null, center.x, center.y, center.z, net.minecraft.sounds.SoundEvents.IRON_GOLEM_ATTACK,
                        net.minecraft.sounds.SoundSource.PLAYERS, 1.8f, 0.65f);
                server.playSound(null, center.x, center.y, center.z, net.minecraft.sounds.SoundEvents.AMETHYST_CLUSTER_BREAK,
                        net.minecraft.sounds.SoundSource.PLAYERS, 1.8f, 0.8f);
                price.apply(caster);
                magic.spendForm(price.cost()).commit(caster);
                if (!DebugItems.unlimited(player)) {
                    player.getCooldowns().addCooldown(this,
                            AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.SPACE, cfg.cooldownTicks()));
                }
            }
            if (level.isClientSide) {
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () ->
                        CastleMobsClient.triggerMotion(CastleMobsClient.MOTION_GAUNTLET_SLAM, 14));
            }
            player.swing(hand, true);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<net.minecraft.network.chat.Component> lines, TooltipFlag flag) {
            var cfg = GolemRules.DATA.gauntlet();
            lines.add(net.minecraft.network.chat.Component.translatable("tooltip.solarion.crystal_golem_gauntlet",
                    (int) Math.round(cfg.slamDamage()),
                    (int) Math.round(cfg.slamRadius()),
                    cfg.mana(),
                    cfg.cooldownTicks() / 20));
            lines.add(net.minecraft.network.chat.Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }
}
