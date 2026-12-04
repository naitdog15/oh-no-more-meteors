package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.MeleeHits;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Magnet weapons: a melee hit with a sword, axe or other tiered weapon in Pull or Push moves a metal-clad target.
 *
 * The change is made to the hit's own knockback, not as extra motion in the hurt event: LivingEntity#hurt fires
 * LivingHurtEvent (inside actuallyHurt) BEFORE it applies the 0.4 knockback, and that knockback halves the motion and
 * pushes away, so motion set in the hurt event would be lost. Instead the hurt event records the hit, and the
 * LivingKnockBackEvent of the same target in the same tick rewrites it:
 * <ul>
 *   <li>Push: the first knockback of the hit gets {@code +0.6 x weight x strength}.</li>
 *   <li>Pull: every knockback of the hit (the hurt knockback and Player#attack's sprint / Knockback-enchantment one)
 *   is blended toward the attacker: {@code toward = (k + 0.4) x w x s - k}. A fully metal target (w x s = 1) is pulled
 *   0.4 toward the attacker, a half-metal one gets no knockback, a lightly armoured one only less. A pull never brings
 *   the target closer than 1.5 blocks (one budget for the whole hit, not per knockback call).</li>
 * </ul>
 * Only vanilla melee damage counts ({@code player_attack}, {@code mob_attack}, {@code mob_attack_no_aggro}); thorns
 * names the wearer as both cause and direct entity, so a direct-entity check alone would let a Thorns wearer's magnet
 * weapon knock back everything that hits them.
 * Knockback resistance still applies (vanilla multiplies it in after the event), so iron golems (resistance 1.0) are
 * not moved by weapon hits; the armour field moves them. Players need an attack strength of 0.9 or more (Forge resets
 * the attack ticker at the end of Player#attack, so the value is accurate here). Hits that did no damage (a shield
 * block) do nothing.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MagnetWeapons {

    private static final double PUSH_BONUS = 0.6D;
    private static final double PULL_STRENGTH = 0.4D;
    /** The closest a pull brings a target (blocks, horizontal). */
    private static final double PULL_MIN_DISTANCE = 1.5D;
    /** Rough blocks travelled per unit of knockback on the ground (friction 0.546 per tick). */
    private static final double KNOCKBACK_TRAVEL = 2.2D;

    /** Hits of the current server tick, by target. Server thread only; cleared every tick. */
    private static final Map<LivingEntity, Hit> PENDING = new IdentityHashMap<>();

    private MagnetWeapons() {
    }

    private static final class Hit {
        final LivingEntity attacker;
        final MagnetMode mode;
        final double power; // weight x strength, 0..1
        boolean pushed;
        /** Pull strength already given by earlier knockbacks of this hit (the 1.5-block floor is per hit). */
        double pulled;

        Hit(LivingEntity attacker, MagnetMode mode, double power) {
            this.attacker = attacker;
            this.mode = mode;
            this.power = power;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) {
            return;
        }
        // A new hit on this target replaces any earlier record of the tick, so a stale Pull never bends the
        // knockback of an unrelated later hit (another attacker, another mod) in the same tick.
        if (!PENDING.isEmpty()) {
            PENDING.remove(target);
        }
        DamageSource source = event.getSource();
        if (event.getAmount() <= 0.0F
                || !(source.getEntity() instanceof LivingEntity attacker)
                || source.getDirectEntity() != attacker
                || !MeleeHits.isMelee(source)) {
            return; // melee hits only (not thorns, which also names the wearer as both cause and direct entity)
        }
        if (!Config.MAGNETISM_ENABLED.get()) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (!MagnetSource.isWeapon(weapon)) {
            return;
        }
        MagnetMode mode = MagnetMode.of(weapon);
        if (mode == MagnetMode.OFF || !MagnetSource.capable(weapon)) {
            return;
        }
        if (attacker instanceof Player player && player.getAttackStrengthScale(0.5F) < 0.9F) {
            return;
        }
        if (!MagnetTargets.canMove(target, attacker)) {
            return;
        }
        double power = Math.min(1.0D, MagnetTargets.weight(target) * MagnetSource.strength(weapon));
        if (power <= 0.0D) {
            return;
        }
        PENDING.put(target, new Hit(attacker, mode, power));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onKnockback(LivingKnockBackEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || PENDING.isEmpty()) {
            return; // the map is only touched on the server thread
        }
        Hit hit = PENDING.get(target);
        if (hit == null) {
            return;
        }
        double base = Math.max(0.0D, event.getStrength());
        if (hit.mode == MagnetMode.PUSH) {
            if (!hit.pushed) {
                hit.pushed = true;
                event.setStrength((float) (base + PUSH_BONUS * hit.power));
            }
            return;
        }
        double toward = (base + PULL_STRENGTH) * hit.power - base;
        if (toward <= 0.0D) {
            event.setStrength((float) -toward); // still away from the attacker, only weaker
            return;
        }
        double dx = hit.attacker.getX() - target.getX();
        double dz = hit.attacker.getZ() - target.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        // The target has not moved yet within the tick, so every knockback of the hit sees the same distance: the
        // floor is a budget for the whole hit (the hurt knockback plus Player#attack's sprint / Knockback one).
        double limit = Math.max(0.0D, (distance - PULL_MIN_DISTANCE) / KNOCKBACK_TRAVEL - hit.pulled);
        double strength = Math.min(toward, limit);
        hit.pulled += strength;
        // knockback(s, x, z) subtracts (x, z) * s from the motion: reversing the ratio pulls toward the attacker.
        event.setRatioX(-event.getRatioX());
        event.setRatioZ(-event.getRatioZ());
        event.setStrength((float) strength);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !PENDING.isEmpty()) {
            PENDING.clear();
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }
}
