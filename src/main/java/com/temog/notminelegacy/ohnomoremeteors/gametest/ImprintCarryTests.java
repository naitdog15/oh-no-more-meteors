package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintCarry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The carry rule (S3, {@link ImprintCarry#resolve}) as a pure function: no menus, no config. It still runs as a
 * gametest because the rule reads item tags (imprintable, imprint_ignored) and the registered Magnetism enchantment.
 * Grids are written row by row (9 slots, EMPTY for a free slot). Written in S7; run only when the owner asks.
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class ImprintCarryTests {

    private static final ItemStack E = ItemStack.EMPTY;

    private ImprintCarryTests() {
    }

    /** Pickaxe: 3 of 5 imprinted = II, 5 of 5 = III, 1 of 5 = I, none = untouched (same instance). */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void imprintCarryPickaxeShareLevels(GameTestHelper h) {
        ItemStack iron = imp(Items.IRON_INGOT);
        ItemStack stick = new ItemStack(Items.STICK);
        level(h, grid(iron, iron, iron, E, stick, E, E, stick, E), Items.IRON_PICKAXE, 2, "3 imprinted iron + 2 plain sticks");
        level(h, grid(iron, iron, iron, E, imp(Items.STICK), E, E, imp(Items.STICK), E), Items.IRON_PICKAXE, 3, "everything imprinted");
        ItemStack plainIron = new ItemStack(Items.IRON_INGOT);
        level(h, grid(iron, plainIron, plainIron, E, stick, E, E, stick, E), Items.IRON_PICKAXE, 1, "1 imprinted of 5");
        ItemStack result = new ItemStack(Items.IRON_PICKAXE);
        ItemStack out = ImprintCarry.resolve(grid(plainIron, plainIron, plainIron, E, stick, E, E, stick, E), null, result);
        h.assertTrue(out == result, "a recipe with no imprint must return the result untouched");
        h.succeed();
    }

    /** A higher Magnetism already on the result is kept; the result never carries the imprint key itself. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void imprintCarryKeepsHigherMagnetism(GameTestHelper h) {
        ItemStack iron = imp(Items.IRON_INGOT);
        ItemStack plainIron = new ItemStack(Items.IRON_INGOT);
        ItemStack stick = new ItemStack(Items.STICK);
        ItemStack result = ImprintCarry.withMagnetismLevel(new ItemStack(Items.IRON_PICKAXE), 3);
        ItemStack out = ImprintCarry.resolve(grid(iron, plainIron, plainIron, E, stick, E, E, stick, E), null, result);
        h.assertTrue(ImprintCarry.magnetismLevel(out) == 3, "an existing Magnetism III was lowered to " + ImprintCarry.magnetismLevel(out));
        h.assertFalse(Imprint.has(out), "gear must get the enchantment, never the imprint key");
        h.succeed();
    }

    /** Anti-dupe: one imprinted ingot gives 9 plain nuggets; 9 imprinted ingots give a plain block. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void imprintCarryNeverMultiplies(GameTestHelper h) {
        ItemStack nuggets = ImprintCarry.resolve(grid(imp(Items.IRON_INGOT), E, E, E, E, E, E, E, E), null,
                Imprint.withLevel(new ItemStack(Items.IRON_NUGGET, 9), Imprint.MAX_LEVEL)); // as if the recipe copied NBT
        h.assertTrue(nuggets.getCount() == 9 && !Imprint.has(nuggets), "1 ingot -> 9 nuggets must be plain");
        ItemStack iron = imp(Items.IRON_INGOT);
        ItemStack block = ImprintCarry.resolve(grid(iron, iron, iron, iron, iron, iron, iron, iron, iron), null,
                new ItemStack(Items.IRON_BLOCK));
        h.assertFalse(Imprint.has(block), "an iron block is not imprintable and must come out plain");
        h.succeed();
    }

    /** Materials: 9 imprinted nuggets give an imprinted ingot; 8 imprinted + 1 plain give a plain one. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void imprintCarryMaterialsNeedEveryInput(GameTestHelper h) {
        ItemStack n = imp(Items.IRON_NUGGET);
        ItemStack all = ImprintCarry.resolve(grid(n, n, n, n, n, n, n, n, n), null, new ItemStack(Items.IRON_INGOT));
        h.assertTrue(Imprint.level(all) == Imprint.MAX_LEVEL, "9 imprinted nuggets must give an imprinted ingot");
        ItemStack mixed = ImprintCarry.resolve(grid(n, n, n, n, n, n, n, n, new ItemStack(Items.IRON_NUGGET)), null,
                new ItemStack(Items.IRON_INGOT));
        h.assertFalse(Imprint.has(mixed), "8 imprinted + 1 plain nugget must give a plain ingot (no dilution)");
        h.succeed();
    }

    /** Recipe filler (imprint_ignored) and kept slots (a remainder, like a bucket) neither count nor dilute. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void imprintCarryIgnoresFillerAndKeptSlots(GameTestHelper h) {
        ItemStack iron = imp(Items.IRON_INGOT);
        List<ItemStack> inputs = grid(iron, new ItemStack(Items.LEATHER), iron, E, E, E, E, E, E);
        level(h, inputs, Items.IRON_CHESTPLATE, 3, "2 imprinted iron + leather filler");
        List<ItemStack> withBucket = grid(iron, new ItemStack(Items.WATER_BUCKET), E, E, E, E, E, E, E);
        List<ItemStack> remainders = grid(E, new ItemStack(Items.BUCKET), E, E, E, E, E, E, E);
        ItemStack out = ImprintCarry.resolve(withBucket, remainders, new ItemStack(Items.IRON_SWORD));
        h.assertTrue(ImprintCarry.magnetismLevel(out) == 3, "a kept bucket must not dilute the imprint, got "
                + ImprintCarry.magnetismLevel(out));
        h.succeed();
    }

    /** Things Magnetism cannot go on (a bow, shears) and that are not materials come out plain. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void imprintCarrySkipsNonMagneticResults(GameTestHelper h) {
        ItemStack iron = imp(Items.IRON_INGOT);
        ItemStack shears = ImprintCarry.resolve(grid(E, iron, E, iron, E, E, E, E, E), null, new ItemStack(Items.SHEARS));
        h.assertTrue(ImprintCarry.magnetismLevel(shears) == 0 && !Imprint.has(shears), "shears must come out plain");
        ItemStack bow = ImprintCarry.resolve(grid(imp(Items.STICK), E, E, E, E, E, E, E, E), null, new ItemStack(Items.BOW));
        h.assertTrue(ImprintCarry.magnetismLevel(bow) == 0 && !Imprint.has(bow), "a bow must come out plain");
        h.succeed();
    }

    // ---- helpers ----

    private static ItemStack imp(Item item) {
        return Imprint.withLevel(new ItemStack(item), Imprint.MAX_LEVEL);
    }

    private static List<ItemStack> grid(ItemStack... slots) {
        return new ArrayList<>(Arrays.asList(slots));
    }

    private static void level(GameTestHelper h, List<ItemStack> inputs, Item result, int expected, String what) {
        ItemStack out = ImprintCarry.resolve(inputs, null, new ItemStack(result));
        int got = ImprintCarry.magnetismLevel(out);
        h.assertTrue(got == expected, what + ": expected Magnetism " + expected + ", got " + got);
        h.assertFalse(Imprint.has(out), what + ": gear must not carry the imprint key");
    }
}
