package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.gear.TinkersGear;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModArmorMaterials;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModEnchantments;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModTiers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;

/**
 * Which gear is a magnet, and how strong and far it reaches.
 *
 * <ul>
 *   <li>Magnet-capable: any Meteoric tool, weapon or armour piece, and any tiered item or armour piece that carries
 *   the Magnetism enchantment (never books, bows, shields or tridents).</li>
 *   <li>Strength: a Meteoric piece is 1.0; otherwise Magnetism level x {@code magnetismEnchantStrength} (0.25, so
 *   III = 0.75, "lighter"). A Meteoric piece that also has Magnetism takes the higher of the two (they do not add).</li>
 *   <li>Held tool range: Meteoric = {@code magnetToolRange} (4) + {@code magnetArmourRangePerPiece} (2) per worn
 *   Meteoric armour piece in any mode, capped at {@code magnetMaxRange} (12). Magnetism-only = {@code
 *   magnetEnchantBaseRange} (1) + level, no armour bonus, never more than {@code magnetToolRange}.</li>
 *   <li>Roles: a digger (pickaxe, axe, shovel, hoe) is a tool and moves metal items; a sword, an axe or any other
 *   tiered item is a weapon and moves metal-clad targets on a hit. The axe is both.</li>
 * </ul>
 */
public final class MagnetSource {

    public static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private MagnetSource() {
    }

    /** Tiered items, armour and Tinkers tools: the gear Magnetism can sit on. */
    private static boolean isGearItem(ItemStack stack) {
        return stack.getItem() instanceof TieredItem || stack.getItem() instanceof ArmorItem || TinkersGear.isGear(stack);
    }

    /** A Meteoric tool, weapon or armour piece (built-in magnetism). */
    public static boolean isMeteoric(ItemStack stack) {
        if (stack.getItem() instanceof TieredItem tiered) {
            return tiered.getTier() == ModTiers.METEORIC;
        }
        return stack.getItem() instanceof ArmorItem armor && armor.getMaterial() == ModArmorMaterials.METEORIC;
    }

    /** Magnetism level on a tiered item or armour piece (0 for anything else, books included). */
    public static int enchantLevel(ItemStack stack) {
        if (stack.isEmpty() || !isGearItem(stack)) {
            return 0;
        }
        if (!stack.isEnchanted()) {
            return 0;
        }
        return Math.min(3, stack.getEnchantmentLevel(ModEnchantments.MAGNETISM.get()));
    }

    /** True when the stack can be switched and has a magnet effect. */
    public static boolean capable(ItemStack stack) {
        if (stack.isEmpty() || !isGearItem(stack)) {
            return false;
        }
        return isMeteoric(stack) || enchantLevel(stack) > 0;
    }

    /**
     * A magnet that is switched by sneak + right-click in the air: tiered items only. Armour is left out on purpose,
     * because right-clicking a held armour piece equips it (ArmorItem#use); armour modes are set in the picker.
     * Items with a use action (getUseDuration > 0) are left alone too.
     */
    public static boolean switchableInHand(ItemStack stack) {
        // Tinkers tools always have a use duration (blocking, charging), so for them sneak + right-click is the only gate.
        boolean tool = stack.getItem() instanceof TieredItem && stack.getUseDuration() == 0 || TinkersGear.isGear(stack);
        return tool && capable(stack);
    }

    /** Pickaxe, axe, shovel, hoe (and modded diggers): moves metal item entities while held. */
    public static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof DiggerItem || TinkersGear.isTool(stack);
    }

    /** Sword, axe or any other tiered item that is not a digger: moves metal-clad targets on a melee hit. */
    public static boolean isWeapon(ItemStack stack) {
        return stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem
                || (stack.getItem() instanceof TieredItem && !(stack.getItem() instanceof DiggerItem))
                || TinkersGear.isWeapon(stack);
    }

    /** Magnet strength of one capable stack (see the class comment). */
    public static double strength(ItemStack stack) {
        double enchant = enchantLevel(stack) * enchantStrength();
        return isMeteoric(stack) ? Math.max(1.0D, enchant) : enchant;
    }

    /** Worn Meteoric armour pieces, whatever their mode (the tool range bonus). */
    public static int wornMeteoricPieces(LivingEntity entity) {
        int count = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof ArmorItem armor && armor.getMaterial() == ModArmorMaterials.METEORIC) {
                count++;
            }
        }
        return count;
    }

    /** Range of a held tool magnet, in blocks. */
    public static double toolRange(ItemStack stack, int wornMeteoric) {
        if (isMeteoric(stack)) {
            double range = Config.MAGNET_TOOL_RANGE.get() + Config.MAGNET_ARMOUR_RANGE_PER_PIECE.get() * wornMeteoric;
            return Math.min(range, Config.MAGNET_MAX_RANGE.get());
        }
        int level = enchantLevel(stack);
        // Magnetism is the lighter magnet (plan v2, D1): it never reaches further than a bare Meteoric tool.
        double cap = Math.min(Config.MAGNET_TOOL_RANGE.get(), Config.MAGNET_MAX_RANGE.get());
        return level <= 0 ? 0.0D : Math.min(Config.MAGNET_ENCHANT_BASE_RANGE.get() + level, cap);
    }

    /** Range one active armour piece adds to the armour field: a full step for Meteoric, half a step for Magnetism only. */
    public static double armourPieceRange(ItemStack stack) {
        double step = Config.MAGNET_ARMOUR_RANGE_PER_PIECE.get();
        return isMeteoric(stack) ? step : step * 0.5D;
    }

    private static double enchantStrength() {
        try {
            return Config.MAGNET_ENCHANT_STRENGTH.get();
        } catch (IllegalStateException e) {
            return 0.25D;
        }
    }

    /**
     * The armour field of an entity: the signed sum of its worn pieces (Pull +, Push -), capped to
     * {@code magnetArmourFieldCap}, with its range and the number of pieces in Pull.
     */
    public static Field armourField(LivingEntity entity) {
        double field = 0.0D;
        double range = 0.0D;
        int pull = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            MagnetMode mode = MagnetMode.of(stack);
            if (mode == MagnetMode.OFF || !(stack.getItem() instanceof ArmorItem) || !capable(stack)) {
                continue;
            }
            field += mode.sign() * strength(stack);
            range += armourPieceRange(stack);
            if (mode == MagnetMode.PULL) {
                pull++;
            }
        }
        double cap = Config.MAGNET_ARMOUR_FIELD_CAP.get();
        field = Math.max(-cap, Math.min(cap, field));
        range = Math.min(range, Config.MAGNET_ARMOUR_MAX_RANGE.get());
        return new Field(field, range, pull);
    }

    /** One armour field: signed size, range in blocks, pieces in Pull. */
    public record Field(double value, double range, int pullPieces) {
        public boolean active() {
            return Math.abs(value) > 1.0E-6D && range > 0.0D;
        }
    }
}
