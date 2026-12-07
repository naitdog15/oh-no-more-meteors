package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import me.emafire003.dev.ohmymeteors.entities.MeteorProjectileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Bends the path of a falling OMM meteor near a charged Meteoric Magnet block (see {@link MagnetMeteorField}).
 * Called every 2 ticks from the end of the meteor's tick, server side, before its first block contact.
 *
 * OMM meteors have no gravity: each tick the speed grows along the current heading, so a turn of the velocity sticks.
 *  - Pull: the heading turns a few degrees per step towards a point near the block (never upwards).
 *  - Push: a meteor due to land inside the radius rebounds once, softly (slower, up and outwards), then turns back
 *    down onto a point outside the radius. A guard forces it down well before OMM's y 2000 discard.
 * The choice (which block, which aim) is made once per meteor and stored in its data, so magnets never fight over it.
 */
public final class MagnetMeteorSteering {

    public static final String NBT_MODE = "onmm_magnet_mode";
    static final String NBT_X = "onmm_magnet_x";
    static final String NBT_Y = "onmm_magnet_y";
    static final String NBT_Z = "onmm_magnet_z";
    public static final String NBT_AIM_X = "onmm_magnet_aim_x";
    public static final String NBT_AIM_Z = "onmm_magnet_aim_z";
    /** The height the steering works against: the higher of the block and the ground at the landing point. */
    static final String NBT_PLANE = "onmm_magnet_plane";
    /** The level the choice was made in (a meteor carried to another dimension forgets it). */
    static final String NBT_DIM = "onmm_magnet_dim";
    /** Push: ticks left of the bounce (> 0), 0 = not yet, -1 = bounced, now falling outside. */
    public static final String NBT_REBOUND = "onmm_rebound";
    static final String NBT_REBOUND_AGE = "onmm_rebound_age";
    /** Push: set while the bounce has halved accelerationPower (OMM does not save it, so a reload halves it again). */
    static final String NBT_SLOWED = "onmm_magnet_slowed";

    static final byte MODE_NONE = 0;
    static final byte MODE_PULL = 1;
    static final byte MODE_PUSH = 2;

    /** A meteor first seen closer than this above the ground (or block) is left alone (too late for a natural turn). */
    static final double MIN_DECIDE_HEIGHT = 24.0D;
    /** Push: the bounce starts at least this high above the ground (or block). */
    static final double REBOUND_HEIGHT = 40.0D;
    /** Push: and at least this many blocks per block of radius, so a wide radius still has room for a soft turn out. */
    static final double REBOUND_HEIGHT_PER_RADIUS = 0.9D;
    static final int REBOUND_TICKS = 20;
    /** Push: the landing aim lies this far outside the radius. */
    static final double PUSH_MARGIN = 6.0D;
    static final double PULL_TURN = Math.toRadians(4.0D);
    static final double BOUNCE_TURN = Math.toRadians(6.0D);
    static final double FALL_TURN = Math.toRadians(8.0D);
    /** Steered headings never point less downwards than this (y of the unit heading). */
    static final double MIN_DOWN = -0.2D;

    private MagnetMeteorSteering() {
    }

