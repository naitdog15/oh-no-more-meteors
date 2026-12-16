package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Event;

/**
 * Posted on the Forge bus (server side, not cancellable) right after a Veyrite weapon hit has added its Radiant Wound
 * stack, so listeners read the stack count after the increment ({@code stacks}, 1 up to radiationMaxStacks).
 */
public final class RadiantWoundStackEvent extends Event {

    private final LivingEntity attacker;
    private final LivingEntity target;
    private final int stacks;

    public RadiantWoundStackEvent(LivingEntity attacker, LivingEntity target, int stacks) {
        this.attacker = attacker;
        this.target = target;
        this.stacks = stacks;
    }

    public LivingEntity getAttacker() {
        return attacker;
    }

    public LivingEntity getTarget() {
        return target;
    }

    public int getStacks() {
        return stacks;
    }
}
