package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MeteoricMagnetBlock;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModSounds;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Client only: the Meteoric Magnet block's rings and switch effect (reached through DistExecutor, so a dedicated server
 * never loads this class). The switch sound and rings follow the gear: Pull two rings contracting, Push two expanding,
 * Off one small ring. While the magnet is active, one ring every 32 ticks (staggered by position) under the same
 * particle gates as the gear's rings (magnetismEnabled and magnetPulseParticles in this client's config, not the
 * 'minimal' particle setting).
 */
public final class MagnetBlockClientFx {

    private static final int PERIOD_TICKS = 32;

    private MagnetBlockClientFx() {
    }

    /** magnetismEnabled and magnetBlockEnabled in this client's config (the particle preference is a separate gate). */
    private static boolean blockEnabled() {
        try {
            return com.temog.notminelegacy.ohnomoremeteors.Config.MAGNETISM_ENABLED.get()
                    && com.temog.notminelegacy.ohnomoremeteors.Config.MAGNET_BLOCK_ENABLED.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    /** Called by the block event: the new mode of the magnet at {@code pos}. */
    public static void onSwitch(Level level, BlockPos pos, MagnetMode mode) {
        if (!(level instanceof ClientLevel client)) {
            return;
        }
        if (!blockEnabled()) {
            return; // magnetism or the block switched off in config: no sound, no rings
        }
        Vec3 centre = Vec3.atCenterOf(pos);
        float pitch = mode == MagnetMode.PULL ? 1.25F : mode == MagnetMode.PUSH ? 0.9F : 0.65F;
        client.playLocalSound(centre.x, centre.y, centre.z, ModSounds.MAGNET_SWITCH.get(), SoundSource.BLOCKS, 0.4F, pitch, false);
        if (!MagnetPulseFx.ringsEnabled()) {
            return;
        }
        float radius = (float) MeteoricMagnetBlock.effectiveRange();
        if (mode == MagnetMode.OFF) {
            MagnetPulseFx.ringAt(client, false, radius * 0.5F, centre);
        } else {
            boolean inward = mode == MagnetMode.PULL;
            MagnetPulseFx.ringAt(client, inward, radius, centre);
            MagnetPulseFx.ringAt(client, inward, radius * 0.65F, centre);
        }
    }

    /** The client ticker of an active (Pull or Push, unpowered) magnet. */
    public static void tick(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ClientLevel client) || ((client.getGameTime() + Mth.getSeed(pos)) & (PERIOD_TICKS - 1)) != 0) {
            return;
        }
        if (!blockEnabled()) {
            return;
        }
        if (!MagnetPulseFx.ringsEnabled()) {
            return;
        }
        boolean inward = state.getValue(MeteoricMagnetBlock.MODE) == MeteoricMagnetBlock.Mode.PULL;
        MagnetPulseFx.ringAt(client, inward, (float) MeteoricMagnetBlock.effectiveRange() * 0.8F, Vec3.atCenterOf(pos));
    }
}
