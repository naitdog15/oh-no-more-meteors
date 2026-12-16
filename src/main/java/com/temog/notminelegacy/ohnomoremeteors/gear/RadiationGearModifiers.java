package com.temog.notminelegacy.ohnomoremeteors.gear;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModArmorMaterials;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Radiation resistance of the meteor armour: ADDITION modifiers on Create Nuclear's
 * {@code createnuclear:generic.irradiated_resistance} (sum clamped 0..1 by Create Nuclear). The attribute is looked up
 * by registry id when an item's modifiers are read, so there is no dependency on Create Nuclear: without it the lookup
 * is null and nothing is added.
 *
 * <pre>
 *            helmet chest leggings boots  full
 * Rimerite    .02    .05    .04    .01   +0.12
 * Meteoric    .04    .07    .06    .03   +0.20
 * Cindrite   -.04   -.04   -.04   -.04   -0.16  (a real cost next to suit pieces, nothing on a bare wearer)
 * </pre>
 * Veyrite has no modifier.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RadiationGearModifiers {

    public static final ResourceLocation RESISTANCE_ID = new ResourceLocation("createnuclear", "generic.irradiated_resistance");

    private static final Map<ModArmorMaterials, Map<EquipmentSlot, UUID>> UUIDS = new EnumMap<>(ModArmorMaterials.class);
    private static final Map<ModArmorMaterials, Map<EquipmentSlot, Double>> AMOUNTS = new EnumMap<>(ModArmorMaterials.class);

    static {
        register(ModArmorMaterials.RIMERITE, "7d1e5a10-6b2c-4e8f-a3d4-0b1f2c3d4e01", 0.02D, 0.05D, 0.04D, 0.01D);
        register(ModArmorMaterials.METEORIC, "7d1e5a10-6b2c-4e8f-a3d4-0b1f2c3d4e11", 0.04D, 0.07D, 0.06D, 0.03D);
        register(ModArmorMaterials.CINDRITE, "7d1e5a10-6b2c-4e8f-a3d4-0b1f2c3d4e21", -0.04D, -0.04D, -0.04D, -0.04D);
    }

    private RadiationGearModifiers() {
    }

    /** Four UUIDs per set: the given one with the last hex digit 0..3 (head, chest, legs, feet). */
    private static void register(ModArmorMaterials material, String headUuid, double head, double chest, double legs, double feet) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        double[] amounts = {head, chest, legs, feet};
        Map<EquipmentSlot, UUID> uuids = new EnumMap<>(EquipmentSlot.class);
        Map<EquipmentSlot, Double> values = new EnumMap<>(EquipmentSlot.class);
        UUID base = UUID.fromString(headUuid);
        for (int i = 0; i < slots.length; i++) {
            uuids.put(slots[i], new UUID(base.getMostSignificantBits(), base.getLeastSignificantBits() + i));
            values.put(slots[i], amounts[i]);
        }
        UUIDS.put(material, uuids);
        AMOUNTS.put(material, values);
    }

    /** The modifier amount of this armour material in this slot (0 when the material has none). */
    public static double amount(ModArmorMaterials material, EquipmentSlot slot) {
        Map<EquipmentSlot, Double> values = AMOUNTS.get(material);
        Double v = values == null ? null : values.get(slot);
        return v == null ? 0.0D : v;
    }

    @SubscribeEvent
    public static void onItemAttributes(ItemAttributeModifierEvent event) {
        EquipmentSlot slot = event.getSlotType();
        if (slot.getType() != EquipmentSlot.Type.ARMOR || !(event.getItemStack().getItem() instanceof ArmorItem armor)
                || armor.getEquipmentSlot() != slot || !(armor.getMaterial() instanceof ModArmorMaterials material)) {
            return;
        }
        Map<EquipmentSlot, UUID> uuids = UUIDS.get(material);
        if (uuids == null || !Config.SPEC.isLoaded() || !Config.RADIATION_GEAR_RESISTANCE.get()) {
            return;
        }
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(RESISTANCE_ID);
        if (attribute == null) {
            return; // Create Nuclear is not loaded
        }
        event.addModifier(attribute, new AttributeModifier(uuids.get(slot), "Meteor armour radiation resistance",
                amount(material, slot), AttributeModifier.Operation.ADDITION));
    }
}
