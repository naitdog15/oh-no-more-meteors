package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.OffhandUse;
import com.temog.notminelegacy.ohnomoremeteors.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Switching magnet modes (server authoritative).
 *
 * <ul>
 *   <li>Tools and weapons: sneak + right-click in the AIR cycles Off -> Pull -> Push. "Air" is checked by a block ray
 *   at the player's block reach on both sides, because a block click whose use passes also goes on to the item's
 *   right-click (Minecraft#startUseItem); so sneak-clicking a block never switches (and stays free for other uses).
 *   Only tiered items with no use action; never armour (right-clicking held armour equips it). The click is
 *   cancelled with SUCCESS on both sides so the item does nothing else and the arm swings. While the offhand holds
 *   something with a use action (shield, bow, food) or its own right-click (ender pearl, snowball, firework, fishing
 *   rod, bucket: any item whose class overrides Item#use), the main hand does not switch, so the offhand item still
 *   works; blocks and torches in the offhand do not count, so the miner's torch hand keeps switching.
 *   In the offhand only tools (diggers) switch: weapon hits only use the main hand. A short per-player
 *   cooldown, restarted by every swallowed click, stops a held right-click (which repeats every 4 ticks) from
 *   spinning the mode and flooding nearby players with effects: holding the button switches once.</li>
 *   <li>Armour: the client's picker sends {@code MagnetModeRequest(slot, mode)}; the server checks the slot (0 head,
 *   1 chest, 2 legs, 3 feet), the mode (0-2), that the player is alive and not a spectator, that the piece there is a
 *   magnet-capable armour piece, and a rate limit (10 requests per second per player; extras are dropped).</li>
 *   <li>Each real switch sends {@code MagnetSwitchFx} to the player and everyone tracking them (burst, faint sound,
 *   slot icon).</li>
 * </ul>
 * With {@code magnetismEnabled} off nothing is switched and the click is left alone.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MagnetSwitching {

    /** Armour slot by request index. */
    public static final EquipmentSlot[] REQUEST_SLOTS = MagnetSource.ARMOR_SLOTS;
    /** Slot kinds in MagnetSwitchFx: 0 main hand, 1 offhand, 2-5 = REQUEST_SLOTS[kind - 2]. */
    public static final byte KIND_MAIN = 0;
    public static final byte KIND_OFF = 1;

    /** Quiet ticks needed since the last swallowed sneak-click before a hand switch (a held button repeats every 4). */
    private static final int HAND_COOLDOWN_TICKS = 8;
    /** Armour requests per player per {@link #RATE_WINDOW_TICKS}. */
    private static final int RATE_LIMIT = 10;
    private static final int RATE_WINDOW_TICKS = 20;

    private static final Map<UUID, Long> LAST_HAND_SWITCH = new HashMap<>();
    private static final Map<UUID, int[]> RATE = new HashMap<>();

    private MagnetSwitching() {
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (!player.isShiftKeyDown() || player.isSpectator()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!MagnetSource.switchableInHand(stack) || !enabled() || !aimingAtAir(player)) {
            return;
        }
        if (event.getHand() == InteractionHand.MAIN_HAND && hasOwnUse(player.getOffhandItem())) {
            return; // a shield, bow, food, pearl, firework, bucket... in the offhand keeps its sneak-use (empty it to switch)
        }
        if (event.getHand() == InteractionHand.OFF_HAND && !MagnetSource.isTool(stack)) {
            return; // weapon magnets only act from the main hand, so an offhand sword is not switched
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer serverPlayer) {
            long now = serverPlayer.server.getTickCount();
            // Every swallowed click restarts the cooldown, so a held button (a repeat every 4 ticks) switches once.
            Long last = LAST_HAND_SWITCH.put(serverPlayer.getUUID(), now);
            if (last != null && now - last < HAND_COOLDOWN_TICKS && now >= last) {
                return;
            }
            MagnetMode next = MagnetMode.of(stack).next();
            MagnetMode.set(stack, next);
            ModNetwork.sendMagnetSwitch(serverPlayer, event.getHand() == InteractionHand.MAIN_HAND ? KIND_MAIN : KIND_OFF, next);
        }
    }

    /** The offhand item does something of its own on right-click (shared rule, gear.OffhandUse). */
    private static boolean hasOwnUse(ItemStack stack) {
        return OffhandUse.hasOwnUse(stack);
    }

    /** Server: one picker request, already decoded. Every field is checked here. */
    public static void handleRequest(ServerPlayer player, int slot, int mode) {
        if (player == null || !player.isAlive() || player.isSpectator() || !Config.MAGNETISM_ENABLED.get()) {
            return;
        }
        if (slot < 0 || slot >= REQUEST_SLOTS.length || mode < 0 || mode >= MagnetMode.values().length) {
            return;
        }
        if (!allowRequest(player)) {
            return;
        }
        ItemStack stack = player.getItemBySlot(REQUEST_SLOTS[slot]);
        if (!(stack.getItem() instanceof ArmorItem) || !MagnetSource.capable(stack)) {
            return;
        }
        MagnetMode wanted = MagnetMode.fromId(mode);
        if (MagnetMode.of(stack) == wanted) {
            return;
        }
        MagnetMode.set(stack, wanted);
        ModNetwork.sendMagnetSwitch(player, (byte) (2 + slot), wanted);
    }

    private static boolean allowRequest(ServerPlayer player) {
        long now = player.server.getTickCount();
        int[] window = RATE.computeIfAbsent(player.getUUID(), k -> new int[]{(int) now, 0});
        if (now - window[0] >= RATE_WINDOW_TICKS || now < window[0]) {
            window[0] = (int) now;
            window[1] = 0;
        }
        return ++window[1] <= RATE_LIMIT;
    }

    /**
     * No block within the player's block reach along the look direction (same answer on client and server). The ray
     * is cast here rather than through Entity#pick, which vanilla only uses on the client.
     */
    public static boolean aimingAtAir(Player player) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.getBlockReach()));
        return player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player))
                .getType() == HitResult.Type.MISS;
    }

    private static boolean enabled() {
        try {
            return Config.MAGNETISM_ENABLED.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_HAND_SWITCH.remove(event.getEntity().getUUID());
        RATE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_HAND_SWITCH.clear();
        RATE.clear();
    }
}
