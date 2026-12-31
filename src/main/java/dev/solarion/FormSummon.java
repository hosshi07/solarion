package dev.solarion;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;

/** Transient owned companion. Never persisted beyond its transformation. */
class FormSummon extends Wolf {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Solarion.ID);
    static final RegistryObject<EntityType<FormSummon>> TYPE=TYPES.register("form_companion",()->
            EntityType.Builder.of(FormSummon::new,MobCategory.CREATURE).sized(.6f,.85f).noSave().noSummon().build("solarion:form_companion"));
    FormSummon(EntityType<? extends Wolf> type, Level level) { super(type,level); }
    static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Wolf.createAttributes().build()));
    }
    @Override public boolean canAttack(LivingEntity target) {
        if(!SummonOrders.fights(this))return false;
        if(DebugItems.hostile(this,target)) return true;
        var owner=getOwner();
        return owner!=null && owner!=target && !owner.isAlliedTo(target) && !target.isAlliedTo(owner)
                && (!(target instanceof net.minecraft.world.entity.player.Player other)
                    || owner instanceof net.minecraft.world.entity.player.Player player && player.canHarmPlayer(other))
                && super.canAttack(target);
    }
    @Override public void tick() {
        super.tick();
        if(!level().isClientSide && (!(getOwner() instanceof net.minecraft.server.level.ServerPlayer player) || !Form.owns(player,this)))
            discard();
    }
    @Override public net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player p,net.minecraft.world.InteractionHand hand) {
        return net.minecraft.world.InteractionResult.PASS;
    }
}
