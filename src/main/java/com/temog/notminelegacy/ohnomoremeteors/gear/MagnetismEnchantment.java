package com.temog.notminelegacy.ohnomoremeteors.gear;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Magnetism I-III: a lighter Pull/Push than Meteoric gear's built-in magnetism, on any tool, weapon or armour piece.
 *
 * Only obtained from a meteoric imprint (imprinted materials crafted into equipment, or a book imprinted on HOT
 * meteoric rock), so it is treasure-only and never offered by the enchanting table, random loot or villager trades.
 * Applies to tiered tools/weapons and armour only: no bows, crossbows, shields or tridents, whose sneak-use would
 * clash with the sneak + right-click mode switch. The behaviour itself lives in the magnet package and is gated by
 * the magnetism config; this class only defines where the enchantment may go.
 */
public class MagnetismEnchantment extends Enchantment {

    /** Tiered items (swords, axes, pickaxes, shovels, hoes, modded tiered tools), armour and Tinkers tools (by item tag). */
    public static final EnchantmentCategory MAGNETISM_CATEGORY = EnchantmentCategory.create("OHNOMOREMETEORS_MAGNETISM",
            item -> item instanceof TieredItem || item instanceof ArmorItem || TinkersGear.isGear(item));

    public MagnetismEnchantment() {
        super(Rarity.VERY_RARE, MAGNETISM_CATEGORY, EquipmentSlot.values());
    }

    @Override
    public int getMaxLevel() {
        return 3;
    }

    @Override
    public int getMinCost(int level) {
        return level * 25;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 50;
    }

    @Override
    public boolean isTreasureOnly() {
        return true;
    }

    @Override
    public boolean isDiscoverable() {
        return false;
    }

    @Override
    public boolean isTradeable() {
        return false;
    }

    /**
     * Where Magnetism may go at all (anvil books, /enchant, imprint crafting). Overridden on purpose: Forge's default
     * canEnchant delegates to canApplyAtEnchantingTable, which is false here, so without this override nothing
     * could ever receive the enchantment.
     */
    @Override
    public boolean canEnchant(ItemStack stack) {
        return MAGNETISM_CATEGORY.canEnchant(stack.getItem());
    }

    /** Never from the enchanting table (also excluded by isDiscoverable / isTreasureOnly). */
    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isAllowedOnBooks() {
        return true;
    }
}
