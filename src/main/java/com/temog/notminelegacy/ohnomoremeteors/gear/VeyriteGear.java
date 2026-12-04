package com.temog.notminelegacy.ohnomoremeteors.gear;

import com.temog.notminelegacy.ohnomoremeteors.registry.ModArmorMaterials;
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
 * Shared checks for the Veyrite gear (green and purple, alien and radiation). The abilities live in the veyrite
 * package: Decay Resonance for the tools (DecayZones / Resonance, config veyriteGear.tools), Radiant Wound and
 * Mutagen for the weapons (RadiantWound, veyriteGear.weapons) and the Radiation Shell for the armour
 * (RadiationShell, veyriteGear.armour).
 */
public final class VeyriteGear {

    private VeyriteGear() {
    }

    /** True for any item of the Veyrite tool tier (sword, pickaxe, axe, shovel, hoe). */
    public static boolean isVeyriteTiered(ItemStack stack) {
        return stack.getItem() instanceof TieredItem tiered && tiered.getTier() == ModTiers.VEYRITE;
    }

    /** Veyrite pickaxe, axe, shovel or hoe (the Decay Resonance tools; the sword is not a tool here). */
    public static boolean isVeyriteTool(ItemStack stack) {
        return stack.getItem() instanceof DiggerItem && isVeyriteTiered(stack);
    }

    /** Veyrite sword or axe (the Radiant Wound weapons). */
    public static boolean isVeyriteWeapon(ItemStack stack) {
        return (stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem) && isVeyriteTiered(stack);
    }

    /** True for a Veyrite armour piece. */
    public static boolean isVeyriteArmor(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor && armor.getMaterial() == ModArmorMaterials.VEYRITE;
    }

    /** Number of Veyrite armour pieces the entity wears (0-4). */
    public static int wornPieces(LivingEntity entity) {
        int count = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ARMOR && isVeyriteArmor(entity.getItemBySlot(slot))) {
                count++;
            }
        }
        return count;
    }
}
