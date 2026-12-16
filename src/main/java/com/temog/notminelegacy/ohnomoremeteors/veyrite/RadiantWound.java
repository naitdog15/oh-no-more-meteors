package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.MeleeHits;
import com.temog.notminelegacy.ohnomoremeteors.gear.VeyriteGear;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Veyrite sword and axe: Radiant Wound and Mutagen (config veyriteGear.weapons).
 *
 * <ul>
 *   <li><b>Radiation.</b> Every real melee hit (a vanilla melee damage type that did damage, see {@link MeleeHits};
 *   players need the attack bar at 90% or more) with a Veyrite sword or axe in the main hand adds one radiation stack
 *   to the target, up to {@code radiationMaxStacks}. Each hit restarts the {@code radiationDecayTicks} timer; after it
 *   the stacks are gone. The stacks live in the target's persistent data ({@value #KEY}: stacks, until game time,
 *   by = last irradiating entity), so they survive a chunk unload. Only the main target of a player swing is stacked; sweep side targets are not (S6-06).</li>
 *   <li><b>Mutagen.</b> After the stack is added, a chance of {@code mutagenBaseChance + mutagenPerStack x stacks}
 *   gives one random debuff: Slowness I, Weakness I, Nausea (players only, 80 ticks) or Hunger I (players only), 60-100
 *   ticks. Mobs roll Slowness for Nausea (it does nothing on mobs) and roll again for Hunger, so a mob gets Slowness
 *   (2/3) or Weakness (1/3). Immunities (MobEffectEvent.Applicable, undead rules) are respected by addEffect.</li>
 *   <li><b>Irradiated death.</b> A target that dies with live stacks bursts in green Veyrite sparks and, with
 *   {@code irradiatedDeathCloud}, leaves a poison cloud (radius 2.0 shrinking to 1.0, 100 active ticks after a
 *   20-tick wait, Poison I 80 ticks). The cloud's owner is the killer, or else the last irradiating entity, so kill
 *   credit follows. Lag guard: no burst and no cloud within {@code irradiatedDeathSpacing} blocks of another burst
 *   younger than {@code irradiatedDeathCooldownTicks} in the same dimension.</li>
 * </ul>
 * Everything runs on the server; the clients only see the particles, effects and the vanilla cloud.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RadiantWound {

    /** Persistent-data key of a target's radiation. */
    public static final String KEY = OhNoMoreMeteors.MODID + ":radiation";
    private static final String STACKS = "stacks";
    private static final String UNTIL = "until";
    private static final String BY = "by";

    private static final float MIN_ATTACK_SCALE = 0.9F;

    private static final float CLOUD_RADIUS = 2.0F;
    private static final int CLOUD_DURATION = 100;
    /** 2.0 -> 1.0 over the active 100 ticks; vanilla removes a cloud below radius 0.5 (S5-09). */
    private static final float CLOUD_RADIUS_PER_TICK = -0.01F;
    /** Vanilla's default wait: the killer has a second to step out before the cloud acts (S6-04). */
    private static final int CLOUD_WAIT_TICKS = 20;
    private static final int CLOUD_POISON_TICKS = 80;
    private static final int CLOUD_COLOUR = 0x5BE36A;
    private static final int BURST_PARTICLES = 24;
    /** Most remembered bursts per dimension (oldest dropped first), so the guard list stays bounded. */
    private static final int MAX_REMEMBERED_BURSTS = 256;

    /** Recent irradiated death bursts per dimension (server thread only). */
    private static final Map<ResourceKey<Level>, ArrayDeque<Burst>> RECENT_BURSTS = new HashMap<>();

    private record Burst(double x, double y, double z, long time) {
    }

    private RadiantWound() {
    }

    // ---- stacks ----

    /**
     * The live radiation stacks of an entity (0 when none or expired). An expired entry is removed from the
     * persistent data on the way, so it does not stay in the save.
     */
    public static int stacks(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(KEY, 10)) {
            return 0;
        }
        CompoundTag tag = data.getCompound(KEY);
        int stacks = tag.getByte(STACKS);
        if (stacks <= 0 || entity.level().getGameTime() > tag.getLong(UNTIL)) {
            data.remove(KEY);
            return 0;
        }
        return stacks;
    }

    @Nullable
    private static UUID irradiator(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(KEY, 10)) {
            return null;
        }
        CompoundTag tag = data.getCompound(KEY);
        return tag.hasUUID(BY) ? tag.getUUID(BY) : null;
    }

    private static int addStack(LivingEntity target, LivingEntity attacker) {
        int stacks = Math.min(Config.RADIATION_MAX_STACKS.get(), stacks(target) + 1);
        CompoundTag tag = new CompoundTag();
        tag.putByte(STACKS, (byte) stacks);
        tag.putLong(UNTIL, target.level().getGameTime() + Config.RADIATION_DECAY_TICKS.get());
        tag.putUUID(BY, attacker.getUUID());
        target.getPersistentData().put(KEY, tag);
        return stacks;
    }

    // ---- hits ----

    /** Last melee target a player attacked: entity id and game time (S6-06: a sweep must not stack its side targets). */
    private record Attack(int targetId, long time) {
    }

    private static final Map<UUID, Attack> LAST_ATTACK = new HashMap<>();

    /** Records the main target of a player attack (server side, not cancelled). */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity().level().isClientSide() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LAST_ATTACK.put(player.getUUID(), new Attack(event.getTarget().getId(), player.level().getGameTime()));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_ATTACK.remove(event.getEntity().getUUID());
    }

    /** True when this player hit another entity first this tick, so this target is only a sweep victim. */
    private static boolean isSweepVictim(Player player, LivingEntity target) {
        Attack last = LAST_ATTACK.get(player.getUUID());
        return last != null && last.time() == player.level().getGameTime() && last.targetId() != target.getId();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || event.getAmount() <= 0.0F) {
            return; // a shield-blocked hit arrives with amount 0
        }
        LivingEntity attacker = MeleeHits.meleeAttacker(event.getSource());
        if (attacker == null || attacker == target || !Config.VEYRITE_WEAPON_ABILITIES.get()
                || !VeyriteGear.isVeyriteWeapon(attacker.getMainHandItem())) {
            return;
        }
        // Forge resets the attack ticker at the END of Player#attack, so the scale is accurate here (SPEC section 0).
        if (attacker instanceof Player player && player.getAttackStrengthScale(0.5F) < MIN_ATTACK_SCALE) {
            return; // spam clicks do not stack
        }
        if (attacker instanceof Player player && isSweepVictim(player, target)) {
            return; // sweep side target: only the main target gets a stack and a Mutagen roll (S6-06)
        }
        int stacks = addStack(target, attacker);
        MinecraftForge.EVENT_BUS.post(new RadiantWoundStackEvent(attacker, target, stacks));
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(ModParticles.VEYRITE_SPARK.get(), target.getX(), target.getY(0.5D), target.getZ(),
                    2 * stacks, target.getBbWidth() * 0.3D, target.getBbHeight() * 0.25D, target.getBbWidth() * 0.3D, 0.02D);
        }
        double chance = Math.min(1.0D, Config.MUTAGEN_BASE_CHANCE.get() + Config.MUTAGEN_PER_STACK.get() * stacks);
        RandomSource random = target.getRandom();
        if (random.nextDouble() < chance) {
            MobEffectInstance debuff = mutagen(target, random);
            target.addEffect(debuff, attacker);
        }
    }

    /** One random Mutagen debuff for this target (players can get all four, mobs Slowness or Weakness). */
    private static MobEffectInstance mutagen(LivingEntity target, RandomSource random) {
        boolean player = target instanceof Player;
        int roll = random.nextInt(4);
        if (!player && roll == 3) {
            roll = random.nextInt(3); // Hunger does nothing on mobs: roll again among the other three
        }
        int duration = 60 + random.nextInt(41); // 60-100 ticks
        MobEffect effect = switch (roll) {
            case 1 -> MobEffects.WEAKNESS;
            case 2 -> player ? MobEffects.CONFUSION : MobEffects.MOVEMENT_SLOWDOWN; // Nausea does nothing on mobs
            case 3 -> MobEffects.HUNGER;
            default -> MobEffects.MOVEMENT_SLOWDOWN;
        };
        if (effect == MobEffects.CONFUSION) {
            duration = 80;
        }
        return new MobEffectInstance(effect, duration, 0);
    }

    // ---- irradiated death ----

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        // Non-player mobs also run die() on the client (entity event 3): server only.
        if (!(dead.level() instanceof ServerLevel level) || !Config.VEYRITE_WEAPON_ABILITIES.get()) {
            return;
        }
        int stacks = stacks(dead);
        if (stacks <= 0) {
            return;
        }
        UUID irradiatorId = irradiator(dead);
        dead.getPersistentData().remove(KEY);
        if (!claimBurst(level, dead.getX(), dead.getY(), dead.getZ())) {
            return; // another irradiated death burst close by and recent (mob farm guard)
        }
        level.sendParticles(ModParticles.VEYRITE_SPARK.get(), dead.getX(), dead.getY(0.5D), dead.getZ(), BURST_PARTICLES,
                Math.max(0.25D, dead.getBbWidth() * 0.5D), Math.max(0.25D, dead.getBbHeight() * 0.35D), Math.max(0.25D, dead.getBbWidth() * 0.5D), 0.12D);
        if (!Config.IRRADIATED_DEATH_CLOUD.get()) {
            return;
        }
        LivingEntity owner = event.getSource().getEntity() instanceof LivingEntity killer && killer != dead ? killer : null;
        if (owner == null && irradiatorId != null && level.getEntity(irradiatorId) instanceof LivingEntity last && last != dead) {
            owner = last;
        }
        AreaEffectCloud cloud = new AreaEffectCloud(level, dead.getX(), dead.getY(), dead.getZ());
        cloud.setRadius(CLOUD_RADIUS);
        cloud.setDuration(CLOUD_DURATION);
        cloud.setWaitTime(CLOUD_WAIT_TICKS);
        cloud.setRadiusPerTick(CLOUD_RADIUS_PER_TICK);
        cloud.setFixedColor(CLOUD_COLOUR);
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, CLOUD_POISON_TICKS, 0));
        cloud.setOwner(owner);
        level.addFreshEntity(cloud);
    }

    /**
     * True (and remembered) when no other burst in this dimension is within the spacing and younger than the
     * cooldown. The list is pruned by age on every call and capped, so it stays small.
     */
    private static boolean claimBurst(ServerLevel level, double x, double y, double z) {
        int cooldown = Config.IRRADIATED_DEATH_COOLDOWN_TICKS.get();
        if (cooldown <= 0) {
            return true;
        }
        long now = level.getGameTime();
        double spacing = Config.IRRADIATED_DEATH_SPACING.get();
        double spacingSq = spacing * spacing;
        ArrayDeque<Burst> bursts = RECENT_BURSTS.computeIfAbsent(level.dimension(), k -> new ArrayDeque<>());
        for (Iterator<Burst> it = bursts.iterator(); it.hasNext(); ) {
            Burst b = it.next();
            if (now - b.time() >= cooldown || now < b.time()) {
                it.remove(); // too old (or from before a /time set back)
                continue;
            }
            double dx = b.x() - x;
            double dy = b.y() - y;
            double dz = b.z() - z;
            if (dx * dx + dy * dy + dz * dz < spacingSq) {
                return false;
            }
        }
        if (bursts.size() >= MAX_REMEMBERED_BURSTS) {
            bursts.pollFirst();
        }
        bursts.addLast(new Burst(x, y, z, now));
        return true;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_ATTACK.clear();
        RECENT_BURSTS.clear(); // singleplayer keeps statics between worlds, with a different game-time clock
    }
}
