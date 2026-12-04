package com.temog.notminelegacy.ohnomoremeteors.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Supplier;

/**
 * The magnet pulse: one ring of small pale-cyan and white pixel arcs. Pull rings contract inward, Push rings expand.
 * A ring is either flat (horizontal, around a chest) or faces the camera (near a hand). It can follow an anchor
 * (a player's chest or hand), so it does not trail behind a walking player.
 *
 * The whole ring is one particle: {@link #render} draws every arc dot as its own small camera-facing quad from the
 * single (placeholder) dot sprite. Rings are few (one per magnet user every 16 ticks), so culling is off rather than
 * sizing the bounding box to the ring.
 */
public class MagnetPulseParticle extends TextureSheetParticle {

    /** Arcs per ring and dots per arc. */
    private static final int ARCS = 12;
    private static final int DOTS_PER_ARC = 2;
    /** Angle between the two dots of one arc (radians). */
    private static final float DOT_STEP = 0.11F;
    private static final float[] CYAN = {0xCF / 255.0F, 0xF6 / 255.0F, 1.0F};
    private static final float[] WHITE = {1.0F, 1.0F, 1.0F};

    private final boolean inward;
    private final boolean facing;
    private final float radius;
    private final float dotSize;
    private final float spin;
    @Nullable
    private final Supplier<Vec3> anchor;

    private final Vector3f[] corners = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

    /**
     * @param inward  true for Pull (contracts), false for Push (expands)
     * @param facing  true: the ring faces the camera; false: flat (horizontal)
     * @param radius  the ring's largest radius in blocks
     * @param dotSize half size of one dot quad in blocks
     * @param anchor  where the ring's centre is each tick (null: stays where it was made)
     */
    public MagnetPulseParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, boolean inward,
                               boolean facing, float radius, float dotSize, int lifetime, @Nullable Supplier<Vec3> anchor) {
        super(level, x, y, z);
        this.inward = inward;
        this.facing = facing;
        this.radius = Mth.clamp(radius, 0.05F, 8.0F);
        this.dotSize = dotSize;
        this.anchor = anchor;
        this.lifetime = Math.max(2, lifetime);
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.xd = 0.0D;
        this.yd = 0.0D;
        this.zd = 0.0D;
        this.spin = (this.random.nextFloat() * Mth.TWO_PI);
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            remove();
            return;
        }
        if (this.anchor != null) {
            Vec3 at = this.anchor.get();
            if (at == null) {
                remove();
                return;
            }
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public boolean shouldCull() {
        return false;
    }

    @Override
    public int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        float progress = Mth.clamp((this.age + partialTick) / this.lifetime, 0.0F, 1.0F);
        float r = this.inward ? this.radius * (1.0F - 0.8F * progress) : this.radius * (0.2F + 0.8F * progress);
        float alpha = Mth.sin(progress * Mth.PI) * 0.85F;
        if (alpha <= 0.01F) {
            return;
        }
        Vec3 cam = camera.getPosition();
        float cx = (float) (Mth.lerp(partialTick, this.xo, this.x) - cam.x);
        float cy = (float) (Mth.lerp(partialTick, this.yo, this.y) - cam.y);
        float cz = (float) (Mth.lerp(partialTick, this.zo, this.z) - cam.z);
        Quaternionf rotation = camera.rotation();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        // Pull turns one way, Push the other, slowly.
        float turn = this.spin + (this.inward ? 1.0F : -1.0F) * progress * 0.6F;
        int light = getLightColor(partialTick);
        float u0 = getU0();
        float u1 = getU1();
        float v0 = getV0();
        float v1 = getV1();
        for (int arc = 0; arc < ARCS; arc++) {
            float[] colour = (arc & 1) == 0 ? CYAN : WHITE;
            for (int dot = 0; dot < DOTS_PER_ARC; dot++) {
                float angle = turn + arc * (Mth.TWO_PI / ARCS) + dot * DOT_STEP;
                float cos = Mth.cos(angle) * r;
                float sin = Mth.sin(angle) * r;
                float ox;
                float oy;
                float oz;
                if (this.facing) {
                    ox = left.x() * cos + up.x() * sin;
                    oy = left.y() * cos + up.y() * sin;
                    oz = left.z() * cos + up.z() * sin;
                } else {
                    ox = cos;
                    oy = 0.0F;
                    oz = sin;
                }
                quad(consumer, rotation, cx + ox, cy + oy, cz + oz, colour, alpha, light, u0, u1, v0, v1);
            }
        }
    }

    private void quad(VertexConsumer consumer, Quaternionf rotation, float x, float y, float z, float[] colour, float alpha,
                      int light, float u0, float u1, float v0, float v1) {
        this.corners[0].set(-1.0F, -1.0F, 0.0F);
        this.corners[1].set(-1.0F, 1.0F, 0.0F);
        this.corners[2].set(1.0F, 1.0F, 0.0F);
        this.corners[3].set(1.0F, -1.0F, 0.0F);
        for (Vector3f corner : this.corners) {
            corner.rotate(rotation);
            corner.mul(this.dotSize);
            corner.add(x, y, z);
        }
        consumer.vertex(corners[0].x(), corners[0].y(), corners[0].z()).uv(u1, v1).color(colour[0], colour[1], colour[2], alpha).uv2(light).endVertex();
        consumer.vertex(corners[1].x(), corners[1].y(), corners[1].z()).uv(u1, v0).color(colour[0], colour[1], colour[2], alpha).uv2(light).endVertex();
        consumer.vertex(corners[2].x(), corners[2].y(), corners[2].z()).uv(u0, v0).color(colour[0], colour[1], colour[2], alpha).uv2(light).endVertex();
        consumer.vertex(corners[3].x(), corners[3].y(), corners[3].z()).uv(u0, v1).color(colour[0], colour[1], colour[2], alpha).uv2(light).endVertex();
    }

    /**
     * Provider for /particle and other plain spawns: a still ring. x speed = radius (0 or less gives 0.5), y speed
     * above 0.5 = facing the camera. It also keeps the sprite set for {@link MagnetPulseFx}, which makes following rings.
     */
    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final boolean inward;

        public Provider(SpriteSet sprites, boolean inward) {
            this.sprites = sprites;
            this.inward = inward;
            if (inward) {
                MagnetPulseFx.spritesIn = sprites;
            } else {
                MagnetPulseFx.spritesOut = sprites;
            }
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd) {
            float r = xd > 0.0D ? (float) xd : 0.5F;
            return new MagnetPulseParticle(level, x, y, z, this.sprites, this.inward, yd > 0.5D, r,
                    MagnetPulseFx.dotSizeFor(r), MagnetPulseFx.RING_LIFETIME, null);
        }
    }
}
