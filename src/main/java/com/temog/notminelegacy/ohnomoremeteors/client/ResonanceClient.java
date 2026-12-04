package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.VeyriteGear;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client only: the local player's Veyrite resonance as the server last sent it (message 7), applied to the client's
 * own mining speed so a block breaks on the client exactly when the server accepts it. The multiplier is the server's
 * (this client's config is not used), and it fades 10 to 20 ticks before the server's does
 * (see {@link #fadeMargin}).
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ResonanceClient {

    private static Block block;
    private static float multiplier = 1.0F;
    private static long until;

    private ResonanceClient() {
    }

    /** Message 7; {@code idleTicks} is what the streak has left on the server (the full idle time right after a break). */
    public static void onSync(int blockId, byte streak, float serverMultiplier, int idleTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || streak <= 0 || blockId < 0 || !(serverMultiplier > 1.0F) || serverMultiplier > 100.0F) {
            reset();
            return;
        }
        block = BuiltInRegistries.BLOCK.byId(blockId);
        multiplier = serverMultiplier;
        until = mc.level.getGameTime() + Math.max(0, idleTicks - fadeMargin(idleTicks));
    }

    /**
     * Ticks the client drops the bonus before the server does: a quarter of the fade time, 10 to 20 ticks. A
     * bonus-assisted break reaches the server about one round trip after the client's clock says it happened, so 20
     * ticks covers pings up to about 1000 ms before the server would reject a break (a ghost block) at the end of a
     * streak.
     */
    private static int fadeMargin(int idleTicks) {
        return Math.max(10, Math.min(20, idleTicks / 4));
    }

    private static void reset() {
        block = null;
        multiplier = 1.0F;
        until = 0L;
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        Minecraft mc = Minecraft.getInstance();
        if (block == null || !player.level().isClientSide() || player != mc.player || mc.level == null) {
            return;
        }
        if (mc.level.getGameTime() > until) {
            reset();
            return;
        }
        if (event.getState().getBlock() == block && VeyriteGear.isVeyriteTool(player.getMainHandItem())) {
            event.setNewSpeed(event.getNewSpeed() * multiplier);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }
}
