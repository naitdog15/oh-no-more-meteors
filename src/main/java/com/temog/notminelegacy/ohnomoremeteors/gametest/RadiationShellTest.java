package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModItems;
import com.temog.notminelegacy.ohnomoremeteors.veyrite.RadiantWound;
import com.temog.notminelegacy.ohnomoremeteors.veyrite.RadiationShell;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Veyrite armour (Radiation Shell, full-set Poison immunity) and weapons (Radiant Wound) from S6, with the default
 * config. Hits are dealt directly as mob melee damage ({@code damageSources().mobAttack}), with the hurt cooldown reset
 * between hits so every hit really lands. Mobs are spawned without AI. Written in S7; run only when the owner asks.
 *
 * Default numbers: the full set has strength 6.525, so after radiationShellThresholdMany (2) charging hits every hit
 * poisons (chance capped at 1) with Poison II.
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class RadiationShellTest {

    private RadiationShellTest() {
    }

    /** Full set worn by a vindicator, hit by a pig: hits 1 and 2 only charge, hit 3 poisons the pig. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void radiationShellPoisonsAfterTheThreshold(GameTestHelper h) {
        Vindicator wearer = h.spawnWithNoFreeWill(EntityType.VINDICATOR, new BlockPos(2, 2, 2));
        GameTestSupport.wear(wearer, ModItems.VEYRITE_ARMOR, 4);
        Pig attacker = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 2));
        hit(h, wearer, attacker);
        hit(h, wearer, attacker);
        h.assertFalse(attacker.hasEffect(MobEffects.POISON), "the shell poisoned before its charge was full");
        hit(h, wearer, attacker);
        MobEffectInstance poison = attacker.getEffect(MobEffects.POISON);
        h.assertTrue(poison != null, "the full shell did not poison the attacker on the 3rd hit");
        h.assertTrue(poison.getAmplifier() == 1, "the full shell should give Poison II, got amplifier " + poison.getAmplifier());
        h.succeed();
    }

    /** An undead attacker (zombie) is never poisoned by the shell. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void radiationShellSparesUndead(GameTestHelper h) {
        Vindicator wearer = h.spawnWithNoFreeWill(EntityType.VINDICATOR, new BlockPos(2, 2, 2));
        GameTestSupport.wear(wearer, ModItems.VEYRITE_ARMOR, 4);
        Zombie attacker = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 2));
        for (int i = 0; i < 5; i++) {
            hit(h, wearer, attacker);
        }
        h.assertFalse(attacker.hasEffect(MobEffects.POISON), "a zombie was poisoned by the shell");
        h.succeed();
    }

    /** Full set: Poison is refused; with three pieces it is not. */
    @GameTest(template = GameTestSupport.TEMPLATE)
    public static void radiationShellFullSetIsPoisonImmune(GameTestHelper h) {
        Vindicator full = h.spawnWithNoFreeWill(EntityType.VINDICATOR, new BlockPos(2, 2, 2));
        GameTestSupport.wear(full, ModItems.VEYRITE_ARMOR, 4);
        Vindicator three = h.spawnWithNoFreeWill(EntityType.VINDICATOR, new BlockPos(4, 2, 4));
        GameTestSupport.wear(three, ModItems.VEYRITE_ARMOR, 3);
        h.assertTrue(RadiationShell.poisonImmune(full), "the full set is not poison immune");
        h.assertFalse(full.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "the full set accepted Poison");
        h.assertFalse(full.hasEffect(MobEffects.POISON), "the full set has Poison");
        h.assertTrue(full.addEffect(new MobEffectInstance(MobEffects.WITHER, 100)), "Wither must still work on the full set");
        h.assertTrue(three.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "three pieces must not be poison immune");
        h.succeed();
    }

    /**
     * A mob holding a Veyrite sword (no attack bar for mobs) stacks radiation on every hit, and the kill leaves the
     * irradiated-death poison cloud.
     */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 60)
    public static void radiantWoundStacksAndBursts(GameTestHelper h) {
        Zombie attacker = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.VEYRITE_SWORD.get()));
        Pig target = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 2));
        hit(h, target, attacker);
        h.assertTrue(RadiantWound.stacks(target) == 1, "expected 1 radiation stack, got " + RadiantWound.stacks(target));
        hit(h, target, attacker);
        hit(h, target, attacker);
        h.assertTrue(RadiantWound.stacks(target) == 3, "expected 3 radiation stacks, got " + RadiantWound.stacks(target));
        target.invulnerableTime = 0;
        target.hurt(h.getLevel().damageSources().mobAttack(attacker), 1000.0F);
        h.assertTrue(target.isDeadOrDying(), "the pig survived the killing hit");
        // only a fresh cloud owned by the killer counts (not a leftover or someone else's cloud in the box)
        h.succeedWhen(() -> h.assertTrue(h.getEntities(EntityType.AREA_EFFECT_CLOUD, new BlockPos(4, 2, 2), 3.0D).stream()
                        .anyMatch(c -> c.getOwner() == attacker && c.tickCount < 40),
                "no irradiated-death cloud after the kill"));
    }

    /** One melee hit of 1 damage that really lands (the hurt cooldown is reset first). */
    private static void hit(GameTestHelper h, LivingEntity target, LivingEntity attacker) {
        target.invulnerableTime = 0;
        target.hurt(h.getLevel().damageSources().mobAttack(attacker), 1.0F);
    }
}
