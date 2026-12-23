package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetBlockTicker;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMeteorField;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMeteorSteering;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetTargets;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MeteoricMagnetBlock;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MeteoricMagnetBlock.Mode;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MeteoricMagnetBlockEntity;
import com.temog.notminelegacy.ohnomoremeteors.meteor.MeteorCommand;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModBlocks;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModItems;
import me.emafire003.dev.ohmymeteors.entities.MeteorProjectileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The Meteoric Magnet block (M1 - M18). Geometry: the magnet's block is {@link #MAG} = (3, 2, 3), its centre is at
 * (3.5, 2.5, 3.5) and the stone floor is at y = 1 (laid by each test, so no test depends on the template floor). The
 * platform is 8 x 6 x 8, so every distance is 3 or less.
 *
 * Tests that change a config value run in their own batch (a batch runs its tests together, batches one after the
 * other) and put the value back in an {@link AfterBatch}. A mock player is only a presence for the nearby-player gate
 * (it is not ticked), so every test logs its players out when it ends; the AfterBatch hooks sweep up leftovers.
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class MagnetBlockTest {

    static final String BATCH = "onmm_magnet_block";
    static final String BATCH_PLAYERS = "onmm_magnet_block_players";
    static final String BATCH_RANGE = "onmm_magnet_block_range";
    static final String BATCH_HOLD = "onmm_magnet_block_hold";
    /** M19 - M21 each run alone: the meteor field is shared by the whole level, so side-by-side plots would claim each other's meteors. */
    static final String BATCH_METEOR_CHARGE = "onmm_magnet_block_meteor_charge";
    static final String BATCH_METEOR_PULL = "onmm_magnet_block_meteor_pull";
    static final String BATCH_METEOR_PUSH = "onmm_magnet_block_meteor_push";

    private static final BlockPos MAG = new BlockPos(3, 2, 3);
    private static final Vec3 CENTRE = new Vec3(3.5D, 2.5D, 3.5D);

    private static final List<GameTestSupport.TestPlayer> OPEN = new ArrayList<>();
    private static boolean pvpBefore;

    private MagnetBlockTest() {
    }

    // ---- batch hooks ----

    /**
     * The item and mob tests were laid out for a 4-block field: at the 8-block default a neighbouring plot's magnet
     * reaches into the next plot and the fields cancel. Those batches run with 4 and restore the configured value.
     */
    static final double TEST_FIELD_RANGE = 4.0D;
    private static double rangeBefore = -1.0D;

    private static void testRange() {
        if (rangeBefore < 0.0D) {
            rangeBefore = Config.MAGNET_BLOCK_RANGE.get();
        }
        Config.MAGNET_BLOCK_RANGE.set(TEST_FIELD_RANGE);
    }

    private static void restoreRange() {
        if (rangeBefore >= 0.0D) {
            Config.MAGNET_BLOCK_RANGE.set(rangeBefore);
            rangeBefore = -1.0D;
        }
    }

    @BeforeBatch(batch = BATCH)
    public static void beforeDefault(ServerLevel level) {
        testRange();
    }

    @BeforeBatch(batch = BATCH_PLAYERS)
    public static void playersOn(ServerLevel level) {
        testRange();
        Config.MAGNET_BLOCK_AFFECTS_PLAYERS.set(true);
        Config.MAGNET_AFFECTS_PLAYERS.set(true);
        // The game-test server never reads server.properties, so its PvP flag is off unless set here.
        pvpBefore = level.getServer().isPvpAllowed();
        level.getServer().setPvpAllowed(true);
    }

    @AfterBatch(batch = BATCH_PLAYERS)
    public static void playersOff(ServerLevel level) {
        Config.MAGNET_BLOCK_AFFECTS_PLAYERS.set(false);
        Config.MAGNET_AFFECTS_PLAYERS.set(false);
        level.getServer().setPvpAllowed(pvpBefore);
        restoreRange();
        sweep();
    }

    @BeforeBatch(batch = BATCH_RANGE)
    public static void smallRange(ServerLevel level) {
        Config.MAGNET_BLOCK_PLAYER_RANGE.set(8);
        testRange();
    }

    @AfterBatch(batch = BATCH_RANGE)
    public static void defaultRange(ServerLevel level) {
        Config.MAGNET_BLOCK_PLAYER_RANGE.set(32);
        restoreRange();
        sweep();
    }

    @BeforeBatch(batch = BATCH_HOLD)
    public static void shortHold(ServerLevel level) {
        Config.MAGNET_BLOCK_MOB_HOLD_TICKS.set(40);
        testRange();
    }

    @AfterBatch(batch = BATCH_HOLD)
    public static void defaultHold(ServerLevel level) {
        Config.MAGNET_BLOCK_MOB_HOLD_TICKS.set(200);
        restoreRange();
        sweep();
    }

    @AfterBatch(batch = BATCH)
    public static void afterDefault(ServerLevel level) {
        restoreRange();
        sweep();
    }

    @BeforeBatch(batch = BATCH_METEOR_CHARGE)
    public static void beforeMeteorCharge(ServerLevel level) {
        MagnetMeteorField.clear();
    }

    @AfterBatch(batch = BATCH_METEOR_CHARGE)
    public static void afterMeteorCharge(ServerLevel level) {
        MagnetMeteorField.clear();
        sweep();
    }

    @BeforeBatch(batch = BATCH_METEOR_PULL)
    public static void beforeMeteorPull(ServerLevel level) {
        MagnetMeteorField.clear();
    }

    @AfterBatch(batch = BATCH_METEOR_PULL)
    public static void afterMeteorPull(ServerLevel level) {
        MagnetMeteorField.clear();
        sweep();
    }

    @BeforeBatch(batch = BATCH_METEOR_PUSH)
    public static void beforeMeteorPush(ServerLevel level) {
        MagnetMeteorField.clear();
    }

    @AfterBatch(batch = BATCH_METEOR_PUSH)
    public static void afterMeteorPush(ServerLevel level) {
        MagnetMeteorField.clear();
        sweep();
    }

    private static void sweep() {
        for (GameTestSupport.TestPlayer p : new ArrayList<>(OPEN)) {
            GameTestSupport.logout(p);
        }
        OPEN.clear();
    }

    // ---- M1 - M5: items, redstone, off, nearby-player gate ----

    /** M1: Pull draws an iron ingot 3 blocks away closer within 40 ticks. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockPullsIron(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM1");
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 6.5D, 2.0D, 3.5D);
        double start = horizontal(h, item);
        finishAt(h, 40, p, () -> h.assertTrue(horizontal(h, item) < start - 0.2D, "not pulled: " + start + " -> " + horizontal(h, item)));
    }

    /** M2: Push drives an iron ingot 2 blocks away further off. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockPushesIron(GameTestHelper h) {
        setup(h, Mode.PUSH);
        GameTestSupport.TestPlayer p = watcher(h, "mbM2");
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 5.5D, 2.0D, 3.5D);
        double start = horizontal(h, item);
        finishAt(h, 40, p, () -> h.assertTrue(horizontal(h, item) > start + 0.2D, "not pushed: " + start + " -> " + horizontal(h, item)));
    }

    /** M3: a dirt item is not in the metallic tag and never moves. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockIgnoresNonMetal(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM3");
        ItemEntity dirt = drop(h, new ItemStack(Items.DIRT), 6.5D, 2.0D, 3.5D);
        ItemEntity iron = drop(h, new ItemStack(Items.IRON_INGOT), 6.5D, 2.0D, 5.5D);
        double start = horizontal(h, dirt);
        double ironStart = horizontal(h, iron);
        finishAt(h, 40, p, () -> {
            h.assertTrue(Math.abs(horizontal(h, dirt) - start) < 0.01D, "dirt moved: " + start + " -> " + horizontal(h, dirt));
            h.assertTrue(horizontal(h, iron) < ironStart - 0.1D, "the control iron did not move");
        });
    }

    /** M4: a redstone signal turns the magnet off (powered=true, mode kept); removing it resumes the field. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 200, batch = BATCH)
    public static void magnetBlockRedstoneOff(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM4");
        BlockPos redstone = MAG.north();
        h.setBlock(redstone, Blocks.REDSTONE_BLOCK);
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 6.5D, 2.0D, 3.5D);
        double start = horizontal(h, item);
        h.runAtTickTime(5, () -> {
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.POWERED, true);
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.PULL);
        });
        h.runAtTickTime(50, () -> {
            try {
                h.assertTrue(Math.abs(horizontal(h, item) - start) < 0.01D, "a powered magnet moved the item: " + start + " -> " + horizontal(h, item));
            } catch (RuntimeException e) {
                logout(p);
                throw e;
            }
            h.setBlock(redstone, Blocks.AIR);
        });
        h.runAtTickTime(60, () -> {
            try {
                h.assertBlockProperty(MAG, MeteoricMagnetBlock.POWERED, false);
                h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.PULL);
            } catch (RuntimeException e) {
                logout(p);
                throw e;
            }
        });
        finishAt(h, 130, p, () -> h.assertTrue(horizontal(h, item) < start - 0.2D, "the field did not resume: " + start + " -> " + horizontal(h, item)));
    }

    /** M5: an Off magnet moves nothing even with a player next to it. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockOffMovesNothing(GameTestHelper h) {
        setup(h, Mode.OFF);
        GameTestSupport.TestPlayer p = watcher(h, "mbM5a");
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 6.5D, 2.0D, 3.5D);
        double start = horizontal(h, item);
        finishAt(h, 40, p, () -> h.assertTrue(Math.abs(horizontal(h, item) - start) < 0.01D, "an Off magnet moved the item"));
    }

    /** M5b: with magnetBlockPlayerRange 8 and the only player 20+ blocks away, a Pull magnet does nothing; with the player back it works. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 200, batch = BATCH_RANGE)
    public static void magnetBlockNeedsANearbyPlayer(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = GameTestSupport.onlinePlayer(h, "mbM5b");
        OPEN.add(p);
        p.player().moveTo(h.absoluteVec(new Vec3(40.5D, 2.0D, 3.5D)));
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 6.5D, 2.0D, 3.5D);
        double start = horizontal(h, item);
        h.runAtTickTime(40, () -> {
            try {
                h.assertTrue(Math.abs(horizontal(h, item) - start) < 0.01D, "no player nearby, yet the item moved");
            } catch (RuntimeException e) {
                logout(p);
                throw e;
            }
            p.player().moveTo(h.absoluteVec(new Vec3(7.5D, 2.0D, 7.5D)));
        });
        finishAt(h, 120, p, () -> h.assertTrue(horizontal(h, item) < start - 0.2D, "with the player back the item did not move"));
    }

    // ---- M6: no lift, no hover ----

    /** M6: an item 2 blocks under a Pull magnet falls and lands; it never rises above where it started. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockNoLift(GameTestHelper h) {
        floor(h);
        GameTestSupport.quietSet(h, new BlockPos(3, 5, 3), magnetState(Mode.PULL));
        GameTestSupport.TestPlayer p = watcher(h, "mbM6");
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 3.5D, 3.2D, 3.5D);
        double startY = item.getY();
        double[] maxY = {startY};
        h.onEachTick(() -> maxY[0] = Math.max(maxY[0], item.getY()));
        finishAt(h, 40, p, () -> {
            h.assertTrue(maxY[0] <= startY + 0.01D, "the item rose from " + startY + " to " + maxY[0]);
            h.assertTrue(item.onGround(), "the item is still hovering at y=" + item.getY());
        });
    }

    /** M6b: four adjacent Pull magnets above an item (staggered phases) still cannot hold it up. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockStackNoHover(GameTestHelper h) {
        floor(h);
        for (BlockPos pos : new BlockPos[]{new BlockPos(3, 5, 3), new BlockPos(4, 5, 3), new BlockPos(3, 5, 4), new BlockPos(4, 5, 4)}) {
            GameTestSupport.quietSet(h, pos, magnetState(Mode.PULL));
        }
        GameTestSupport.TestPlayer p = watcher(h, "mbM6b");
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 4.0D, 3.2D, 4.0D);
        double startY = item.getY();
        double[] maxY = {startY};
        h.onEachTick(() -> maxY[0] = Math.max(maxY[0], item.getY()));
        finishAt(h, 50, p, () -> {
            h.assertTrue(maxY[0] <= startY + 0.01D, "the item rose from " + startY + " to " + maxY[0]);
            h.assertTrue(item.onGround(), "the item is still hovering at y=" + item.getY());
        });
    }

    // ---- M7: no dupes ----

    /** M7: 20 stacks of iron and a hopper set into the floor next to the magnet: the total never changes. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 200, batch = BATCH)
    public static void magnetBlockNoDupe(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.quietSet(h, new BlockPos(4, 1, 3), Blocks.HOPPER.defaultBlockState());
        GameTestSupport.TestPlayer p = watcher(h, "mbM7");
        int total = 0;
        for (int i = 0; i < 20; i++) {
            ItemStack stack = new ItemStack(Items.IRON_INGOT, 8);
            stack.getOrCreateTag().putInt("n", i);
            drop(h, stack, 5.5D + (i % 2) * 0.8D, 2.0D, 1.0D + (i / 2) * 0.55D);
            total += 8;
        }
        int expected = total;
        finishAt(h, 100, p, () -> {
            int count = 0;
            for (ItemEntity e : h.getEntities(EntityType.ITEM, new BlockPos(4, 2, 3), 8.0D)) {
                if (e.getItem().is(Items.IRON_INGOT)) {
                    count += e.getItem().getCount();
                }
            }
            int inHopper = 0;
            if (h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(4, 1, 3))) instanceof HopperBlockEntity hopper) {
                for (int i = 0; i < hopper.getContainerSize(); i++) {
                    inHopper += hopper.getItem(i).getCount();
                }
            }
            h.assertTrue(count + inHopper == expected, "items " + count + " + hopper " + inHopper + " != " + expected);
            h.assertTrue(inHopper > 0, "the hopper collected nothing (the magnet did not gather the items)");
        });
    }

    // ---- M8: work caps ----

    /** M8: 200 distinct iron items in range: each update moves at most magnetMaxItemsPerTick and inspects at most 4x that. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockWorkCap(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM8");
        for (int i = 0; i < 200; i++) {
            ItemStack stack = new ItemStack(Items.IRON_INGOT);
            stack.getOrCreateTag().putInt("n", i);
            drop(h, stack, 1.0D + (i % 10) * 0.55D + 0.05D, 2.0D, 1.0D + (i / 10) * 0.28D);
        }
        int cap = Config.MAGNET_MAX_ITEMS_PER_TICK.get();
        int[] peak = {0};
        h.onEachTick(() -> {
            MeteoricMagnetBlockEntity be = entity(h);
            h.assertTrue(be.lastMoved() <= cap, "moved " + be.lastMoved() + " > cap " + cap);
            h.assertTrue(be.lastInspected() <= cap * 4, "inspected " + be.lastInspected() + " > " + cap * 4);
            peak[0] = Math.max(peak[0], be.lastMoved());
        });
        finishAt(h, 30, p, () -> h.assertTrue(peak[0] > 0, "the magnet never moved an item"));
    }

    /** M8b: 80 items settled at the block must not use up the cap: a far ingot still moves. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 120, batch = BATCH)
    public static void magnetBlockSettledDoNotStarve(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM8b");
        for (int i = 0; i < 80; i++) {
            // 20 points on each side of a square ring of half side 0.75 around the centre (outside the cube, inside 1.25)
            double t = -0.75D + 1.5D * ((i / 4) % 20) / 19.0D;
            double x = i % 4 == 0 ? 0.75D : i % 4 == 1 ? -0.75D : t;
            double z = i % 4 == 2 ? 0.75D : i % 4 == 3 ? -0.75D : t;
            ItemStack stack = new ItemStack(Items.IRON_INGOT);
            stack.getOrCreateTag().putInt("n", i);
            drop(h, stack, CENTRE.x + x, 2.0D, CENTRE.z + z);
        }
        ItemEntity far = drop(h, new ItemStack(Items.IRON_INGOT), 6.5D, 2.0D, 3.5D);
        double start = horizontal(h, far);
        finishAt(h, 60, p, () -> h.assertTrue(horizontal(h, far) < start - 0.2D, "the far ingot did not move: " + start + " -> " + horizontal(h, far)));
    }

    // ---- M9: stacked speed ----

    /** M9: four Pull magnets drag one item, its horizontal speed never goes above 0.2. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockStackedNoSpeedUp(GameTestHelper h) {
        floor(h);
        for (BlockPos pos : new BlockPos[]{new BlockPos(3, 2, 2), new BlockPos(3, 2, 3), new BlockPos(3, 2, 4), new BlockPos(3, 3, 3)}) {
            GameTestSupport.quietSet(h, pos, magnetState(Mode.PULL));
        }
        GameTestSupport.TestPlayer p = watcher(h, "mbM9");
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 6.5D, 2.0D, 3.5D);
        double start = horizontal(h, item);
        double[] fastest = {0.0D};
        h.onEachTick(() -> {
            Vec3 v = item.getDeltaMovement();
            fastest[0] = Math.max(fastest[0], Math.sqrt(v.x * v.x + v.z * v.z));
            h.assertTrue(fastest[0] <= 0.2D + 1.0E-6D, "item speed " + fastest[0]);
        });
        finishAt(h, 50, p, () -> h.assertTrue(horizontal(h, item) < start - 0.2D, "the stack did not move the item"));
    }

    // ---- M10: switching ----

    /** M10: empty-hand right-click cycles Off, Pull, Push, Off; the cooldown, a held block and the offhand do nothing. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockSwitch(GameTestHelper h) {
        setup(h, Mode.OFF);
        GameTestSupport.TestPlayer p = watcher(h, "mbM10");
        ServerPlayer player = p.player();
        step(h, 1, p, () -> {
            h.assertTrue(click(h, player, InteractionHand.MAIN_HAND) != InteractionResult.PASS, "an empty hand click was passed");
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.PULL);
        });
        step(h, 3, p, () -> {
            click(h, player, InteractionHand.MAIN_HAND);
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.PULL); // inside the 8-tick cooldown
        });
        step(h, 12, p, () -> {
            click(h, player, InteractionHand.MAIN_HAND);
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.PUSH);
        });
        step(h, 14, p, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
            h.assertTrue(click(h, player, InteractionHand.MAIN_HAND) == InteractionResult.PASS, "a held block did not pass");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(click(h, player, InteractionHand.OFF_HAND) == InteractionResult.PASS, "an offhand click did not pass");
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.PUSH);
        });
        step(h, 24, p, () -> {
            click(h, player, InteractionHand.MAIN_HAND);
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.OFF);
        });
        finishAt(h, 26, p, () -> {
            click(h, player, InteractionHand.MAIN_HAND);
            h.assertBlockProperty(MAG, MeteoricMagnetBlock.MODE, Mode.OFF); // cooldown again
        });
    }

    // ---- M11 - M13b: living entities ----

    /** M11: a husk in iron armour is pulled, a bare husk is not; an iron golem (metal mob, knockback resistance waived) is pulled too, each at least a block in 70 ticks. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 120, batch = BATCH)
    public static void magnetBlockMovesArmouredHusk(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM11");
        Mob armoured = spawn(h, EntityType.HUSK, 6.5D, 2.0D, 3.5D);
        ironArmour(armoured);
        Mob bare = spawn(h, EntityType.HUSK, 3.5D, 2.0D, 6.5D);
        Mob golem = spawn(h, EntityType.IRON_GOLEM, 0.5D, 2.0D, 3.5D);
        double armouredStart = horizontal(h, armoured);
        double bareStart = horizontal(h, bare);
        double golemStart = horizontal(h, golem);
        finishAt(h, 70, p, () -> {
            h.assertTrue(horizontal(h, armoured) < armouredStart - 1.0D, "the armoured husk did not move: " + armouredStart + " -> " + horizontal(h, armoured));
            h.assertTrue(Math.abs(horizontal(h, bare) - bareStart) < 0.02D, "the bare husk moved");
            h.assertTrue(horizontal(h, golem) < golemStart - 1.0D, "the iron golem (a metal mob) was not pulled: " + golemStart + " -> " + horizontal(h, golem));
        });
    }

    /** M12: knockback resistance 1.0 on an armoured husk stops the block from moving it; an unresisting one moves. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 120, batch = BATCH)
    public static void magnetBlockKnockbackResistance(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM12");
        Mob resistant = spawn(h, EntityType.HUSK, 6.5D, 2.0D, 1.5D);
        ironArmour(resistant);
        resistant.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
        Mob plain = spawn(h, EntityType.HUSK, 6.5D, 2.0D, 5.5D);
        ironArmour(plain);
        double resistantStart = horizontal(h, resistant);
        double plainStart = horizontal(h, plain);
        finishAt(h, 70, p, () -> {
            h.assertTrue(Math.abs(horizontal(h, resistant) - resistantStart) < 0.02D, "the resistant husk moved");
            h.assertTrue(horizontal(h, plain) < plainStart - 0.1D, "the unresisting husk did not move");
        });
    }

    /** M13: bosses (the magnet_immune tag) and armour stands are never eligible, and an armour stand in iron stays put. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 120, batch = BATCH)
    public static void magnetBlockSkipsImmune(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM13");
        Mob control = spawn(h, EntityType.HUSK, 6.5D, 2.0D, 6.5D);
        h.assertTrue(MagnetTargets.canMoveByBlock(control), "a plain husk should be eligible");
        Mob warden = spawn(h, EntityType.WARDEN, 6.5D, 2.0D, 0.5D);
        boolean wardenEligible = MagnetTargets.canMoveByBlock(warden);
        warden.discard();
        h.assertTrue(!wardenEligible, "the warden (magnet_immune) is eligible");
        ArmorStand stand = EntityType.ARMOR_STAND.create(h.getLevel());
        Vec3 at = h.absoluteVec(new Vec3(6.5D, 2.0D, 3.5D));
        stand.moveTo(at.x, at.y, at.z);
        stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        h.getLevel().addFreshEntity(stand);
        h.assertTrue(!MagnetTargets.canMoveByBlock(stand), "an armour stand is eligible");
        double start = horizontal(h, stand);
        finishAt(h, 50, p, () -> h.assertTrue(Math.abs(horizontal(h, stand) - start) < 0.01D, "the armour stand moved"));
    }

    /** M13b: a tamed horse with iron horse armour is never moved; the same horse without an owner is eligible. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockSkipsPets(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM13b");
        Horse owned = spawn(h, EntityType.HORSE, 6.5D, 2.0D, 3.5D);
        owned.setTamed(true);
        owned.setOwnerUUID(UUID.randomUUID());
        owned.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_HORSE_ARMOR));
        Horse wild = spawn(h, EntityType.HORSE, 6.5D, 2.0D, 0.5D);
        h.assertTrue(!MagnetTargets.canMoveByBlock(owned), "an owned horse is eligible");
        h.assertTrue(MagnetTargets.canMoveByBlock(wild), "an unowned horse should be eligible");
        double start = horizontal(h, owned);
        finishAt(h, 50, p, () -> h.assertTrue(Math.abs(horizontal(h, owned) - start) < 0.02D, "the owned horse moved"));
    }

    // ---- M14: players ----

    /** M14a: by default a survival player in iron armour is not moved. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockPlayersGateDefaultOff(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM14a");
        ironArmour(p.player());
        p.player().setDeltaMovement(Vec3.ZERO);
        p.player().moveTo(h.absoluteVec(new Vec3(6.5D, 2.0D, 3.5D)));
        finishAt(h, 40, p, () -> h.assertTrue(speed(p.player()) < 1.0E-6D, "the player was moved with the player keys off"));
    }

    /** M14b: with the block key, the gear key and PvP on, the same player is moved (and a creative one is not). */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH_PLAYERS)
    public static void magnetBlockPlayersGateOn(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM14b");
        ironArmour(p.player());
        // negative case: the same player in creative mode is not eligible (put back to survival before the move check)
        h.assertTrue(MagnetTargets.canMoveByBlock(p.player()), "a survival player in iron should be eligible with the keys on");
        p.player().setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        boolean creativeEligible = MagnetTargets.canMoveByBlock(p.player());
        p.player().setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertTrue(!creativeEligible, "a creative player was eligible");
        p.player().setDeltaMovement(Vec3.ZERO);
        p.player().moveTo(h.absoluteVec(new Vec3(6.5D, 2.0D, 3.5D)));
        finishAt(h, 40, p, () -> h.assertTrue(speed(p.player()) > 1.0E-4D, "the player was not moved with all player keys on"));
    }

    // ---- M15: hazards ----

    /** M15: a pulled-off husk is stopped before a lava pit set into the floor; the cliff and void checks are exercised directly. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 220, batch = BATCH)
    public static void magnetBlockHazardStop(GameTestHelper h) {
        setup(h, Mode.PUSH);
        GameTestSupport.quietSet(h, new BlockPos(7, 1, 3), Blocks.LAVA.defaultBlockState());
        GameTestSupport.TestPlayer p = watcher(h, "mbM15");
        Mob husk = spawn(h, EntityType.HUSK, 5.5D, 2.0D, 3.5D);
        ironArmour(husk);
        double startX = h.relativeVec(husk.position()).x;
        ServerLevel level = h.getLevel();
        boolean lavaAhead = MagnetBlockTicker.hazardAt(level, h.absoluteVec(new Vec3(7.5D, 2.0D, 3.5D)));
        boolean floorSafe = !MagnetBlockTicker.hazardAt(level, h.absoluteVec(new Vec3(5.5D, 2.0D, 3.5D)));
        boolean cliff = MagnetBlockTicker.hazardAt(level, h.absoluteVec(new Vec3(5.5D, 7.0D, 3.5D)));
        h.assertTrue(lavaAhead, "a spot over lava is not a hazard");
        h.assertTrue(floorSafe, "a spot on the floor is a hazard");
        h.assertTrue(cliff, "a spot 5 blocks above any floor is not a hazard (cliff)");
        finishAt(h, 160, p, () -> {
            double x = h.relativeVec(husk.position()).x;
            h.assertTrue(x > startX + 0.4D, "the husk was not pushed at all: " + startX + " -> " + x);
            h.assertTrue(x < 6.8D, "the husk reached the lava pit: x=" + x);
            h.assertTrue(!husk.isOnFire() && husk.isAlive(), "the husk burned");
        });
    }

    // ---- M16: hold / release ----

    /** M16: with magnetBlockMobHoldTicks 40 a pulled husk is let go after about 40 ticks, for 20 (about ticks 40-60), then pulled again (about 60-100). */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 160, batch = BATCH_HOLD)
    public static void magnetBlockHoldRelease(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM16");
        Mob husk = spawn(h, EntityType.HUSK, 6.5D, 2.0D, 3.5D);
        ironArmour(husk);
        h.runAtTickTime(30, () -> {
            try {
                h.assertTrue(!entity(h).isReleased(husk.getId(), h.getLevel().getGameTime()), "released too early");
            } catch (RuntimeException e) {
                logout(p);
                throw e;
            }
        });
        h.runAtTickTime(50, () -> {
            try {
                h.assertTrue(entity(h).isReleased(husk.getId(), h.getLevel().getGameTime()), "not released after the hold time");
            } catch (RuntimeException e) {
                logout(p);
                throw e;
            }
        });
        double[] at70 = new double[1];
        h.runAtTickTime(70, () -> at70[0] = horizontal(h, husk));
        finishAt(h, 90, p, () -> {
            h.assertTrue(!entity(h).isReleased(husk.getId(), h.getLevel().getGameTime()), "still released at tick 90 (the second moving window is about ticks 60-100)");
            // the stronger mob pull can bring the husk to the 1.5-block minimum distance before tick 70, where it cannot get closer
            double now = horizontal(h, husk);
            h.assertTrue(now < at70[0] - 0.03D || now <= 1.5D + 0.6D,
                    "the husk was not pulled again after the release: " + at70[0] + " -> " + now);
        });
    }

    // ---- MB-fix tests (Sol review 2026-11-29) ----

    /** MB-H1: a one-block lava trench inside the 1.6-block look-ahead of a 0.2 push, safe floor beyond it, is a hazard; the same row without a trench is not. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 60, batch = BATCH)
    public static void magnetBlockHazardNarrowTrench(GameTestHelper h) {
        setup(h, Mode.OFF);
        GameTestSupport.quietSet(h, new BlockPos(5, 1, 3), Blocks.LAVA.defaultBlockState());
        ServerLevel level = h.getLevel();
        Mob onTrenchRow = spawn(h, EntityType.HUSK, 4.5D, 2.0D, 3.5D);
        Mob onSafeRow = spawn(h, EntityType.HUSK, 4.5D, 2.0D, 5.5D);
        Vec3 fast = new Vec3(0.2D, 0.0D, 0.0D);
        boolean trench = MagnetBlockTicker.hazardAhead(level, onTrenchRow, fast);
        boolean safe = MagnetBlockTicker.hazardAhead(level, onSafeRow, fast);
        boolean endpointSafe = !MagnetBlockTicker.hazardAt(level, h.absoluteVec(new Vec3(6.1D, 2.0D, 3.5D)));
        onTrenchRow.discard();
        onSafeRow.discard();
        h.assertTrue(endpointSafe, "the spot beyond the trench should be safe on its own (an endpoint-only check would pass)");
        h.assertTrue(trench, "a one-block lava trench inside the projected path was missed");
        h.assertTrue(!safe, "a plain floor row was reported as a hazard");
        h.succeed();
    }

    /** MB-L1: a thin open trapdoor flush against the magnet face blocks the line of sight; an item with a clear line is pulled. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH)
    public static void magnetBlockThinColliderBlocks(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.quietSet(h, new BlockPos(4, 2, 3), Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true)
                .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.EAST));
        GameTestSupport.TestPlayer p = watcher(h, "mbL1");
        ItemEntity behind = drop(h, new ItemStack(Items.IRON_INGOT), 7.0D, 2.0D, 3.5D);
        ItemEntity clear = drop(h, new ItemStack(Items.IRON_INGOT), 3.5D, 2.0D, 7.0D);
        double behindStart = behind.getX();
        double clearStart = clear.getZ();
        finishAt(h, 40, p, () -> {
            h.assertTrue(Math.abs(behind.getX() - behindStart) < 0.01D, "the item behind the thin trapdoor was pulled: " + behindStart + " -> " + behind.getX());
            h.assertTrue(clear.getZ() < clearStart - 0.1D, "the control item with a clear line was not pulled");
        });
    }

    /** MB-W1: 400 non-merging metal stacks (iron pickaxes) hidden behind a wall: the query visits stay under the cap and a visible ingot still moves. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 160, batch = BATCH)
    public static void magnetBlockHiddenPileBudget(GameTestHelper h) {
        setup(h, Mode.PULL);
        for (int y = 2; y <= 5; y++) {
            for (int z = 0; z < 8; z++) {
                GameTestSupport.quietSet(h, new BlockPos(5, y, z), Blocks.STONE.defaultBlockState());
            }
        }
        GameTestSupport.TestPlayer p = watcher(h, "mbW1");
        int n = 0;
        for (int xi = 0; xi < 4; xi++) {
            for (int zi = 0; zi < 20; zi++) {
                for (int yi = 0; yi < 5; yi++) {
                    ItemStack stack = new ItemStack(Items.IRON_PICKAXE); // not imprintable (tool), so the imprint tracker cap is not touched
                    stack.getOrCreateTag().putInt("n", n++);
                    ItemEntity item = drop(h, stack, 6.2D + xi * 0.45D, 2.0D + yi * 0.4D, 0.2D + zi * 0.39D);
                    item.setPickUpDelay(32767);
                }
            }
        }
        ItemEntity visible = drop(h, new ItemStack(Items.IRON_INGOT), 3.5D, 2.0D, 7.0D);
        double start = visible.getZ();
        int[] peak = {0};
        h.onEachTick(() -> {
            MeteoricMagnetBlockEntity be = entity(h);
            peak[0] = Math.max(peak[0], be.lastVisited());
            h.assertTrue(be.lastVisited() <= MagnetBlockTicker.VISIT_CAP + 1, "visited " + be.lastVisited() + " > cap");
            h.assertTrue(be.lastInspected() <= Config.MAGNET_MAX_ITEMS_PER_TICK.get() * 4, "inspected too many");
        });
        finishAt(h, 100, p, () -> {
            h.assertTrue(peak[0] > 16, "the visit counter never saw the pile: " + peak[0]);
            h.assertTrue(visible.getZ() < start - 0.2D, "the visible ingot starved behind the hidden pile: " + start + " -> " + visible.getZ());
        });
    }

    /** MB-F1: a Push magnet moves an iron golem (a metal mob; its knockback resistance is waived). M11 covers Pull. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 120, batch = BATCH)
    public static void magnetBlockPushesGolem(GameTestHelper h) {
        setup(h, Mode.PUSH);
        GameTestSupport.TestPlayer p = watcher(h, "mbF1");
        Mob golem = spawn(h, EntityType.IRON_GOLEM, 5.5D, 2.0D, 3.5D);
        double start = horizontal(h, golem);
        finishAt(h, 70, p, () -> h.assertTrue(horizontal(h, golem) > start + 0.1D, "the golem was not pushed: " + start + " -> " + horizontal(h, golem)));
    }

    // ---- MB-fix tests, second Sol audit (2026-11-29) ----

    /**
     * MB-W2: 1100 iron pickaxes on one spot (one section, more than VISIT_CAP + 512) and an ingot added last. The
     * cursor scan never tests more than VISIT_CAP per call, walks past the first window (skip above VISIT_CAP), and
     * reaches the ingot at the tail within a few calls. All in one tick, the pile is removed straight after.
     */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 40, batch = BATCH)
    public static void magnetBlockCursorReachesTailItems(GameTestHelper h) {
        setup(h, Mode.OFF);
        ServerLevel level = h.getLevel();
        List<ItemEntity> pile = new ArrayList<>();
        for (int i = 0; i < 1100; i++) {
            ItemStack stack = new ItemStack(Items.IRON_PICKAXE);
            stack.getOrCreateTag().putInt("n", i);
            pile.add(drop(h, stack, 5.5D, 2.2D, 5.5D));
        }
        ItemEntity tail = drop(h, new ItemStack(Items.IRON_INGOT), 5.5D, 2.2D, 5.5D);
        pile.add(tail);
        AABB box = new AABB(h.absolutePos(MAG)).inflate(4.0D);
        try {
            MagnetBlockTicker.ScanCursor walk = new MagnetBlockTicker.ScanCursor();
            for (int call = 0; call < 2; call++) {
                List<ItemEntity> out = new ArrayList<>();
                MagnetBlockTicker.scan(level, box, ItemEntity.class, walk, MagnetBlockTicker.VISIT_CAP, MagnetBlockTicker.SKIP_CAP,
                        1000, e -> false, out, 64);
                h.assertTrue(walk.lastEvaluated() <= MagnetBlockTicker.VISIT_CAP, "call " + call + " tested " + walk.lastEvaluated());
                h.assertTrue(walk.lastWork() <= MagnetBlockTicker.VISIT_CAP * 8 + MagnetBlockTicker.SKIP_CAP + 8, "call " + call + " work " + walk.lastWork());
            }
            h.assertTrue(walk.peakSkip() >= MagnetBlockTicker.VISIT_CAP, "the cursor never moved past the first window: " + walk.peakSkip());
            // a nearly spent budget (1 unit = 256 work) cannot reach the stored spot: the front is tested, the spot is kept
            int spot = walk.skip();
            MagnetBlockTicker.scan(level, box, ItemEntity.class, walk, MagnetBlockTicker.VISIT_CAP, MagnetBlockTicker.SKIP_CAP,
                    1, e -> false, new ArrayList<>(), 64);
            h.assertTrue(walk.skip() == spot, "a tight-budget scan moved the cursor from " + spot + " to " + walk.skip());
            h.assertTrue(walk.lastEvaluated() > 0, "a tight-budget scan tested nothing (the magnet would stall)");
            h.assertTrue(walk.lastWork() <= 256 + 8, "a 1-unit scan did " + walk.lastWork() + " work");
            MagnetBlockTicker.ScanCursor find = new MagnetBlockTicker.ScanCursor();
            boolean found = false;
            for (int call = 0; call < 8 && !found; call++) {
                List<ItemEntity> out = new ArrayList<>();
                MagnetBlockTicker.scan(level, box, ItemEntity.class, find, MagnetBlockTicker.VISIT_CAP, MagnetBlockTicker.SKIP_CAP,
                        1000, e -> e == tail, out, 1);
                found = out.contains(tail);
            }
            h.assertTrue(found, "the ingot behind 1100 pickaxes was never reached in 8 scans");
        } finally {
            pile.forEach(Entity::discard);
        }
        h.succeed();
    }

    /** MB-W3: 300 armour stands (living, never eligible) on one spot and an iron husk added last: the living scan stays capped and reaches the husk. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 40, batch = BATCH)
    public static void magnetBlockCursorReachesTailMob(GameTestHelper h) {
        setup(h, Mode.OFF);
        ServerLevel level = h.getLevel();
        List<Entity> crowd = new ArrayList<>();
        Vec3 at = h.absoluteVec(new Vec3(5.5D, 2.0D, 5.5D));
        for (int i = 0; i < 300; i++) {
            ArmorStand stand = EntityType.ARMOR_STAND.create(level);
            stand.moveTo(at.x, at.y, at.z);
            stand.setNoGravity(true);
            level.addFreshEntity(stand);
            crowd.add(stand);
        }
        Mob husk = spawn(h, EntityType.HUSK, 5.5D, 2.0D, 5.5D);
        ironArmour(husk);
        crowd.add(husk);
        AABB box = new AABB(h.absolutePos(MAG)).inflate(4.0D);
        try {
            MagnetBlockTicker.ScanCursor find = new MagnetBlockTicker.ScanCursor();
            boolean found = false;
            for (int call = 0; call < 8 && !found; call++) {
                List<LivingEntity> out = new ArrayList<>();
                MagnetBlockTicker.scan(level, box, LivingEntity.class, find, MagnetBlockTicker.MOB_VISIT_CAP, MagnetBlockTicker.MOB_SKIP_CAP,
                        1000, e -> MagnetTargets.canMoveByBlock(e) && MagnetTargets.weight(e) > 0.0D, out, 8);
                h.assertTrue(find.lastEvaluated() <= MagnetBlockTicker.MOB_VISIT_CAP, "call " + call + " tested " + find.lastEvaluated());
                found = out.contains(husk);
            }
            h.assertTrue(find.peakSkip() >= MagnetBlockTicker.MOB_VISIT_CAP, "the mob cursor never moved past the first window: " + find.peakSkip());
            h.assertTrue(found, "the iron husk behind 300 armour stands was never reached in 8 scans");
        } finally {
            crowd.forEach(Entity::discard);
        }
        h.succeed();
    }

    /** MB-B1: a nearly spent shared budget is never overdrawn: 30 visible ingots, budget 3 then 1, two magnets in turn. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 40, batch = BATCH)
    public static void magnetBlockBudgetNeverOverdrawn(GameTestHelper h) {
        setup(h, Mode.PULL);
        BlockPos second = new BlockPos(1, 2, 1);
        GameTestSupport.quietSet(h, second, magnetState(Mode.PULL));
        GameTestSupport.TestPlayer p = watcher(h, "mbB1");
        for (int i = 0; i < 30; i++) {
            ItemStack stack = new ItemStack(Items.IRON_INGOT);
            stack.getOrCreateTag().putInt("n", i);
            double a = i * Math.PI * 2.0D / 30.0D;
            drop(h, stack, CENTRE.x + Math.cos(a) * 2.6D, 2.0D, CENTRE.z + Math.sin(a) * 2.6D);
        }
        step(h, 2, p, () -> {
            ServerLevel level = h.getLevel();
            int saved = MagnetBlockTicker.serverBudgetLeft();
            MeteoricMagnetBlockEntity a = entity(h);
            MeteoricMagnetBlockEntity b = (MeteoricMagnetBlockEntity) level.getBlockEntity(h.absolutePos(second));
            try {
                MagnetBlockTicker.setServerBudgetLeft(3);
                MagnetBlockTicker.runUpdate(level, h.absolutePos(MAG), a);
                int afterA = MagnetBlockTicker.serverBudgetLeft();
                int movedA = a.lastMoved();
                MagnetBlockTicker.runUpdate(level, h.absolutePos(second), b);
                int afterB = MagnetBlockTicker.serverBudgetLeft();
                h.assertTrue(afterA >= 0 && afterB >= 0, "the budget went negative: " + afterA + ", " + afterB);
                h.assertTrue(movedA <= 1, "moved " + movedA + " with 3 budget units (1 base, 1 scan, 1 move)");
                h.assertTrue(b.lastMoved() <= Math.max(0, afterA), "the second magnet moved more than was left");
                MagnetBlockTicker.setServerBudgetLeft(1);
                MagnetBlockTicker.runUpdate(level, h.absolutePos(MAG), a);
                h.assertTrue(MagnetBlockTicker.serverBudgetLeft() >= 0 && a.lastMoved() == 0, "budget 1 (the base charge) still moved " + a.lastMoved());
            } finally {
                MagnetBlockTicker.setServerBudgetLeft(saved);
            }
        });
        finishAt(h, 4, p, () -> { });
    }

    /** MB-H3: twelve iron husks round a Pull magnet (more than the 8-target window): hold time survives the window rotation and several are released. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 160, batch = BATCH_HOLD)
    public static void magnetBlockHoldReleaseInGroup(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbH3");
        List<Mob> husks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI * 2.0D / 12.0D;
            Mob husk = spawn(h, EntityType.HUSK, CENTRE.x + Math.cos(a) * 3.0D, 2.0D, CENTRE.z + Math.sin(a) * 3.0D);
            ironArmour(husk);
            husks.add(husk);
        }
        java.util.Set<Integer> released = new java.util.HashSet<>();
        java.util.Set<Integer> held = new java.util.HashSet<>();
        h.onEachTick(() -> {
            MeteoricMagnetBlockEntity be = entity(h);
            long now = h.getLevel().getGameTime();
            for (Mob husk : husks) {
                if (be.isReleased(husk.getId(), now)) {
                    released.add(husk.getId());
                }
                if (be.isHeld(husk.getId())) {
                    held.add(husk.getId());
                }
            }
        });
        finishAt(h, 120, p, () -> {
            h.assertTrue(held.size() > 8, "the window never rotated past 8 husks: " + held.size() + " held");
            h.assertTrue(released.size() >= 4, "only " + released.size() + " of " + held.size() + " moved husks were ever released (hold time lost between windows)");
        });
    }

    /** MB-H4: a 1.4-wide iron golem sliding along a fire row that only its edge reaches is stopped; a narrow husk on the same line is not. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 40, batch = BATCH)
    public static void magnetBlockHazardWideGolem(GameTestHelper h) {
        floor(h);
        GameTestSupport.quietSet(h, new BlockPos(4, 2, 3), Blocks.FIRE.defaultBlockState());
        GameTestSupport.quietSet(h, new BlockPos(5, 2, 3), Blocks.FIRE.defaultBlockState());
        ServerLevel level = h.getLevel();
        Vec3 fast = new Vec3(0.2D, 0.0D, 0.0D);
        Mob golem = spawn(h, EntityType.IRON_GOLEM, 2.5D, 2.0D, 2.4D);
        boolean golemStopped = MagnetBlockTicker.hazardAhead(level, golem, fast);
        golem.discard();
        Mob husk = spawn(h, EntityType.HUSK, 2.5D, 2.0D, 2.4D);
        boolean huskStopped = MagnetBlockTicker.hazardAhead(level, husk, fast);
        husk.discard();
        h.assertTrue(golemStopped, "the golem's edge (z up to 3.1) would slide into the fire row at z = 3");
        h.assertTrue(!huskStopped, "a 0.6-wide husk on the same line (z up to 2.7) was stopped");
        h.succeed();
    }

    /** MB-H5: a diagonal push whose footprint corner clips a fire cell that the centre and side lines never enter is stopped; the same move one row over is not. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 40, batch = BATCH)
    public static void magnetBlockHazardDiagonalCorner(GameTestHelper h) {
        floor(h);
        GameTestSupport.quietSet(h, new BlockPos(4, 2, 2), Blocks.FIRE.defaultBlockState());
        ServerLevel level = h.getLevel();
        Vec3 diagonal = new Vec3(0.1D, 0.0D, 0.1D);
        Mob near = spawn(h, EntityType.HUSK, 3.467D, 2.0D, 2.667D);
        boolean nearStopped = MagnetBlockTicker.hazardAhead(level, near, diagonal);
        near.discard();
        Mob control = spawn(h, EntityType.HUSK, 3.467D, 2.0D, 4.667D);
        boolean controlStopped = MagnetBlockTicker.hazardAhead(level, control, diagonal);
        control.discard();
        h.assertTrue(nearStopped, "the footprint corner crossing the fire cell (4, 2) was missed");
        h.assertTrue(!controlStopped, "the same diagonal move over plain floor was stopped");
        h.succeed();
    }

    // ---- M19 - M21: meteor charge, Pull steering, Push rebound ----

    /** Charges the magnet at {@link #MAG} at once (one update short of full, then one update). */
    private static MeteoricMagnetBlockEntity charge(GameTestHelper h) {
        MeteoricMagnetBlockEntity be = entity(h);
        be.setChargeTicksForTest(Config.MAGNET_BLOCK_METEOR_CHARGE_TICKS.get() - 4);
        MagnetBlockTicker.setServerBudgetLeft(Config.MAGNET_BLOCK_SERVER_BUDGET.get());
        MagnetBlockTicker.runUpdate(h.getLevel(), h.absolutePos(MAG), be);
        return be;
    }

    /** M19: the meteor charge fills up, survives a save/load, and a mode switch starts it again. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH_METEOR_CHARGE)
    public static void magnetBlockMeteorChargePersists(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM19");
        finishAt(h, 5, p, () -> {
            ServerLevel level = h.getLevel();
            BlockPos abs = h.absolutePos(MAG);
            MeteoricMagnetBlockEntity be = charge(h);
            h.assertTrue(be.isMeteorCharged(), "not charged: " + be.chargeTicks());
            h.assertTrue(MagnetMeteorField.get(level, abs, level.getGameTime()) != null, "not in the meteor field");
            CompoundTag tag = be.saveWithoutMetadata();
            MeteoricMagnetBlockEntity copy = new MeteoricMagnetBlockEntity(abs, level.getBlockState(abs));
            copy.load(tag);
            h.assertTrue(copy.chargeTicks() == be.chargeTicks(), "charge lost on reload: " + copy.chargeTicks());
            click(h, p.player(), InteractionHand.MAIN_HAND);
            h.assertTrue(be.chargeTicks() == 0, "a mode switch kept the charge: " + be.chargeTicks());
            h.assertTrue(MagnetMeteorField.get(level, abs, level.getGameTime()) == null, "still in the meteor field");
        });
    }

    /** M20: a charged Pull magnet turns a meteor falling straight down 30 blocks away towards itself. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 100, batch = BATCH_METEOR_PULL)
    public static void magnetBlockPullSteersMeteor(GameTestHelper h) {
        setup(h, Mode.PULL);
        GameTestSupport.TestPlayer p = watcher(h, "mbM20");
        MeteoricMagnetBlockEntity be = charge(h);
        Vec3 centre = h.absoluteVec(CENTRE);
        clearFlightColumn(h, centre.add(30.0D, 0.0D, 0.0D), 80);
        clearFlightColumn(h, centre, 80, 9); // the landing area over the magnet: leftover rock raises the heightmap and the meteor is never claimed
        MeteorProjectileEntity meteor = MeteorCommand.spawn(h.getLevel(), centre.add(30.0D, 0.0D, 0.0D), 3, 80, null, true);
        h.assertTrue(meteor != null, "no meteor spawned");
        finishAt(h, 12, p, () -> {
            try {
                Vec3 v = meteor.getDeltaMovement();
                h.assertTrue(v.x < -0.02D, "not steered towards the magnet: " + v + meteorState(h, meteor));
                h.assertTrue(meteor.getPersistentData().getByte(MagnetMeteorSteering.NBT_MODE) == 1, "no Pull choice stored");
            } finally {
                meteor.discard();
                be.resetCharge();
            }
        });
    }

    /** M21: a charged Push magnet makes a meteor falling onto it rebound sideways instead of landing on it. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 200, batch = BATCH_METEOR_PUSH)
    public static void magnetBlockPushReboundsMeteor(GameTestHelper h) {
        setup(h, Mode.PUSH);
        GameTestSupport.TestPlayer p = watcher(h, "mbM21");
        MeteoricMagnetBlockEntity be = charge(h);
        Vec3 centre = h.absoluteVec(CENTRE);
        clearFlightColumn(h, centre, 60, 9);
        MeteorProjectileEntity meteor = MeteorCommand.spawn(h.getLevel(), centre, 3, 60, null, true);
        h.assertTrue(meteor != null, "no meteor spawned");
        boolean[] cleaned = {false};
        h.onEachTick(() -> {
            if (meteor.isRemoved() && meteor.getPersistentData().getInt(MagnetMeteorSteering.NBT_REBOUND) == 0 && !cleaned[0]) {
                // landed (or gone) without a rebound: clean up and fail now, not at the timeout
                cleaned[0] = true;
                be.resetCharge();
                logout(p);
                h.fail("the meteor was removed without a rebound" + meteorState(h, meteor));
            }
            if (h.getTick() % 4 == 0 && !meteor.isRemoved()) {
                MagnetBlockTicker.setServerBudgetLeft(Config.MAGNET_BLOCK_SERVER_BUDGET.get());
                MagnetBlockTicker.runUpdate(h.getLevel(), h.absolutePos(MAG), be);
            }
        });
        h.succeedWhen(() -> {
            try {
                h.assertTrue(meteor.getPersistentData().getInt(MagnetMeteorSteering.NBT_REBOUND) != 0, "no rebound yet");
                h.assertTrue(speed(meteor) > 0.1D, "no sideways motion yet");
                h.assertTrue(meteor.getY() < centre.y + 200.0D, "the meteor flew off upwards");
            } catch (RuntimeException e) {
                if (!cleaned[0] && h.getTick() >= 190) {
                    cleaned[0] = true;
                    meteor.discard();
                    be.resetCharge();
                    logout(p);
                }
                throw e;
            }
            meteor.discard();
            be.resetCharge();
            logout(p);
        });
    }

    /** M21b: a meteor due to land 30 blocks from a charged Push magnet (inside the default 48 radius) comes down outside the radius. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 900, batch = BATCH_METEOR_PUSH)
    public static void magnetBlockPushClearsWideRadius(GameTestHelper h) {
        setup(h, Mode.PUSH);
        GameTestSupport.TestPlayer p = watcher(h, "mbM21b");
        MeteoricMagnetBlockEntity be = charge(h);
        Vec3 centre = h.absoluteVec(CENTRE);
        double radius = Config.MAGNET_BLOCK_PUSH_METEOR_RADIUS.get();
        clearFlightColumn(h, centre.add(30.0D, 0.0D, 0.0D), 100);
        clearFlightColumn(h, centre, 100, 9);
        MeteorProjectileEntity meteor = MeteorCommand.spawn(h.getLevel(), centre.add(30.0D, 0.0D, 0.0D), 3, 100, null, true);
        h.assertTrue(meteor != null, "no meteor spawned");
        Vec3[] last = {meteor.position()};
        double[] landedAt = {-1.0D};
        boolean[] done = {false};
        h.onEachTick(() -> {
            if (done[0]) {
                return;
            }
            if (!meteor.isRemoved()) {
                last[0] = meteor.position();
                if (h.getTick() % 4 == 0) {
                    MagnetBlockTicker.setServerBudgetLeft(Config.MAGNET_BLOCK_SERVER_BUDGET.get());
                    MagnetBlockTicker.runUpdate(h.getLevel(), h.absolutePos(MAG), be);
                }
            }
            // about to land (or gone): measure where, and stop it before it cratered the test area.
            // Past the rebound it is steered onto a stored aim outside the radius; once it is outside the radius and
            // falling towards that aim, that is where it comes down (the far chunks may stop ticking it before it lands).
            CompoundTag d = meteor.getPersistentData();
            boolean outsideAndDown = d.getInt(MagnetMeteorSteering.NBT_REBOUND) != 0
                    && Math.hypot(last[0].x - centre.x, last[0].z - centre.z) > radius
                    && Math.hypot(d.getDouble(MagnetMeteorSteering.NBT_AIM_X) - centre.x, d.getDouble(MagnetMeteorSteering.NBT_AIM_Z) - centre.z) > radius;
            if (meteor.isRemoved() || last[0].y - centre.y < 4.0D || outsideAndDown) {
                done[0] = true;
                landedAt[0] = Math.sqrt(Math.pow(last[0].x - centre.x, 2) + Math.pow(last[0].z - centre.z, 2));
                meteor.discard();
                be.resetCharge();
                logout(p);
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(done[0], "the meteor has not come down yet" + (meteor.isRemoved() ? "" : meteorState(h, meteor)));
            h.assertTrue(meteor.getPersistentData().getInt(MagnetMeteorSteering.NBT_REBOUND) != 0, "no rebound happened");
            h.assertTrue(landedAt[0] > radius, String.format("came down %.1f blocks from the Push magnet, inside its %.0f radius", landedAt[0], radius));
        });
    }

    // ---- M17, M18: drop and recipe ----

    /** M17: breaking drops one plain magnet item (no NBT); a magnet always starts Off. */
    @GameTest(template = GameTestSupport.TEMPLATE, batch = BATCH)
    public static void magnetBlockDropsItself(GameTestHelper h) {
        setup(h, Mode.PUSH);
        BlockPos abs = h.absolutePos(MAG);
        BlockState state = h.getLevel().getBlockState(abs);
        List<ItemStack> drops = Block.getDrops(state, h.getLevel(), abs, h.getLevel().getBlockEntity(abs), null, new ItemStack(Items.STONE_PICKAXE));
        h.assertTrue(drops.size() == 1, "expected 1 drop, got " + drops);
        ItemStack drop = drops.get(0);
        h.assertTrue(drop.is(ModItems.METEORIC_MAGNET.get()) && drop.getCount() == 1, "wrong drop " + drop);
        CompoundTag tag = drop.getTag();
        h.assertTrue(tag == null || tag.isEmpty(), "the drop carries NBT: " + tag);
        h.assertTrue(ModBlocks.METEORIC_MAGNET.get().defaultBlockState().getValue(MeteoricMagnetBlock.MODE) == Mode.OFF, "the default mode is not Off");
        h.succeed();
    }

    /** M18: the shaped recipe exists, makes one magnet, and is 3 x 3 with 9 ingredients. */
    @GameTest(template = GameTestSupport.TEMPLATE, batch = BATCH)
    public static void magnetBlockRecipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<? extends Recipe<?>> recipe = level.getRecipeManager().byKey(new ResourceLocation(OhNoMoreMeteors.MODID, "meteoric_magnet"));
        h.assertTrue(recipe.isPresent(), "the recipe is missing");
        ItemStack result = recipe.get().getResultItem(level.registryAccess());
        h.assertTrue(result.is(ModItems.METEORIC_MAGNET.get()) && result.getCount() == 1, "wrong result " + result);
        h.assertTrue(recipe.get() instanceof ShapedRecipe shaped && shaped.getWidth() == 3 && shaped.getHeight() == 3, "not a 3 x 3 shaped recipe");
        h.assertTrue(recipe.get().getIngredients().size() == 9, "expected 9 ingredients");
        // exactly 6 meteoric alloy ingots, 2 redstone, 1 lodestone, and no iron (MRM / MLM / MRM)
        net.minecraft.tags.TagKey<net.minecraft.world.item.Item> alloyTag = net.minecraft.tags.ItemTags.create(new ResourceLocation("forge", "ingots/meteoric_alloy"));
        List<ItemStack> alloyIngots = net.minecraftforge.registries.ForgeRegistries.ITEMS.tags().getTag(alloyTag).stream().map(ItemStack::new).toList();
        h.assertTrue(!alloyIngots.isEmpty(), "the forge:ingots/meteoric_alloy tag is empty");
        int alloy = 0;
        int redstone = 0;
        int lodestone = 0;
        int iron = 0;
        for (net.minecraft.world.item.crafting.Ingredient ing : recipe.get().getIngredients()) {
            if (alloyIngots.stream().anyMatch(ing)) {
                alloy++;
            }
            if (ing.test(new ItemStack(Items.REDSTONE))) {
                redstone++;
            }
            if (ing.test(new ItemStack(Items.LODESTONE))) {
                lodestone++;
            }
            if (ing.test(new ItemStack(Items.IRON_INGOT))) {
                iron++;
            }
        }
        h.assertTrue(alloy == 6 && redstone == 2 && lodestone == 1 && iron == 0,
                "expected 6 alloy / 2 redstone / 1 lodestone / 0 iron, got " + alloy + " / " + redstone + " / " + lodestone + " / " + iron);
        h.succeed();
    }

    /**
     * AU magnet-01: a Push magnet drives an iron ingot along the floor toward a lava cell. The ingot is pushed some way
     * but never into the lava (the look-ahead skips it), and it still exists after 60 ticks.
     */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 120, batch = BATCH)
    public static void magnetBlockSparesLava(GameTestHelper h) {
        setup(h, Mode.PUSH);
        // The lava is walled in (stone on every side but the item's) and its fluid tick is dropped, so it can never flow
        // out of the plot into a neighbour's test (a first draft with the lava at the plot edge flooded other plots).
        BlockPos lava = new BlockPos(6, 2, 3);
        for (BlockPos wall : new BlockPos[] {lava.east(), lava.north(), lava.south(), lava.above()}) {
            GameTestSupport.quietSet(h, wall, Blocks.STONE.defaultBlockState());
        }
        GameTestSupport.quietSet(h, lava, Blocks.LAVA.defaultBlockState());
        net.minecraft.world.level.levelgen.structure.BoundingBox box = net.minecraft.world.level.levelgen.structure.BoundingBox
                .fromCorners(h.absolutePos(lava), h.absolutePos(lava));
        h.getLevel().getFluidTicks().clearArea(box);
        GameTestSupport.TestPlayer p = watcher(h, "mbLava");
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT), 4.5D, 2.0D, 3.5D);
        double lavaX = h.absoluteVec(new Vec3(6.0D, 2.0D, 3.5D)).x;
        double startX = item.getX();
        finishAt(h, 70, p, () -> {
            try {
                h.assertTrue(!item.isRemoved(), "the item was lost");
                h.assertFalse(item.isInLava(), "the magnet pushed the item into lava");
                h.assertTrue(item.getX() < lavaX - 0.05D, "the item reached the lava cell: x " + item.getX() + " lava at " + lavaX);
                h.assertTrue(item.getX() > startX + 0.2D, "control: the magnet never pushed the item");
            } finally {
                GameTestSupport.quietSet(h, lava, Blocks.AIR.defaultBlockState()); // no lava is left behind
            }
        });
    }

    // ---- helpers ----

    private static BlockState magnetState(Mode mode) {
        return ModBlocks.METEORIC_MAGNET.get().defaultBlockState().setValue(MeteoricMagnetBlock.MODE, mode);
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                GameTestSupport.quietSet(h, new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            }
        }
    }

    /** Floor plus the magnet at {@link #MAG}. */
    private static void setup(GameTestHelper h, Mode mode) {
        floor(h);
        GameTestSupport.quietSet(h, MAG, magnetState(mode));
    }

    private static MeteoricMagnetBlockEntity entity(GameTestHelper h) {
        if (h.getLevel().getBlockEntity(h.absolutePos(MAG)) instanceof MeteoricMagnetBlockEntity be) {
            return be;
        }
        throw new IllegalStateException("no magnet block entity");
    }

    /** A survival player standing in the far corner of the plot (inside every range, in nobody's way). */
    private static GameTestSupport.TestPlayer watcher(GameTestHelper h, String name) {
        GameTestSupport.TestPlayer p = GameTestSupport.onlinePlayer(h, name);
        OPEN.add(p);
        p.player().moveTo(h.absoluteVec(new Vec3(7.5D, 2.0D, 7.5D)));
        return p;
    }

    private static void logout(GameTestSupport.TestPlayer p) {
        OPEN.remove(p);
        GameTestSupport.logout(p);
    }

    /** Runs {@code check} at the tick, logs the player out either way, then succeeds. */
    /** Failure detail for the meteor tests: where the meteor is, how long it lived, its stored choice and the field. */
    /**
     * Clears the flight column of a meteor (5 x 5 blocks from the target up to {@code height + 3}). The plots of different
     * batches share their coordinates, and an earlier test's meteor impact can leave rock in the air 60-80 blocks above
     * the plot; a meteor spawned inside it explodes on its first tick (diagnosed 2026-12-19: meteoric rock / blackstone
     * at the spawn point, exploded=true, ticks 1).
     */
    private static void clearFlightColumn(GameTestHelper h, Vec3 target, int height) {
        clearFlightColumn(h, target, height, 2);
    }

    /** Same with a chosen horizontal radius: the magnet's aim point is spread by pull accuracy, so the heightmap around the magnet matters too. */
    private static void clearFlightColumn(GameTestHelper h, Vec3 target, int height, int radius) {
        ServerLevel level = h.getLevel();
        BlockPos base = BlockPos.containing(target);
        for (int dy = 1; dy <= height + 3; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos p = base.offset(dx, dy, dz);
                    if (!level.isOutsideBuildHeight(p) && !level.getBlockState(p).isAir()) {
                        level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    /** exploded / explosionPos / travelledBlocks of an OMM meteor, read reflectively (they are protected). */
    private static String ommFields(MeteorProjectileEntity m) {
        StringBuilder sb = new StringBuilder();
        for (String f : new String[]{"exploded", "explosionPos", "travelledBlocks", "travelledBlocksAfterHit", "collisionPos"}) {
            try {
                java.lang.reflect.Field fld = MeteorProjectileEntity.class.getDeclaredField(f);
                fld.setAccessible(true);
                sb.append(f).append('=').append(fld.get(m)).append(' ');
            } catch (ReflectiveOperationException | RuntimeException ex) {
                sb.append(f).append("=?").append(' ');
            }
        }
        return sb.toString();
    }

    private static String meteorState(GameTestHelper h, MeteorProjectileEntity m) {
        BlockPos mag = h.absolutePos(MAG);
        return " [removed " + m.isRemoved() + " (" + m.getRemovalReason() + "), ticks " + m.tickCount + ", at " + m.position()
                + ", owner " + m.getOwner() + ", chunkAtMeteor " + h.getLevel().hasChunkAt(m.blockPosition())
                + ", omm " + ommFields(m)
                + ", groundLevel " + m.groundLevel + " heightmapAtMeteor " + h.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, m.blockPosition().getX(), m.blockPosition().getZ())
                + ", blocksAtMeteor " + h.getLevel().getBlockState(m.blockPosition()) + " / above " + h.getLevel().getBlockState(m.blockPosition().above())
                + " / below " + h.getLevel().getBlockState(m.blockPosition().below()) + " / minY " + h.getLevel().getMinBuildHeight()
                + ", magnet " + mag + ", nbt " + m.getPersistentData() + ", field "
                + MagnetMeteorField.get(h.getLevel(), mag, h.getLevel().getGameTime()) + "]";
    }

    private static void finishAt(GameTestHelper h, int tick, GameTestSupport.TestPlayer p, Runnable check) {
        h.runAtTickTime(tick, () -> {
            try {
                check.run();
            } finally {
                logout(p);
            }
            h.succeed();
        });
    }

    /** Runs {@code check} at the tick; a failure logs the player out first. */
    private static void step(GameTestHelper h, int tick, GameTestSupport.TestPlayer p, Runnable check) {
        h.runAtTickTime(tick, () -> {
            try {
                check.run();
            } catch (RuntimeException e) {
                logout(p);
                throw e;
            }
        });
    }

    private static InteractionResult click(GameTestHelper h, ServerPlayer player, InteractionHand hand) {
        BlockPos abs = h.absolutePos(MAG);
        BlockState state = h.getLevel().getBlockState(abs);
        return state.use(h.getLevel(), player, hand, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
    }

    private static ItemEntity drop(GameTestHelper h, ItemStack stack, double x, double y, double z) {
        Vec3 at = h.absoluteVec(new Vec3(x, y, z));
        ItemEntity item = new ItemEntity(h.getLevel(), at.x, at.y, at.z, stack);
        item.setDeltaMovement(Vec3.ZERO);
        item.setNoPickUpDelay();
        h.getLevel().addFreshEntity(item);
        return item;
    }

    /** A mob with its goals removed (it stands where it is put; only the magnet moves it). */
    private static <T extends Mob> T spawn(GameTestHelper h, EntityType<T> type, double x, double y, double z) {
        T mob = type.create(h.getLevel());
        Vec3 at = h.absoluteVec(new Vec3(x, y, z));
        mob.moveTo(at.x, at.y, at.z);
        mob.removeFreeWill();
        mob.setPersistenceRequired();
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void ironArmour(LivingEntity entity) {
        entity.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        entity.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        entity.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        entity.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
    }

    /** Horizontal distance from the magnet's centre (positions compared as test-relative values). */
    private static double horizontal(GameTestHelper h, Entity e) {
        Vec3 rel = h.relativeVec(e.position());
        double dx = rel.x - CENTRE.x;
        double dz = rel.z - CENTRE.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static double speed(Entity e) {
        Vec3 v = e.getDeltaMovement();
        return Math.sqrt(v.x * v.x + v.z * v.z);
    }
}
