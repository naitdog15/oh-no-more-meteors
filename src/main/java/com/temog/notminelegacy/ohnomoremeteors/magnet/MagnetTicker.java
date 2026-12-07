package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The server side of Meteoric magnetism: held tools and the armour field (weapon hits are in {@link MagnetWeapons}).
 *
 * <ul>
 *   <li>Held tools (main hand and offhand, mode not Off), every 2 ticks: metal item entities within range and in line
 *   of sight slide toward the player (Pull) or away (Push). Both hands add up into one signed strength; the range is
 *   the longer of the two. Push is horizontal only and Pull's upward part is small, so nothing is launched.</li>
 *   <li>Armour field (worn pieces, mode not Off), every 4 ticks: the signed, capped sum of the pieces moves metal items
 *   (line of sight) and metal-clad mobs (line of sight, horizontal only, weighted by their metal) gently. Pieces in
 *   opposite modes cancel out.</li>
 *   <li>Optional storm lightning for two or more pieces in Pull (config, off by default).</li>
 * </ul>
 *
 * Lag guards: updates are staggered by player id; one AABB query per update; at most {@code magnetMaxItemsPerTick}
 * items (the nearest ones in view; hidden items do not use up the cap) and {@link #MAX_MOBS_PER_UPDATE} mobs (the
 * nearest) per update; at most twice the item cap of fresh line-of-sight rays per update, and results are cached for
 * {@link #LOS_CACHE_TICKS} ticks per (player, item) pair.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MagnetTicker {

    /** Speed added per tool update per strength unit (blocks/tick). */
    private static final double TOOL_ACCEL = 0.08D;
    /** Highest horizontal speed a tool gives an item. */
    private static final double TOOL_MAX_SPEED = 0.35D;
    /** Speed added per armour update per field unit (times the target's weight for mobs). */
    static final double FIELD_ACCEL = 0.03D;
    /** Highest horizontal speed the armour field gives an item or mob. */
    static final double FIELD_MAX_SPEED = 0.2D;
    /** Highest upward speed Pull ever gives an item (no launches). */
    static final double MAX_UP_SPEED = 0.1D;
    /** Pull lets go of an item this close (the player picks it up there). */
    private static final double PULL_RELEASE_DISTANCE = 0.75D;
    /** The armour field never pulls a mob closer than this (blocks, horizontal). */
    static final double MOB_MIN_DISTANCE = 1.5D;
    /** Speed a magnet block adds to a mob per update (every 4 ticks) per field unit, times its weight: strong
     *  enough to beat ground drag and a walking mob's own steps. */
    static final double MOB_FIELD_ACCEL = 0.18D;
    /** Highest horizontal speed a magnet block gives a mob. */
    static final double MOB_FIELD_MAX_SPEED = 0.3D;
    /** A mob moved at least this hard (weight times one minus knockback resistance) drops its current path. */
    static final double MOB_STOP_PATH_SHARE = 0.5D;
    public static final int MAX_MOBS_PER_UPDATE = 8;
    /** Items a player threw are left alone for this many ticks of item age (no pulling back what you just dropped). */
    private static final int OWN_THROW_GRACE_TICKS = 40;
    public static final int LOS_CACHE_TICKS = 10;
    private static final int LOS_CACHE_MAX = 8192;

    /** (item entity id << 32 | player id) -> (expiry game time << 1 | visible). Server thread only. */
    private static final Long2LongOpenHashMap LOS_CACHE = new Long2LongOpenHashMap();
    private static long lastPurge;

    private MagnetTicker() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (!player.isAlive() || player.isSpectator() || !Config.MAGNETISM_ENABLED.get()) {
            return;
        }
        try {
            int phase = player.tickCount + player.getId();
            if ((phase & 1) == 0) {
                tools(player);
            }
            if ((phase & 3) == 0) {
                armour(player);
            }
        } catch (RuntimeException ex) {
            logOnce(ex);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        long now = event.getServer().getTickCount();
        if (now - lastPurge >= 200) {
            lastPurge = now;
            purgeLos(now);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LOS_CACHE.clear();
        lastPurge = 0;
    }

    /** Drops a departing player's line-of-sight entries (the low 32 bits of each key are the player id). */
    @SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        int id = event.getEntity().getId();
        LOS_CACHE.long2LongEntrySet().removeIf(e -> (int) e.getLongKey() == id);
    }

    // ---- held tools ----

    private static void tools(ServerPlayer player) {
        double signed = 0.0D;
        double range = 0.0D;
        int worn = -1;
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (!MagnetSource.isTool(stack)) {
                continue;
            }
            MagnetMode mode = MagnetMode.of(stack);
            if (mode == MagnetMode.OFF || !MagnetSource.capable(stack)) {
                continue;
            }
            if (worn < 0) {
                worn = MagnetSource.wornMeteoricPieces(player);
            }
            signed += mode.sign() * MagnetSource.strength(stack);
            range = Math.max(range, MagnetSource.toolRange(stack, worn));
        }
        if (Math.abs(signed) > 1.0E-6D && range > 0.0D) {
            moveItems(player, signed, range, TOOL_ACCEL, TOOL_MAX_SPEED, false);
        }
    }

    // ---- armour field ----

    private static void armour(ServerPlayer player) {
        MagnetSource.Field field = MagnetSource.armourField(player);
        if (!field.active()) {
            return;
        }
        moveItems(player, field.value(), field.range(), FIELD_ACCEL, FIELD_MAX_SPEED, true);
        if (Config.MAGNET_AFFECTS_MOBS.get() || Config.MAGNET_AFFECTS_PLAYERS.get()) {
            moveMobs(player, field.value(), field.range());
        }
        if (field.value() > 0.0D && field.pullPieces() >= 2 && Config.MAGNET_LIGHTNING_IN_STORM.get()) {
            maybeLightning(player);
        }
    }

    // ---- shared ----

    /**
     * Moves the nearest metal items within {@code range}. {@code field} &gt; 0 pulls, &lt; 0 pushes; its size scales
     * the speed added. Items this player threw are skipped for 2 seconds; with {@code skipAllOwnThrows} (the armour
     * field, which is always on) they are skipped for good, so handing items over or dropping them into a hopper or
     * sorter works while wearing Pull armour. Death drops carry no thrower, so the field does collect those.
     */
    private static void moveItems(ServerPlayer player, double field, double range, double accel, double maxSpeed,
                                  boolean skipAllOwnThrows) {
        ServerLevel level = player.serverLevel();
        Vec3 centre = player.position().add(0.0D, 0.5D, 0.0D);
        double range2 = range * range;
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(range),
                item -> MagnetTargets.movableItem(item) && item.position().distanceToSqr(centre) <= range2
                        && !ownThrow(item, player, skipAllOwnThrows));
        if (items.isEmpty()) {
            return;
        }
        int cap = Config.MAGNET_MAX_ITEMS_PER_TICK.get();
        int inspectBudget = cap * 4;
        if (items.size() > cap) {
            items = nearest(items, centre, inspectBudget);
        }
        long now = level.getServer().getTickCount(); // one clock for every dimension (the purge uses it too)
        int inspected = 0;
        double push = accel * Math.abs(field);
        // The cap counts items actually moved, so hidden items (behind a wall) or items already at the player do not
        // use up the slots of visible items further out. Fresh line-of-sight rays are capped too (cached ones are free).
        int moved = 0;
        int freshRays = 0;
        int rayBudget = cap * 2;
        for (ItemEntity item : items) {
            if (moved >= cap) {
                break;
            }
            if (++inspected > inspectBudget) {
                break; // bounded work per update, whatever is hidden or already at the player
            }
            Vec3 to = centre.subtract(item.position());
            double dist = to.length();
            if (field > 0.0D && dist < PULL_RELEASE_DISTANCE) {
                continue;
            }
            if (dist < 1.0E-3D) {
                continue;
            }
            int seen = cachedVisibility(player, item, now);
            if (seen < 0) {
                if (freshRays >= rayBudget) {
                    break; // no fresh rays left: stop rather than walk the rest of the pile
                }
                freshRays++;
                seen = castVisibility(player, item, now) ? 1 : 0;
            }
            if (seen == 0) {
                continue;
            }
            Vec3 velocity = item.getDeltaMovement();
            Vec3 dir = to.scale(1.0D / dist);
            double dx;
            double dy;
            double dz;
            if (field > 0.0D) {
                dx = dir.x * push;
                dz = dir.z * push;
                // Lift may only cancel a fall, never make an item rise: with several sources at once (two held tools,
                // the armour field, other players) a per-source cap below gravity still added up to floating items.
                dy = dir.y > 0.0D ? Math.min(Math.min(dir.y * push, push * 0.5D), Math.max(0.0D, -velocity.y)) : dir.y * push;
            } else {
                double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
                if (h < 1.0E-3D) {
                    continue; // straight above or below: Push never moves items vertically
                }
                dx = -dir.x / h * push;
                dz = -dir.z / h * push;
                dy = 0.0D;
            }
            Vec3 next = clampHorizontal(velocity, velocity.add(dx, dy, dz), maxSpeed);
            if (next.y > MAX_UP_SPEED && next.y > velocity.y) {
                next = new Vec3(next.x, Math.max(velocity.y, MAX_UP_SPEED), next.z);
            }
            item.setDeltaMovement(next);
            item.hasImpulse = true; // items only sync motion every 20 ticks unless marked
            moved++;
        }
    }

    /** Moves the nearest metal-clad mobs (and players when allowed) horizontally. */
    private static void moveMobs(ServerPlayer player, double field, double range) {
        ServerLevel level = player.serverLevel();
        Vec3 centre = player.position();
        double range2 = range * range;
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                e -> e != player && e.position().distanceToSqr(centre) <= range2 && MagnetTargets.canMove(e, player)
                        && MagnetTargets.weight(e) > 0.0D); // non-metal mobs never reach the selection
        if (targets.isEmpty()) {
            return;
        }
        // S4-01: candidates behind walls must not use up the cap. Take the nearest 2 x cap with the bounded heap, nearest
        // first, and count only those that pass the distance and line-of-sight checks toward the cap (at most 2 x cap rays).
        if (targets.size() > 2 * MAX_MOBS_PER_UPDATE) {
            targets = nearest(targets, centre, 2 * MAX_MOBS_PER_UPDATE);
        }
        targets.sort(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(centre)));
        int moved = 0;
        for (LivingEntity target : targets) {
            if (moved >= MAX_MOBS_PER_UPDATE) {
                break;
            }
            double weight = MagnetTargets.weight(target);
            if (weight <= 0.0D) {
                continue;
            }
            double dx = centre.x - target.getX();
            double dz = centre.z - target.getZ();
            double h = Math.sqrt(dx * dx + dz * dz);
            if (h < 1.0E-3D || (field > 0.0D && h <= MOB_MIN_DISTANCE) || !player.hasLineOfSight(target)) {
                continue;
            }
            double push = FIELD_ACCEL * Math.abs(field) * weight * Math.signum(field);
            Vec3 velocity = target.getDeltaMovement();
            Vec3 next = clampHorizontal(velocity, velocity.add(dx / h * push, 0.0D, dz / h * push), FIELD_MAX_SPEED);
            target.setDeltaMovement(next);
            target.hurtMarked = true; // sends the motion to clients (and to a moved player)
            moved++;
        }
    }

    /**
     * Keeps the horizontal speed under {@code max}, but never slows something that was already faster (a knockback).
     */
    static Vec3 clampHorizontal(Vec3 before, Vec3 after, double max) {
        double speed = Math.sqrt(after.x * after.x + after.z * after.z);
        double limit = Math.max(max, Math.sqrt(before.x * before.x + before.z * before.z));
        if (speed <= limit || speed < 1.0E-9D) {
            return after;
        }
        double scale = limit / speed;
        return new Vec3(after.x * scale, after.y, after.z * scale);
    }

    /** An item this player threw (any age, or less than 2 seconds ago: cheap age check first, then the owner lookup). */
    private static boolean ownThrow(ItemEntity item, ServerPlayer player, boolean anyAge) {
        return (anyAge || item.getAge() < OWN_THROW_GRACE_TICKS) && item.getOwner() == player;
    }

    /** Cached line of sight from the player's eyes to the item: 1 visible, 0 hidden, -1 not cached (or expired). */
    private static int cachedVisibility(ServerPlayer player, ItemEntity item, long now) {
        long cached = LOS_CACHE.getOrDefault(losKey(player, item), Long.MIN_VALUE);
        if (cached != Long.MIN_VALUE && (cached >> 1) >= now) {
            return (int) (cached & 1L);
        }
        return -1;
    }

    /** Casts the line-of-sight ray from the player's eyes to the item and caches it for a few ticks. */
    private static boolean castVisibility(ServerPlayer player, ItemEntity item, long now) {
        Vec3 eye = player.getEyePosition();
        Vec3 target = item.position().add(0.0D, item.getBbHeight() * 0.5D, 0.0D);
        boolean clear = player.level().clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                .getType() == HitResult.Type.MISS;
        if (LOS_CACHE.size() >= LOS_CACHE_MAX) {
            LOS_CACHE.clear(); // hard bound; entries are only a few ticks of saved rays
        }
        LOS_CACHE.put(losKey(player, item), ((now + LOS_CACHE_TICKS) << 1) | (clear ? 1L : 0L));
        return clear;
    }

    /** The {@code k} nearest items, nearest first: a bounded max-heap, so a huge pile costs O(N log k), not a full sort. */
    static <T extends net.minecraft.world.entity.Entity> List<T> nearest(List<T> items, Vec3 centre, int k) {
        java.util.PriorityQueue<T> heap = new java.util.PriorityQueue<>(k + 1,
                Comparator.comparingDouble((T item) -> item.position().distanceToSqr(centre)).reversed());
        for (T item : items) {
            heap.add(item);
            if (heap.size() > k) {
                heap.poll();
            }
        }
        List<T> out = new ArrayList<>(heap);
        out.sort(Comparator.comparingDouble(item -> item.position().distanceToSqr(centre)));
        return out;
    }

    private static long losKey(ServerPlayer player, ItemEntity item) {
        return ((long) item.getId() << 32) | (player.getId() & 0xFFFFFFFFL);
    }

    private static void purgeLos(long now) {
        LOS_CACHE.long2LongEntrySet().removeIf(e -> (e.getLongValue() >> 1) < now - LOS_CACHE_TICKS);
    }

    private static void maybeLightning(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        if (!level.isThundering() || !level.isRainingAt(head)) {
            return;
        }
        if (player.getRandom().nextInt(Config.MAGNET_LIGHTNING_ONE_IN.get()) != 0) {
            return;
        }
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(Vec3.atBottomCenterOf(player.blockPosition()));
            level.addFreshEntity(bolt);
        }
    }

    private static boolean loggedFailure;

    static void logOnce(RuntimeException ex) {
        if (!loggedFailure) {
            loggedFailure = true;
            OhNoMoreMeteors.LOGGER.warn("[ohnomoremeteors] A magnet update failed; magnets may skip updates (this is logged once).", ex);
        }
    }
}
