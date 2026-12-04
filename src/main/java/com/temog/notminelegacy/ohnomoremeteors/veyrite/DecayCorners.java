package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.OffhandUse;
import com.temog.notminelegacy.ohnomoremeteors.gear.VeyriteGear;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Marking a Veyrite decay zone: sneak + right-click a block with a Veyrite pickaxe, axe, shovel or hoe in the main hand
 * sets the first corner, a second sneak + right-click (same tool, same dimension, within
 * {@code decayCornerTimeoutTicks}) sets the opposite corner and starts the zone. The same block twice is a one-block
 * zone. Sneaking is required, so stripping, pathing and tilling keep working on a normal right-click; the sneak click
 * is cancelled with SUCCESS on both sides so the tool does nothing else (no predicted strip or till on the client).
 * While the offhand holds something with its own block click (a torch, blocks, seeds, bone meal, a bucket, food...;
 * see gear.OffhandUse) the click is left alone, because cancelling the main hand would stop the offhand from being
 * used: sneak-placing a torch from the offhand keeps working. A shield or an empty offhand allows marking.
 *
 * A held right-click repeats every 4 ticks; every swallowed click restarts a short cooldown and clicks inside it are
 * ignored, so holding the button sets the first corner only (and never an instant one-block zone).
 * Pending corners are memory only and are forgotten on logout, dimension change and server stop. Fake players
 * (machines) are left alone.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DecayCorners {

    /** Ticks after a swallowed click during which further clicks are ignored (restarted by each of them). */
    private static final int CLICK_COOLDOWN_TICKS = 8;

    private record Pending(BlockPos pos, ResourceKey<Level> dimension, ItemStack tool, int tick) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, Integer> LAST_CLICK = new HashMap<>();

    private DecayCorners() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
                || player instanceof FakePlayer) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        if (!VeyriteGear.isVeyriteTool(tool) || !DecayZones.enabled()) {
            return;
        }
        if (OffhandUse.actsOnBlock(player.getOffhandItem())) {
            return; // a torch, block, seeds, bone meal, bucket... in the offhand keeps its sneak-click (empty it to mark)
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer serverPlayer && !player.level().isClientSide()) {
            click(serverPlayer, event.getPos().immutable(), tool);
        }
    }

    private static void click(ServerPlayer player, BlockPos pos, ItemStack tool) {
        UUID uuid = player.getUUID();
        int now = player.server.getTickCount();
        Integer last = LAST_CLICK.put(uuid, now);
        if (last != null && now - last >= 0 && now - last < CLICK_COOLDOWN_TICKS) {
            return; // a held button, or a double click: one corner per click
        }
        if (DecayZones.hasLiveZone(tool)) {
            PENDING.remove(uuid);
            message(player, "already_active");
            return;
        }
        ServerLevel level = player.serverLevel();
        Pending pending = PENDING.get(uuid);
        if (pending == null || pending.tool() != tool || pending.dimension() != level.dimension()
                || now - pending.tick() > Config.DECAY_CORNER_TIMEOUT_TICKS.get() || now < pending.tick()) {
            if (DecayZones.ownedBy(uuid) >= Config.DECAY_MAX_ZONES_PER_PLAYER.get()) {
                PENDING.remove(uuid);
                message(player, "zone_limit");
                return;
            }
            PENDING.put(uuid, new Pending(pos, level.dimension(), tool, now));
            player.displayClientMessage(Component.translatable("message.ohnomoremeteors.decay.corner1",
                    pos.getX(), pos.getY(), pos.getZ()), true);
            return;
        }
        PENDING.remove(uuid);
        BlockPos first = pending.pos();
        if (!player.canReach(first, 1.0D) || !player.canReach(pos, 1.0D)) {
            message(player, "too_far");
            return;
        }
        long volume = (long) (Math.abs(first.getX() - pos.getX()) + 1)
                * (Math.abs(first.getY() - pos.getY()) + 1)
                * (Math.abs(first.getZ() - pos.getZ()) + 1);
        int maxBlocks = Config.DECAY_MAX_BLOCKS.get();
        if (volume > maxBlocks) {
            player.displayClientMessage(Component.translatable("message.ohnomoremeteors.decay.too_big", volume, maxBlocks), true);
            return;
        }
        if (DecayZones.ownedBy(uuid) >= Config.DECAY_MAX_ZONES_PER_PLAYER.get()
                || DecayZones.liveCount(level) >= Config.DECAY_MAX_ZONES_PER_LEVEL.get()) {
            message(player, "zone_limit");
            return;
        }
        UUID zoneId = UUID.randomUUID();
        List<DecayZones.Target> targets = DecayZones.select(level, first, pos, tool,
                zoneId.getMostSignificantBits() ^ zoneId.getLeastSignificantBits());
        if (targets.isEmpty()) {
            message(player, "empty");
            return;
        }
        DecayZone zone = DecayZones.create(player, tool, first, pos, targets, zoneId);
        player.displayClientMessage(Component.translatable("message.ohnomoremeteors.decay.started", zone.total()), true);
    }

    private static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.ohnomoremeteors.decay." + key), true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
        LAST_CLICK.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
        LAST_CLICK.clear();
    }
}
