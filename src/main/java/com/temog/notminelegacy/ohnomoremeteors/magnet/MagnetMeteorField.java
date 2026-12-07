package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.fix.OmmFixes;
import com.temog.notminelegacy.ohnomoremeteors.meteor.MeteorCommand;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import me.emafire003.dev.ohmymeteors.OhMyMeteors;
import me.emafire003.dev.ohmymeteors.config.OMMConfigV2;
import me.emafire003.dev.ohmymeteors.util.MeteorUtils;
import me.emafire003.dev.ohmymeteors.util.datasaver.SimpleDataSaverUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The charged Meteoric Magnet blocks of each level (server only). A block that has been on (Pull or Push, no redstone
 * signal) for {@code magnetBlockMeteorChargeTicks} refreshes its entry here on each update; an entry that is not
 * refreshed for 40 ticks (block off, broken, unloaded, no player near) expires.
 *
 * Pull: extra meteor rolls near the block ({@link #tickSpawns}) and steering of falling meteors onto it.
 * Push: meteors about to land inside its radius rebound softly and land outside (see {@link MagnetMeteorSteering}).
 * Push wins over Pull, the nearest block wins within a mode, and each meteor keeps the first choice made for it.
 */
public final class MagnetMeteorField {

    public record Charged(BlockPos pos, MagnetMode mode, long expires) {
    }

    /** An entry lives this long after its last refresh (the block updates every 4 ticks). */
    static final long EXPIRY_TICKS = 40L;
    /** Most charged blocks tracked per level; extra Pull blocks are ignored, a Push block replaces a Pull one. */
    static final int MAX_PER_LEVEL = 64;
    /** Used when OMM's spawn chance cannot be read. */
    private static final int FALLBACK_CHANCE = 24000;

    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Charged>> FIELDS = new HashMap<>();
    /** Game time of the last extra meteor of each Pull block (keyed by its position), per level. */
    private static final Map<ResourceKey<Level>, Long2LongOpenHashMap> LAST_SPAWN = new HashMap<>();
    /** Game time of the last extra meteor in each level, any block (for Oh My Meteors' between-meteor cooldown). */
    private static final Map<ResourceKey<Level>, Long> LAST_LEVEL_SPAWN = new HashMap<>();

    private MagnetMeteorField() {
    }

    static void put(ServerLevel level, BlockPos pos, MagnetMode mode, long now) {
        if (mode == MagnetMode.OFF) {
            return;
        }
        Long2ObjectOpenHashMap<Charged> map = FIELDS.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>());
        long key = pos.asLong();
        if (!map.containsKey(key) && map.size() >= MAX_PER_LEVEL && !evictForPush(map, mode, now)) {
            return;
        }
        map.put(key, new Charged(pos.immutable(), mode, now + EXPIRY_TICKS));
    }

    /** Frees a slot for a Push block (an expired entry first, else a Pull one); Pull blocks never evict. */
    private static boolean evictForPush(Long2ObjectOpenHashMap<Charged> map, MagnetMode mode, long now) {
        if (map.values().removeIf(c -> c.expires() < now)) {
            return true;
        }
        if (mode != MagnetMode.PUSH) {
            return false;
        }
        Iterator<Charged> it = map.values().iterator();
        while (it.hasNext()) {
            if (it.next().mode() == MagnetMode.PULL) {
                it.remove();
                return true;
            }
        }
        return false;
    }

    static void remove(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        Long2ObjectOpenHashMap<Charged> map = FIELDS.get(level.dimension());
        if (map != null) {
            map.remove(pos.asLong());
        }
    }

    public static void clear() {
        FIELDS.clear();
        LAST_SPAWN.clear();
        LAST_LEVEL_SPAWN.clear();
    }

    public static boolean isEmpty(ServerLevel level) {
        Long2ObjectOpenHashMap<Charged> map = FIELDS.get(level.dimension());
        return map == null || map.isEmpty();
    }

    /** The live entry of the block at {@code pos}, or null when it is not charged any more. */
    @Nullable
    public static Charged get(ServerLevel level, BlockPos pos, long now) {
        Long2ObjectOpenHashMap<Charged> map = FIELDS.get(level.dimension());
        if (map == null) {
            return null;
        }
        Charged c = map.get(pos.asLong());
        return c != null && c.expires() >= now ? c : null;
    }

    /** The nearest charged Pull block within the Pull range (horizontal distance) of (x, z). */
    @Nullable
    public static Charged nearestPull(ServerLevel level, double x, double z, long now) {
        double range = Config.MAGNET_BLOCK_PULL_METEOR_RANGE.get();
        return nearest(level, MagnetMode.PULL, x, z, range * range, now);
    }

    /** The nearest charged Push block whose radius holds the landing point (x, z). */
    @Nullable
    public static Charged pushCovering(ServerLevel level, double x, double z, long now) {
        double r = Config.MAGNET_BLOCK_PUSH_METEOR_RADIUS.get();
        return nearest(level, MagnetMode.PUSH, x, z, r * r, now);
    }

    @Nullable
    private static Charged nearest(ServerLevel level, MagnetMode mode, double x, double z, double max2, long now) {
        Long2ObjectOpenHashMap<Charged> map = FIELDS.get(level.dimension());
        if (map == null || map.isEmpty()) {
            return null;
        }
        Charged best = null;
        double bestD = max2;
        Iterator<Charged> it = map.values().iterator();
        while (it.hasNext()) {
            Charged c = it.next();
            if (c.expires() < now) {
                it.remove();
                continue;
            }
            if (c.mode() != mode) {
                continue;
            }
            double dx = c.pos().getX() + 0.5D - x;
            double dz = c.pos().getZ() + 0.5D - z;
            double d = dx * dx + dz * dz;
            if (d <= bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    /**
     * One extra meteor roll per level tick for each charged Pull block: OMM's chance for the block's nearest player
     * (dimension, biome and night overrides, start delay, chance increase) scaled by the Pull rate, with the min gap
     * kept per block. OMM's own between-meteor cooldown holds back the extra meteors of the whole level, and at most
     * one extra meteor comes per level tick. Expired entries are dropped here. Called once per level tick, END phase.
     */
    public static void tickSpawns(ServerLevel level) {
        ResourceKey<Level> dimKey = level.dimension();
        Long2ObjectOpenHashMap<Charged> map = FIELDS.get(dimKey);
        if (map == null) {
            return;
        }
        long now = level.getGameTime();
        Long2LongOpenHashMap last = LAST_SPAWN.get(dimKey);
        Iterator<Charged> it = map.values().iterator();
        while (it.hasNext()) {
            Charged c = it.next();
            if (c.expires() < now) {
                it.remove();
                if (last != null) {
                    last.remove(c.pos().asLong());
                }
            }
        }
        if (map.isEmpty()) {
            FIELDS.remove(dimKey);
            LAST_SPAWN.remove(dimKey);
            return;
        }
        double rate = Config.MAGNET_BLOCK_PULL_METEOR_RATE.get();
        if (rate <= 0.0D || !Config.MAGNET_BLOCK_METEOR_ENABLED.get()) {
            return;
        }
        long cooldown = ommCooldownTicks();
        if (cooldown > 0L && now - LAST_LEVEL_SPAWN.getOrDefault(dimKey, Long.MIN_VALUE / 2) < cooldown) {
            return;
        }
        long gap = Config.MAGNET_BLOCK_PULL_METEOR_MIN_GAP.get();
        // a cheap pre-roll first (almost every tick ends there), the rest of rate / chance after the lookups
        double pre = Math.min(1.0D, rate);
        RandomSource random = level.getRandom();
        Charged pick = null;
        for (Charged c : map.values()) {
            if (c.mode() != MagnetMode.PULL || random.nextDouble() >= pre) {
                continue;
            }
            if (last != null && now - last.getOrDefault(c.pos().asLong(), Long.MIN_VALUE / 2) < gap) {
                continue;
            }
            Vec3 centre = Vec3.atCenterOf(c.pos());
            Player near = level.getNearestPlayer(centre.x, centre.y, centre.z, Config.MAGNET_BLOCK_PLAYER_RANGE.get(),
                    EntitySelector.NO_SPECTATORS.and(Entity::isAlive));
            if (!(near instanceof ServerPlayer player)) {
                continue;
            }
            int chance = ommChance(level, player, now);
            if (chance < 0) {
                continue; // OMM would spawn nothing here now
            }
            if (random.nextDouble() < (rate / pre) / Math.max(1, chance)) {
                pick = c;
                break;
            }
        }
        if (pick != null && trySpawn(level, pick, random)) {
            LAST_SPAWN.computeIfAbsent(dimKey, k -> new Long2LongOpenHashMap()).put(pick.pos().asLong(), now);
            LAST_LEVEL_SPAWN.put(dimKey, now);
        }
    }

    /** OMM's between-meteor cooldown in ticks (0 when it is off or cannot be read). */
    private static long ommCooldownTicks() {
        try {
            OMMConfigV2.MeteorSpawningSection cfg = OhMyMeteors.CONFIG.meteorSpawning;
            return cfg.should_cooldown_between_meteors ? 20L * Math.max(0, cfg.min_meteor_cooldown_time) : 0L;
        } catch (RuntimeException | LinkageError ex) {
            OmmFixes.warnOnce("magnetMeteorCooldown", "Could not read Oh My Meteors' meteor cooldown; the magnet ignores it.", ex);
            return 0L;
        }
    }

    /**
     * OMM's natural spawn chance (1 in n per level tick) for this player, as its own spawner works it out, or -1 when
     * OMM would spawn nothing (spawning off, start delay or start dimension not reached, a player OMM leaves alone).
     */
    private static int ommChance(ServerLevel level, ServerPlayer player, long now) {
        try {
            OMMConfigV2.MeteorSpawningSection cfg = OhMyMeteors.CONFIG.meteorSpawning;
            int chance = cfg.meteor_spawn_chance;
            if (chance < 0) {
                return -1;
            }
            if (cfg.start_spawning_after_delay && (now % Integer.MAX_VALUE) < cfg.start_spawning_after_days * 24000.0D) {
                return -1;
            }
            if (cfg.start_spawning_after_dimension && !SimpleDataSaverUtils.DATA.dimensionTriggered) {
                return -1;
            }
            Holder<DimensionType> dim = level.dimensionTypeRegistration();
            Holder<Biome> biome = level.getBiome(player.blockPosition());
            if (!MeteorUtils.canMeteorSpawn(player, dim, biome)) {
                return -1;
            }
            String dimId = dim.unwrapKey().map(k -> k.location().toString()).orElse("");
            String biomeId = biome.unwrapKey().map(k -> k.location().toString()).orElse("");
            chance = override(cfg.dimension_chances, dimId, chance);
            chance = override(cfg.biome_chances, biomeId, chance);
            if (cfg.modify_spawn_chance_at_night && level.isNight()) {
                chance = cfg.meteor_night_spawn_chance;
                chance = override(cfg.dimension_night_chances, dimId, chance);
                chance = override(cfg.biome_night_chances, biomeId, chance);
            }
            if (cfg.increase_spawn_chance_with_time) {
                int steps = SimpleDataSaverUtils.DATA.getChanceIncrements();
                if (cfg.increase_spawn_chance_limit >= Math.abs(cfg.increase_spawn_chance_by) * steps) {
                    chance = Math.max(1, chance - cfg.increase_spawn_chance_by * steps);
                }
            }
            return chance;
        } catch (RuntimeException | LinkageError ex) {
            OmmFixes.warnOnce("magnetMeteorChance", "Could not read Oh My Meteors' spawn settings; the magnet uses 1 in "
                    + FALLBACK_CHANCE + ".", ex);
            return FALLBACK_CHANCE;
        }
    }

    private static int override(@Nullable Map<String, Integer> chances, String id, int chance) {
        if (chances == null) {
            return chance;
        }
        Integer v = chances.get(id);
        return v != null ? v : chance;
    }

    private static boolean trySpawn(ServerLevel level, Charged c, RandomSource random) {
        Vec3 centre = Vec3.atCenterOf(c.pos());
        try {
            if (!MeteorUtils.canSpawnInModdedRegion(level, c.pos())) {
                return false;
            }
        } catch (RuntimeException | LinkageError ex) {
            OmmFixes.warnOnce("magnetMeteorSpawnCheck", "Oh My Meteors' spawn checks failed; the magnet calls no extra meteors.", ex);
            return false;
        }
        int accuracy = Config.MAGNET_BLOCK_PULL_METEOR_ACCURACY.get();
        double a = random.nextDouble() * Math.PI * 2.0D;
        double r = random.nextDouble() * accuracy;
        int tx = Mth.floor(centre.x + Math.cos(a) * r);
        int tz = Mth.floor(centre.z + Math.sin(a) * r);
        if (!level.isLoaded(new BlockPos(tx, c.pos().getY(), tz))) {
            return false;
        }
        int ty = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, tx, tz), level.getMinBuildHeight());
        Vec3 target = new Vec3(tx + 0.5D, ty, tz + 0.5D);
        int height = 100 + random.nextInt(51);
        float angle = 20.0F + random.nextFloat() * 25.0F;
        float yaw = random.nextFloat() * 360.0F;
        return MeteorCommand.spawn(level, target, null, height, null, false, angle, yaw) != null;
    }
}
