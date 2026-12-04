package com.temog.notminelegacy.ohnomoremeteors.imprint;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModEnchantments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Recipe carry-through of the meteoric imprint (plan v2 "lite carry-through", build stage S3).
 *
 * Only the vanilla crafting grids (table and 2x2), the furnace family (furnace, blast furnace, smoker) and smithing
 * upgrades carry an imprint; every other machine loses it. The rule, applied to the result of ONE craft:
 * <ol>
 *   <li>Counted inputs: every non-empty input slot (one per slot, whatever the stack count) that is not recipe filler
 *       (item tag ohnomoremeteors:imprint_ignored) and is consumed (a slot whose recipe remainder is non-empty, such as
 *       a bucket or a kept tool, neither counts nor dilutes). Imprinted inputs: counted inputs that
 *       {@link Imprint#carries carry} an imprint (a hand-made key on gear never counts).</li>
 *   <li>Anti-dupe: a result with more items than imprinted inputs (block to 9 ingots, ingot to 9 nuggets) is plain.</li>
 *   <li>Equipment (anything Magnetism may go on): the real Magnetism enchantment, by share of imprinted inputs: all
 *       = III, half or more = II, less = I. An existing Magnetism level is kept when it is higher (never lowered).</li>
 *   <li>A material (ohnomoremeteors:imprintable, a step toward equipment such as nuggets to an ingot): imprinted only
 *       when EVERY counted input is imprinted, so plain materials cannot be diluted into imprinted ones.</li>
 *   <li>Anything else (blocks, food, decorations): plain.</li>
 * </ol>
 * "Plain" actively removes the imprint key: recipes from other mods that copy NBT from an input would otherwise turn
 * one imprinted ingot into nine imprinted nuggets. Inputs are never changed; a changed result is always a copy, and
 * an unchanged result is returned as the same instance.
 *
 * {@link #resolve} is a pure function of its arguments (no config, no level) so gametests can call it directly;
 * {@link #apply} adds the config gates.
 */
public final class ImprintCarry {

    /** Where a craft happens; each has its own config switch under [imprint]. */
    public enum Source { CRAFTING, FURNACE, SMITHING }

    private ImprintCarry() {
    }

    /**
     * The config-gated entry point for the three carrying stations. With imprintEnabled or the station's own carry
     * key off, nothing is carried, but an imprint a recipe copied onto the result is still removed (no multiplication).
     */
    public static ItemStack apply(Source source, List<ItemStack> inputs, @Nullable List<ItemStack> remainders,
                                  ItemStack result) {
        if (result.isEmpty()) {
            return result;
        }
        return carryEnabled(source) ? resolve(inputs, remainders, result) : stripCopied(inputs, result);
    }

    /**
     * The carry rule (class comment). {@code remainders} lines up with {@code inputs} by index (the recipe's
     * getRemainingItems); null means nothing is kept.
     */
    public static ItemStack resolve(List<ItemStack> inputs, @Nullable List<ItemStack> remainders, ItemStack result) {
        if (result.isEmpty()) {
            return result;
        }
        int counted = 0;
        int imprinted = 0;
        int minLevel = Imprint.MAX_LEVEL;
        boolean anyImprint = false;
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack input = inputs.get(i);
            if (input.isEmpty()) {
                continue;
            }
            if (Imprint.has(input)) {
                anyImprint = true;
            }
            if (Imprint.ignored(input) || kept(remainders, i)) {
                continue;
            }
            counted++;
            if (Imprint.carries(input)) {
                imprinted++;
                minLevel = Math.min(minLevel, Imprint.level(input));
            }
        }
        if (!anyImprint) {
            // No imprint anywhere in the recipe: the result is left exactly as the recipe made it.
            return result;
        }
        if (imprinted == 0 || counted == 0 || result.getCount() > imprinted) {
            return plain(result);
        }
        Enchantment magnetism = magnetism();
        if (magnetism != null && magnetism.canEnchant(result)) {
            int level = imprinted == counted ? 3 : imprinted * 2 >= counted ? 2 : 1;
            return withMagnetism(result, magnetism, level);
        }
        if (Imprint.imprintable(result) && imprinted == counted) {
            return Imprint.withLevel(result, minLevel);
        }
        return plain(result);
    }

    /**
     * Nothing is carried, but when any input has an imprint, an imprint already on the result (copied by the recipe)
     * is removed. Used when carry-through is turned off and for stations that never carry (trims, the Frostery).
     */
    public static ItemStack stripCopied(List<ItemStack> inputs, ItemStack result) {
        if (result.isEmpty() || !Imprint.has(result)) {
            return result;
        }
        for (ItemStack input : inputs) {
            if (Imprint.has(input)) {
                return plain(result);
            }
        }
        return result;
    }

    /** The result without the imprint key: the same instance when it has none, else a stripped copy. */
    public static ItemStack plain(ItemStack result) {
        if (!Imprint.has(result)) {
            return result;
        }
        ItemStack copy = result.copy();
        Imprint.strip(copy);
        return copy;
    }

    /**
     * A copy of the equipment {@code result} with Magnetism at least {@code level} (and no imprint key). An existing
     * higher level is kept. When another enchantment on the result is incompatible with Magnetism, nothing is added.
     */
    static ItemStack withMagnetism(ItemStack result, Enchantment magnetism, int level) {
        ItemStack out = result.copy();
        Imprint.strip(out);
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(out);
        int existing = enchantments.getOrDefault(magnetism, 0);
        int wanted = Math.min(level, magnetism.getMaxLevel());
        if (existing >= wanted) {
            return out;
        }
        if (existing == 0 && !EnchantmentHelper.isEnchantmentCompatible(enchantments.keySet(), magnetism)) {
            return out;
        }
        enchantments.put(magnetism, wanted);
        EnchantmentHelper.setEnchantments(enchantments, out);
        return out;
    }

    /** Magnetism level on a stack (enchanted books read their stored enchantments). 0 when absent. */
    public static int magnetismLevel(ItemStack stack) {
        Enchantment magnetism = magnetism();
        if (magnetism == null || stack.isEmpty()) {
            return 0;
        }
        return EnchantmentHelper.getEnchantments(stack).getOrDefault(magnetism, 0);
    }

    /**
     * A copy of {@code stack} with Magnetism set to exactly {@code level} (0 removes it); other enchantments are
     * kept in order. Enchanted books are rewritten from scratch, because EnchantedBookItem#addEnchantment (used by
     * EnchantmentHelper#setEnchantments for books) can only raise a stored level, never lower it.
     */
    public static ItemStack withMagnetismLevel(ItemStack stack, int level) {
        Enchantment magnetism = magnetism();
        if (magnetism == null || stack.isEmpty()) {
            return stack;
        }
        ItemStack out = stack.copy();
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(out);
        if (level <= 0) {
            enchantments.remove(magnetism);
        } else {
            enchantments.put(magnetism, Math.min(level, magnetism.getMaxLevel()));
        }
        if (out.is(Items.ENCHANTED_BOOK)) {
            out.removeTagKey("StoredEnchantments");
        }
        EnchantmentHelper.setEnchantments(enchantments, out);
        return out;
    }

    @Nullable
    public static Enchantment magnetism() {
        return ModEnchantments.MAGNETISM.isPresent() ? ModEnchantments.MAGNETISM.get() : null;
    }

    private static boolean kept(@Nullable List<ItemStack> remainders, int index) {
        return remainders != null && index < remainders.size() && !remainders.get(index).isEmpty();
    }

    private static boolean carryEnabled(Source source) {
        if (!read(Config.IMPRINT_ENABLED, true)) {
            return false;
        }
        return switch (source) {
            case CRAFTING -> read(Config.IMPRINT_CARRY_CRAFTING, true);
            case FURNACE -> read(Config.IMPRINT_CARRY_FURNACE, true);
            case SMITHING -> read(Config.IMPRINT_CARRY_SMITHING, true);
        };
    }

    /** A config value, or {@code fallback} when the config is not loaded yet (early client menus, tests). */
    public static boolean read(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return fallback;
        }
    }
}
