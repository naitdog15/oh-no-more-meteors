package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetTicker;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Regression tests of the Meteoric GEAR magnetism (G1 pickaxe Pull, G2 armour Push), written before the shared helpers
 * of {@link MagnetTicker} were made package-visible for the Meteoric Magnet block. A mock player is not ticked by a
 * connection, so the tests feed MagnetTicker's player tick by hand.
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class MagnetGearTest {

    static final String BATCH = "onmm_magnet_gear";

    private MagnetGearTest() {
    }

    /** G1: a Meteoric pickaxe in Pull draws an iron ingot 3 blocks away closer within 20 ticks. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 80, batch = BATCH)
    public static void magnetGearPickaxePullsIron(GameTestHelper h) {
        floor(h);
        GameTestSupport.TestPlayer test = GameTestSupport.onlinePlayer(h, "gearG1");
        ServerPlayer player = test.player();
        player.moveTo(h.absoluteVec(new Vec3(1.5D, 2.0D, 3.5D)));
        ItemStack pickaxe = new ItemStack(ModItems.METEORIC_PICKAXE.get());
        MagnetMode.set(pickaxe, MagnetMode.PULL);
        player.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);
        ItemEntity item = drop(h, new Vec3(4.5D, 2.0D, 3.5D));
        double start = item.position().distanceTo(player.position());
        h.onEachTick(() -> tickGear(player, h));
        h.runAtTickTime(20, () -> {
            try {
                double now = item.position().distanceTo(player.position());
                h.assertTrue(now < start - 0.1D, "the ingot did not come closer: " + start + " -> " + now);
            } finally {
                GameTestSupport.logout(test);
            }
            h.succeed();
        });
    }

    /** G2: one Meteoric chestplate in Push drives an iron ingot 1.5 blocks away further off within 20 ticks. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 80, batch = BATCH)
    public static void magnetGearArmourPushesIron(GameTestHelper h) {
        floor(h);
        GameTestSupport.TestPlayer test = GameTestSupport.onlinePlayer(h, "gearG2");
        ServerPlayer player = test.player();
        player.moveTo(h.absoluteVec(new Vec3(2.5D, 2.0D, 3.5D)));
        ItemStack chest = new ItemStack(ModItems.METEORIC_ARMOR.get(1).get());
        MagnetMode.set(chest, MagnetMode.PUSH);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        ItemEntity item = drop(h, new Vec3(4.0D, 2.0D, 3.5D));
        double start = item.position().distanceTo(player.position());
        h.onEachTick(() -> tickGear(player, h));
        h.runAtTickTime(20, () -> {
            try {
                double now = item.position().distanceTo(player.position());
                h.assertTrue(now > start + 0.02D, "the ingot was not pushed away: " + start + " -> " + now);
            } finally {
                GameTestSupport.logout(test);
            }
            h.succeed();
        });
    }

    private static void tickGear(ServerPlayer player, GameTestHelper h) {
        player.tickCount = (int) h.getTick();
        MagnetTicker.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                GameTestSupport.quietSet(h, new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            }
        }
    }

    private static ItemEntity drop(GameTestHelper h, Vec3 relative) {
        Vec3 at = h.absoluteVec(relative);
        ItemEntity item = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT));
        item.setDeltaMovement(Vec3.ZERO);
        item.setNoPickUpDelay();
        h.getLevel().addFreshEntity(item);
        return item;
    }
}
