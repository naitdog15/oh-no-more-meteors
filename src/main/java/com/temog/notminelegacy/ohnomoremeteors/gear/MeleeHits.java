package com.temog.notminelegacy.ohnomoremeteors.gear;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * The one rule for "a melee hit" used by every on-hit gear ability (meteor blades, magnet weapons, Veyrite weapons and
 * the Radiation Shell).
 *
 * Only vanilla melee damage types count: {@code player_attack} (sweep hits included), {@code mob_attack} and
 * {@code mob_attack_no_aggro}. A plain "the direct entity is the attacker" check is not enough: Thorns
 * ({@code DamageSources#thorns}) names the armour's wearer as both cause and direct entity, and so do stings, sonic
 * booms and many modded abilities.
 */
public final class MeleeHits {

    private MeleeHits() {
    }

    /** True for a vanilla melee damage type (player or mob attack). */
    public static boolean isMelee(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
    }

    /**
     * The living attacker of a melee hit: a melee damage type whose cause and direct entity are the same living
     * entity. Null for anything else (projectiles, thorns, magic, explosions, environment).
     */
    @Nullable
    public static LivingEntity meleeAttacker(DamageSource source) {
        if (isMelee(source) && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
            return attacker;
        }
        return null;
    }
}
