package com.temog.notminelegacy.ohnomoremeteors.block;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Optional link to Mixed Blessing's Freezing effect: when that mod is present, Rimerite's cold
 * (contact and meteor blast) also puts the Freezing status effect on the victim, so the chill gets
 * the effect icon, the 1.5x freeze damage and the local-temperature scaling. Looked up by registry
 * id, so there is no compile or load dependency; without Mixed Blessing nothing happens.
 */
public final class FreezingLink {

    private static final ResourceLocation FREEZING = new ResourceLocation("mixedblessings", "freezing");

    private FreezingLink() {}

    /** Gives {@code living} Freezing for at least {@code ticks}; a longer existing effect is left alone. */
    public static void apply(LivingEntity living, int ticks) {
        MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(FREEZING);
        if (effect == null || ticks <= 0) {
            return;
        }
        MobEffectInstance current = living.getEffect(effect);
        if (current == null || current.getDuration() < ticks) {
            living.addEffect(new MobEffectInstance(effect, ticks, 0, false, true, true));
        }
    }
}
