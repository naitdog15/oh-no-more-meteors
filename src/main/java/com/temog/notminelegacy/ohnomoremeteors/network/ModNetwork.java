package com.temog.notminelegacy.ohnomoremeteors.network;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.meteor.MeteorVariant;
import com.temog.notminelegacy.ohnomoremeteors.meteor.SkyGlowKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * The add-on's network channel. Messages:
 * 0: which variant a falling Oh My, Meteors! meteor is, sent to a player when the meteor comes into their view (the
 * variant claim lives in server-only entity data), so the client can draw the variant's body texture and particles.
 * 1: a meteor-laser shot at a Komit Kitty (beam, flash and pop), sent to players near the shot.
 * 2: a sky-glow omen (target strength, ticks to get there, which SkyGlowKind), sent to players near a Komit Kitty shower.
 * 3: which other mod's registered variant look a falling meteor has (its claim string, ForeignVariantLooks), sent like 0.
 * 4: (client to server) the armour magnet picker asks for one armour piece's mode (slot 0-3, mode 0-2); checked on the
 * server in magnet.MagnetSwitching#handleRequest (2026-11-28, protocol 5).
 * 5: a player's magnet gear switched mode (entity id, slot kind 0 main / 1 off / 2-5 armour, mode), sent to that player
 * and everyone tracking them for the burst, the faint sound and the slot icon.
 * 6: a Veyrite decay zone's outline (zone id, min and max corner, state 0 active / 1 paused / 2 ended, the blocks decaying
 * right now), sent to the zone's owner only, for the outline and the tears (veyrite.DecayZones, 2026-11-28, protocol 6).
 * 7: a player's Veyrite resonance (block registry id, streak, speed multiplier, ticks it has left on the server before it fades), sent to that
 * player only, so the client mines at exactly the speed the server checks (veyrite.Resonance).
 */
public final class ModNetwork {

