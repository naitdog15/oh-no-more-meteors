package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.registry.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * Veyrite tear: a drop that hangs under a decaying block, falls and splats, like a crying-obsidian tear but quicker
 * and alien. One class for the three phases:
 * <ul>
 *   <li>HANG (20 ticks, shorter than the obsidian tear's 40): stays put, purple {@code #8A3CFF}, then becomes FALL.</li>
 *   <li>FALL: gravity 0.06 and a little drag; turns from purple to green {@code #5BE36A} over its first 10 ticks; on the
 *   ground it becomes LAND (or just ends after 60 ticks).</li>
 *   <li>LAND: a green splat for 4 ticks.</li>
 * </ul>
 * Full bright (it glows). Sprites: PLACEHOLDER, the vanilla drip_hang / drip_fall / drip_land sprites tinted here.
 */
public class VeyriteTearParticle extends TextureSheetParticle {

    public enum Phase { HANG, FALL, LAND }

    private static final float PURPLE_R = 0x8A / 255.0F;
    private static final float PURPLE_G = 0x3C / 255.0F;
    private static final float PURPLE_B = 0xFF / 255.0F;
    private static final float GREEN_R = 0x5B / 255.0F;
    private static final float GREEN_G = 0xE3 / 255.0F;
    private static final float GREEN_B = 0x6A / 255.0F;
    private static final int FADE_TICKS = 10;

    private final Phase phase;

    protected VeyriteTearParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, Phase phase) {
        super(level, x, y, z);
        this.phase = phase;
        this.setSize(0.01F, 0.01F);
        this.pickSprite(sprites);
        this.xd = 0.0D;
        this.yd = 0.0D;
        this.zd = 0.0D;
        this.hasPhysics = true;
        switch (phase) {
            case HANG -> {
                this.lifetime = 20;
                this.gravity = 0.0F;
                this.setColor(PURPLE_R, PURPLE_G, PURPLE_B);
            }
            case FALL -> {
                this.lifetime = 60;
                this.gravity = 0.06F;
                this.setColor(PURPLE_R, PURPLE_G, PURPLE_B);
            }
            case LAND -> {
                this.lifetime = 4;
                this.gravity = 0.0F;
                this.setColor(GREEN_R, GREEN_G, GREEN_B);
            }
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public int getLightColor(float partialTick) {
        return 240 | (240 << 16);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            if (phase == Phase.HANG) {
                this.level.addParticle(ModParticles.VEYRITE_TEAR_FALL.get(), this.x, this.y, this.z, 0.0D, 0.0D, 0.0D);
            }
            return;
        }
        if (phase != Phase.FALL) {
            return;
        }
        float t = Mth.clamp(this.age / (float) FADE_TICKS, 0.0F, 1.0F);
        this.setColor(Mth.lerp(t, PURPLE_R, GREEN_R), Mth.lerp(t, PURPLE_G, GREEN_G), Mth.lerp(t, PURPLE_B, GREEN_B));
        this.yd -= this.gravity;
        this.move(this.xd, this.yd, this.zd);
        this.xd *= 0.98D;
        this.yd *= 0.98D;
        this.zd *= 0.98D;
        if (this.onGround) {
            this.remove();
            this.level.addParticle(ModParticles.VEYRITE_TEAR_LAND.get(), this.x, this.y, this.z, 0.0D, 0.0D, 0.0D);
        }
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final Phase phase;

        public Provider(SpriteSet sprites, Phase phase) {
            this.sprites = sprites;
            this.phase = phase;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd) {
            return new VeyriteTearParticle(level, x, y, z, sprites, phase);
        }
    }
}
