package com.temog.notminelegacy.ohnomoremeteors.fix;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * ommFixes.fixStructureDepth. Oh My, Meteors! blasts first and then walks down through the new air to the crater floor
 * and builds its structure there, so a big meteor leaves a deep hole with the structure at the bottom. This keeps the
 * blast but puts back every block it removed below a shallow bowl (the same idea as the add-on's own CraterBuilder
 * carve): the floor top is {@code ground - depth} at the centre, rising to the ground at the bowl radius, and outside
 * the bowl only the top layer may go. OMM's own offset walk then ends on that floor and the structure stands on or
 * at the original surface.
 *
 * Only blocks the blast removed are restored (air now, solid before, no block entity), nothing is written over
 * anything else, and at most {@link #MAX_WRITES} blocks are written. The cube is read once before the blast.
 */
public final class StructureDepth {

    private static final int MAX_WRITES = 24000;
    private static final int MAX_RADIUS = 24;

    private StructureDepth() {
    }

    /** What the cube around the impact held before the blast. */
    public static final class Snapshot {
        final int cx;
        final int cz;
        final int minY;
        final int minX;
        final int minZ;
        final int side;
        final int height;
        final int radius;
        final int bowlRadius;
        final int depth;
        final int centreGround;
        final BlockState[] states;
        final int[] ground;

        Snapshot(int cx, int cz, int minX, int minZ, int minY, int side, int height, int radius, int bowlRadius, int depth,
                 int centreGround, BlockState[] states, int[] ground) {
            this.cx = cx;
            this.cz = cz;
            this.minX = minX;
            this.minZ = minZ;
            this.minY = minY;
            this.side = side;
            this.height = height;
            this.radius = radius;
            this.bowlRadius = bowlRadius;
            this.depth = depth;
            this.centreGround = centreGround;
            this.states = states;
            this.ground = ground;
        }

        int index(int x, int y, int z) {
            return (y * side + z) * side + x;
        }
    }

    /** Reads the cube before the blast. Null when the fix is off, the ground at the centre is unknown, or the chunk is not loaded. */
    public static Snapshot capture(ServerLevel level, Vec3 centre, int meteorSize) {
        if (!Config.FIX_STRUCTURE_DEPTH.get() && !Config.FIX_EXPOSE_CLUSTER.get()) {
            return null;
        }
        int radius = Mth.clamp(meteorSize + 3, 4, MAX_RADIUS);
        int cx = Mth.floor(centre.x);
        int cz = Mth.floor(centre.z);
        int cy = Mth.floor(centre.y);
        int side = radius * 2 + 1;
        int minY = Math.max(level.getMinBuildHeight(), cy - radius - 4);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, cy + radius);
        int height = maxY - minY + 1;
        if (height < 4) {
            return null;
        }
        int minX = cx - radius;
        int minZ = cz - radius;
        BlockState[] states = new BlockState[side * side * height];
        int[] ground = new int[side * side];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                int top = Integer.MIN_VALUE;
                for (int y = 0; y < height; y++) {
                    pos.set(minX + x, minY + y, minZ + z);
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    states[(y * side + z) * side + x] = state;
                    if (state.blocksMotion() && state.getFluidState().isEmpty()
                            && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS) && !state.is(Blocks.SNOW)) {
                        top = minY + y; // ascending: the last hit is the highest ground
                    }
                }
                ground[z * side + x] = top;
            }
        }
        int centreGround = ground[radius * side + radius];
        if (centreGround == Integer.MIN_VALUE) {
            return null;
        }
        int bowlRadius = Mth.clamp(Math.round(0.6F * meteorSize), 2, radius - 1);
        int depth = Mth.clamp((int) Math.ceil(0.25D * meteorSize), 2, Math.max(2, Config.STRUCTURE_MAX_DEPTH.get()));
        return new Snapshot(cx, cz, minX, minZ, minY, side, height, radius, bowlRadius, depth, centreGround, states, ground);
    }

    /** Puts back what the blast removed below the shallow bowl. Returns how many blocks were written. */
    public static int restore(ServerLevel level, Snapshot snap) {
        if (snap == null || !Config.FIX_STRUCTURE_DEPTH.get()) {
            return 0;
        }
        int written = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = 0; z < snap.side; z++) {
            for (int x = 0; x < snap.side; x++) {
                int col = snap.ground[z * snap.side + x];
                if (col == Integer.MIN_VALUE) {
                    continue;
                }
                double dx = snap.minX + x - snap.cx;
                double dz = snap.minZ + z - snap.cz;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > snap.radius) {
                    continue;
                }
                int floorTop;
                if (d <= snap.bowlRadius) {
                    double k = d / snap.bowlRadius;
                    floorTop = (int) Math.floor(snap.centreGround - snap.depth * (1.0D - k * k));
                } else {
                    floorTop = col - 1;
                }
                for (int y = 0; y < snap.height; y++) {
                    int wy = snap.minY + y;
                    if (wy > floorTop) {
                        break;
                    }
                    BlockState before = snap.states[snap.index(x, y, z)];
                    if (before == null || before.isAir() || before.hasBlockEntity() || !before.getFluidState().isEmpty()) {
                        continue;
                    }
                    pos.set(snap.minX + x, wy, snap.minZ + z);
                    BlockState now = level.getBlockState(pos);
                    if (!now.isAir()) {
                        continue;
                    }
                    if (written >= MAX_WRITES) {
                        return written;
                    }
                    level.setBlock(pos, before, Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                    written++;
                }
            }
        }
        return written;
    }

    /** Enough for the largest bowl (rim 14, a few blocks deep is under 2000 blocks); the cap is a safety net, not a target. */
    private static final int EXPOSE_MAX_WRITES = 3000;
    /** Blocks at or above this blast resistance (obsidian, reinforced deepslate...) are never removed by the exposure pass. */
    private static final float EXPOSE_MAX_RESISTANCE = 1200.0F;

    /**
     * ommFixes.exposeCluster: after OMM built its structure, digs a bowl down to the top of the cluster. The cluster = every block of the
     * cube that is solid now and was not there before the blast (the structure; blast fire and restored blocks are excluded). Around its
     * centre every non-cluster block above a paraboloid that starts at the cluster top and rises to the original ground at the bowl rim is
     * removed. When no cluster is found (structure off, nothing built, built outside the cube) a plain bowl is carved at the impact column
     * instead, so a meteor never lands without a crater. Claims are respected through OMM's own check (fail closed); fluids, block
     * entities and very hard blocks are kept; the writes send the change to clients without neighbour updates. Logs one INFO line per impact
     * (ommFixes.exposeLog). Returns the blocks removed.
     */
    public static int expose(ServerLevel level, Snapshot snap, int meteorSize) {
        if (snap == null || !Config.FIX_EXPOSE_CLUSTER.get()) {
            return 0;
        }
        int side = snap.side;
        int[] clusterTop = new int[side * side];
        java.util.Arrays.fill(clusterTop, Integer.MIN_VALUE);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int top = Integer.MIN_VALUE, minCx = Integer.MAX_VALUE, maxCx = Integer.MIN_VALUE, minCz = Integer.MAX_VALUE, maxCz = Integer.MIN_VALUE, count = 0;
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                for (int y = 0; y < snap.height; y++) {
                    BlockState before = snap.states[snap.index(x, y, z)];
                    pos.set(snap.minX + x, snap.minY + y, snap.minZ + z);
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    BlockState now = level.getBlockState(pos);
                    if (now == before || now.isAir() || !now.blocksMotion() || !now.getFluidState().isEmpty()
                            || now.is(Blocks.FIRE) || now.is(Blocks.SOUL_FIRE) || now.is(Blocks.SNOW)) {
                        continue;
                    }
                    int wy = snap.minY + y;
                    int col = z * side + x;
                    clusterTop[col] = Math.max(clusterTop[col], wy);
                    top = Math.max(top, wy);
                    minCx = Math.min(minCx, x);
                    maxCx = Math.max(maxCx, x);
                    minCz = Math.min(minCz, z);
                    maxCz = Math.max(maxCz, z);
                    count++;
                }
            }
        }
        boolean found = count > 0;
        double ccx, ccz, half, rim;
        int floorTop; // the bowl's lowest point (cluster top, or the plain crater floor)
        int rimCap = Math.max(2, snap.radius - 2); // never wider than the meteor's own blast area (size + 1)
        if (found) {
            ccx = (minCx + maxCx) / 2.0D;
            ccz = (minCz + maxCz) / 2.0D;
            half = Math.max(maxCx - minCx, maxCz - minCz) / 2.0D;
            rim = Math.min(rimCap, Math.max(snap.bowlRadius + 2.0D, half + 3.0D));
            floorTop = top;
        } else {
            ccx = snap.radius;
            ccz = snap.radius;
            half = 0.0D;
            rim = Math.min(rimCap, Math.max(2, Math.min(Mth.clamp(meteorSize, 2, 12), snap.radius - 2)));
            floorTop = snap.centreGround - snap.depth;
        }
        java.util.Map<Long, Boolean> claims = new java.util.HashMap<>();
        int written = 0;
        outer:
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                int ground = snap.ground[z * side + x];
                if (ground == Integer.MIN_VALUE) {
                    continue;
                }
                double d = Math.sqrt((x - ccx) * (x - ccx) + (z - ccz) * (z - ccz));
                if (d > rim) {
                    continue;
                }
                int own = clusterTop[z * side + x];
                int cut;
                if (own != Integer.MIN_VALUE) {
                    cut = own; // a column of the cluster: only what lies above its top goes
                } else {
                    double k = Math.max(0.0D, (d - half) / Math.max(1.0D, rim - half));
                    cut = (int) Math.floor((floorTop - 1) + (ground - (floorTop - 1)) * Math.min(1.0D, k * k));
                }
                if (cut >= ground) {
                    continue; // the bowl does not dip below the ground here: leave the surface (snow, plants, trees) alone
                }
                int topY = Math.min(ground + 2, snap.minY + snap.height - 1);
                for (int wy = cut + 1; wy <= topY; wy++) {
                    pos.set(snap.minX + x, wy, snap.minZ + z);
                    BlockState now = level.getBlockState(pos);
                    if (now.isAir() || !now.getFluidState().isEmpty() || now.hasBlockEntity()
                            || now.getDestroySpeed(level, pos) < 0.0F || now.getBlock().getExplosionResistance() >= EXPOSE_MAX_RESISTANCE) {
                        continue;
                    }
                    long key = pos.asLong();
                    Boolean ok = claims.get(key);
                    if (ok == null) {
                        try {
                            ok = me.emafire003.dev.ohmymeteors.util.MeteorUtils.canSpawnInModdedRegion(level, pos);
                        } catch (RuntimeException | LinkageError ex) {
                            ok = Boolean.FALSE; // fail closed: an unanswered claim check protects the position
                        }
                        claims.put(key, ok);
                    }
                    if (!ok) {
                        continue;
                    }
                    if (written >= EXPOSE_MAX_WRITES) {
                        break outer;
                    }
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                    written++;
                }
            }
        }
        if (Config.EXPOSE_LOG.get()) {
            OhNoMoreMeteors.LOGGER.info("[ohnomoremeteors] OMM meteor crater pass: size {} impact {},{} ground {} cluster {} (top Y {}, {} blocks) bowl rim {} floor Y {} carved {}{}",
                    meteorSize, snap.cx, snap.cz, snap.centreGround, found ? "FOUND" : "NOT FOUND (plain crater)", found ? top : "-", count,
                    (int) Math.round(rim), floorTop, written, written >= EXPOSE_MAX_WRITES ? " (write cap reached)" : "");
        }
        return written;
    }

    /** Lowest crater cell (air where the ground was) at the centre column, for tests: ground minus the floor top, 0 when none. */
    public static int craterDepthAtCentre(ServerLevel level, Snapshot snap) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(snap.cx, snap.centreGround, snap.cz);
        int depth = 0;
        while (pos.getY() > level.getMinBuildHeight() && level.getBlockState(pos).isAir()) {
            pos.move(0, -1, 0);
            depth++;
        }
        return depth;
    }
}
