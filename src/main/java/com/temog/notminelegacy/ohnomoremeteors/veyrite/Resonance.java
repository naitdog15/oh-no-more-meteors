package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.VeyriteGear;
import com.temog.notminelegacy.ohnomoremeteors.network.ModNetwork;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModSounds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Veyrite resonance (server side; the client mirror is client.ResonanceClient).
 *
 * Breaking the same block type again and again, by hand with a Veyrite tool in the main hand or in one of the player's
 * decay zones, builds a streak (+1 per same-type break, up to {@code resonanceMaxStreak}). A different block type starts
 * a new streak at 0; {@code resonanceIdleTicks} without a same-type break loses it. The streak speeds up hand mining with
 * a Veyrite tool and the decay of zone blocks by {@code 1 + resonancePerStep * streak}, on the streak's block type only
 * (so a streak built on soft blocks never speeds up a harder one). Each step up plays a rising hum.
 *
 * In survival the client decides when a block breaks and the server only checks it, so the server sends the player
 * their multiplier (message 7) and the client applies exactly that; the client lets it fade a little earlier than the
 * server, so it is never faster than the server allows.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Resonance {

    private static final class Streak {
        Block block;
        int count;
        int lastTick;
        boolean synced;
        /** What the client was last told, so a config change (multiplier or idle time) is noticed and re-sent. */
        float sentMultiplier = 1.0F;
        int sentIdle = -1;
    }

    private static final Map<UUID, Streak> STREAKS = new HashMap<>();

    private Resonance() {
    }

    private static boolean active(Streak streak, int now) {
        return streak.block != null && now - streak.lastTick >= 0 && now - streak.lastTick <= Config.RESONANCE_IDLE_TICKS.get();
    }

    /** The speed multiplier for this player on this block type (1.0 = none). */
    public static double multiplier(ServerPlayer player, Block block) {
        Streak streak = STREAKS.get(player.getUUID());
        if (streak == null || streak.count <= 0 || streak.block != block || !active(streak, player.server.getTickCount())) {
            return 1.0D;
        }
        return 1.0D + Config.RESONANCE_PER_STEP.get() * Math.min(streak.count, Config.RESONANCE_MAX_STREAK.get());
    }

    /** One break of {@code block} by this player (hand or zone). */
    static void feed(ServerPlayer player, Block block) {
        int max = Config.RESONANCE_MAX_STREAK.get();
        if (max <= 0 || player instanceof FakePlayer) {
            return;
        }
        int now = player.server.getTickCount();
        Streak streak = STREAKS.computeIfAbsent(player.getUUID(), k -> new Streak());
        int before = streak.count;
        Block beforeBlock = streak.block;
        if (streak.block == block && active(streak, now)) {
            streak.count = Math.min(max, streak.count + 1);
        } else {
            streak.block = block;
            streak.count = 0;
        }
        streak.lastTick = now;
        if (streak.count > before && streak.block == beforeBlock && Config.RESONANCE_PER_STEP.get() > 0.0D) {
            float pitch = Mth.clamp(0.8F + 0.06F * streak.count, 0.5F, 2.0F);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.VEYRITE_RESONANCE_HUM.get(), SoundSource.PLAYERS, 0.5F, pitch);
        }
        // The fade timer restarts with every break, so the client is told on every break while a bonus is running.
        if (streak.count > 0 || before > 0 || streak.synced) {
            sync(player, streak);
        }
    }

    private static void sync(ServerPlayer player, Streak streak) {
        if (player instanceof FakePlayer || player.connection == null) {
            return;
        }
        int steps = Math.min(streak.count, Config.RESONANCE_MAX_STREAK.get());
        float multiplier = steps > 0 ? (float) (1.0D + Config.RESONANCE_PER_STEP.get() * steps) : 1.0F;
        int blockId = streak.block == null ? -1 : BuiltInRegistries.BLOCK.getId(streak.block);
        // Send the ticks the streak has left on the server, not the full idle time: a resync in the middle of a streak
        // (config change) must not let the client's bonus outlast the server's.
        int idle = Config.RESONANCE_IDLE_TICKS.get();
        int since = player.server.getTickCount() - streak.lastTick;
        int remaining = streak.block == null || since < 0 ? 0 : Mth.clamp(idle - since, 0, idle);
        ModNetwork.sendResonance(player, blockId, streak.count, multiplier, remaining);
        streak.sentMultiplier = multiplier;
        streak.sentIdle = Config.RESONANCE_IDLE_TICKS.get();
        streak.synced = streak.count > 0;
    }

    /** Hand mining with a Veyrite tool feeds the streak. A zone's own breaks are fed by the zone (skipped here). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (DecayZones.postingSynthetic() || event.getLevel().isClientSide()
                || !(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !VeyriteGear.isVeyriteTool(player.getMainHandItem()) || !DecayZones.enabled()) {
            return;
        }
        feed(player, event.getState().getBlock());
    }

    /** Server side of the mining speed bonus (the client applies the same multiplier from message 7). */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                || !VeyriteGear.isVeyriteTool(player.getMainHandItem())) {
            return; // no config check here: the client applies what it was sent, so both sides must agree
        }
        double multiplier = multiplier(serverPlayer, event.getState().getBlock());
        if (multiplier > 1.0D) {
            event.setNewSpeed((float) (event.getNewSpeed() * multiplier));
        }
    }

    /** Once a second: a streak that faded is reset and the client told. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || (player.tickCount + player.getId()) % 20 != 10) {
            return;
        }
        Streak streak = STREAKS.get(player.getUUID());
        if (streak == null) {
            return;
        }
        // Faded, abilities switched off or resonance disabled: the streak ends and the client is told (the client applies
        // what it was last sent, so it must hear a reset when the server stops granting the bonus).
        if (!active(streak, player.server.getTickCount()) || !DecayZones.enabled() || Config.RESONANCE_MAX_STREAK.get() <= 0) {
            STREAKS.remove(player.getUUID());
            if (streak.synced) {
                streak.count = 0;
                streak.block = null;
                sync(player, streak);
            }
            return;
        }
        // A config change (per-step bonus, max streak, idle time) while a streak runs: tell the client the new numbers.
        if (streak.synced) {
            int steps = Math.min(streak.count, Config.RESONANCE_MAX_STREAK.get());
            float multiplier = steps > 0 ? (float) (1.0D + Config.RESONANCE_PER_STEP.get() * steps) : 1.0F;
            if (Math.abs(multiplier - streak.sentMultiplier) > 1.0E-4F || Config.RESONANCE_IDLE_TICKS.get() != streak.sentIdle) {
                sync(player, streak);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STREAKS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STREAKS.clear();
    }
}
