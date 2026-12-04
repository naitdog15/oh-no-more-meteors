package com.temog.notminelegacy.ohnomoremeteors.imprint;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;

/**
 * The meteoric imprint on a plain material: a byte 1-3 under the item tag key {@value #KEY}.
 *
 * Only materials carry it (item tag ohnomoremeteors:imprintable, never gear: equipment gets the real Magnetism
 * enchantment instead). An imprinted stack shows the enchantment glint and never stacks with plain items of the same
 * kind, because item stacking compares the whole tag. Stripping removes the key, and the whole tag when nothing else
 * is left in it, so a stripped item stacks with plain ones again.
 *
 * Level values outside 1-3 (hand-edited NBT) are clamped to 3; 0 or below counts as no imprint. Any numeric tag type
 * is read, so {@code /give @s iron_ingot{"ohnomoremeteors:imprint":2}} (an int) works like {@code 2b}.
 */
public final class Imprint {

    /** Item tag key of the imprint level. */
    public static final String KEY = OhNoMoreMeteors.MODID + ":imprint";
    public static final int MAX_LEVEL = 3;

    /** Materials that can be imprinted (and carry an imprint through a recipe). */
    public static final TagKey<Item> IMPRINTABLE = ItemTags.create(OhNoMoreMeteors.id("imprintable"));
    /** Recipe filler (templates, string, leather...) that neither counts for nor dilutes the imprint share. */
    public static final TagKey<Item> IGNORED = ItemTags.create(OhNoMoreMeteors.id("imprint_ignored"));

    private Imprint() {
    }

    /** The imprint level 1-3, or 0 when the stack has none. Allocation-free (hot: called from ItemStack#hasFoil). */
    public static int level(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(KEY, Tag.TAG_ANY_NUMERIC)) {
            return 0;
        }
        int level = tag.getInt(KEY);
        return level <= 0 ? 0 : Math.min(level, MAX_LEVEL);
    }

    /** True when the stack carries an imprint. */
    public static boolean has(ItemStack stack) {
        return level(stack) > 0;
    }

    /**
     * A copy of {@code stack} with the imprint set to {@code level} (clamped to 1-3). The stack passed in is not
     * changed. Level 0 or below returns a stripped copy. An empty stack returns {@link ItemStack#EMPTY} untouched
     * (copy() hands back the shared EMPTY singleton, which must never get a tag).
     */
    public static ItemStack withLevel(ItemStack stack, int level) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        if (level <= 0) {
            strip(copy);
            return copy;
        }
        copy.getOrCreateTag().putByte(KEY, (byte) Math.min(level, MAX_LEVEL));
        return copy;
    }

    /** Removes the imprint in place; drops the item tag entirely when nothing else is left in it. */
    public static void strip(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(KEY)) {
            return;
        }
        tag.remove(KEY);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
    }

    /**
     * True when the stack may be imprinted: in ohnomoremeteors:imprintable, not in ohnomoremeteors:imprint_ignored,
     * and not equipment or anything with durability (gear takes the Magnetism enchantment instead).
     */
    public static boolean imprintable(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(IMPRINTABLE) || stack.is(IGNORED)) {
            return false;
        }
        Item item = stack.getItem();
        return !(item instanceof TieredItem) && !(item instanceof ArmorItem) && !stack.isDamageableItem();
    }

    /**
     * True when the stack carries an imprint that counts in a recipe: imprinted AND imprintable. An imprint key put
     * on gear or any other item by hand (/give, NBT editors) shows its glint but never counts.
     */
    public static boolean carries(ItemStack stack) {
        return has(stack) && imprintable(stack);
    }

    /** True for recipe filler that is left out of the imprint share. */
    public static boolean ignored(ItemStack stack) {
        return !stack.isEmpty() && stack.is(IGNORED);
    }
}
