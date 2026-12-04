package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Furnace carry-through and the no-mix guard (S3, mixin AbstractFurnaceImprintMixin). The positive case is also the
 * runtime check of that mixin's @ModifyVariable ordinals (FINDINGS S3-16). A raw iron smelts in 200 ticks.
 * Written in S7; run only when the owner asks.
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class FurnaceNoMixTest {

    private static final BlockPos FURNACE = new BlockPos(3, 2, 3);
    private static final int INPUT = 0;
    private static final int FUEL = 1;
    private static final int OUTPUT = 2;

    private FurnaceNoMixTest() {
    }

    /** Imprinted raw iron with an empty output smelts into an imprinted iron ingot. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 400)
    public static void furnaceImprintCarriesToIngot(GameTestHelper h) {
        AbstractFurnaceBlockEntity furnace = furnace(h, imprinted(Items.RAW_IRON), ItemStack.EMPTY);
        h.succeedWhen(() -> {
            ItemStack out = furnace.getItem(OUTPUT);
            h.assertTrue(out.is(Items.IRON_INGOT) && out.getCount() == 1, "no iron ingot yet, output " + out);
            h.assertTrue(Imprint.level(out) == Imprint.MAX_LEVEL, "the ingot came out plain");
            h.assertTrue(furnace.getItem(INPUT).isEmpty(), "the raw iron was not used up");
        });
    }

    /** Imprinted raw iron with a plain ingot in the output: the furnace never lights and nothing changes. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 400)
    public static void furnaceRefusesImprintedOntoPlain(GameTestHelper h) {
        AbstractFurnaceBlockEntity furnace = furnace(h, imprinted(Items.RAW_IRON), new ItemStack(Items.IRON_INGOT));
        h.runAtTickTime(260, () -> {
            assertStalled(h, furnace, true);
            h.succeed();
        });
    }

    /** Plain raw iron with an imprinted ingot in the output: the same stall the other way round. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 400)
    public static void furnaceRefusesPlainOntoImprinted(GameTestHelper h) {
        AbstractFurnaceBlockEntity furnace = furnace(h, new ItemStack(Items.RAW_IRON), imprinted(Items.IRON_INGOT));
        h.runAtTickTime(260, () -> {
            assertStalled(h, furnace, false);
            h.succeed();
        });
    }

    private static void assertStalled(GameTestHelper h, AbstractFurnaceBlockEntity furnace, boolean inputImprinted) {
        ItemStack in = furnace.getItem(INPUT);
        ItemStack fuel = furnace.getItem(FUEL);
        ItemStack out = furnace.getItem(OUTPUT);
        h.assertTrue(in.is(Items.RAW_IRON) && in.getCount() == 1 && Imprint.has(in) == inputImprinted, "input changed: " + in);
        h.assertTrue(fuel.is(Items.COAL) && fuel.getCount() == 1, "the furnace burnt fuel although it cannot smelt: " + fuel);
        h.assertTrue(out.is(Items.IRON_INGOT) && out.getCount() == 1 && Imprint.has(out) != inputImprinted,
                "imprinted and plain ingots mixed in the output: " + out + " " + out.getTag());
    }

    private static AbstractFurnaceBlockEntity furnace(GameTestHelper h, ItemStack input, ItemStack output) {
        h.setBlock(FURNACE, Blocks.FURNACE);
        if (!(h.getBlockEntity(FURNACE) instanceof AbstractFurnaceBlockEntity furnace)) {
            throw new IllegalStateException("no furnace block entity");
        }
        furnace.setItem(INPUT, input);
        furnace.setItem(FUEL, new ItemStack(Items.COAL));
        furnace.setItem(OUTPUT, output);
        return furnace;
    }

    private static ItemStack imprinted(net.minecraft.world.item.Item item) {
        return Imprint.withLevel(new ItemStack(item), Imprint.MAX_LEVEL);
    }
}
