package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.GearAbilities;
import com.temog.notminelegacy.ohnomoremeteors.gear.MeleeHits;
import com.temog.notminelegacy.ohnomoremeteors.gear.VeyriteGear;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModArmorMaterials;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Veyrite armour: Radiation Shell (config veyriteGear.armour).
 *
 * <ul>
 *   <li><b>Charge.</b> A real melee hit on a wearer of Veyrite armour (a vanilla melee damage type that did damage,
 *   see {@link MeleeHits}; projectiles, thorns and magic never count) charges the shell against that attacker. The
 *   first {@code radiationShellThresholdFew} hits (1-2 pieces worn) or {@code radiationShellThresholdMany} hits
 *   (3-4 pieces) only build the charge. From the next hit on, each hit by that attacker may poison it.</li>
 *   <li><b>Strength.</b> {@code e = (sum of piece weights) x (1 + radiationShellExtraPieceBonus x (pieces - 1))}
 *   (helmet, leggings, boots {@code radiationShellPieceWeight} 1.0, chestplate {@code radiationShellChestWeight} 1.5).
 *   Chance {@code min(1, radiationShellChancePerWeight x e)}, Poison II from e >= 4 (else Poison I), duration
 *   {@code 40 + 15 x e} ticks. The full set multiplies the chance and the duration by
 *   {@code radiationShellFullSetMultiplier}. Applied with {@code addEffect(.., wearer)}, so undead, spiders and every
 *   other poison immunity are respected.</li>
 *   <li><b>Memory.</b> Charges live in memory only, per wearer and attacker: an attacker's charge lasts
 *   {@code radiationShellChargeTicks} after its last hit, at most 16 attackers per wearer (the least recent goes),
 *   stale entries are purged every 10 seconds, a wearer's map goes when it dies or logs out, and everything goes when
 *   the server stops.</li>
 *   <li><b>Poison immunity.</b> With the full set (and {@code veyriteFullSetPoisonImmunity}), new Poison is refused
 *   through {@code MobEffectEvent.Applicable} (DENY), which covers charged Veyrite floors ({@code VeyritePoison}),
 *   potions, clouds and other mods' addEffect and forceAddEffect calls (both go through canBeAffected). Poison
 *   already running is removed when the set is completed (equipment change) and by a once-a-second check on players
 *   (Poison that was running when the config was turned on). Only Poison: Wither and Instant Damage still work.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RadiationShell {

    /** Most remembered attackers per wearer (the least recently active one is dropped). */
    private static final int MAX_ATTACKERS_PER_WEARER = 16;
    /** Ticks between the purges of stale charges. */
    private static final int PURGE_INTERVAL = 200;
    /** Strength from which the poison is level II. */
    private static final double STRONG_POISON_STRENGTH = 4.0D;

    /** Charges by wearer, then by attacker. Server thread only. */
    private static final Map<UUID, AttackerCharges> CHARGES = new HashMap<>();

    private static final class Charge {
        int hits;
        long lastTick;
    }

    /** Access-ordered and capped: the least recently active attacker is dropped first. */
    private static final class AttackerCharges extends LinkedHashMap<UUID, Charge> {
        AttackerCharges() {
            super(8, 0.75F, true);
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Charge> eldest) {
            return size() > MAX_ATTACKERS_PER_WEARER;
        }
    }

    private RadiationShell() {
    }

    // ---- the shell ----

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity wearer = event.getEntity();
        if (wearer.level().isClientSide() || event.getAmount() <= 0.0F || !Config.VEYRITE_ARMOUR_ABILITIES.get()) {
            return; // a shield-blocked hit arrives with amount 0
        }
        LivingEntity attacker = MeleeHits.meleeAttacker(event.getSource());
        if (attacker == null || attacker == wearer) {
            return;
        }
        int pieces = 0;
        double weight = 0.0D;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ARMOR && VeyriteGear.isVeyriteArmor(wearer.getItemBySlot(slot))) {
                pieces++;
                weight += slot == EquipmentSlot.CHEST ? Config.RADIATION_SHELL_CHEST_WEIGHT.get() : Config.RADIATION_SHELL_PIECE_WEIGHT.get();
            }
        }
        if (pieces == 0) {
            return;
        }
        long now = wearer.level().getGameTime();
        int hits = charge(wearer.getUUID(), attacker.getUUID(), now);
        int threshold = pieces <= 2 ? Config.RADIATION_SHELL_THRESHOLD_FEW.get() : Config.RADIATION_SHELL_THRESHOLD_MANY.get();
        if (hits <= threshold) {
            return; // still charging against this attacker
        }
        double strength = weight * (1.0D + Config.RADIATION_SHELL_EXTRA_PIECE_BONUS.get() * (pieces - 1));
        if (strength <= 0.0D) {
            return;
        }
        double multiplier = pieces == 4 ? Config.RADIATION_SHELL_FULL_SET_MULTIPLIER.get() : 1.0D;
        double chance = Math.min(1.0D, Config.RADIATION_SHELL_CHANCE_PER_WEIGHT.get() * strength * multiplier);
        if (wearer.getRandom().nextDouble() >= chance) {
            return;
        }
        // Other mods (Building Bridges' Create Nuclear weave) may replace the Poison with their own effect.
        if (MinecraftForge.EVENT_BUS.post(new RadiationShellProcEvent(attacker, wearer, strength))) {
            return;
        }
        int amplifier = strength >= STRONG_POISON_STRENGTH ? 1 : 0;
        int duration = (int) Math.round((40.0D + 15.0D * strength) * multiplier);
        attacker.addEffect(new MobEffectInstance(MobEffects.POISON, duration, amplifier), wearer);
    }

    /** Counts one hit of {@code attacker} on {@code wearer} and returns the hits of its live charge (this one included). */
    private static int charge(UUID wearer, UUID attacker, long now) {
        AttackerCharges charges = CHARGES.computeIfAbsent(wearer, k -> new AttackerCharges());
        Charge charge = charges.get(attacker);
        if (charge == null) {
            charge = new Charge();
            charges.put(attacker, charge);
        } else if (now - charge.lastTick > Config.RADIATION_SHELL_CHARGE_TICKS.get() || now < charge.lastTick) {
            charge.hits = 0; // the old charge ran out (or the clock went back)
        }
        charge.hits = Math.min(charge.hits + 1, 1000);
        charge.lastTick = now;
        return charge.hits;
    }

    // ---- memory upkeep ----

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || CHARGES.isEmpty() || event.getServer().getTickCount() % PURGE_INTERVAL != 0) {
            return;
        }
        long now = event.getServer().overworld().getGameTime();
        long window = Config.RADIATION_SHELL_CHARGE_TICKS.get();
        for (Iterator<AttackerCharges> wearers = CHARGES.values().iterator(); wearers.hasNext(); ) {
            AttackerCharges charges = wearers.next();
            charges.values().removeIf(c -> now - c.lastTick > window || now < c.lastTick);
            if (charges.isEmpty()) {
                wearers.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide() && !CHARGES.isEmpty()) {
            CHARGES.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CHARGES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CHARGES.clear(); // singleplayer keeps statics between worlds, with a different game-time clock
    }

    // ---- full set: poison immunity ----

    /** True when the full-set poison immunity is on and the entity wears all four Veyrite pieces. */
    public static boolean poisonImmune(LivingEntity entity) {
        return Config.VEYRITE_ARMOUR_ABILITIES.get() && Config.VEYRITE_FULL_SET_POISON_IMMUNITY.get()
                && GearAbilities.fullSet(entity, ModArmorMaterials.VEYRITE);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity entity = event.getEntity();
        if (event.getEffectInstance().getEffect() == MobEffects.POISON && !entity.level().isClientSide() && poisonImmune(entity)) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || event.getSlot().getType() != EquipmentSlot.Type.ARMOR
                || !VeyriteGear.isVeyriteArmor(event.getTo())) {
            return;
        }
        if (entity.hasEffect(MobEffects.POISON) && poisonImmune(entity)) {
            entity.removeEffect(MobEffects.POISON);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        // Catches Poison that was already running when the config was turned on, or that a mod put straight into the
        // effect map. addEffect and forceAddEffect both go through canBeAffected, so the Applicable DENY covers them.
        if (event.phase == TickEvent.Phase.END && !event.player.level().isClientSide() && event.player.tickCount % 20 == 0
                && event.player.hasEffect(MobEffects.POISON) && poisonImmune(event.player)) {
            event.player.removeEffect(MobEffects.POISON);
        }
    }
}
