package dev.solarion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Maintains one roaming Elder Vampire in the Heretic Forest and respawns it after a configured cooldown. */
@Mod.EventBusSubscriber(modid = Solarion.ID)
public final class ElderVampireSpawner {
    private static final String DATA_NAME = "solarion_elder_vampire";

    static final class State extends SavedData {
        long nextSpawnTick;

        static State get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(State::load, State::new, DATA_NAME);
        }

        static State load(CompoundTag tag) {
            var s = new State();
            s.nextSpawnTick = tag.getLong("nextSpawnTick");
            return s;
        }

        @Override public CompoundTag save(CompoundTag tag) {
            tag.putLong("nextSpawnTick", nextSpawnTick);
            return tag;
        }
    }

    @SubscribeEvent public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (level.getGameTime() % 40 != 0) return;

        var cfg = HereticForest.SETTINGS.elderVampire();
        var state = State.get(level);
        if (level.getGameTime() < state.nextSpawnTick) return;

        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            if (!level.getBiome(player.blockPosition()).is(HereticForest.BIOME)) continue;

            double presence = cfg.biomePresenceRadius();
            var existing = level.getEntitiesOfClass(ElderVampire.class,
                    new AABB(player.getX() - presence, level.getMinBuildHeight(), player.getZ() - presence,
                            player.getX() + presence, level.getMaxBuildHeight(), player.getZ() + presence),
                    ElderVampire::isAlive);
            if (!existing.isEmpty()) return;

            for (int attempt = 0; attempt < 12; attempt++) {
                double angle = level.random.nextDouble() * Math.PI * 2;
                int dist = cfg.spawnMinDistance()
                        + level.random.nextInt(Math.max(1, cfg.spawnMaxDistance() - cfg.spawnMinDistance() + 1));
                int x = player.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
                int z = player.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
                if (!level.hasChunkAt(new BlockPos(x, 64, z))) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos pos = new BlockPos(x, y, z);
                if (!level.getBiome(pos).is(HereticForest.BIOME)) continue;
                if (!level.getBlockState(pos.below()).isSolid()) continue;

                var elder = HereticForest.ELDER_VAMPIRE.get().create(level);
                if (elder == null) continue;
                elder.moveTo(x + 0.5, y, z + 0.5, level.random.nextFloat() * 360f, 0f);
                if (!level.noCollision(elder)) continue;

                if (level.addFreshEntity(elder)) {
                    HereticVfxEntity.spawnPillar(level, elder.position(), 1.6f, 28);
                    HereticForest.playSound(elder, "elder_vampire_sigil");
                    return;
                }
            }
        }
    }

    @SubscribeEvent public static void onElderDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ElderVampire elder)) return;
        if (!(elder.level() instanceof ServerLevel level)) return;
        var state = State.get(level);
        state.nextSpawnTick = level.getGameTime() + HereticForest.SETTINGS.elderVampire().respawnCooldownTicks();
        state.setDirty();
    }
}
