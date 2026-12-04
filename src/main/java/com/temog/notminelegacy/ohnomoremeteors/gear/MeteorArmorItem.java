package com.temog.notminelegacy.ohnomoremeteors.gear;

import com.temog.notminelegacy.ohnomoremeteors.registry.ModArmorMaterials;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** Armour piece of a meteor metal; worn with the material's shaped model (client/MeteorArmorModels). */
public class MeteorArmorItem extends ArmorItem {

    private final ModArmorMaterials meteorMaterial;

    public MeteorArmorItem(ModArmorMaterials material, Type type, Properties properties) {
        super(material, type, properties);
        this.meteorMaterial = material;
    }

    /**
     * Forge's Item constructor calls this before {@link #meteorMaterial} is assigned, so the material must be read
     * when the model is requested, not here (it is still null now; capturing it crashed every worn render).
     */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                                                          HumanoidModel<?> original) {
                return com.temog.notminelegacy.ohnomoremeteors.client.MeteorArmorModels.armorModel(meteorMaterial, slot);
            }
        });
    }
}
