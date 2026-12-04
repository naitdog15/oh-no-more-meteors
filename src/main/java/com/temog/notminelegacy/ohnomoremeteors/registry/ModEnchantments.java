package com.temog.notminelegacy.ohnomoremeteors.registry;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.MagnetismEnchantment;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Enchantment registry. Magnetism is only obtained by imprinting (meteoric rock) and carrying the imprint into
 * equipment; it never comes from the enchanting table, loot or villagers. It stays registered when the config
 * turns magnetism off, so saved items keep their enchantment (it then does nothing).
 */
public final class ModEnchantments {

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, OhNoMoreMeteors.MODID);

    public static final RegistryObject<Enchantment> MAGNETISM = ENCHANTMENTS.register("magnetism", MagnetismEnchantment::new);

    private ModEnchantments() {
    }
}