    /** One steering step (the caller has already left out client side, removed, exploded and embedded meteors). */
    public static void steer(MeteorProjectileEntity m) {
        if (!(m.level() instanceof ServerLevel level) || !Config.MAGNET_BLOCK_METEOR_ENABLED.get()) {
            return;
        }
        CompoundTag data = m.getPersistentData();
        Vec3 v = m.getDeltaMovement();
        double speed = v.length();
        if (speed < 1.0E-3D) {
            return;
        }
        long now = level.getGameTime();
        if (data.contains(NBT_MODE) && !sameLevel(level, data.getString(NBT_DIM))) {
            forget(m, data); // changed dimension: the old choice and bounce mean nothing here
        }
        int rebound = data.getInt(NBT_REBOUND);
        if (!data.contains(NBT_MODE)) {
            if (MagnetMeteorField.isEmpty(level)) {
                return;
            }
            decide(level, m, data, v, now);
        }
        byte mode = data.getByte(NBT_MODE);
        if (mode == MODE_NONE) {
            return;
        }
        BlockPos magnet = new BlockPos(data.getInt(NBT_X), data.getInt(NBT_Y), data.getInt(NBT_Z));
        MagnetMeteorField.Charged live = MagnetMeteorField.get(level, magnet, now);
        boolean bouncing = mode == MODE_PUSH && rebound != 0;
        if (live == null && !bouncing) {
            forget(m, data); // the block lost its charge: the meteor flies on and may be claimed afresh
            return;
        }
        Vec3 pos = m.position();
        double planeY = data.contains(NBT_PLANE) ? data.getDouble(NBT_PLANE) : magnet.getY();
        Vec3 aim = new Vec3(data.getDouble(NBT_AIM_X), planeY, data.getDouble(NBT_AIM_Z));
        Vec3 dir = v.scale(1.0D / speed);
        if (mode == MODE_PULL) {
            setHeading(m, keepDown(turn(dir, aim.subtract(pos).normalize(), PULL_TURN)), speed);
            return;
        }
        // ---- Push ----
        Vec3 out = horizontal(aim.subtract(Vec3.atCenterOf(magnet)));
        if (rebound == 0) {
            if (pos.y - planeY > reboundHeight()) {
                return; // not yet: it falls as OMM sent it
            }
            Vec3 land = landing(pos, v, planeY);
            double radius = Config.MAGNET_BLOCK_PUSH_METEOR_RADIUS.get();
            if (land == null || horizontal(land.subtract(Vec3.atCenterOf(magnet))).lengthSqr() > radius * radius) {
                data.putByte(NBT_MODE, MODE_NONE); // already lands outside: it keeps its own path, claimed by no other block
                return;
            }
            // the soft rebound: slower, up and away from the block
            Vec3 bounce = out.scale(0.6D).add(0.0D, 0.25D, 0.0D);
            setHeading(m, bounce.normalize(), speed * 0.6D);
            m.accelerationPower *= 0.5D;
            data.putBoolean(NBT_SLOWED, true);
            data.putInt(NBT_REBOUND, REBOUND_TICKS);
            data.putInt(NBT_REBOUND_AGE, 0);
            level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 24, 1.2D, 1.2D, 1.2D, 0.08D);
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 4.0F, 0.6F);
            return;
        }
        int age = data.getInt(NBT_REBOUND_AGE) + 2;
        data.putInt(NBT_REBOUND_AGE, age);
        Vec3 toAim = aim.subtract(pos).normalize();
        if (pos.y - planeY > 200.0D || age > 200) {
            // guard: straight onto the aim, before it climbs towards OMM's y 2000 discard
            setHeading(m, keepDown(toAim), speed);
            return;
        }
        if (rebound > 0) {
            rebound = Math.max(0, rebound - 2);
            data.putInt(NBT_REBOUND, rebound == 0 ? -1 : rebound);
            // over the bounce, the heading swings gradually from up and out to down and out
            setHeading(m, turn(dir, out.add(0.0D, -1.0D, 0.0D).normalize(), BOUNCE_TURN), speed);
            return;
        }
        setHeading(m, turn(dir, toAim, FALL_TURN), speed);
    }

    /** Push: the height above the ground (or block) at which the bounce starts, scaled with the configured radius. */
    static double reboundHeight() {
        return Math.max(REBOUND_HEIGHT, Config.MAGNET_BLOCK_PUSH_METEOR_RADIUS.get() * REBOUND_HEIGHT_PER_RADIUS);
    }

    private static void decide(ServerLevel level, MeteorProjectileEntity m, CompoundTag data, Vec3 v, long now) {
        Vec3 pos = m.position();
        double groundY = m.groundLevel > level.getMinBuildHeight() ? m.groundLevel
                : level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(pos.x), Mth.floor(pos.z));
        Vec3 land = landing(pos, v, groundY);
        if (land == null) {
            return; // not falling yet: decided on a later step
        }
        byte mode = MODE_NONE;
        MagnetMeteorField.Charged c = MagnetMeteorField.pushCovering(level, land.x, land.z, now);
        if (c != null) {
            mode = MODE_PUSH;
        } else {
            c = MagnetMeteorField.nearestPull(level, land.x, land.z, now);
            if (c != null) {
                mode = MODE_PULL;
            }
        }
        if (c == null) {
            return; // nothing near its path (yet): checked again on the next step
        }
        // the ground over a buried block: the bounce and the aim work against what the meteor will actually hit
        double planeY = Math.max(c.pos().getY(), groundAt(level, land.x, land.z, groundY));
        if (pos.y - planeY < MIN_DECIDE_HEIGHT) {
            data.putByte(NBT_MODE, MODE_NONE);
            data.putString(NBT_DIM, level.dimension().location().toString());
            return;
        }
        Vec3 centre = Vec3.atCenterOf(c.pos());
        double aimX;
        double aimZ;
        if (mode == MODE_PULL) {
            double r = level.getRandom().nextDouble() * Config.MAGNET_BLOCK_PULL_METEOR_ACCURACY.get() * 0.5D;
            double a = level.getRandom().nextDouble() * Math.PI * 2.0D;
            aimX = centre.x + Math.cos(a) * r;
            aimZ = centre.z + Math.sin(a) * r;
            if (MagnetMeteorField.pushCovering(level, aimX, aimZ, now) != null
                    || MagnetMeteorField.pushCovering(level, centre.x, centre.z, now) != null) {
                return; // Push wins: never steer a meteor into a charged Push block's radius
            }
            planeY = Math.max(c.pos().getY(), groundAt(level, aimX, aimZ, c.pos().getY()));
        } else {
            Vec3 at = landing(pos, v, planeY);
            Vec3 out = at == null ? Vec3.ZERO : horizontal(at.subtract(centre));
            if (out.lengthSqr() < 1.0E-4D) {
                double a = level.getRandom().nextDouble() * Math.PI * 2.0D;
                out = new Vec3(Math.cos(a), 0.0D, Math.sin(a));
            }
            out = out.normalize();
            double d = Config.MAGNET_BLOCK_PUSH_METEOR_RADIUS.get() + PUSH_MARGIN;
            aimX = centre.x + out.x * d;
            aimZ = centre.z + out.z * d;
        }
        data.putByte(NBT_MODE, mode);
        data.putInt(NBT_X, c.pos().getX());
        data.putInt(NBT_Y, c.pos().getY());
        data.putInt(NBT_Z, c.pos().getZ());
        data.putDouble(NBT_AIM_X, aimX);
        data.putDouble(NBT_AIM_Z, aimZ);
        data.putDouble(NBT_PLANE, planeY);
        data.putString(NBT_DIM, level.dimension().location().toString());
    }

    /** The top of the ground at (x, z), or {@code fallback} when that chunk is not loaded. */
    private static double groundAt(ServerLevel level, double x, double z, double fallback) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) {
            return fallback;
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
    }

    /**
     * Called when a meteor joins a level, after its accelerationPower was set again (OMM does not save it): a meteor
     * saved during or after its Push bounce gets the bounce's halving back, so it falls as it would have unsaved.
     */
    public static void reapplyBounceSlowdown(MeteorProjectileEntity m) {
        if (m.getPersistentData().getBoolean(NBT_SLOWED)) {
            m.accelerationPower *= 0.5D;
        }
    }

    /** The level's id equals the stored one (no string built: this runs every 2 ticks for each decided meteor). */
    private static boolean sameLevel(ServerLevel level, String stored) {
        ResourceLocation id = level.dimension().location();
        String ns = id.getNamespace();
        String path = id.getPath();
        return stored.length() == ns.length() + 1 + path.length() && stored.startsWith(ns)
                && stored.charAt(ns.length()) == ':' && stored.endsWith(path);
    }

    /** Drops the stored choice and bounce, so the next step decides again. */
    private static void forget(MeteorProjectileEntity m, CompoundTag data) {
        if (data.getBoolean(NBT_SLOWED)) {
            m.accelerationPower *= 2.0D; // the bounce is over: back to its tuned acceleration
        }
        data.remove(NBT_SLOWED);
        data.remove(NBT_MODE);
        data.remove(NBT_PLANE);
        data.remove(NBT_DIM);
        data.remove(NBT_REBOUND);
        data.remove(NBT_REBOUND_AGE);
    }

    /** Where the straight path meets the plane y = planeY, or null when it is not falling. */
    static Vec3 landing(Vec3 pos, Vec3 v, double planeY) {
        if (v.y > -0.05D) {
            return null;
        }
        double t = (pos.y - planeY) / -v.y;
        if (t < 0.0D) {
            t = 0.0D;
        }
        return pos.add(v.scale(t));
    }

    private static Vec3 horizontal(Vec3 v) {
        Vec3 h = new Vec3(v.x, 0.0D, v.z);
        double l = h.length();
        return l < 1.0E-6D ? Vec3.ZERO : h.scale(1.0D / l);
    }

    /** Turns the unit vector {@code from} towards the unit vector {@code to} by at most {@code max} radians. */
    static Vec3 turn(Vec3 from, Vec3 to, double max) {
        double dot = Mth.clamp(from.dot(to), -1.0D, 1.0D);
        double angle = Math.acos(dot);
        if (angle <= max) {
            return to;
        }
        double s = Math.sin(angle);
        if (s < 1.0E-4D) {
            return to; // opposite: no defined plane, take the target
        }
        return from.scale(Math.sin(angle - max) / s).add(to.scale(Math.sin(max) / s)).normalize();
    }

    /** Keeps a steered heading pointing downwards (OMM meteors have no gravity to bring them back). */
    static Vec3 keepDown(Vec3 dir) {
        if (dir.y <= MIN_DOWN) {
            return dir;
        }
        Vec3 h = horizontal(dir);
        double hl = Math.sqrt(1.0D - MIN_DOWN * MIN_DOWN);
        return h == Vec3.ZERO ? new Vec3(0.0D, -1.0D, 0.0D) : new Vec3(h.x * hl, MIN_DOWN, h.z * hl);
    }

    private static void setHeading(MeteorProjectileEntity m, Vec3 dir, double speed) {
        m.setDeltaMovement(dir.scale(speed));
        m.hasImpulse = true;
    }
}
