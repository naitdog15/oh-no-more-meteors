package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * The server side of the Meteoric Magnet block (the block has a ticker only while its mode is Pull or Push and no
 * redstone signal reaches it).
 *
 * Work caps: an update every 4 ticks (staggered by position), only while a non-spectator player is within
 * {@code magnetBlockPlayerRange}; per update at most {@code magnetMaxItemsPerTick} items moved (64 inspected, 32 fresh
 * rays) and {@link #BLOCK_MAX_MOBS} mobs (8 rays); bounded, abortable entity scans with a persistent cursor
 * ({@link #scan}); and a server-wide budget per tick shared by all magnets, charged for the scans before any move.
 * Nothing loads chunks: a ray or a hazard check that would leave the loaded chunks skips the target.
 *
 * Items: Pull is sideways and down only (never up), Push is sideways only, so stacked or staggered magnets can never
 * make an item float. Living things: the armour field's weight rule times (1 - knockback resistance), sideways only,
 * through velocity only (never a teleport), with a look-ahead that skips a push into lava, fire, a cliff or an
 * unloaded chunk, and a hold/release timer so nothing is pinned for ever.
 */
@Mod.EventBusSubscriber(modid = com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MagnetBlockTicker {

    /** A pulled item is left alone this close to the block's centre (it rests against the cube). */
    static final double BLOCK_PULL_RELEASE = 1.25D;
    static final int BLOCK_MAX_MOBS = 4;
    /** Most entities one update tests for items / for living things (see {@link #scan}). */
    public static final int VISIT_CAP = 512;
    public static final int MOB_VISIT_CAP = 256;
    /** Most entities one update steps over inside a section to reach its cursor spot. */
    public static final int SKIP_CAP = 4 * VISIT_CAP;
    public static final int MOB_SKIP_CAP = 4 * MOB_VISIT_CAP;
    /** Fewest tests a scan wants after stepping over the stored spot; with less allowance it tests the front instead. */
    private static final int FRONT_TESTS = 16;
    private static final int LOS_CACHE_MAX = 256;
    static final int HOLD_MAP_MAX = 64;

    /** Entities all magnet blocks may still move this server tick. Reset at the start of every server tick. */
    static int serverBudgetLeft;

    /** Gametest access to the shared budget (read it, or set it just before a direct {@link #runUpdate}). */
    public static int serverBudgetLeft() {
        return serverBudgetLeft;
    }

    public static void setServerBudgetLeft(int value) {
        serverBudgetLeft = value;
    }

    /** Runs one update of the magnet at {@code pos} now, without the 4-tick phase gate (gametests only). */
    public static void runUpdate(ServerLevel level, BlockPos pos, MeteoricMagnetBlockEntity be) {
        update(level, pos, level.getBlockState(pos), be, level.getGameTime());
    }

    private MagnetBlockTicker() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            serverBudgetLeft = Config.MAGNET_BLOCK_SERVER_BUDGET.get();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MeteoricMagnetBlockEntity be) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        long now = server.getGameTime();
        if (((now + be.phase) & 3) != 0) {
            return;
        }
        try {
            update(server, pos, state, be, now);
        } catch (RuntimeException ex) {
            MagnetTicker.logOnce(ex);
        }
    }

    private static void update(ServerLevel level, BlockPos pos, BlockState state, MeteoricMagnetBlockEntity be, long now) {
        be.lastMoved = 0;
        be.lastInspected = 0;
        be.lastMobsMoved = 0;
        if (!Config.MAGNETISM_ENABLED.get() || !Config.MAGNET_BLOCK_ENABLED.get()) {
            return;
        }
        MagnetMode mode = state.getValue(MeteoricMagnetBlock.MODE).magnet();
        if (mode == MagnetMode.OFF || state.getValue(MeteoricMagnetBlock.POWERED)) {
            return;
        }
        if (serverBudgetLeft <= 0 && !needsMeteorCharge(level, pos, be, now)) {
            return; // budget spent and nothing for the meteor charge to do: no player search
        }
        Vec3 centre = Vec3.atCenterOf(pos);
        if (level.getNearestPlayer(centre.x, centre.y, centre.z, Config.MAGNET_BLOCK_PLAYER_RANGE.get(),
                EntitySelector.NO_SPECTATORS.and(Entity::isAlive)) == null) {
            return; // no player near: the meteor charge pauses (it is not reset)
        }
        // the meteor charge costs no budget, so a starved budget never freezes it
        tickMeteorCharge(level, pos, be, mode, now);
        if (serverBudgetLeft <= 0) {
            return;
        }
        serverBudgetLeft--; // every update costs at least 1, so many idle magnets still run out
        double range = MeteoricMagnetBlock.effectiveRange();
        double field = MeteoricMagnetBlock.effectiveStrength() * mode.sign();
        moveItems(level, pos, be, centre, range, field, now);
        if (serverBudgetLeft > 0 && (Config.MAGNET_BLOCK_AFFECTS_MOBS.get() || Config.MAGNET_BLOCK_AFFECTS_PLAYERS.get())) {
            moveLiving(level, pos, be, centre, range, field, now);
        }
    }

    // ---- meteor charge ----

    /** True while the block is still charging, or charged with its meteor field entry due for a refresh. */
    private static boolean needsMeteorCharge(ServerLevel level, BlockPos pos, MeteoricMagnetBlockEntity be, long now) {
        if (!Config.MAGNET_BLOCK_METEOR_ENABLED.get()) {
            return false;
        }
        return !be.isMeteorCharged() || MagnetMeteorField.get(level, pos, now + MagnetMeteorField.EXPIRY_TICKS / 2) == null;
    }

    /** One update's worth (4 ticks) of meteor charge; a charged block refreshes its entry in the meteor field. */
    static void tickMeteorCharge(ServerLevel level, BlockPos pos, MeteoricMagnetBlockEntity be, MagnetMode mode, long now) {
        if (!Config.MAGNET_BLOCK_METEOR_ENABLED.get()) {
            return;
        }
        int max = Config.MAGNET_BLOCK_METEOR_CHARGE_TICKS.get();
        if (be.chargeTicks < max) {
            int before = be.chargeTicks;
            be.chargeTicks = Math.min(max, be.chargeTicks + 4);
            // saved every 80 ticks and on reaching full charge, not on every update (no chunk dirtying each tick)
            if (be.chargeTicks >= max || before / 80 != be.chargeTicks / 80) {
                be.setChanged();
            }
            if (be.chargeTicks < max) {
                return;
            }
            // just charged: a one-off sound and burst, so the end of the long charge-up is noticed
            Vec3 c = Vec3.atCenterOf(pos);
            level.sendParticles(mode == MagnetMode.PULL ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD,
                    c.x, c.y + 0.6D, c.z, 40, 0.6D, 0.6D, 0.6D, 0.1D);
            level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, mode == MagnetMode.PULL ? 1.4F : 0.8F);
        }
        MagnetMeteorField.put(level, pos, mode, now);
        if (now - be.lastChargeCue >= 40L) {
            be.lastChargeCue = now;
            Vec3 c = Vec3.atCenterOf(pos);
            ParticleOptions particle = mode == MagnetMode.PULL ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD;
            for (int i = 0; i < 12; i++) {
                double a = i * (Math.PI * 2.0D / 12.0D);
                level.sendParticles(particle, c.x + Math.cos(a) * 0.9D, c.y + 0.6D, c.z + Math.sin(a) * 0.9D,
                        1, 0.0D, 0.05D, 0.0D, 0.01D);
            }
        }
    }

    // ---- items ----

    private static void moveItems(ServerLevel level, BlockPos pos, MeteoricMagnetBlockEntity be, Vec3 centre,
                                  double range, double field, long now) {
        boolean pull = field > 0.0D;
        double range2 = range * range;
        double release2 = BLOCK_PULL_RELEASE * BLOCK_PULL_RELEASE;
        // Settled items (Pull, within the release radius) are left out inside the query, so a ring of items resting
        // against the block never uses up the budget. The query is an abortable scan with a persistent cursor (see
        // scan): bounded work per update, charged to the shared server budget before any item is moved, and every
        // item in range is reached within a few updates however big the pile in front of it.
        if (serverBudgetLeft <= 0) {
            return;
        }
        int inspectBudget = Math.min(Config.MAGNET_MAX_ITEMS_PER_TICK.get(), serverBudgetLeft) * 4;
        List<ItemEntity> items = new java.util.ArrayList<>();
        int work = scan(level, new AABB(pos).inflate(range), ItemEntity.class, be.itemCursor, VISIT_CAP, SKIP_CAP,
                queryUnits(), item -> {
                    if (!MagnetTargets.movableItem(item)) {
                        return false;
                    }
                    double d2 = item.position().distanceToSqr(centre);
                    // an item already known to be out of sight (fresh LOS cache) does not take a window slot
                    return d2 <= range2 && !(pull && d2 < release2) && cached(be, item.getId(), now) != 0;
                }, items, inspectBudget);
        be.lastVisited = be.itemCursor.lastEvaluated;
        be.lastSkipped = be.itemCursor.lastSkipped;
        serverBudgetLeft -= work;
        // recomputed after the query was charged: never more moves than the budget still holds
        int cap = Math.min(Config.MAGNET_MAX_ITEMS_PER_TICK.get(), serverBudgetLeft);
        if (cap <= 0) {
            return;
        }
        if (items.isEmpty()) {
            return;
        }
        items.sort(java.util.Comparator.comparingDouble((ItemEntity e) -> e.position().distanceToSqr(centre)));
        double push = MagnetTicker.FIELD_ACCEL * Math.abs(field);
        int moved = 0;
        int inspected = 0;
        int freshRays = 0;
        int rayBudget = cap * 2;
        int cacheMax = Math.max(LOS_CACHE_MAX, 2 * inspectBudget);
        for (ItemEntity item : items) {
            // moves and the rays cast so far are both charged to the shared budget: never start one the budget cannot pay
            if (moved >= cap || ++inspected > inspectBudget || moved + (freshRays + 7) / 8 >= serverBudgetLeft) {
                break;
            }
            if (item.isInLava()) {
                continue; // an item already in lava is not touched
            }
            Vec3 to = centre.subtract(item.position());
            double dist = to.length();
            if (dist < 1.0E-3D) {
                continue;
            }
            int seen = cached(be, item.getId(), now);
            if (seen < 0) {
                // rays are charged to the shared budget too (one unit per 8), so stop casting when it is gone
                // (the new ray, the move it leads to and the rays before must all fit)
                if (freshRays >= rayBudget || moved + 1 + (freshRays + 8) / 8 > serverBudgetLeft) {
                    break;
                }
                freshRays++;
                seen = visible(level, centre, item, item.position().add(0.0D, item.getBbHeight() * 0.5D, 0.0D)) ? 1 : 0;
                if (be.losCache.size() >= cacheMax) {
                    be.losCache.int2LongEntrySet().removeIf(e -> (e.getLongValue() >> 1) < now);
                    if (be.losCache.size() >= cacheMax) {
                        be.losCache.clear();
                    }
                }
                be.losCache.put(item.getId(), ((now + MagnetTicker.LOS_CACHE_TICKS) << 1) | seen);
            }
            if (seen == 0) {
                continue;
            }
            Vec3 dir = to.scale(1.0D / dist);
            Vec3 velocity = item.getDeltaMovement();
            double dx;
            double dy = 0.0D;
            double dz;
            if (pull) {
                dx = dir.x * push;
                dz = dir.z * push;
                if (dir.y < 0.0D) {
                    dy = dir.y * push; // a magnet below an item pulls it down; an item below the magnet is never lifted
                }
            } else {
                double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
                if (h < 1.0E-3D) {
                    continue; // straight above or below: Push never moves items vertically
                }
                dx = -dir.x / h * push;
                dz = -dir.z / h * push;
            }
            Vec3 next = MagnetTicker.clampHorizontal(velocity, velocity.add(dx, dy, dz), MagnetTicker.FIELD_MAX_SPEED);
            if (itemHazardAhead(level, item, next)) {
                continue; // never push an item into lava, fire, a portal or the void (a pushed item would be lost)
            }
            item.setDeltaMovement(next);
            item.hasImpulse = true;
            moved++;
        }
        be.lastMoved = moved;
        be.lastInspected = inspected;
        serverBudgetLeft -= moved + (freshRays + 7) / 8;
    }

    /**
     * True when the cell half a block ahead of the item's next horizontal motion (or the cell below it) would destroy or
     * lose an item: unloaded, lava, fire, magma, cactus, a campfire, a portal, or the void.
     */
    static boolean itemHazardAhead(ServerLevel level, ItemEntity item, Vec3 next) {
        BlockPos probe = BlockPos.containing(item.getX() + Math.signum(next.x) * 0.5D, item.getY(), item.getZ() + Math.signum(next.z) * 0.5D);
        if (!level.isLoaded(probe)) {
            return true;
        }
        if (itemHazardCell(level.getBlockState(probe))) {
            return true;
        }
        BlockPos below = probe.below();
        if (below.getY() < level.getMinBuildHeight() || !level.isLoaded(below)) {
            return true;
        }
        BlockState belowState = level.getBlockState(below);
        if (itemHazardCell(belowState)) {
            return true;
        }
        if (belowState.isAir()) {
            BlockPos deeper = below.below();
            return deeper.getY() < level.getMinBuildHeight() || !level.isLoaded(deeper) || itemHazardCell(level.getBlockState(deeper));
        }
        return false;
    }

    private static boolean itemHazardCell(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        return state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS) || state.is(BlockTags.CAMPFIRES) || state.is(Blocks.NETHER_PORTAL)
                || state.is(Blocks.END_PORTAL);
    }

    private static int cached(MeteoricMagnetBlockEntity be, int id, long now) {
        long value = be.losCache.getOrDefault(id, Long.MIN_VALUE);
        if (value != Long.MIN_VALUE && (value >> 1) >= now) {
            return (int) (value & 1L);
        }
        return -1;
    }

    /**
     * Line of sight from the block to a target: a ray from just outside the block's cube (a ray from the centre would
     * hit the block itself) with collider shapes, so glass blocks it. The ray starts 0.002 outside the cube surface actually crossed (no fixed offset, no short-range bypass). Never loads chunks: a ray over unloaded chunks counts as blocked.
     */
    static boolean visible(ServerLevel level, Vec3 centre, Entity target, Vec3 to) {
        Vec3 line = to.subtract(centre);
        double reach = Math.max(Math.abs(line.x), Math.max(Math.abs(line.y), Math.abs(line.z)));
        if (reach < 1.0E-6D) {
            return true;
        }
        double surface = 0.5D / reach; // fraction of the line at which it leaves the cube of the magnet
        if (surface >= 1.0D) {
            return true; // the target is inside the cube itself: nothing can lie between
        }
        double length = line.length();
        if (length * (1.0D - surface) <= 0.004D) {
            return true; // the target sits on the cube surface
        }
        // start 0.002 outside the real surface point so a thin collider flush against the face is still tested
        Vec3 from = centre.add(line.scale(surface + 0.002D / length));
        if (!level.hasChunksAt(BlockPos.containing(from), BlockPos.containing(to))) {
            return false;
        }
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target))
                .getType() == HitResult.Type.MISS;
    }

    // ---- the bounded entity scan ----

    /**
     * A persistent scan position: which section-aligned piece of the query box comes next, and how many of its own
     * entities to step over before evaluating. Transient (never saved), one per magnet per query kind.
     */
    public static final class ScanCursor {
        int section;
        int skip;
        /** Instrumentation of the last scan (read by the gametests). */
        int lastEvaluated;
        int lastSkipped;
        int lastWork;
        int peakSkip;

        void reset() {
            section = 0;
            skip = 0;
        }

        public int section() {
            return section;
        }

        public int skip() {
            return skip;
        }

        public int lastEvaluated() {
            return lastEvaluated;
        }

        public int lastSkipped() {
            return lastSkipped;
        }

        public int lastWork() {
            return lastWork;
        }

        public int peakSkip() {
            return peakSkip;
        }
    }

    /** Most budget units one query may take: half of what is left (at least 1), so moves always keep a share. */
    private static int queryUnits() {
        return Math.max(1, (serverBudgetLeft + 1) / 2);
    }

    /**
     * Collects up to {@code limit} entities of {@code type} inside {@code box} that pass {@code test}, starting where
     * the last scan of this cursor stopped. Bounded and abortable: the box is split into the 16-block sections it
     * overlaps (8 at range 4, at most 27 at range 8); inside a section the first {@code cursor.skip} own entities are
     * stepped over (a counter only, no test, never more than {@code skipCap}), then at most {@code evalCap} entities in
     * all are tested. The traversal is aborted (vanilla stops iterating) when the result list is full, the evaluation cap
     * is hit or the work allowance runs out; the cursor then keeps the spot (never moving it backwards), so the next
     * update goes on from there and every entity in range is reached within a few updates. With too little allowance to
     * reach the stored spot, the front of the section is tested and the spot kept. Work: a tested entity costs 8, a stepped-over one 1, and 256
     * work is one budget unit; at most {@code maxUnits} units are spent and the units spent are returned.
     *
     * Known limit (owner review): one single section holding more than skipCap + evalCap entities in range has its
     * tail beyond that point never reached; the cursor moves on to the next section instead.
     */
    public static <T extends Entity> int scan(ServerLevel level, AABB box, Class<T> type, ScanCursor cursor,
                                              int evalCap, int skipCap, int maxUnits,
                                              java.util.function.Predicate<T> test, List<T> out, int limit) {
        int sx0 = SectionPos.blockToSectionCoord(Mth.floor(box.minX));
        int sy0 = SectionPos.blockToSectionCoord(Mth.floor(box.minY));
        int sz0 = SectionPos.blockToSectionCoord(Mth.floor(box.minZ));
        int nx = SectionPos.blockToSectionCoord(Mth.floor(box.maxX - 1.0E-7D)) - sx0 + 1;
        int ny = SectionPos.blockToSectionCoord(Mth.floor(box.maxY - 1.0E-7D)) - sy0 + 1;
        int nz = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ - 1.0E-7D)) - sz0 + 1;
        int sections = nx * ny * nz;
        long workCap = Math.min((long) evalCap * 8L + skipCap, (long) Math.max(0, maxUnits) * 256L);
        if (cursor.section >= sections || cursor.section < 0) {
            cursor.reset();
        }
        EntityTypeTest<Entity, T> typeTest = EntityTypeTest.forClass(type);
        LevelEntityGetter<Entity> getter = level.getEntities();
        int[] evaluated = {0};
        int[] skipped = {0};
        long[] work = {0L};
        int[] stop = {0}; // 0 running, 1 aborted (window full, test cap or work allowance)
        int start = cursor.section;
        int stored = Math.min(cursor.skip, skipCap);
        // Too little allowance to step over the stored spot and still test a few: test the front of that section this
        // update and keep the stored spot (a later update with more budget goes on from it; the magnet never stalls).
        boolean front = stored > 0 && (long) stored + 8L * FRONT_TESTS > workCap;
        int skip = front ? 0 : stored;
        for (int n = 0; n < sections && stop[0] == 0 && work[0] < workCap; n++) {
            int s = (start + n) % sections;
            int ix = s % nx;
            int iy = (s / nx) % ny;
            int iz = s / (nx * ny);
            double minX = Math.max(box.minX, SectionPos.sectionToBlockCoord(sx0 + ix));
            double minY = Math.max(box.minY, SectionPos.sectionToBlockCoord(sy0 + iy));
            double minZ = Math.max(box.minZ, SectionPos.sectionToBlockCoord(sz0 + iz));
            double maxX = Math.min(box.maxX, SectionPos.sectionToBlockCoord(sx0 + ix + 1));
            double maxY = Math.min(box.maxY, SectionPos.sectionToBlockCoord(sy0 + iy + 1));
            double maxZ = Math.min(box.maxZ, SectionPos.sectionToBlockCoord(sz0 + iz + 1));
            AABB piece = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
            int toSkip = skip;
            int[] own = {0};
            cursor.section = s;
            getter.get(typeTest, piece, e -> {
                double x = e.getX();
                double y = e.getY();
                double z = e.getZ();
                work[0]++;
                if (x < minX || x >= maxX || y < minY || y >= maxY || z < minZ || z >= maxZ) {
                    skipped[0]++; // a neighbour's entity whose box reaches in: it is counted once, in its own piece
                } else if (own[0]++ < toSkip) {
                    skipped[0]++;
                } else {
                    evaluated[0]++;
                    work[0] += 7;
                    if (test.test(e)) {
                        out.add(e);
                    }
                    if (out.size() >= limit || evaluated[0] >= evalCap) {
                        stop[0] = 1;
                        return AbortableIterationConsumer.Continuation.ABORT;
                    }
                }
                if (work[0] >= workCap) {
                    stop[0] = 1;
                    return AbortableIterationConsumer.Continuation.ABORT;
                }
                return AbortableIterationConsumer.Continuation.CONTINUE;
            });
            boolean first = n == 0;
            if (stop[0] == 1 && first && front) {
                cursor.skip = stored; // only the front was tested: the stored spot stays
            } else if (stop[0] == 1 && own[0] <= toSkip) {
                cursor.skip = toSkip; // aborted while still stepping over: never move the spot backwards
            } else if (stop[0] == 1 && toSkip < skipCap) {
                cursor.skip = Math.min(own[0], skipCap); // go on right after the last entity tested
            } else {
                // the piece is done, or tested from the skip ceiling on: the next scan starts at the next piece
                cursor.section = (s + 1) % sections;
                cursor.skip = 0;
            }
            skip = 0;
        }
        cursor.peakSkip = Math.max(cursor.peakSkip, cursor.skip);
        cursor.lastEvaluated = evaluated[0];
        cursor.lastSkipped = skipped[0];
        cursor.lastWork = (int) Math.min(Integer.MAX_VALUE, work[0]);
        return work[0] == 0L ? 0 : (int) Math.min(maxUnits, (work[0] + 255L) / 256L);
    }

    // ---- living entities ----

    private static void moveLiving(ServerLevel level, BlockPos pos, MeteoricMagnetBlockEntity be, Vec3 centre,
                                   double range, double field, long now) {
        double range2 = range * range;
        int limit = 2 * BLOCK_MAX_MOBS;
        List<LivingEntity> targets = new java.util.ArrayList<>();
        int work = scan(level, new AABB(pos).inflate(range), LivingEntity.class, be.mobCursor, MOB_VISIT_CAP,
                MOB_SKIP_CAP, queryUnits(), e -> e.position().distanceToSqr(centre) <= range2
                        && MagnetTargets.canMoveByBlock(e) && MagnetTargets.weight(e) > 0.0D, targets, limit);
        be.lastMobVisits = be.mobCursor.lastEvaluated;
        serverBudgetLeft -= work;
        long holdTicks = Config.MAGNET_BLOCK_MOB_HOLD_TICKS.get();
        // A mob left alone for as long as a release lasts starts afresh. Entries are kept across scan windows: a mob
        // in a big group is moved only every few updates, but its hold time still runs from its first move.
        long holdGap = Math.max(20L, holdTicks / 2L);
        pruneHolds(be, now, holdGap);
        if (targets.isEmpty() || serverBudgetLeft <= 0) {
            return;
        }
        targets.sort(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(centre)));
        boolean pull = field > 0.0D;
        int moved = 0;
        for (LivingEntity target : targets) {
            if (moved >= BLOCK_MAX_MOBS || serverBudgetLeft <= 0) {
                break;
            }
            int id = target.getId();
            if (be.releasedUntil.getOrDefault(id, Long.MIN_VALUE) > now) {
                continue;
            }
            if (!be.holdStart.containsKey(id) && be.holdStart.size() >= HOLD_MAP_MAX) {
                continue; // its hold time cannot be tracked, so it is not moved (nothing is ever pinned untracked)
            }
            double dx = centre.x - target.getX();
            double dz = centre.z - target.getZ();
            double h = Math.sqrt(dx * dx + dz * dz);
            if (h < 1.0E-3D) {
                continue;
            }
            if (pull && h <= MagnetTicker.MOB_MIN_DISTANCE) {
                if (be.holdStart.containsKey(id)) {
                    hold(be, id, now, holdTicks); // pinned against the magnet still counts as held
                }
                continue;
            }
            double weight = MagnetTargets.weight(target);
            // a metal mob (iron golem, tag ohnomoremeteors:metallic) is what a magnet moves: its knockback resistance is waived
            double resist = target.getType().is(MagnetTargets.METALLIC_ENTITIES) ? 0.0D
                    : Mth.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0D, 1.0D);
            double share = weight * (1.0D - resist);
            double push = MagnetTicker.MOB_FIELD_ACCEL * Math.abs(field) * share * Math.signum(field);
            if (Math.abs(push) < 1.0E-6D) {
                continue;
            }
            if (!visible(level, centre, target, target.getEyePosition())) {
                continue;
            }
            Vec3 velocity = target.getDeltaMovement();
            Vec3 next = null;
            // a fast mob looks further ahead: near a hazard it is eased towards it at a lower speed instead of not at all
            for (double scale = 1.0D; scale >= 0.25D && next == null; scale *= 0.5D) {
                Vec3 tried = MagnetTicker.clampHorizontal(velocity, velocity.add(dx / h * push * scale, 0.0D, dz / h * push * scale),
                        MagnetTicker.MOB_FIELD_MAX_SPEED * scale);
                if (!hazardAhead(level, target, tried)) {
                    next = tried;
                }
            }
            if (next == null) {
                continue;
            }
            target.setDeltaMovement(next);
            target.hurtMarked = true;
            if (share >= MagnetTicker.MOB_STOP_PATH_SHARE && target instanceof Mob mob) {
                mob.getNavigation().stop(); // a heavily armoured mob cannot walk against the field; it picks a new path later
            }
            moved++;
            serverBudgetLeft--;
            hold(be, id, now, holdTicks);
        }
        if (be.releasedUntil.size() > HOLD_MAP_MAX) {
            be.releasedUntil.int2LongEntrySet().removeIf(e -> e.getLongValue() <= now);
            if (be.releasedUntil.size() > HOLD_MAP_MAX) {
                be.releasedUntil.clear();
            }
        }
        be.lastMobsMoved = moved;
    }

    /** Counts this update towards the mob's hold time; once held long enough it is released for half as long. */
    private static void hold(MeteoricMagnetBlockEntity be, int id, long now, long holdTicks) {
        long first = be.holdStart.getOrDefault(id, Long.MIN_VALUE);
        if (first == Long.MIN_VALUE) {
            first = now;
            be.holdStart.put(id, now);
        }
        be.holdLast.put(id, now);
        if (now - first >= holdTicks) {
            be.releasedUntil.put(id, now + Math.max(1L, holdTicks / 2L));
            be.holdStart.remove(id);
            be.holdLast.remove(id);
        }
    }

    /** Drops the hold entries of mobs not moved for {@code gap} ticks (they were free that long). */
    private static void pruneHolds(MeteoricMagnetBlockEntity be, long now, long gap) {
        if (be.holdLast.isEmpty()) {
            return;
        }
        it.unimi.dsi.fastutil.ints.IntIterator ids = be.holdLast.keySet().iterator();
        while (ids.hasNext()) {
            int id = ids.nextInt();
            if (now - be.holdLast.get(id) > gap) {
                ids.remove();
                be.holdStart.remove(id);
            }
        }
    }

    /**
     * Looks ahead along the motion (at least 0.6 block, more for a fast mover) and reports a push that would end in
     * lava, fire, another non-water fluid, over a cliff or the void, or in an unloaded chunk. Every block cell that the
     * entity's real footprint (its full width) sweeps over is checked, except the cells it already stands in (so a mob
     * at a ledge can still be moved back from it).
     */
    public static boolean hazardAhead(ServerLevel level, LivingEntity target, Vec3 next) {
        double horizontal = Math.sqrt(next.x * next.x + next.z * next.z);
        if (horizontal < 1.0E-6D) {
            return false;
        }
        double look = Math.max(0.6D, horizontal * 8.0D);
        double ex = next.x / horizontal * look;
        double ez = next.z / horizontal * look;
        double half = target.getBbWidth() * 0.5D;
        double x0 = target.getX();
        double z0 = target.getZ();
        double y = target.getY();
        final double eps = 1.0E-7D;
        int curMinX = Mth.floor(x0 - half + eps);
        int curMaxX = Mth.floor(x0 + half - eps);
        int curMinZ = Mth.floor(z0 - half + eps);
        int curMaxZ = Mth.floor(z0 + half - eps);
        int minX = Mth.floor(Math.min(x0, x0 + ex) - half + eps);
        int maxX = Mth.floor(Math.max(x0, x0 + ex) + half - eps);
        int minZ = Mth.floor(Math.min(z0, z0 + ez) - half + eps);
        int maxZ = Mth.floor(Math.max(z0, z0 + ez) + half - eps);
        double reach = 0.5D + half - eps;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (cx >= curMinX && cx <= curMaxX && cz >= curMinZ && cz <= curMaxZ) {
                    continue;
                }
                // does the square footprint, slid from t = 0 to 1 along (ex, ez), overlap this cell?
                double[] t = {0.0D, 1.0D};
                if (!slab(x0, ex, cx + 0.5D, reach, t) || !slab(z0, ez, cz + 0.5D, reach, t)) {
                    continue;
                }
                if (hazardAt(level, new Vec3(cx + 0.5D, y, cz + 0.5D))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Narrows {@code t} to where |a + d t - c| < r; false when nothing is left. */
    private static boolean slab(double a, double d, double c, double r, double[] t) {
        if (Math.abs(d) < 1.0E-9D) {
            return Math.abs(a - c) < r;
        }
        double t1 = (c - r - a) / d;
        double t2 = (c + r - a) / d;
        if (t1 > t2) {
            double swap = t1;
            t1 = t2;
            t2 = swap;
        }
        t[0] = Math.max(t[0], t1);
        t[1] = Math.min(t[1], t2);
        return t[0] < t[1];
    }

    /** True when standing at {@code p} would be in lava, fire or non-water fluid, above a drop of 4+ blocks, in the void, or unloaded. */
    public static boolean hazardAt(ServerLevel level, Vec3 p) {
        BlockPos feet = BlockPos.containing(p);
        if (!level.isLoaded(feet) || feet.getY() < level.getMinBuildHeight() + 1) {
            return true;
        }
        if (dangerous(level.getBlockState(feet)) || dangerous(level.getBlockState(feet.above()))) {
            return true;
        }
        for (int i = 1; i <= 4; i++) {
            BlockState below = level.getBlockState(feet.below(i));
            FluidState fluid = below.getFluidState();
            if (!fluid.isEmpty() && !fluid.is(FluidTags.WATER)) {
                return true; // lava (or another non-water fluid) under the spot
            }
            if (below.is(Blocks.MAGMA_BLOCK) || below.is(Blocks.CAMPFIRE) || below.is(Blocks.SOUL_CAMPFIRE) || below.is(BlockTags.FIRE)) {
                return true;
            }
            if (below.blocksMotion() || fluid.is(FluidTags.WATER)) {
                return false; // something to stand on
            }
        }
        return true; // nothing within 4 blocks below: a cliff or the void
    }

    private static boolean dangerous(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty() && !fluid.is(FluidTags.WATER)) {
            return true;
        }
        return state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE);
    }
}
