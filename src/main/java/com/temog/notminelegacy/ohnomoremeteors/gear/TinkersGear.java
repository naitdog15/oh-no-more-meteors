package com.temog.notminelegacy.ohnomoremeteors.gear;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Soft support for Tinkers' Construct tools. There is no Tinkers dependency: the tools are recognised through Tinkers'
 * own item tags (plain tag keys, which are empty when Tinkers is not installed), so no Tinkers class is ever loaded.
 * Tinkers tools are not DiggerItem or TieredItem, which is why magnetism ignored them before.
 */
public final class TinkersGear {
    /** Pickaxes, hammers, mattocks, axes, kamas, scythes (Tinkers' primary harvest tools). */
    public static final TagKey<Item> TOOLS = ItemTags.create(new ResourceLocation("tconstruct", "modifiable/harvest/primary"));
    /** Swords and cleavers. */
    public static final TagKey<Item> WEAPONS = ItemTags.create(new ResourceLocation("tconstruct", "modifiable/melee/sword"));

    private TinkersGear() {
    }

    public static boolean isTool(ItemStack stack) {
        return stack.is(TOOLS);
    }

    public static boolean isWeapon(ItemStack stack) {
        return stack.is(WEAPONS);
    }

    /** A Tinkers tool or weapon that may carry Magnetism. */
    public static boolean isGear(ItemStack stack) {
        return stack.is(TOOLS) || stack.is(WEAPONS);
    }

    /** The same test for an Item (enchantment categories only see the item). */
    @SuppressWarnings("deprecation")
    public static boolean isGear(Item item) {
        return item.builtInRegistryHolder().is(TOOLS) || item.builtInRegistryHolder().is(WEAPONS);
    }
}
