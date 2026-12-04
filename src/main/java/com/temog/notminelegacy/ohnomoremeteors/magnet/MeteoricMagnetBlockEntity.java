package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.registry.ModFrostery;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Meteoric Magnet's block entity. It saves nothing: the mode and the redstone state live in the block state, and
 * everything here is a transient cache (line-of-sight results, how long a mob has been held, the last switch time).
 * Server only, cleared when the block is removed or its chunk unloads.
 */
public class MeteoricMagnetBlockEntity extends BlockEntity {

    /** Fixed per position: spreads the 4-tick updates of many magnets over the 4 phases. */
    final int phase;
    long lastSwitchTick = Long.MIN_VALUE / 2;
    /** Items moved / inspected by the last update (read by the gametests). */
    int lastMoved;
    int lastInspected;
    int lastMobsMoved;
    /** Predicate visits of the last item query and the last living query (work-budget instrumentation). */
    int lastVisited;
    int lastMobVisits;
    /** Entities stepped over by the last item scan (work-budget instrumentation). */
    int lastSkipped;
    /** Persistent scan positions (fair continuation over big piles). */
    final MagnetBlockTicker.ScanCursor itemCursor = new MagnetBlockTicker.ScanCursor();
    final MagnetBlockTicker.ScanCursor mobCursor = new MagnetBlockTicker.ScanCursor();
    /** Item entity id -> (expiry game time << 1 | visible). */
    final Int2LongOpenHashMap losCache = new Int2LongOpenHashMap();
    /** Mob entity id -> game time of its first move in the current hold, and of its last move (expiry). */
    final Int2LongOpenHashMap holdStart = new Int2LongOpenHashMap();
    final Int2LongOpenHashMap holdLast = new Int2LongOpenHashMap();
    /** Mob entity id -> game time until which it is left alone. */
    final Int2LongOpenHashMap releasedUntil = new Int2LongOpenHashMap();

    public MeteoricMagnetBlockEntity(BlockPos pos, BlockState state) {
        super(ModFrostery.METEORIC_MAGNET_BLOCK_ENTITY.get(), pos, state);
        this.phase = (int) Mth.getSeed(pos);
    }

    public int lastMoved() {
        return lastMoved;
    }

    public int lastInspected() {
        return lastInspected;
    }

    public int lastMobsMoved() {
        return lastMobsMoved;
    }

    public int lastVisited() {
        return lastVisited;
    }

    public int lastMobVisits() {
        return lastMobVisits;
    }

    public int lastSkipped() {
        return lastSkipped;
    }

    public MagnetBlockTicker.ScanCursor itemCursor() {
        return itemCursor;
    }

    public MagnetBlockTicker.ScanCursor mobCursor() {
        return mobCursor;
    }

    public boolean isHeld(int entityId) {
        return holdStart.containsKey(entityId);
    }

    public boolean isReleased(int entityId, long now) {
        return releasedUntil.getOrDefault(entityId, Long.MIN_VALUE) > now;
    }

    void clearCaches() {
        losCache.clear();
        holdStart.clear();
        holdLast.clear();
        releasedUntil.clear();
        itemCursor.reset();
        mobCursor.reset();
    }

    @Override
    public void setRemoved() {
        clearCaches();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        clearCaches();
        super.onChunkUnloaded();
    }
}
