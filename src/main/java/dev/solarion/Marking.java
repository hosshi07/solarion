package dev.solarion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;

import java.util.UUID;

import static dev.solarion.MagicConfig.*;

/** One transient mark per Anna. No shared entity data or persistent player state. */
final class Marking {
    record View(int id, UUID uuid, boolean warning, UUID bossBar) {
        static final View NONE = new View(-1, new UUID(0,0), false, null);
    }

    private LivingEntity enemy;
    private long expires;
    private double leash;
    private View sent = View.NONE;

    boolean active() { return enemy != null; }

    void start(ServerPlayer owner, LivingEntity target) {
        if (!Survey.boss(target)) return;
        enemy = target;
        leash = Math.max(MARK_RANGE.get(),Growth.Node.SCAN.value(Solarion.get(owner)));
        expires = Survey.known(owner,target) ? Long.MAX_VALUE : owner.level().getGameTime() + MARK_TICKS.get();
        publish(owner);
    }

    static boolean keep(long now, long expires, double distanceSquared, double range) {
        return now < expires && distanceSquared <= range*range;
    }

    static boolean inWindow(int remaining, int lead, double distanceSquared, double range) {
        return remaining <= lead && distanceSquared <= range*range;
    }

    void tick(ServerPlayer owner, Anna anna) {
        if (enemy == null) return;
        if (!owner.isAlive() || owner.isSpectator() || anna.isRemoved() || anna.level() != owner.level()
                || !enemy.isAlive() || enemy.level() != owner.level()
                || !keep(owner.level().getGameTime(), expires, owner.distanceToSqr(enemy), leash)) {
            enemy = null;
        }
        publish(owner);
    }

    private void publish(ServerPlayer owner) {
        var next = enemy == null ? View.NONE : new View(enemy.getId(), enemy.getUUID(), danger(enemy),
                enemy instanceof FlowerGuardian boss ? boss.barId() : null);
        if (!next.equals(sent)) {
            PlayerSync.target(owner,next);
            sent = next;
        }
    }

    private static boolean danger(LivingEntity enemy) {
        if(enemy instanceof LawTempleEntities.ArchangelBoss angel)return angel.attackAnimTicks()>0;
        if (enemy instanceof CrystalGolem golem) return golem.preparing();
        if (enemy instanceof FlowerGuardian boss) return boss.preparingAttack();
        if (enemy instanceof CastleStage3.Elisabeth queen) {
            return switch(queen.action()){
                case CastleStage3.Elisabeth.ACTION_BLOOD_ORB -> queen.actionTicks()<6;
                case CastleStage3.Elisabeth.ACTION_MIST_VANISH,CastleStage3.Elisabeth.ACTION_RED_DEVIL_CHARGE -> true;
                default -> false;
            };
        }
        if (enemy instanceof net.minecraft.world.entity.boss.wither.WitherBoss wither && wither.getInvulnerableTicks()>0) return true;
        if (enemy instanceof Creeper creeper) return creeper.isIgnited() || creeper.getSwellDir() > 0;
        if (enemy instanceof Ghast ghast) return ghast.isCharging();
        if (enemy instanceof Blaze blaze) return blaze.isOnFire(); // Blaze exposes its charge through the fire animation.
        if (enemy instanceof Guardian guardian) return guardian.hasActiveAttackTarget();
        if (enemy instanceof SpellcasterIllager caster && caster.isCastingSpell()) return true;
        if (!(enemy instanceof Mob mob) || mob.isNoAi()) return false;
        var victim = mob.getTarget();
        if (victim == null || !victim.isAlive()) return false;
        if (mob instanceof MeadowMob meadow) return meadow.preparingAttack(victim, MARK_LEAD.get());
        if (mob.getMainHandItem().getItem() instanceof BowItem) return mob.isUsingItem();
        if (mob.getMainHandItem().getItem() instanceof CrossbowItem)
            return mob.isUsingItem() || CrossbowItem.isCharged(mob.getMainHandItem());
        // Vanilla melee attacks may hit on the first swing tick. Warn on approach, not after damage.
        return inWindow(0,0,mob.distanceToSqr(victim),MARK_MELEE.get()) && mob.hasLineOfSight(victim);
    }
}
