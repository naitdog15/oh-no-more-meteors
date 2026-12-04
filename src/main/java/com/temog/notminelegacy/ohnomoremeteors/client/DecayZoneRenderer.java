package com.temog.notminelegacy.ohnomoremeteors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Client only: the owner's view of their Veyrite decay zones (message 6). Draws each zone's box as a purple outline
 * (grey while paused) and lets Veyrite tears drip from the blocks decaying right now: about
 * {@code decayParticlesPerSecond} per zone (this client's own config), mostly from bottom faces, a quarter from side
 * faces, never from a face covered by a solid block. The 'minimal' particle setting hides the tears. The crack overlay
 * is vanilla's and reaches every nearby player by itself.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DecayZoneRenderer {

    /** A misbehaving server cannot make this client keep more zones than this. */
    private static final int MAX_ZONES = 32;
    private static final double RENDER_DISTANCE = 96.0D;

    private static final class ClientZone {
        final BlockPos min;
        final BlockPos max;
        final boolean paused;
        final long[] active;
        final ResourceKey<Level> dimension;
        float budget;

        ClientZone(BlockPos min, BlockPos max, boolean paused, long[] active, ResourceKey<Level> dimension) {
            this.min = min;
            this.max = max;
            this.paused = paused;
            this.active = active;
            this.dimension = dimension;
        }
    }

    private static final Map<UUID, ClientZone> ZONES = new LinkedHashMap<>();

    private DecayZoneRenderer() {
    }

    /** Message 6: state 0 active, 1 paused, 2 ended (forgotten). */
    public static void onSync(UUID zoneId, BlockPos min, BlockPos max, byte state, long[] active) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || state == 2) {
            ZONES.remove(zoneId);
            return;
        }
        if (!ZONES.containsKey(zoneId) && ZONES.size() >= MAX_ZONES) {
            Iterator<UUID> oldest = ZONES.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
        ClientZone previous = ZONES.get(zoneId);
        ClientZone zone = new ClientZone(min, max, state == 1, active, mc.level.dimension());
        if (previous != null) {
            zone.budget = previous.budget;
        }
        ZONES.put(zoneId, zone);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || ZONES.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        boolean drew = false;
        for (ClientZone zone : ZONES.values()) {
            if (zone.dimension != level.dimension()) {
                continue;
            }
            AABB box = new AABB(zone.min.getX(), zone.min.getY(), zone.min.getZ(),
                    zone.max.getX() + 1.0D, zone.max.getY() + 1.0D, zone.max.getZ() + 1.0D).inflate(0.004D);
            if (box.getCenter().distanceToSqr(cam) > RENDER_DISTANCE * RENDER_DISTANCE) {
                continue;
            }
            if (zone.paused) {
                LevelRenderer.renderLineBox(pose, lines, box, 0.62F, 0.62F, 0.66F, 0.8F);
            } else {
                LevelRenderer.renderLineBox(pose, lines, box, 0x9B / 255.0F, 0x4D / 255.0F, 1.0F, 0.9F);
            }
            drew = true;
        }
        pose.popPose();
        if (drew) {
            buffers.endBatch(RenderType.lines());
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ZONES.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused() || mc.options.particles().get() == ParticleStatus.MINIMAL) {
            return;
        }
        int perSecond;
        try {
            perSecond = Config.DECAY_PARTICLES_PER_SECOND.get();
        } catch (IllegalStateException ex) {
            return;
        }
        if (perSecond <= 0) {
            return;
        }
        RandomSource random = level.getRandom();
        for (ClientZone zone : ZONES.values()) {
            if (zone.paused || zone.active.length == 0 || zone.dimension != level.dimension()) {
                continue;
            }
            zone.budget = Math.min(zone.budget + perSecond / 20.0F, 4.0F);
            while (zone.budget >= 1.0F) {
                zone.budget -= 1.0F;
                spawnTear(level, BlockPos.of(zone.active[random.nextInt(zone.active.length)]), random);
            }
        }
    }

    private static void spawnTear(ClientLevel level, BlockPos pos, RandomSource random) {
        if (!level.isLoaded(pos) || level.getBlockState(pos).isAir()
                || mc().player.distanceToSqr(Vec3.atCenterOf(pos)) > 48.0D * 48.0D) {
            return;
        }
        double u = 0.15D + random.nextDouble() * 0.7D;
        double v = 0.15D + random.nextDouble() * 0.7D;
        if (random.nextFloat() < 0.75F) {
            BlockPos below = pos.below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                level.addParticle(ModParticles.VEYRITE_TEAR_HANG.get(), pos.getX() + u, pos.getY() - 0.06D, pos.getZ() + v, 0.0D, 0.0D, 0.0D);
            }
            return;
        }
        Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        BlockPos next = pos.relative(side);
        if (level.getBlockState(next).isFaceSturdy(level, next, side.getOpposite())) {
            return;
        }
        double out = 0.56D; // just outside the face
        double x = pos.getX() + 0.5D + side.getStepX() * out + (side.getStepX() == 0 ? u - 0.5D : 0.0D);
        double z = pos.getZ() + 0.5D + side.getStepZ() * out + (side.getStepZ() == 0 ? v - 0.5D : 0.0D);
        level.addParticle(ModParticles.VEYRITE_TEAR_HANG.get(), x, pos.getY() + 0.1D + random.nextDouble() * 0.6D, z, 0.0D, 0.0D, 0.0D);
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ZONES.clear();
    }
}
