package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetSwitching;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * Client only: what a magnet mode switch looks and sounds like (message 5, reached through DistExecutor, so a
 * dedicated server never loads it). A short burst of rings at the hand or chest (Pull: two rings contracting,
 * Push: two expanding, Off: one small ring fading out), the faint switch sound played locally (so it never plays
 * twice), and, for your own gear, the small mode icon on the slot ({@link MagnetSlotDecorator}).
 */
public final class MagnetClientFx {

    private static final int ICON_TICKS = 30;

    private MagnetClientFx() {
    }

    public static void onSwitch(int entityId, int slotKind, int modeId) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || slotKind < 0 || slotKind > 5 || modeId < 0 || modeId >= MagnetMode.values().length) {
            return;
        }
        Entity entity = level.getEntity(entityId);
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        MagnetMode mode = MagnetMode.fromId(modeId);
        boolean self = living == mc.player;
        boolean firstPersonSelf = living == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        if (self) {
            EquipmentSlot slot = slotKind == 0 ? EquipmentSlot.MAINHAND : slotKind == 1 ? EquipmentSlot.OFFHAND
                    : MagnetSwitching.REQUEST_SLOTS[slotKind - 2];
            MagnetSlotDecorator.mark(slot, living.getItemBySlot(slot).getItem(), mode, level.getGameTime() + ICON_TICKS);
        }

        Supplier<Vec3> anchor = MagnetPulseFx.anchorForKind(living, slotKind, firstPersonSelf);
        Vec3 at = anchor == null ? living.position() : anchor.get();
        if (at == null) {
            return;
        }
        float pitch = mode == MagnetMode.PULL ? 1.25F : mode == MagnetMode.PUSH ? 0.9F : 0.65F;
        level.playLocalSound(at.x, at.y, at.z, ModSounds.MAGNET_SWITCH.get(), SoundSource.PLAYERS, 0.4F, pitch, false);

        boolean particles = mc.options.particles().get() != ParticleStatus.MINIMAL && anchor != null
                && !(living.isInvisible() && !self);
        if (!particles) {
            return;
        }
        boolean chest = slotKind >= 2;
        if (chest && firstPersonSelf) {
            return; // a chest ring would surround the camera
        }
        float radius = chest ? 0.9F : 0.45F;
        boolean facing = !chest;
        if (mode == MagnetMode.OFF) {
            MagnetPulseFx.ring(level, living, false, facing, radius * 0.5F, anchor);
        } else {
            boolean inward = mode == MagnetMode.PULL;
            MagnetPulseFx.ring(level, living, inward, facing, radius, anchor);
            MagnetPulseFx.ring(level, living, inward, facing, radius * 0.65F, anchor);
        }
    }
}