    private static final String PROTOCOL = "6";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            OhNoMoreMeteors.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(MeteorVariantMessage.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MeteorVariantMessage::encode)
                .decoder(MeteorVariantMessage::decode)
                .consumerMainThread(MeteorVariantMessage::handle)
                .add();
        CHANNEL.messageBuilder(KittyShotMessage.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(KittyShotMessage::encode)
                .decoder(KittyShotMessage::decode)
                .consumerMainThread(KittyShotMessage::handle)
                .add();
        CHANNEL.messageBuilder(KittySkyMessage.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(KittySkyMessage::encode)
                .decoder(KittySkyMessage::decode)
                .consumerMainThread(KittySkyMessage::handle)
                .add();
        CHANNEL.messageBuilder(ForeignVariantMessage.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ForeignVariantMessage::encode)
                .decoder(ForeignVariantMessage::decode)
                .consumerMainThread(ForeignVariantMessage::handle)
                .add();
        CHANNEL.messageBuilder(MagnetModeRequest.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MagnetModeRequest::encode)
                .decoder(MagnetModeRequest::decode)
                .consumerMainThread(MagnetModeRequest::handle)
                .add();
        CHANNEL.messageBuilder(MagnetSwitchFx.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MagnetSwitchFx::encode)
                .decoder(MagnetSwitchFx::decode)
                .consumerMainThread(MagnetSwitchFx::handle)
                .add();
        CHANNEL.messageBuilder(DecayZoneSync.class, 6, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DecayZoneSync::encode)
                .decoder(DecayZoneSync::decode)
                .consumerMainThread(DecayZoneSync::handle)
                .add();
        CHANNEL.messageBuilder(ResonanceSync.class, 7, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ResonanceSync::encode)
                .decoder(ResonanceSync::decode)
                .consumerMainThread(ResonanceSync::handle)
                .add();
    }

    /** Tells a player and everyone tracking them that one of their magnet pieces switched (slotKind: 0 main, 1 off, 2-5 armour). */
    public static void sendMagnetSwitch(ServerPlayer player, byte slotKind, com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode mode) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new MagnetSwitchFx(player.getId(), slotKind, mode.id()));
    }

    /** Client: asks the server to set one armour piece's magnet mode (slot 0 head .. 3 feet, mode 0 off, 1 pull, 2 push). */
    public static void requestArmourMode(int slot, int mode) {
        CHANNEL.sendToServer(new MagnetModeRequest((byte) slot, (byte) mode));
    }

    /** Armour slot index 0-3 + wanted mode 0-2. 2 bytes. The server checks both (and everything else) before use. */
    public record MagnetModeRequest(byte slot, byte mode) {
        static void encode(MagnetModeRequest m, FriendlyByteBuf buf) {
            buf.writeByte(m.slot);
            buf.writeByte(m.mode);
        }

        static MagnetModeRequest decode(FriendlyByteBuf buf) {
            return new MagnetModeRequest(buf.readByte(), buf.readByte());
        }

        static void handle(MagnetModeRequest m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer sender = ctx.get().getSender();
            if (sender != null) {
                try {
                    com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetSwitching.handleRequest(sender, m.slot, m.mode);
                } catch (RuntimeException ex) {
                    OhNoMoreMeteors.LOGGER.debug("[ohnomoremeteors] Ignored a bad magnet mode request from {}", sender.getGameProfile().getName(), ex);
                }
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** Entity id + slot kind (0 main, 1 off, 2-5 armour head..feet) + new mode. */
    public record MagnetSwitchFx(int entityId, byte slotKind, byte mode) {
        static void encode(MagnetSwitchFx m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
            buf.writeByte(m.slotKind);
            buf.writeByte(m.mode);
        }

        static MagnetSwitchFx decode(FriendlyByteBuf buf) {
            return new MagnetSwitchFx(buf.readVarInt(), buf.readByte(), buf.readByte());
        }

        static void handle(MagnetSwitchFx m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.temog.notminelegacy.ohnomoremeteors.client.MagnetClientFx.onSwitch(m.entityId, m.slotKind, m.mode));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Most decaying positions message 6 carries (config decayConcurrent is at most 8). */
    public static final int MAX_DECAY_ACTIVE = 16;

    /** Sends a decay zone's outline and decaying blocks to its owner (state 0 active, 1 paused, 2 ended). */
    public static void sendDecayZone(ServerPlayer owner, DecayZoneSync message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> owner), message);
    }

    /** Sends a player their own resonance (block registry id, streak 0 = none, the server's multiplier, ticks it has left on the server). */
    public static void sendResonance(ServerPlayer player, int blockId, int streak, float multiplier, int idleTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ResonanceSync(blockId, (byte) Math.min(streak, 127), multiplier, idleTicks));
    }

    /** Zone id + box corners + state + the packed positions (BlockPos#asLong) decaying right now. */
    public record DecayZoneSync(java.util.UUID zoneId, BlockPos min, BlockPos max, byte state, long[] active) {
        static void encode(DecayZoneSync m, FriendlyByteBuf buf) {
            buf.writeUUID(m.zoneId);
            buf.writeBlockPos(m.min);
            buf.writeBlockPos(m.max);
            buf.writeByte(m.state);
            int count = Math.min(m.active.length, MAX_DECAY_ACTIVE);
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                buf.writeLong(m.active[i]);
            }
        }

        static DecayZoneSync decode(FriendlyByteBuf buf) {
            java.util.UUID id = buf.readUUID();
            BlockPos min = buf.readBlockPos();
            BlockPos max = buf.readBlockPos();
            byte state = buf.readByte();
            int count = buf.readVarInt();
            if (count < 0 || count > MAX_DECAY_ACTIVE) {
                throw new io.netty.handler.codec.DecoderException("Bad decay zone position count " + count);
            }
            long[] active = new long[count];
            for (int i = 0; i < count; i++) {
                active[i] = buf.readLong();
            }
            return new DecayZoneSync(id, min, max, state, active);
        }

        static void handle(DecayZoneSync m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.temog.notminelegacy.ohnomoremeteors.client.DecayZoneRenderer.onSync(m.zoneId, m.min, m.max, m.state, m.active));
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * Block registry id + streak (0 = no resonance) + the server's speed multiplier (so a client with other config
     * values never mines faster than the server allows) + ticks the streak has left on the server without another break.
     */
    public record ResonanceSync(int blockId, byte streak, float multiplier, int idleTicks) {
        static void encode(ResonanceSync m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.blockId);
            buf.writeByte(m.streak);
            buf.writeFloat(m.multiplier);
            buf.writeVarInt(m.idleTicks);
        }

        static ResonanceSync decode(FriendlyByteBuf buf) {
            return new ResonanceSync(buf.readVarInt(), buf.readByte(), buf.readFloat(), buf.readVarInt());
        }

        static void handle(ResonanceSync m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.temog.notminelegacy.ohnomoremeteors.client.ResonanceClient.onSync(m.blockId, m.streak, m.multiplier, m.idleTicks));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Tells one player the claim of another mod's registered variant on a meteor (the client checks it again). */
    public static void sendForeignVariant(ServerPlayer player, int entityId, String claim) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ForeignVariantMessage(entityId, claim));
    }

    /** Entity id + another mod's claim string (at most {@link #MAX_CLAIM_LENGTH} characters). */
    public record ForeignVariantMessage(int entityId, String claim) {
        static void encode(ForeignVariantMessage m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
            buf.writeUtf(m.claim, MAX_CLAIM_LENGTH);
        }

        static ForeignVariantMessage decode(FriendlyByteBuf buf) {
            return new ForeignVariantMessage(buf.readVarInt(), buf.readUtf(MAX_CLAIM_LENGTH));
        }

        static void handle(ForeignVariantMessage m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.temog.notminelegacy.ohnomoremeteors.client.ClientMeteorVariants.applyForeign(m.entityId, m.claim));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Longest claim string message 3 carries. */
    public static final int MAX_CLAIM_LENGTH = 256;

    public static void sendVariant(ServerPlayer player, int entityId, MeteorVariant variant) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new MeteorVariantMessage(entityId, variant.ordinal()));
    }

    /**
     * Tells the players near a Komit Kitty that a laser shot it down. The beam starts at the top of the laser block.
     * Sent with PacketDistributor.NEAR around the kitty, so it reaches players who see either end of the beam and
     * never asks the world for a chunk (TRACKING_CHUNK would call getChunkAt, which can load one).
     *
     * @param level    the level of the shot
     * @param laser    the laser block's position
     * @param target   where the kitty was shot
     * @param beam     false when the per-tick beam budget is used up: the client then draws only the flash and the pop
     * @param advanced true for the Advanced laser
     */
    public static void sendKittyShot(ServerLevel level, BlockPos laser, Vec3 target, boolean beam, boolean advanced) {
        double range = Config.KITTY_TRAIL_RANGE.get();
        byte flags = (byte) ((beam ? 1 : 0) | (advanced ? 2 : 0));
        KittyShotMessage message = new KittyShotMessage(
                laser.getX() + 0.5F, laser.getY() + 1.5F, laser.getZ() + 0.5F,
                (float) target.x, (float) target.y, (float) target.z, flags);
        CHANNEL.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(target.x, target.y, target.z, range, level.dimension())), message);
    }

    /** A sky-glow omen for one player (strength 0 fades it back). */
    public static void sendSkyOmen(ServerPlayer player, float strength, int rampTicks, SkyGlowKind kind) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new KittySkyMessage(strength, rampTicks, (byte) kind.ordinal()));
    }

    /** Target omen strength (0..1), ticks to reach it, SkyGlowKind ordinal. 6-9 bytes. */
    public record KittySkyMessage(float strength, int rampTicks, byte kind) {
        static void encode(KittySkyMessage m, FriendlyByteBuf buf) {
            buf.writeFloat(m.strength);
            buf.writeVarInt(m.rampTicks);
            buf.writeByte(m.kind);
        }

        static KittySkyMessage decode(FriendlyByteBuf buf) {
            return new KittySkyMessage(buf.readFloat(), buf.readVarInt(), buf.readByte());
        }

        static void handle(KittySkyMessage m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.temog.notminelegacy.ohnomoremeteors.client.SkyGlow.receiveOmen(m.strength, m.rampTicks, m.kind));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Entity id + variant ordinal. */
    public record MeteorVariantMessage(int entityId, int variant) {
        static void encode(MeteorVariantMessage m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
            buf.writeByte(m.variant);
        }

        static MeteorVariantMessage decode(FriendlyByteBuf buf) {
            return new MeteorVariantMessage(buf.readVarInt(), buf.readByte());
        }

        static void handle(MeteorVariantMessage m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.temog.notminelegacy.ohnomoremeteors.client.ClientMeteorVariants.apply(m.entityId, m.variant));
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * A laser shot at a kitty: where the beam starts (the laser top), where the kitty was, and flags
     * (bit 0 = draw the beam, bit 1 = Advanced laser). 25 bytes.
     */
    public record KittyShotMessage(float fx, float fy, float fz, float tx, float ty, float tz, byte flags) {
        static void encode(KittyShotMessage m, FriendlyByteBuf buf) {
            buf.writeFloat(m.fx);
            buf.writeFloat(m.fy);
            buf.writeFloat(m.fz);
            buf.writeFloat(m.tx);
            buf.writeFloat(m.ty);
            buf.writeFloat(m.tz);
            buf.writeByte(m.flags);
        }

        static KittyShotMessage decode(FriendlyByteBuf buf) {
            return new KittyShotMessage(buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte());
        }

        static void handle(KittyShotMessage m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.temog.notminelegacy.ohnomoremeteors.client.KittyClientEffects.shot(
                            m.fx, m.fy, m.fz, m.tx, m.ty, m.tz, (m.flags & 1) != 0, (m.flags & 2) != 0));
            ctx.get().setPacketHandled(true);
        }
    }
}
