package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Client only: spawns the magnet pulse rings while magnet gear is on.
 *
 * Every 16 ticks (staggered by player id) for each visible player within 32 blocks: a flat ring around the chest when
 * the armour field is on (Pull contracts, Push expands; pieces that cancel out show nothing), and a smaller ring
 * facing the camera near each hand whose magnet acts (a tool in either hand, a weapon in the main hand) in Pull or
 * Push. The rings follow the player.
 * For yourself in first person only the hand rings show, placed in front of the view; the chest ring would surround
 * the camera. The 'minimal' particle setting hides them, 'decreased' halves them, and the config key
 * {@code magnetPulseParticles} (read from this client's own config) turns them off.
 *
 * Every player's held items and armour reach this client with their NBT (equipment sync), so the modes are known
 * without any extra message.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MagnetPulseFx {

    public static final int RING_LIFETIME = 12;
    private static final int PERIOD_TICKS = 16;
    private static final double VIEW_DISTANCE = 32.0D;
    private static final float CHEST_RADIUS = 0.7F;
    private static final float HAND_RADIUS = 0.3F;

    /** Filled by the particle providers when the sprite sets are registered. */
    static SpriteSet spritesIn;
    static SpriteSet spritesOut;

    private MagnetPulseFx() {
    }

    /** Dot quad half size for a ring radius (hand rings get finer dots). */
    static float dotSizeFor(float radius) {
        return Mth.clamp(radius * 0.06F, 0.015F, 0.05F);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused() || spritesIn == null || spritesOut == null) {
            return;
        }
        if (!enabled()) {
            return;
        }
        ParticleStatus status = mc.options.particles().get();
        if (status == ParticleStatus.MINIMAL) {
            return;
        }
        long time = level.getGameTime();
        Entity camera = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        try {
            for (AbstractClientPlayer player : level.players()) {
                if (((time + player.getId()) % PERIOD_TICKS) != 0 || player.isSpectator() || !player.isAlive()) {
                    continue;
                }
                boolean self = player == camera;
                if (player.isInvisible() && player != mc.player) {
                    continue; // the rings would give an invisible player away
                }
                if (player.distanceToSqr(camera) > VIEW_DISTANCE * VIEW_DISTANCE) {
                    continue;
                }
                if (status == ParticleStatus.DECREASED && (((time / PERIOD_TICKS) + player.getId()) & 1) == 1) {
                    continue;
                }
                spawnFor(level, player, self && firstPerson);
            }
        } catch (RuntimeException ex) {
            logOnce(ex);
        }
    }

    private static void spawnFor(ClientLevel level, AbstractClientPlayer player, boolean firstPersonSelf) {
        if (!firstPersonSelf) {
            MagnetSource.Field field = MagnetSource.armourField(player);
            if (field.active()) {
                ring(level, player, field.value() > 0.0D, false, CHEST_RADIUS, chestAnchor(player));
            }
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            MagnetMode mode = MagnetMode.of(stack);
            boolean acts = MagnetSource.isTool(stack) || (hand == InteractionHand.MAIN_HAND && MagnetSource.isWeapon(stack));
            if (mode == MagnetMode.OFF || !acts || !MagnetSource.capable(stack)) {
                continue;
            }
            ring(level, player, mode == MagnetMode.PULL, true, HAND_RADIUS, handAnchor(player, hand, firstPersonSelf));
        }
    }

    /** Adds one ring following {@code anchor}. */
    static void ring(ClientLevel level, LivingEntity owner, boolean inward, boolean facing, float radius, Supplier<Vec3> anchor) {
        SpriteSet sprites = inward ? spritesIn : spritesOut;
        if (sprites == null) {
            return;
        }
        Vec3 at = anchor.get();
        if (at == null) {
            return;
        }
        Minecraft.getInstance().particleEngine.add(new MagnetPulseParticle(level, at.x, at.y, at.z, sprites, inward, facing,
                radius, dotSizeFor(radius), RING_LIFETIME, anchor));
    }

    /** One ring fixed at {@code centre} (a placed magnet block: no owner entity). */
    static void ringAt(ClientLevel level, boolean inward, float radius, Vec3 centre) {
        SpriteSet sprites = inward ? spritesIn : spritesOut;
        if (sprites == null) {
            return;
        }
        Minecraft.getInstance().particleEngine.add(new MagnetPulseParticle(level, centre.x, centre.y, centre.z, sprites, inward,
                false, radius, dotSizeFor(radius), RING_LIFETIME, () -> centre));
    }

    /** The shared gate of the ring effects: magnetism and pulse particles on in this client's config, particles not minimal. */
    static boolean ringsEnabled() {
        return enabled() && Minecraft.getInstance().options.particles().get() != ParticleStatus.MINIMAL;
    }

    /** The chest of a living entity, or null once it is gone. */
    static Supplier<Vec3> chestAnchor(LivingEntity entity) {
        return () -> entity.isRemoved() ? null : entity.position().add(0.0D, entity.getBbHeight() * 0.6D, 0.0D);
    }

    /**
     * Near the hand holding {@code hand}'s item. First person (yourself): in front of the view, low and to that hand's
     * side. Otherwise: beside the body at hand height, turned with the body.
     */
    static Supplier<Vec3> handAnchor(LivingEntity entity, InteractionHand hand, boolean firstPersonSelf) {
        return () -> {
            if (entity.isRemoved()) {
                return null;
            }
            HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
            double side = arm == HumanoidArm.RIGHT ? 1.0D : -1.0D;
            if (firstPersonSelf) {
                Vec3 look = entity.getViewVector(1.0F);
                float yaw = entity.getYRot() * Mth.DEG_TO_RAD;
                Vec3 right = new Vec3(-Mth.cos(yaw), 0.0D, -Mth.sin(yaw));
                return entity.getEyePosition().add(look.scale(0.9D)).add(right.scale(0.38D * side)).add(0.0D, -0.32D, 0.0D);
            }
            float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0D, Mth.cos(yaw));
            Vec3 right = new Vec3(-Mth.cos(yaw), 0.0D, -Mth.sin(yaw));
            return entity.position().add(0.0D, entity.getBbHeight() * 0.4D, 0.0D)
                    .add(right.scale(0.38D * side)).add(forward.scale(0.15D));
        };
    }

    /** The anchor for a switch burst (slot kind 0 main, 1 off, 2-5 armour). */
    @Nullable
    static Supplier<Vec3> anchorForKind(LivingEntity entity, int slotKind, boolean firstPersonSelf) {
        return switch (slotKind) {
            case 0 -> handAnchor(entity, InteractionHand.MAIN_HAND, firstPersonSelf);
            case 1 -> handAnchor(entity, InteractionHand.OFF_HAND, firstPersonSelf);
            default -> chestAnchor(entity);
        };
    }

    private static boolean enabled() {
        try {
            return Config.MAGNETISM_ENABLED.get() && Config.MAGNET_PULSE_PARTICLES.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    private static boolean loggedFailure;

    private static void logOnce(RuntimeException ex) {
        if (!loggedFailure) {
            loggedFailure = true;
            OhNoMoreMeteors.LOGGER.warn("[ohnomoremeteors] Magnet pulse particles failed; they may not show (this is logged once).", ex);
        }
    }
}
