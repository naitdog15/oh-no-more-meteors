package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.VeyriteGear;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Veyrite Decay Resonance, the zone half (server only; the click handling is in {@link DecayCorners}, the streak in
 * {@link Resonance}).
 *
 * A Veyrite pickaxe, axe, shovel or hoe marks a box (two sneak + right-clicks). The blocks inside that the tool can
 * properly mine (no block entities, no fluids, nothing in {@code #ohnomoremeteors:decay_immune}) then decay a few at a
 * time, from both corners inward, and drop into the owner's inventory as if the owner had mined them with the tool
 * (Fortune and Silk Touch apply; one durability per block; protection is checked through a {@link BlockEvent.BreakEvent}
 * per block). Zones live in memory only: a server stop, the owner leaving, dying or changing dimension, or the tool
 * leaving the owner's inventory ends them. A zone pauses while its owner is too far away or its next block is in an
 * unloaded chunk; nothing here ever loads a chunk. Hand-mining any block a live zone still owns makes the zone
 * collapse: the rest stays in place and a poison cloud bursts out.
 *
 * The tool carries the zone id ({@link #TOOL_KEY}, a UUID int array) while its zone runs; a copy of the tag (creative
 * middle click, /give) can never start or keep a second zone, because a zone is looked up by id and must be alive and
 * owned by the player who holds the tool. Stale tags are removed from the holder's inventory once a second.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DecayZones {

    /** Tool NBT key: the id of the zone this tool is running. */
    public static final String TOOL_KEY = "ohnomoremeteors:decay_zone";
    /** Blocks a zone never touches (bedrock, wither-immune blocks, spawners, reinforced deepslate; packs can add more). */
    public static final TagKey<Block> DECAY_IMMUNE = BlockTags.create(OhNoMoreMeteors.id("decay_immune"));

    /** Breaker ids for the crack overlay. Negative, so they never match a player's entity id. */
    private static final int FIRST_BREAKER_ID = -10_000_000;
    private static int nextBreakerId = FIRST_BREAKER_ID;

    /** > 0 while this mod posts a zone's own BreakEvent (its listeners skip those). */
    private static int syntheticDepth;

    static final class LevelZones {
        final List<DecayZone> zones = new ArrayList<>();
        /** Every position a live zone still owns (queued or decaying), packed with BlockPos#asLong. */
        final Long2ObjectOpenHashMap<DecayZone> index = new Long2ObjectOpenHashMap<>();
    }

    private static final Map<ResourceKey<Level>, LevelZones> LEVELS = new HashMap<>();
    /** Live (not ended) zones by id, across all dimensions. */
    private static final Map<UUID, DecayZone> LIVE = new HashMap<>();

    private DecayZones() {
    }

    // ---------------------------------------------------------------- rules

    /** True when this tool can decay this block: the same rule is used to select a zone and again before each block. */
    public static boolean decayable(Level level, BlockPos pos, BlockState state, ItemStack tool) {
        return !state.isAir()
                && !state.hasBlockEntity()
                && state.getFluidState().isEmpty()
                && state.getDestroySpeed(level, pos) >= 0.0F
                && !state.is(DECAY_IMMUNE)
                // Two-block plants drop their own loot in playerWillDestroy: decaying them would roll drops twice.
                && !(state.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock)
                && tool.isCorrectToolForDrops(state);
    }

    /** The zone id on a tool, or null. */
    public static UUID toolZone(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID(TOOL_KEY) ? tag.getUUID(TOOL_KEY) : null;
    }

    /** True when the tool's zone id names a live zone. */
    public static boolean hasLiveZone(ItemStack stack) {
        UUID id = toolZone(stack);
        return id != null && LIVE.containsKey(id);
    }

    static void tagTool(ItemStack tool, UUID zoneId) {
        tool.getOrCreateTag().putUUID(TOOL_KEY, zoneId);
    }

    /** Removes the zone id, and the whole tag when nothing else is left in it. */
    static void stripTool(ItemStack tool) {
        CompoundTag tag = tool.getTag();
        if (tag != null && tag.contains(TOOL_KEY)) {
            tag.remove(TOOL_KEY);
            if (tag.isEmpty()) {
                tool.setTag(null);
            }
        }
    }

    /** Removes this zone id from every stack in the owner's inventory and on their cursor (copies included). */
    static void stripAll(ServerPlayer owner, UUID zoneId) {
        Inventory inventory = owner.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.hasTag() && zoneId.equals(toolZone(stack))) {
                stripTool(stack);
            }
        }
        ItemStack carried = owner.containerMenu.getCarried();
        if (!carried.isEmpty() && carried.hasTag() && zoneId.equals(toolZone(carried))) {
            stripTool(carried);
        }
    }

    /**
     * The live Veyrite tool carrying this zone id in the owner's inventory (41 slots) or on their cursor, or EMPTY.
     * Only a Veyrite tool counts, so a zone id copied onto another item (commands) cannot run the zone.
     */
    static ItemStack findTool(ServerPlayer owner, UUID zoneId) {
        Inventory inventory = owner.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (isZoneTool(stack, zoneId)) {
                return stack;
            }
        }
        ItemStack carried = owner.containerMenu.getCarried();
        if (isZoneTool(carried, zoneId)) {
            return carried; // moving the tool between slots does not end the zone
        }
        return ItemStack.EMPTY;
    }

    private static boolean isZoneTool(ItemStack stack, UUID zoneId) {
        return !stack.isEmpty() && stack.hasTag() && zoneId.equals(toolZone(stack)) && VeyriteGear.isVeyriteTool(stack);
    }

    static int nextBreakerId() {
        int id = nextBreakerId--;
        if (nextBreakerId < Integer.MIN_VALUE + 1024) {
            nextBreakerId = FIRST_BREAKER_ID;
        }
        return id;
    }

    /** Posts one of this mod's own BreakEvents; the collapse and resonance listeners ignore it. */
    public static void postSynthetic(Event event) {
        syntheticDepth++;
        try {
            MinecraftForge.EVENT_BUS.post(event);
        } finally {
            syntheticDepth--;
        }
    }

    /** True while a zone's own BreakEvent is being posted. */
    public static boolean postingSynthetic() {
        return syntheticDepth > 0;
    }

    static LevelZones zonesOf(ServerLevel level) {
        return LEVELS.computeIfAbsent(level.dimension(), k -> new LevelZones());
    }

    /** Number of live zones in this level. */
    public static int liveCount(ServerLevel level) {
        LevelZones lz = LEVELS.get(level.dimension());
        if (lz == null) {
            return 0;
        }
        int n = 0;
        for (DecayZone zone : lz.zones) {
            if (!zone.ended() || zone.hasPendingClouds()) {
                n++;
            }
        }
        return n;
    }

    /**
     * Number of zones this player owns (all dimensions): live ones, and ended ones that still have clouds to spawn
     * (S5-01: tossing the tool must not free the limit while its clouds are pending).
     */
    public static int ownedBy(UUID owner) {
        int n = 0;
        for (LevelZones lz : LEVELS.values()) {
            for (DecayZone zone : lz.zones) {
                if (zone.ownerId.equals(owner) && (!zone.ended() || zone.hasPendingClouds())) {
                    n++;
                }
            }
        }
        return n;
    }

    /** A block a zone will decay: where, and which block it was when the zone was marked. Public for the gametests. */
    public record Target(BlockPos pos, Block block) {
    }

    /**
     * The blocks of the box [a, b] this tool can decay, not already owned by another zone, ordered from both corners
     * inward (distance to the nearer corner plus a little seeded noise, so two fronts meet in the middle). Changes
     * nothing (public so the gametests can check the selection rule).
     */
    public static List<Target> select(ServerLevel level, BlockPos a, BlockPos b, ItemStack tool, long seed) {
        LevelZones lz = zonesOf(level);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        RandomSource random = RandomSource.create(seed);
        List<Target> targets = new ArrayList<>();
        Map<Target, Double> keys = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (!level.isLoaded(p) || lz.index.containsKey(p.asLong())) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            if (!decayable(level, p, state, tool)) {
                continue;
            }
            BlockPos pos = p.immutable();
            Target target = new Target(pos, state.getBlock());
            double key = Math.min(Math.sqrt(pos.distSqr(a)), Math.sqrt(pos.distSqr(b))) + random.nextDouble() * 0.75D;
            keys.put(target, key);
            targets.add(target);
        }
        targets.sort(Comparator.comparingDouble(keys::get));
        return targets;
    }

    /** Starts a zone (all checks done by the caller) and tags the tool with its id. */
    static DecayZone create(ServerPlayer owner, ItemStack tool, BlockPos a, BlockPos b, List<Target> targets, UUID id) {
        ServerLevel level = owner.serverLevel();
        LevelZones lz = zonesOf(level);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        DecayZone zone = new DecayZone(id, owner.getUUID(), level, min, max, targets, lz.index);
        for (Target t : targets) {
            lz.index.put(t.pos().asLong(), zone);
        }
        lz.zones.add(zone);
        LIVE.put(id, zone);
        tagTool(tool, id);
        return zone;
    }

    /** Called by a zone when it ends. */
    static void forget(DecayZone zone) {
        LIVE.remove(zone.id, zone);
    }

    // ---------------------------------------------------------------- events

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        LevelZones lz = LEVELS.get(level.dimension());
        if (lz == null || lz.zones.isEmpty()) {
            return;
        }
        for (DecayZone zone : List.copyOf(lz.zones)) {
            boolean remove;
            try {
                remove = zone.tick();
            } catch (RuntimeException ex) {
                OhNoMoreMeteors.LOGGER.error("[ohnomoremeteors] A Veyrite decay zone failed and was ended", ex);
                zone.endQuietly();
                remove = true;
            }
            if (remove) {
                lz.zones.remove(zone);
            }
        }
    }

    /** Hand-mining (or any other player break) of a block a live zone still owns: that zone collapses. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (postingSynthetic() || !(event.getLevel() instanceof ServerLevel level)
                || event.getPlayer() instanceof net.minecraftforge.common.util.FakePlayer) {
            return; // machines (and permission checks posted with fake players) do not collapse a zone; the zone
                    // just finds that block gone and skips it
        }
        LevelZones lz = LEVELS.get(level.dimension());
        if (lz == null || lz.index.isEmpty()) {
            return;
        }
        DecayZone zone = lz.index.get(event.getPos().asLong());
        if (zone != null && !zone.ended()) {
            zone.collapse(event.getPos());
        }
    }

    /** Once a second per player: removes zone ids of zones that are gone (or not this player's) from their tools. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || (player.tickCount + player.getId()) % 20 != 0) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            cleanTag(player, inventory.getItem(i));
        }
        cleanTag(player, player.containerMenu.getCarried());
    }

    private static void cleanTag(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return;
        }
        UUID id = toolZone(stack);
        if (id == null) {
            return;
        }
        DecayZone zone = LIVE.get(id);
        if (zone == null || !zone.ownerId.equals(player.getUUID()) || !VeyriteGear.isVeyriteTool(stack)) {
            stripTool(stack);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            LevelZones lz = LEVELS.remove(level.dimension());
            if (lz != null) {
                for (DecayZone zone : lz.zones) {
                    zone.endQuietly();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LEVELS.clear();
        LIVE.clear();
        nextBreakerId = FIRST_BREAKER_ID;
        syntheticDepth = 0;
    }

    /** True when the config allows the tool abilities (false if the config is not loaded yet). */
    static boolean enabled() {
        try {
            return Config.VEYRITE_TOOL_ABILITIES.get();
        } catch (IllegalStateException ex) {
            return false;
        }
    }
}
