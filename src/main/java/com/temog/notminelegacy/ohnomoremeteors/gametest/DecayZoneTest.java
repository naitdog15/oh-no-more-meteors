package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModItems;
import com.temog.notminelegacy.ohnomoremeteors.veyrite.DecayCorners;
import com.temog.notminelegacy.ohnomoremeteors.veyrite.DecayZones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Veyrite Decay Resonance (S5): which blocks a zone takes, and one whole zone run by a real listed player.
 * Written in S7; run only when the owner asks for a gametest run.
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class DecayZoneTest {

    private DecayZoneTest() {
    }

    /**
     * A 2 x 2 x 2 box with 4 stone, a chest (block entity), a spawner (decay_immune), bedrock (unbreakable) and obsidian
     * (needs a diamond tool; Veyrite is below diamond): a Veyrite pickaxe selects exactly the 4 stone.
     */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void decaySelectionSkipsProtectedBlocks(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 2, 2);
        BlockPos b = new BlockPos(3, 3, 3);
        h.setBlock(2, 2, 2, Blocks.STONE);
        h.setBlock(3, 2, 2, Blocks.STONE);
        h.setBlock(2, 3, 2, Blocks.STONE);
        h.setBlock(3, 3, 3, Blocks.STONE);
        h.setBlock(2, 2, 3, Blocks.CHEST);
        h.setBlock(3, 2, 3, Blocks.SPAWNER);
        h.setBlock(2, 3, 3, Blocks.BEDROCK);
        h.setBlock(3, 3, 2, Blocks.OBSIDIAN);
        ItemStack pickaxe = new ItemStack(ModItems.VEYRITE_PICKAXE.get());
        List<DecayZones.Target> targets = DecayZones.select(h.getLevel(), h.absolutePos(a), h.absolutePos(b), pickaxe, 42L);
        h.assertTrue(targets.size() == 4, "expected 4 decayable stone blocks, got " + targets.size());
        for (DecayZones.Target t : targets) {
            h.assertTrue(t.block() == Blocks.STONE, "selected a non-stone block: " + t.block() + " at " + t.pos());
        }
        h.succeed();
    }

    /** The tool decides: a pickaxe leaves dirt, a shovel takes it; nobody takes air or water. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void decaySelectionFollowsTheTool(GameTestHelper h) {
        h.setBlock(2, 2, 2, Blocks.DIRT);
        h.setBlock(3, 2, 2, Blocks.WATER);
        BlockPos a = h.absolutePos(new BlockPos(2, 2, 2));
        BlockPos b = h.absolutePos(new BlockPos(3, 3, 2)); // dirt, water and two air
        ItemStack pickaxe = new ItemStack(ModItems.VEYRITE_PICKAXE.get());
        ItemStack shovel = new ItemStack(ModItems.VEYRITE_SHOVEL.get());
        h.assertTrue(DecayZones.select(h.getLevel(), a, b, pickaxe, 1L).isEmpty(), "a pickaxe must not decay dirt, water or air");
        List<DecayZones.Target> dug = DecayZones.select(h.getLevel(), a, b, shovel, 1L);
        h.assertTrue(dug.size() == 1 && dug.get(0).block() == Blocks.DIRT, "a shovel must decay exactly the dirt, got " + dug);
        h.succeed();
    }

    /**
     * Not required (it needs a real player in the player list, see GameTestSupport#onlinePlayer): a survival player
     * marks a 2 x 2 x 2 stone box with a Veyrite pickaxe. All 8 blocks decay, 8 cobblestone land in the inventory, the
     * pickaxe loses 8 durability, and the zone id is removed from the pickaxe at the end.
     */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 600, required = false)
    public static void decayZoneRunsToTheEnd(GameTestHelper h) {
        for (int x = 2; x <= 3; x++) {
            for (int y = 2; y <= 3; y++) {
                for (int z = 2; z <= 3; z++) {
                    h.setBlock(x, y, z, Blocks.STONE);
                }
            }
        }
        GameTestSupport.TestPlayer test = GameTestSupport.onlinePlayer(h, "onmm-decay-test");
        ServerPlayer player = test.player();
        Vec3 stand = h.absoluteVec(new Vec3(5.5D, 2.0D, 2.5D));
        player.teleportTo(h.getLevel(), stand.x, stand.y, stand.z, 90.0F, 0.0F);
        ItemStack pickaxe = new ItemStack(ModItems.VEYRITE_PICKAXE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        player.setShiftKeyDown(true);
        BlockPos first = h.absolutePos(new BlockPos(2, 2, 2));
        BlockPos second = h.absolutePos(new BlockPos(3, 3, 3));
        // failure-safe: a failed wait or assertion must not leave the listed player (and its zone) on the server
        h.runAfterDelay(590L, () -> GameTestSupport.logout(test));

        h.startSequence()
                .thenExecute(() -> guarded(test, () -> click(player, first)))
                .thenIdle(12) // longer than DecayCorners' 8-tick click cooldown
                .thenExecute(() -> guarded(test, () -> {
                    click(player, second);
                    h.assertTrue(DecayZones.hasLiveZone(player.getMainHandItem()), "the second corner did not start a zone");
                }))
                .thenWaitUntil(() -> {
                    for (int x = 2; x <= 3; x++) {
                        for (int y = 2; y <= 3; y++) {
                            for (int z = 2; z <= 3; z++) {
                                h.assertBlockPresent(Blocks.AIR, x, y, z);
                            }
                        }
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    try {
                        ItemStack tool = player.getMainHandItem();
                        int cobble = player.getInventory().countItem(Items.COBBLESTONE);
                        h.assertTrue(cobble == 8, "expected 8 cobblestone in the inventory, got " + cobble);
                        h.assertTrue(tool.getDamageValue() == 8, "expected 8 durability used, got " + tool.getDamageValue());
                        h.assertTrue(DecayZones.toolZone(tool) == null, "the zone id was left on the pickaxe");
                    } finally {
                        GameTestSupport.logout(test);
                    }
                })
                .thenSucceed();
    }

    /** Runs a step; when it throws (an assertion), the listed test player is logged out first, then the error goes on. */
    private static void guarded(GameTestSupport.TestPlayer test, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | Error ex) {
            GameTestSupport.logout(test);
            throw ex;
        }
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        DecayCorners.onRightClickBlock(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit));
    }
}
