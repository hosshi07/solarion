package dev.solarion;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class AstralPortal extends Entity {
    static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Solarion.ID);
    static final RegistryObject<EntityType<AstralPortal>> TYPE = TYPES.register("wandering_portal", () ->
            EntityType.Builder.of(AstralPortal::new, MobCategory.MISC).sized(1.25f, 1.7f)
                    .fireImmune().clientTrackingRange(5).build("solarion:wandering_portal"));
    private static final AstralCavernRules.Portal RULES = AstralCavernRules.DATA.portal();
    private static final UUID GRAVITY = UUID.fromString("a0481c75-f776-473a-94ce-a32bc0bcd999");
    private static final java.util.Map<ServerPlayer,Integer> checks = new java.util.WeakHashMap<>();
    private static final int SIZE = 9;
    private final SimpleContainer loot = new SimpleContainer(SIZE);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> BORN =
            net.minecraft.network.syncher.SynchedEntityData.defineId(AstralPortal.class, net.minecraft.network.syncher.EntityDataSerializers.LONG);
    long age() { return Math.max(0, level().getGameTime() - entityData.get(BORN)); }
    private long expires;
    private boolean generated;

    AstralPortal(EntityType<? extends AstralPortal> type, Level level) {
        super(type, level);
        noPhysics = true;
        setInvulnerable(true);
    }

    private static boolean inside(ServerLevel w, BlockPos pos) {
        var scenery = AstralCavernRules.DATA.scenery();
        return w.dimension() == Level.OVERWORLD && pos.getY() >= scenery.minY() && pos.getY() <= scenery.maxY()
                && w.hasChunkAt(pos) && w.getBiome(pos).is(AstralCavern.BIOME);
    }

    private static boolean exploring(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && inside(p.serverLevel(), p.blockPosition());
    }

    @SubscribeEvent public static void gravity(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !(event.player instanceof ServerPlayer p)) return;
        var attr = p.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        if (attr == null) return;
        boolean active = exploring(p) && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying
                && !p.isInWaterOrBubble() && !p.isInLava();
        if (active && attr.getModifier(GRAVITY) == null)
            attr.addTransientModifier(new AttributeModifier(GRAVITY, "Astral buoyancy",
                    AstralCavernRules.DATA.gravityFactor()-1, AttributeModifier.Operation.MULTIPLY_TOTAL));
        else if (!active && attr.getModifier(GRAVITY) != null) attr.removeModifier(GRAVITY);
    }

    @SubscribeEvent public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && exploring(p)) {
            var attr = p.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
            if (attr != null && attr.getModifier(GRAVITY) != null)
                event.setDistance((float)(event.getDistance()*AstralCavernRules.DATA.gravityFactor()));
        }
    }

    @SubscribeEvent public static void search(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel w)
                || w.dimension() != Level.OVERWORLD || w.getGameTime()%RULES.intervalTicks() != 0) return;
        for (var p : w.players()) {
            if (!exploring(p) || RULES.chance() == 0) {
                checks.remove(p);
                continue;
            }
            int count = checks.merge(p, 1, Integer::sum);
            if (count >= RULES.guaranteeChecks() || w.random.nextDouble() < RULES.chance()) place(p, null);
        }
    }

    private static void place(ServerPlayer p, Vec3 previous) {
        var w = p.serverLevel();
        for (var other : w.getEntitiesOfClass(AstralPortal.class, p.getBoundingBox().inflate(RULES.separation()))) {
            if (other.isAlive() && (other.distanceTo(p) < RULES.minRange() || p.hasLineOfSight(other))) {
                checks.remove(p);
                return;
            }
        }
        for (int i=0; i<RULES.attempts(); i++) {
            boolean ahead = i < RULES.attempts()/2;
            double angle = ahead ? Math.toRadians(p.getYRot()+90) + (w.random.nextDouble()-.5)*Math.PI/2
                    : w.random.nextDouble()*Math.PI*2;
            double r = RULES.minRange()+w.random.nextDouble()*(RULES.maxRange()-RULES.minRange());
            var at = BlockPos.containing(p.getX()+Math.cos(angle)*r,
                    p.getY()+(ahead ? 0 : w.random.nextIntBetweenInclusive(-RULES.verticalRange(),RULES.verticalRange())),
                    p.getZ()+Math.sin(angle)*r);
            var pos = Vec3.atBottomCenterOf(at);
            if (previous != null && previous.distanceToSqr(pos) < RULES.minRange()*RULES.minRange()) continue;
            if (!w.hasChunksAt(at.offset(-1,0,-1),at.offset(1,2,1)) || !inside(w,at)
                    || !w.getWorldBorder().isWithinBounds(at) || !w.isEmptyBlock(at) || !w.isEmptyBlock(at.above())
                    || !w.noCollision(TYPE.get().getDimensions().makeBoundingBox(pos))) continue;
            if (w.clip(new ClipContext(p.getEyePosition(), pos.add(0,0.85,0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS) continue;
            var portal = TYPE.get().create(w);
            if (portal == null) return;
            portal.setPos(pos);
            if (portal.generate(w) && w.addFreshEntity(portal)) {
                checks.remove(p);
                w.playSound(null,at,Content.sound("portal_bloom"),net.minecraft.sounds.SoundSource.AMBIENT,
                        MagicConfig.EFFECT_VOLUME.get().floatValue(),1);
            }
            return;
        }
    }

    private boolean generate(ServerLevel w) {
        generated = true;
        entityData.set(BORN,w.getGameTime());
        expires = w.getGameTime()+RULES.lifetimeTicks();
        var params = new LootParams.Builder(w).withParameter(LootContextParams.ORIGIN, position())
                .create(LootContextParamSets.CHEST);
        w.getServer().getLootData().getLootTable(Meadow.id("chests/wandering_portal")).fill(loot,params,random.nextLong());
        return !loot.isEmpty();
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel w)) return;
        if (!generated) generate(w);
        if (loot.isEmpty()) { discard(); return; }
        if (w.getGameTime() < expires) return;
        discard();
        var p = w.getNearestPlayer(getX(),getY(),getZ(),RULES.separation(),
                e -> e instanceof ServerPlayer sp && exploring(sp));
        if (p instanceof ServerPlayer sp) place(sp, position());
    }

    private boolean accessible(Player p) {
        return p.isAlive() && !p.isSpectator() && level()==p.level() && isAlive() && !loot.isEmpty()
                && level().getGameTime()<expires && distanceToSqr(p)<=RULES.accessRange()*RULES.accessRange();
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!accessible(p)) return InteractionResult.FAIL;
        p.openMenu(new SimpleMenuProvider((id,inventory,user)->new PortalMenu(id,inventory,this), getDisplayName()));
        return InteractionResult.CONSUME;
    }

    // The standard 9x1 chest wire layout, with take-only slots so deposits cannot expire.
    private static final class PortalMenu extends AbstractContainerMenu {
        private final AstralPortal portal;
        PortalMenu(int id, Inventory inv, AstralPortal portal) {
            super(MenuType.GENERIC_9x1,id);
            this.portal=portal;
            for (int i=0;i<SIZE;i++) addSlot(new Slot(portal.loot,i,8+i*18,18){
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player p) { return portal.accessible(p); }
            });
            for (int i=0;i<27;i++) addSlot(new Slot(inv,i+9,8+i%9*18,49+i/9*18));
            for (int i=0;i<9;i++) addSlot(new Slot(inv,i,8+i*18,107));
        }
        @Override public boolean stillValid(Player p) { return portal.accessible(p); }
        @Override public ItemStack quickMoveStack(Player p,int index) {
            if (index<0 || index>=SIZE || !stillValid(p)) return ItemStack.EMPTY;
            Slot slot=getSlot(index);
            ItemStack stack=slot.getItem();
            if (stack.isEmpty()) return ItemStack.EMPTY;
            var before=stack.copy();
            if (!moveItemStackTo(stack,SIZE,slots.size(),true)) return ItemStack.EMPTY;
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
            slot.onTake(p,stack);
            return before;
        }
    }

    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override protected void defineSynchedData() { entityData.define(BORN,0L); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (!generated) return;
        tag.putLong("Expires",expires);
        var stacks=NonNullList.withSize(SIZE,ItemStack.EMPTY);
        for (int i=0;i<SIZE;i++) stacks.set(i,loot.getItem(i));
        ContainerHelper.saveAllItems(tag,stacks);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        generated=tag.contains("Expires");
        expires=tag.getLong("Expires");
        entityData.set(BORN, expires-RULES.lifetimeTicks());
        var stacks=NonNullList.withSize(SIZE,ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag,stacks);
        for (int i=0;i<SIZE;i++) loot.setItem(i,stacks.get(i));
    }
}