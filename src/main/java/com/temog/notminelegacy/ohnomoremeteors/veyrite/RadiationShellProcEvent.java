package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;

/**
 * Posted on the Forge bus (server side) when Veyrite armour's Radiation Shell has charged, rolled its chance and is
 * about to poison {@code attacker}. Cancel it to take over: the native Poison is then not applied. If nobody cancels,
 * the native Poison path runs unchanged.
 *
 * <p>{@code strength} is the shell strength of the wearer's pieces (about 6.5 for the full set), before the full-set
 * multiplier. Meant for add-ons (Building Bridges' radiation weave replaces the Poison with contagion).
 */
@Cancelable
public final class RadiationShellProcEvent extends Event {

    private final LivingEntity attacker;
    private final LivingEntity wearer;
    private final double strength;

    public RadiationShellProcEvent(LivingEntity attacker, LivingEntity wearer, double strength) {
        this.attacker = attacker;
        this.wearer = wearer;
        this.strength = strength;
    }

    public LivingEntity getAttacker() {
        return attacker;
    }

    public LivingEntity getWearer() {
        return wearer;
    }

    public double getStrength() {
        return strength;
    }
}
