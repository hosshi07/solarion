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
    static final ConsumableRules CONSUMABLES=FormDefinitions.read("/solarion-cavern-consumables.json",ConsumableRules.class);
    static final RegistryObject<Item> MANA_POTION=ITEMS.register("mana_potion",ManaPotionItem::new);
    static final RegistryObject<Item> ABUNDANT_BLESSING=ITEMS.register("abundant_blessing",AbundantBlessingItem::new);
    static final MagicSwordRules MAGIC_SWORDS=FormDefinitions.read("/solarion-magic-swords.json",MagicSwordRules.class);
    static final RegistryObject<Item> NATURE_MAGIC_SWORD=ITEMS.register("nature_magic_sword",()->new MagicSwordItem(PlayerData.Affinity.NATURE));
    static final RegistryObject<Item> SPACE_MAGIC_SWORD=ITEMS.register("space_magic_sword",()->new MagicSwordItem(PlayerData.Affinity.SPACE));
    static final RegistryObject<Item> ORDER_MAGIC_SWORD=ITEMS.register("order_magic_sword",()->new MagicSwordItem(PlayerData.Affinity.ORDER));
    static final RegistryObject<Item> CHAOS_MAGIC_SWORD=ITEMS.register("chaos_magic_sword",()->new MagicSwordItem(PlayerData.Affinity.CHAOS));
    static final Map<String,RegistryObject<EntityType<Resident>>> MOBS=new LinkedHashMap<>();

    record MagicSwordRules(double attackDamage,double attackSpeed,int durability,int enchantability){
        MagicSwordRules{
            if(attackDamage<=0 || attackSpeed<=0 || durability<1 || enchantability<0)
                throw new IllegalArgumentException("Invalid solarion-magic-swords.json");
        }
    }

    record ConsumableRules(int manaPotionMaxStack,int manaPotionUseTicks,double manaPotionPercent,int manaPotionCooldownTicks,
                           int blessingMaxStack,double blessingHeal,int blessingHunger,double blessingSaturation){
        ConsumableRules{
            if(manaPotionMaxStack<1 || manaPotionMaxStack>64 || manaPotionUseTicks<1
                    || !(manaPotionPercent>0 && manaPotionPercent<=1) || manaPotionCooldownTicks<0
                    || blessingMaxStack<1 || blessingMaxStack>64 || blessingHeal<0
                    || blessingHunger<0 || blessingHunger>20 || blessingSaturation<0 || blessingSaturation>20)
                throw new IllegalArgumentException("Invalid solarion-cavern-consumables.json");
        }
    }
    static void register(IEventBus bus){
        PARTICLES.register(bus);
        WhiteBox.register(bus);
        PurpleBox.register(bus);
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
                var price = AffinityScaling.price(caster, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"mana_cost",cfg.mana()));
                if (magic.mana() < price.cost()) {
                    caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.solarion.mana"), true);
                    return net.minecraft.world.InteractionResultHolder.fail(stack);
                }
                var forward = net.minecraft.world.phys.Vec3.directionFromRotation(0, caster.getYRot()).normalize();
                var center = caster.position().add(forward.scale(2.4));
                double radius = cfg.slamRadius() * AffinityScaling.range(data, PlayerData.Affinity.SPACE) * ForgeGear.reach(stack);
                for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class,
                        new net.minecraft.world.phys.AABB(center.x - radius, center.y - 2.0, center.z - radius,
                                center.x + radius, center.y + 3.0, center.z + radius),
                        e -> FormBehaviors.validTarget(caster, e))) {
                    var delta = target.position().subtract(center);
                    if (delta.horizontalDistanceSqr() > radius * radius) continue;
                    float dmg = AffinityScaling.damage(caster, target, PlayerData.Affinity.SPACE, cfg.slamDamage() * ForgeGear.power(stack));
                    if (dmg > 0f && BranchEffects.hurt(caster,PlayerData.Affinity.SPACE,target,new ForgeGear.SkillHit(caster),dmg)) {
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
                Passives.spaceCast(caster);
                magic.spendForm(price.cost()).commit(caster);
                if (!DebugItems.unlimited(player)) {
                    player.getCooldowns().addCooldown(this,
                            AffinityScaling.cooldownWithPassives(data, PlayerData.Affinity.SPACE, ForgeGear.reduce(stack,"cooldown",cfg.cooldownTicks())));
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
                    WeaponTooltip.power(stack,cfg.slamDamage()),
                    WeaponTooltip.reach(stack,cfg.slamRadius()),
                    WeaponTooltip.mana(stack,cfg.mana()),
                    WeaponTooltip.cooldown(stack,cfg.cooldownTicks())));
            lines.add(net.minecraft.network.chat.Component.translatable("tooltip.solarion.heretic_unbreakable"));
        }
    }

    static final class ManaPotionItem extends Item {
        private static final net.minecraft.core.particles.DustParticleOptions MANA_DUST =
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.28f, 0.86f, 1.0f), 1.0f);

        ManaPotionItem() {
            super(new Properties().stacksTo(CONSUMABLES.manaPotionMaxStack()).rarity(Rarity.UNCOMMON));
        }

        @Override public int getUseDuration(ItemStack stack) {
            return CONSUMABLES.manaPotionUseTicks();
        }

        @Override public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player instanceof net.minecraft.server.level.ServerPlayer p && DeepPressure.exposed(p))
                return net.minecraft.world.InteractionResultHolder.fail(stack);
            if (player.getCooldowns().isOnCooldown(this)) return net.minecraft.world.InteractionResultHolder.fail(stack);
            player.startUsingItem(hand);
            return net.minecraft.world.InteractionResultHolder.consume(stack);
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            if (!level.isClientSide && entity instanceof net.minecraft.server.level.ServerPlayer player) {
                if (DeepPressure.exposed(player)) return stack;
                int cap = MagicState.capacity(player);
                int restore = Math.max(1, (int) Math.round(cap * CONSUMABLES.manaPotionPercent()));
                MagicState.get(player).recharge(restore, cap).commit(player);
                if (!DebugItems.unlimited(player) && CONSUMABLES.manaPotionCooldownTicks() > 0) {
                    player.getCooldowns().addCooldown(this, CONSUMABLES.manaPotionCooldownTicks());
                }
                if (level instanceof net.minecraft.server.level.ServerLevel server) {
                    server.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                            net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                            net.minecraft.sounds.SoundSource.PLAYERS, 1.1f, 1.28f);
                    server.sendParticles(MANA_DUST, player.getX(), player.getY() + 1.05, player.getZ(), 18, 0.4, 0.5, 0.4, 0.04);
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            player.getX(), player.getY() + 1.1, player.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
                }
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
            return stack;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<net.minecraft.network.chat.Component> lines, TooltipFlag flag) {
            lines.add(net.minecraft.network.chat.Component.translatable("tooltip.solarion.mana_potion",
                    (int) Math.round(CONSUMABLES.manaPotionPercent() * 100)));
        }
    }

    static final class AbundantBlessingItem extends Item {
        private static final net.minecraft.core.particles.DustParticleOptions BLESSING_DUST =
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.32f, 0.94f, 0.48f), 1.0f);

        AbundantBlessingItem() {
            super(new Properties().stacksTo(CONSUMABLES.blessingMaxStack()).rarity(Rarity.RARE)
                    .food(new net.minecraft.world.food.FoodProperties.Builder()
                            .nutrition(CONSUMABLES.blessingHunger())
                            .saturationMod(1.0f)
                            .alwaysEat()
                            .build()));
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            ItemStack result = super.finishUsingItem(stack, level, entity);
            if (!level.isClientSide && entity instanceof net.minecraft.server.level.ServerPlayer player) {
                player.getFoodData().setFoodLevel(CONSUMABLES.blessingHunger());
                player.getFoodData().setSaturation((float) CONSUMABLES.blessingSaturation());
                player.heal((float) CONSUMABLES.blessingHeal());
                if (level instanceof net.minecraft.server.level.ServerLevel server) {
                    server.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                            net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                            net.minecraft.sounds.SoundSource.PLAYERS, 1.1f, 1.15f);
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                            player.getX(), player.getY() + 1.15, player.getZ(), 12, 0.45, 0.45, 0.45, 0.04);
                    server.sendParticles(BLESSING_DUST, player.getX(), player.getY() + 1.05, player.getZ(), 16, 0.4, 0.5, 0.4, 0.04);
                }
            }
            return result;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<net.minecraft.network.chat.Component> lines, TooltipFlag flag) {
            lines.add(net.minecraft.network.chat.Component.translatable("tooltip.solarion.abundant_blessing",
                    (int) Math.round(CONSUMABLES.blessingHeal())));
        }
    }

    static final class MagicSwordItem extends SwordItem {
        private static final Tier TIER = new Tier() {
            @Override public int getUses() { return MAGIC_SWORDS.durability(); }
            @Override public float getSpeed() { return 7.0f; }
            @Override public float getAttackDamageBonus() { return 0.0f; }
            @Override public int getLevel() { return 3; }
            @Override public int getEnchantmentValue() { return MAGIC_SWORDS.enchantability(); }
            @Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() {
                var pure = ForgeRegistries.ITEMS.getValue(Meadow.id("pure_crystal"));
                return pure != null && pure != Items.AIR
                        ? net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, pure)
                        : net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT);
            }
        };

        final PlayerData.Affinity affinity;
        private final String tooltipKey;

        MagicSwordItem(PlayerData.Affinity affinity) {
            super(TIER,
                    (int) Math.round(MAGIC_SWORDS.attackDamage()) - 1,
                    (float) (MAGIC_SWORDS.attackSpeed() - 4.0),
                    new Item.Properties().rarity(Rarity.UNCOMMON));
            this.affinity = affinity;
            this.tooltipKey = "tooltip.solarion." + affinity.name().toLowerCase(Locale.ROOT) + "_magic_sword";
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<net.minecraft.network.chat.Component> lines, TooltipFlag flag) {
            lines.add(net.minecraft.network.chat.Component.translatable(tooltipKey));
        }
    }

    @SubscribeEvent public static void onMagicSwordHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0f) return;
        if (!(event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer attacker)) return;
        if (event.getSource().getDirectEntity() != attacker) return;
        if (!(attacker.getMainHandItem().getItem() instanceof MagicSwordItem sword)) return;
        var victim = event.getEntity();
        double factor = Encounters.factor(victim, sword.affinity)
                * AffinityScaling.power(Solarion.get(attacker), sword.affinity)
                * Passives.power(attacker);
        if (sword.affinity == PlayerData.Affinity.CHAOS) {
            factor *= CastleRewards.chaosSetDamageMultiplier(attacker);
        }
        event.setAmount((float) (event.getAmount() * factor));
        if (victim.level() instanceof net.minecraft.server.level.ServerLevel server) {
            int idx = switch (sword.affinity) {
                case CHAOS -> 0;
                case SPACE -> 1;
                case NATURE -> 2;
                case ORDER -> 3;
            };
            server.sendParticles(Resident.MOTIF_DUST[idx],
                    victim.getX(), victim.getY() + victim.getBbHeight() * 0.55, victim.getZ(),
                    10, 0.35, 0.35, 0.35, 0.04);
        }
    }
}
