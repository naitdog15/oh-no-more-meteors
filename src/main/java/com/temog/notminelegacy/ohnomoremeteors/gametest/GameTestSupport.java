package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.UUID;

/**
 * Shared bits of this mod's gametests (package {@code gametest}; build stage S7).
 *
 * The tests are only registered when Forge's gametests are enabled (a dev run with the
 * {@code forge.enabledGameTestNamespaces} property this build.gradle sets for runClient / runServer); a released jar
 * never loads these classes. They use the template {@code ohnomoremeteors:platform} (8 x 6 x 8 air with a stone floor
 * on its bottom layer). Every test builds what it needs itself from relative y = 2 up, so it does not depend on where
 * that floor ends up.
 *
 * Test names are not prefixed with the class name (template prefix off), so every method name starts with its topic.
 */
final class GameTestSupport {

    /** Template of every test in this package: data/ohnomoremeteors/structures/platform.nbt. */
    static final String TEMPLATE = "platform";

    private GameTestSupport() {
    }

    /** Sets a block without neighbour updates (flag 2: clients only), so nothing reacts to the build order. */
    static void quietSet(GameTestHelper h, BlockPos relative, BlockState state) {
        h.getLevel().setBlock(h.absolutePos(relative), state, Block.UPDATE_CLIENTS);
    }

    /** Drops every scheduled block tick inside the test box (Oh My, Meteors! schedules rock cooling on placement). */
    static void clearScheduledTicks(GameTestHelper h, BlockPos fromRelative, BlockPos toRelative) {
        ServerLevel level = h.getLevel();
        level.getBlockTicks().clearArea(BoundingBox.fromCorners(h.absolutePos(fromRelative), h.absolutePos(toRelative)));
    }

    /** Puts a full armour set (helmet, chestplate, leggings, boots, as ModItems lists them) on a mob. */
    static void wear(Mob mob, List<RegistryObject<net.minecraft.world.item.Item>> set, int pieces) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < pieces && i < slots.length; i++) {
            mob.setItemSlot(slots[i], new ItemStack(set.get(i).get()));
        }
    }

    /**
     * A real, listed survival player for tests that need one (DecayZone looks its owner up in the player list, and
     * FakePlayers are ignored by the corner clicks). Vanilla's {@code makeMockServerPlayerInLevel} cannot be used under
     * Forge: its Connection has no channel and Forge's {@code NetworkFilters.injectIfNecessary} reads the channel
     * pipeline during {@code placeNewPlayer}. Here the Connection gets a Netty {@link EmbeddedChannel}, so everything
     * sent to the player is just kept in that channel (released by {@link #logout}). The player is not ticked by a
     * network connection: no PlayerTickEvent, no effect ticking, no gravity. Always call {@link #logout} afterwards.
     */
    static TestPlayer onlinePlayer(GameTestHelper h, String name) {
        MinecraftServer server = h.getLevel().getServer();
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        ServerPlayer player = new ServerPlayer(server, h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        server.getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        return new TestPlayer(player, channel);
    }

    /** Removes a player made by {@link #onlinePlayer} from the server and drops what was sent to it. */
    static void logout(TestPlayer test) {
        MinecraftServer server = test.player().getServer();
        if (server != null && server.getPlayerList().getPlayer(test.player().getUUID()) == test.player()) {
            server.getPlayerList().remove(test.player());
        }
        test.channel().finishAndReleaseAll();
    }

    record TestPlayer(ServerPlayer player, EmbeddedChannel channel) {
    }
}
