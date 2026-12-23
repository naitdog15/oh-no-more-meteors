package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.meteor.MeteorCommand;
import me.emafire003.dev.ohmymeteors.entities.MeteorProjectileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * ommFixes.fixStructureDepth: a plain Oh My, Meteors! meteor's blast is capped to a shallow bowl so its structure
 * stands on the original surface instead of the floor of a deep crater. Each test builds a flat grass field (grass
 * on dirt on stone, ground top at relative y 1), lands one or more plain meteors by calling explodeMeteor() at the
 * contact point, and measures: how deep the air goes below the cap (must be none with the fix on) and how low the
 * first non-ground block sits (the structure). Every test has its own batch so no neighbour's blast reaches it and
 * the config toggle of the OFF test never leaks. Run only when the owner asks (no JVM while the game is open).
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class StructureDepthTest {

    private static final int GROUND = 12;      // relative y of the grass top (high enough that the stone below stays inside the world: plots sit near the world bottom)
    private static final int REACH = 30;       // field half width
    private static final int DEEP = 14;        // stone below the grass

    private static final String B_S4 = "onmm_depth_s4";
    private static final String B_S10 = "onmm_depth_s10";
    private static final String B_S16 = "onmm_depth_s16";
    private static final String B_OFF = "onmm_depth_off";
    private static final String B_SHOWER = "onmm_depth_shower";
    private static final String B_THIN = "onmm_depth_thin";
    private static final String B_LEAFY = "onmm_depth_leafy";

    private static Boolean savedFix;

    private StructureDepthTest() {
    }

    // ---- helpers ----------------------------------------------------------------------------

    private static void field(GameTestHelper h, boolean thin) {
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                for (int y = GROUND - DEEP; y <= GROUND + 8; y++) {
                    BlockState s;
                    if (y > GROUND) {
                        s = Blocks.AIR.defaultBlockState();
                    } else if (y == GROUND) {
                        s = Blocks.GRASS_BLOCK.defaultBlockState();
                    } else if (thin && y < GROUND - 1) {
                        s = Blocks.AIR.defaultBlockState();
                    } else {
                        s = y >= GROUND - 3 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    }
                    h.getLevel().setBlock(h.absolutePos(new BlockPos(x, y, z)), s, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Lands a plain meteor of this size at the contact point above the grass (the way OMM does after the dig-in). */
    private static void land(GameTestHelper h, int size, int dx, int dz) {
        Vec3 target = h.absoluteVec(new Vec3(dx + 0.5D, GROUND + 1.0D, dz + 0.5D));
        MeteorProjectileEntity meteor = MeteorCommand.spawn(h.getLevel(), target, size, 8, null, true);
        h.assertTrue(meteor != null, "meteor did not spawn");
        meteor.moveTo(target.x, target.y, target.z);
        meteor.explodeMeteor();
    }

    /** Lowest relative y of a block that is neither air nor the ground materials, within the field; Integer.MAX_VALUE when none. */
    private static int lowestForeign(GameTestHelper h, int radius) {
        return lowestForeign(h, 0, 0, radius);
    }

    private static int lowestForeign(GameTestHelper h, int cx, int cz, int radius) {
        int lowest = Integer.MAX_VALUE;
        ServerLevel level = h.getLevel();
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                for (int y = GROUND - DEEP; y <= GROUND + 8; y++) {
                    BlockState s = level.getBlockState(h.absolutePos(new BlockPos(x, y, z)));
                    if (s.isAir() || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.STONE)) {
                        continue;
                    }
                    lowest = Math.min(lowest, y);
                    break; // columns ascend: the first foreign block is the lowest of the column
                }
            }
        }
        return lowest;
    }

    /** Air cells deeper than the cap (ground minus cap) inside the radius: crater deeper than the bowl is allowed to be. */
    private static int airBelowCap(GameTestHelper h, int radius, int cap) {
        return airBelowCap(h, 0, 0, radius, cap);
    }

    private static int airBelowCap(GameTestHelper h, int cx, int cz, int radius, int cap) {
        int count = 0;
        ServerLevel level = h.getLevel();
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                for (int y = GROUND - DEEP; y < GROUND - cap; y++) {
                    if (level.getBlockState(h.absolutePos(new BlockPos(x, y, z))).isAir()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static void checkShallow(GameTestHelper h, int size, String what) {
        checkShallowAt(h, size, 0, 0, what);
    }

    private static void checkShallowAt(GameTestHelper h, int size, int cx, int cz, String what) {
        int cap = Config.STRUCTURE_MAX_DEPTH.get();
        int air = airBelowCap(h, cx, cz, size + 3, cap);
        h.assertTrue(air == 0, what + ": " + air + " air cells deeper than the cap of " + cap + " (the crater is still deep)");
        int low = lowestForeign(h, cx, cz, size + 3);
        // a template may reach 2 blocks below its base (roots / tails), so the floor itself is cap deep and the allowance is cap + 3
        h.assertTrue(low == Integer.MAX_VALUE || low >= GROUND - cap - 3,
                what + ": a structure block sits at relative y " + low + ", deeper than ground " + GROUND + " - cap " + cap + " - 3");
    }

    // ---- fix on: flat ground, three sizes ----------------------------------------------------

    @GameTest(template = GameTestSupport.TEMPLATE, batch = B_S4, timeoutTicks = 200)
    public static void depthFlatSize4(GameTestHelper h) {
        field(h, false);
        h.runAfterDelay(5, () -> {
            land(h, 4, 0, 0);
            checkShallow(h, 4, "size 4");
            h.succeed();
        });
    }

    @GameTest(template = GameTestSupport.TEMPLATE, batch = B_S10, timeoutTicks = 200)
    public static void depthFlatSize10(GameTestHelper h) {
        field(h, false);
        h.runAfterDelay(5, () -> {
            land(h, 10, 0, 0);
            checkShallow(h, 10, "size 10");
            h.succeed();
        });
    }

    @GameTest(template = GameTestSupport.TEMPLATE, batch = B_S16, timeoutTicks = 200)
    public static void depthFlatSize16(GameTestHelper h) {
        field(h, false);
        h.runAfterDelay(5, () -> {
            land(h, 16, 0, 0);
            checkShallow(h, 16, "size 16");
            h.succeed();
        });
    }

    // ---- toggle off: vanilla OMM crater comes back --------------------------------------------

    @BeforeBatch(batch = B_OFF)
    public static void turnFixOff(ServerLevel level) {
        savedFix = Config.FIX_STRUCTURE_DEPTH.get();
        Config.FIX_STRUCTURE_DEPTH.set(false);
    }

    @AfterBatch(batch = B_OFF)
    public static void turnFixBackOn(ServerLevel level) {
        if (savedFix != null) {
            Config.FIX_STRUCTURE_DEPTH.set(savedFix);
        }
        savedFix = null;
    }

    @GameTest(template = GameTestSupport.TEMPLATE, batch = B_OFF, timeoutTicks = 200)
    public static void depthToggleOffKeepsVanillaCrater(GameTestHelper h) {
        h.assertTrue(!Config.FIX_STRUCTURE_DEPTH.get(), "the toggle is still on");
        field(h, false);
        h.runAfterDelay(5, () -> {
            land(h, 16, 0, 0);
            int cap = Config.STRUCTURE_MAX_DEPTH.get();
            int air = airBelowCap(h, 19, cap);
            int low = lowestForeign(h, 19);
            h.assertTrue(air > 0 || (low != Integer.MAX_VALUE && low < GROUND - cap - 1),
                    "fix off, size 16: expected OMM's deep crater / floor-level structure, got air " + air + " lowest " + low);
            h.succeed();
        });
    }

    // ---- shower: several meteors in one go ---------------------------------------------------

    @GameTest(template = GameTestSupport.TEMPLATE, batch = B_SHOWER, timeoutTicks = 300)
    public static void depthShowerOfMeteors(GameTestHelper h) {
        field(h, false);
        h.runAfterDelay(5, () -> {
            land(h, 8, -16, -16);
            land(h, 6, 16, -14);
            land(h, 10, 0, 16);
            checkShallowAt(h, 8, -16, -16, "shower 1");
            checkShallowAt(h, 6, 16, -14, "shower 2");
            checkShallowAt(h, 10, 0, 16, "shower 3");
            h.succeed();
        });
    }

    // ---- thin terrain: nothing is invented where there was no ground -------------------------

    @GameTest(template = GameTestSupport.TEMPLATE, batch = B_THIN, timeoutTicks = 200)
    public static void depthThinTerrainInventsNoGround(GameTestHelper h) {
        field(h, true);
        h.runAfterDelay(5, () -> {
            land(h, 10, 0, 0);
            ServerLevel level = h.getLevel();
            int invented = 0;
            for (int x = -13; x <= 13; x++) {
                for (int z = -13; z <= 13; z++) {
                    for (int y = GROUND - DEEP; y < GROUND - 1; y++) {
                        BlockState s = level.getBlockState(h.absolutePos(new BlockPos(x, y, z)));
                        if (s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.STONE)) {
                            invented++; // ground materials where the field had none (the structure itself may reach down)
                        }
                    }
                }
            }
            h.assertTrue(invented == 0, "the fix put " + invented + " blocks into the void under a thin layer");
            h.succeed();
        });
    }

    // ---- leafy ground: canopy is not ground -------------------------------------------------

    @GameTest(template = GameTestSupport.TEMPLATE, batch = B_LEAFY, timeoutTicks = 200)
    public static void depthLeafyGroundUsesRealGround(GameTestHelper h) {
        field(h, false);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                h.getLevel().setBlock(h.absolutePos(new BlockPos(x, GROUND + 3, z)), Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int y = GROUND + 1; y <= GROUND + 3; y++) {
            h.getLevel().setBlock(h.absolutePos(new BlockPos(0, y, 0)), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        h.runAfterDelay(5, () -> {
            land(h, 10, 5, 5);
            checkShallow(h, 10, "leafy ground");
            h.succeed();
        });
    }
}
