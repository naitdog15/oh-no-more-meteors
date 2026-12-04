package com.temog.notminelegacy.ohnomoremeteors.veyrite;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.network.ModNetwork;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModSounds;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * One Veyrite decay zone (server only, in memory, never saved). Ticked by {@link DecayZones} once per level tick.
 *
 * Each tick: the owner must be online, alive, in this dimension and not a spectator, and the tool carrying this zone's
 * id must be in their inventory (or on their cursor), or the zone ends. While the owner is further than
 * {@code decayMaxOwnerDistance} from the centre, or a block it needs is in an unloaded chunk, it pauses (the crack
 * overlays are cleared and come back on resume). Otherwise at most {@code decayConcurrent} blocks decay at once; each
 * takes {@code decayBaseTicks * clamp(hardness / 1.5, 0.5, 4) * (1 + blocks / decaySizeSlowdown) / resonance} ticks and
 * shows vanilla crack stages under its own negative breaker id.
 */
final class DecayZone {

    enum State { ACTIVE, PAUSED, ENDED }

    enum EndReason {
        /** Every block decayed (or was skipped). */
        DONE("ended"),
        /** The tool left the owner's inventory or broke. */
        STOPPED("stopped"),
        /** A player broke one of the zone's blocks. */
        COLLAPSED("collapsed"),
        /** Owner gone, dead, in another dimension, config off, level unload: no message. */
        QUIET(null);

        final String messageKey;

        EndReason(String messageKey) {
            this.messageKey = messageKey;
        }
    }

    private static final class Active {
        final BlockPos pos;
        final Block block;
        final int breakerId;
        final int duration;
        int elapsed;
        int lastStage = -1;

        Active(BlockPos pos, Block block, int breakerId, int duration) {
            this.pos = pos;
            this.block = block;
            this.breakerId = breakerId;
            this.duration = duration;
        }
    }

    private record PendingCloud(BlockPos pos, long at) {
    }

    final UUID id;
    final UUID ownerId;
    final ServerLevel level;
    final BlockPos min;
    final BlockPos max;
    private final Vec3 centre;
    private final int total;
    private final ArrayDeque<DecayZones.Target> queue;
    private final Long2ObjectOpenHashMap<DecayZone> index;
    private final List<Active> active = new ArrayList<>();
    private final List<PendingCloud> pendingClouds = new ArrayList<>();
    private final List<AreaEffectCloud> clouds = new ArrayList<>();
    private State state = State.ACTIVE;
    /** True while paused because the owner is too far (the resume margin only applies to that pause). */
    private boolean pausedForDistance;
    /** Game time the current pause began, and the ticks of earlier pauses (never reset on resume: no pause / resume cycling). */
    private long pausedAt;
    private long pausedTicks;
    private boolean syncDirty = true;

    DecayZone(UUID id, UUID ownerId, ServerLevel level, BlockPos min, BlockPos max, List<DecayZones.Target> targets,
              Long2ObjectOpenHashMap<DecayZone> index) {
        this.id = id;
        this.ownerId = ownerId;
        this.level = level;
        this.min = min;
        this.max = max;
        this.centre = new Vec3((min.getX() + max.getX() + 1) / 2.0D, (min.getY() + max.getY() + 1) / 2.0D, (min.getZ() + max.getZ() + 1) / 2.0D);
        this.total = targets.size();
        this.queue = new ArrayDeque<>(targets);
        this.index = index;
    }

    boolean ended() {
        return state == State.ENDED;
    }

    /** True while an ended zone still has clouds waiting to spawn (it stays counted in the zone limits, S5-01). */
    boolean hasPendingClouds() {
        return !pendingClouds.isEmpty();
    }

    int total() {
        return total;
    }

    /** One level tick. Returns true when the zone can be dropped (ended and no cloud left to spawn). */
    boolean tick() {
        long now = level.getGameTime();
        tickClouds(now);
        if (state == State.ENDED) {
            return pendingClouds.isEmpty();
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null || !owner.isAlive() || owner.level() != level || owner.isSpectator() || !DecayZones.enabled()) {
            end(EndReason.QUIET, owner);
            return pendingClouds.isEmpty();
        }
        ItemStack tool = DecayZones.findTool(owner, id);
        if (tool.isEmpty()) {
            end(EndReason.STOPPED, owner);
            return pendingClouds.isEmpty();
        }
        // Pauses beyond decayMaxOwnerDistance, resumes 2 blocks inside it (no pause / resume flicker at the edge).
        double maxDistance = Config.DECAY_MAX_OWNER_DISTANCE.get() - (state == State.PAUSED && pausedForDistance ? 2.0D : 0.0D);
        boolean far = owner.position().distanceToSqr(centre) > maxDistance * maxDistance;
        if (far || !loadedAhead()) {
            if (state != State.PAUSED) {
                pause(owner, far);
            } else if (far && !pausedForDistance) {
                pausedForDistance = true; // paused for a chunk first, then the owner walked away
                owner.displayClientMessage(Component.translatable("message.ohnomoremeteors.decay.paused"), true);
            }
            int timeout = Config.DECAY_PAUSED_TIMEOUT_TICKS.get();
            if (timeout > 0 && pausedTicks + (now - pausedAt) > timeout) {
                end(EndReason.STOPPED, owner); // paused too long in total: the zone does not wait forever
                return pendingClouds.isEmpty();
            }
            return false;
        }
        if (state == State.PAUSED) {
            pausedTicks += now - pausedAt;
            state = State.ACTIVE; // the crack stages are sent again below (lastStage was reset)
            syncDirty = true;
        }

        for (Active a : List.copyOf(active)) {
            a.elapsed++;
            if (a.elapsed >= a.duration) {
                level.destroyBlockProgress(a.breakerId, a.pos, -1);
                active.remove(a);
                syncDirty = true;
                finish(owner, tool, a);
                if (state == State.ENDED || tool.isEmpty()) {
                    break; // a broken tool ends the zone on the next tick
                }
            } else {
                int stage = Math.min(9, a.elapsed * 10 / a.duration);
                if (stage != a.lastStage) {
                    a.lastStage = stage;
                    level.destroyBlockProgress(a.breakerId, a.pos, stage);
                }
            }
        }
        if (state == State.ENDED) {
            return pendingClouds.isEmpty();
        }

        int concurrent = Config.DECAY_CONCURRENT.get();
        while (!tool.isEmpty() && active.size() < concurrent && !queue.isEmpty()) {
            DecayZones.Target next = queue.peekFirst();
            if (!level.isLoaded(next.pos())) {
                break; // paused on the next tick
            }
            queue.pollFirst();
            BlockState current = level.getBlockState(next.pos());
            if (!current.is(next.block()) || !DecayZones.decayable(level, next.pos(), current, tool)) {
                unindex(next.pos()); // changed since the zone was marked: left alone
                continue;
            }
            start(owner, next, current);
        }
        if (active.isEmpty() && queue.isEmpty()) {
            end(EndReason.DONE, owner);
            return pendingClouds.isEmpty();
        }
        if (syncDirty) {
            sync(owner);
        }
        return false;
    }

    private boolean loadedAhead() {
        for (Active a : active) {
            if (!level.isLoaded(a.pos)) {
                return false;
            }
        }
        DecayZones.Target next = queue.peekFirst();
        return next == null || active.size() >= Config.DECAY_CONCURRENT.get() || level.isLoaded(next.pos());
    }

    private void start(ServerPlayer owner, DecayZones.Target target, BlockState state) {
        float hardness = state.getDestroySpeed(level, target.pos());
        double hardFactor = Mth.clamp(hardness / 1.5D, 0.5D, 4.0D);
        double sizeFactor = 1.0D + total / (double) Config.DECAY_SIZE_SLOWDOWN.get();
        double resonance = Resonance.multiplier(owner, state.getBlock());
        int duration = Math.max(1, (int) Math.round(Config.DECAY_BASE_TICKS.get() * hardFactor * sizeFactor / resonance));
        active.add(new Active(target.pos(), target.block(), DecayZones.nextBreakerId(), duration));
        syncDirty = true;
    }

    /** One block is done decaying: check it again, then break it for the owner with the tool. */
    private void finish(ServerPlayer owner, ItemStack tool, Active a) {
        BlockPos pos = a.pos;
        unindex(pos);
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(a.block) || !DecayZones.decayable(level, pos, state, tool)) {
            return;
        }
        // Spawn protection, world border, adventure / spectator mode (BreakEvent alone covers none of these).
        if (!level.mayInteract(owner, pos) || owner.blockActionRestricted(level, pos, owner.gameMode.getGameModeForPlayer())) {
            return;
        }
        // Claims and other protection mods: the same event a hand break posts. Its XP is worked out from the zone's
        // tool, not from whatever the owner holds right now.
        int fortune = tool.getEnchantmentLevel(Enchantments.BLOCK_FORTUNE);
        int silk = tool.getEnchantmentLevel(Enchantments.SILK_TOUCH);
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, state, owner);
        event.setExpToDrop(state.getExpDrop(level, level.random, pos, fortune, silk));
        // S5-02: claim mods read the owner's held item during the event, so the zone tool is in the main hand for it
        // and for the harvest check (as if the owner mined with it); the held item is back before drops and removal.
        boolean harvestable = withToolInMainHand(owner, tool, () -> {
            DecayZones.postSynthetic(event);
            if (event.isCanceled()) {
                return false;
            }
            BlockState now = level.getBlockState(pos); // a listener may have changed it
            if (!now.is(a.block) || !DecayZones.decayable(level, pos, now, tool)) {
                return false;
            }
            return now.canHarvestBlock(level, pos, owner);
        });
        if (!harvestable) {
            return;
        }
        // A listener may have taken the tool out of the owner's hands during the event: this block is not broken, and the
        // zone ends on the next tick (findTool no longer finds it).
        if (DecayZones.findTool(owner, id) != tool) {
            return;
        }
        state = level.getBlockState(pos);
        if (owner.getAbilities().instabuild) {
            // A creative owner's zone mirrors a vanilla creative break: the block is removed (playerWillDestroy runs inside
            // onDestroyedByPlayer, which also angers piglins as a hand break would), with no drops, XP, spawnAfterBreak,
            // durability, mined stat, exhaustion, Resonance or clouds.
            if (state.onDestroyedByPlayer(level, pos, owner, false, level.getFluidState(pos))) {
                state.getBlock().destroy(level, pos, state);
            }
            return;
        }
        int xp = event.getExpToDrop();
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, owner, tool);
        // The player-aware removal hook (as a hand break), so blocks that veto onDestroyedByPlayer keep their veto (Forge's default also runs playerWillDestroy).
        if (!state.onDestroyedByPlayer(level, pos, owner, true, level.getFluidState(pos))) {
            return; // nothing removed: nothing given
        }
        state.getBlock().destroy(level, pos, state);
        state.spawnAfterBreak(level, pos, tool, false); // silverfish from infested blocks; XP is given below
        if (level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            for (ItemStack drop : drops) {
                give(owner, drop);
            }
            if (xp > 0) {
                ExperienceOrb.award(level, owner.position(), xp);
            }
        }
        InteractionHand hand = owner.getMainHandItem() == tool ? InteractionHand.MAIN_HAND
                : owner.getOffhandItem() == tool ? InteractionHand.OFF_HAND : null;
        ItemStack before = tool.copy();
        tool.mineBlock(level, state, pos, owner); // 1 durability per block (none for instant blocks) + used stat
        if (tool.isEmpty() && hand != null) {
            ForgeEventFactory.onPlayerDestroyItem(owner, before, hand); // tool-replacement mods hear about it
        }
        owner.awardStat(Stats.BLOCK_MINED.get(state.getBlock()));
        owner.causeFoodExhaustion(0.005F);
        Resonance.feed(owner, state.getBlock());
        if (Config.DECAY_MAX_CLOUDS_PER_ZONE.get() > 0) {
            pendingClouds.add(new PendingCloud(pos, level.getGameTime() + Config.DECAY_CLOUD_DELAY_TICKS.get()));
        }
    }

    /**
     * Runs {@code action} with the zone tool in the owner's main hand. A true swap: the tool leaves the slot (or the
     * cursor) it was in, the held item takes its place, so the tool is never in two places while listeners run. Afterwards
     * the swap is undone only when both positions are still as the swap left them; otherwise whatever a listener did stays
     * (the zone then ends, as the tool is gone from where it was). A tool already in the main hand needs no swap; a tool
     * that cannot be found returns false. Used only for the BreakEvent post and the harvest check, never across drops,
     * removal or mineBlock.
     */
    private static boolean withToolInMainHand(ServerPlayer owner, ItemStack tool, java.util.function.BooleanSupplier action) {
        ItemStack held = owner.getMainHandItem();
        if (held == tool) {
            return action.getAsBoolean();
        }
        net.minecraft.world.entity.player.Inventory inventory = owner.getInventory();
        int selected = inventory.selected;
        int origin = -1;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i) == tool) {
                origin = i;
                break;
            }
        }
        boolean cursor = origin < 0 && owner.containerMenu.getCarried() == tool;
        if (origin < 0 && !cursor) {
            return false;
        }
        if (cursor) {
            owner.containerMenu.setCarried(held);
        } else {
            inventory.setItem(origin, held);
        }
        inventory.items.set(selected, tool);
        try {
            return action.getAsBoolean();
        } finally {
            boolean handIntact = inventory.items.get(selected) == tool;
            boolean originIntact = cursor ? owner.containerMenu.getCarried() == held : inventory.getItem(origin) == held;
            if (handIntact && originIntact) {
                inventory.items.set(selected, held);
                if (cursor) {
                    owner.containerMenu.setCarried(tool);
                } else {
                    inventory.setItem(origin, tool);
                }
            }
        }
    }

    /** Into the owner's inventory; what does not fit lands at their feet. */
    private void give(ServerPlayer owner, ItemStack drop) {
        if (drop.isEmpty()) {
            return;
        }
        owner.getInventory().add(drop);
        if (!drop.isEmpty()) {
            ItemEntity entity = new ItemEntity(level, owner.getX(), owner.getY(), owner.getZ(), drop);
            entity.setNoPickUpDelay();
            entity.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(entity);
        }
    }

    private void tickClouds(long now) {
        if (!clouds.isEmpty()) {
            clouds.removeIf(c -> c.isRemoved());
        }
        if (pendingClouds.isEmpty()) {
            return;
        }
        int maxClouds = Config.DECAY_MAX_CLOUDS_PER_ZONE.get();
        if (maxClouds <= 0 || !DecayZones.enabled()) {
            // Clouds or the tool abilities switched off: nothing is owed, live or ended zone alike, so the zone also stops
            // counting toward the limits (STOPPED, QUIET and DONE keep their pending clouds otherwise).
            pendingClouds.clear();
            return;
        }
        Iterator<PendingCloud> it = pendingClouds.iterator();
        while (it.hasNext()) {
            PendingCloud pending = it.next();
            if (now < pending.at()) {
                continue;
            }
            it.remove();
            if (clouds.size() < maxClouds && level.isLoaded(pending.pos())) {
                clouds.add(spawnCloud(pending.pos(), 0.75F, -0.005F, 40, 60));
            }
        }
    }

    /**
     * A small green Poison I cloud. Vanilla removes a cloud whose radius drops below 0.5, so the radius and its shrink
     * per tick are chosen to stay above that for the whole duration (SPEC's 0.6 / -0.01 would vanish after 10 ticks).
     */
    private AreaEffectCloud spawnCloud(BlockPos pos, float radius, float radiusPerTick, int duration, int poisonTicks) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        cloud.setRadius(radius);
        cloud.setDuration(duration);
        cloud.setWaitTime(5); // vanilla default is 20, which would leave a 40-tick cloud active for only 20 ticks
        cloud.setRadiusPerTick(radiusPerTick);
        cloud.setFixedColor(0x5BE36A);
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, poisonTicks, 0));
        cloud.setOwner(level.getServer().getPlayerList().getPlayer(ownerId));
        level.addFreshEntity(cloud);
        return cloud;
    }

    private void pause(ServerPlayer owner, boolean far) {
        state = State.PAUSED;
        pausedAt = level.getGameTime();
        pausedForDistance = far;
        for (Active a : active) {
            level.destroyBlockProgress(a.breakerId, a.pos, -1);
            a.lastStage = -1; // sent again on resume (the client also drops overlays not updated for 400 ticks)
        }
        sync(owner);
        if (far) {
            owner.displayClientMessage(Component.translatable("message.ohnomoremeteors.decay.paused"), true);
        }
    }

    /** A player broke one of this zone's blocks: everything left stays in place, and a poison cloud bursts out. */
    void collapse(BlockPos pos) {
        if (state == State.ENDED) {
            return;
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        end(EndReason.COLLAPSED, owner);
        if (Config.DECAY_MAX_CLOUDS_PER_ZONE.get() > 0 && level.isLoaded(pos)) {
            spawnCloud(pos.immutable(), 2.0F, -0.01F, 80, 80);
        }
        level.playSound(null, pos, ModSounds.VEYRITE_DECAY_COLLAPSE.get(), SoundSource.BLOCKS, 0.8F, 0.7F);
    }

    /** Ends without a message (level unload, error); the owner's outline is removed when they are still online. */
    void endQuietly() {
        ServerPlayer owner = null;
        try {
            owner = level.getServer().getPlayerList().getPlayer(ownerId);
        } catch (RuntimeException ignored) {
            // server shutting down
        }
        end(EndReason.QUIET, owner);
        pendingClouds.clear();
    }

    private void end(EndReason reason, ServerPlayer owner) {
        if (state == State.ENDED) {
            return;
        }
        state = State.ENDED;
        for (Active a : active) {
            level.destroyBlockProgress(a.breakerId, a.pos, -1);
            unindex(a.pos);
        }
        active.clear();
        for (DecayZones.Target t : queue) {
            unindex(t.pos());
        }
        queue.clear();
        DecayZones.forget(this);
        if (owner != null) {
            DecayZones.stripAll(owner, id);
            sync(owner);
            if (reason.messageKey != null) {
                owner.displayClientMessage(Component.translatable("message.ohnomoremeteors.decay." + reason.messageKey), true);
            }
        }
    }

    private void unindex(BlockPos pos) {
        index.remove(pos.asLong(), this);
    }

    private void sync(ServerPlayer owner) {
        syncDirty = false;
        if (owner == null || owner.hasDisconnected()) {
            return;
        }
        long[] positions = new long[Math.min(active.size(), ModNetwork.MAX_DECAY_ACTIVE)];
        for (int i = 0; i < positions.length; i++) {
            positions[i] = active.get(i).pos.asLong();
        }
        byte code = (byte) (state == State.ACTIVE ? 0 : state == State.PAUSED ? 1 : 2);
        ModNetwork.sendDecayZone(owner, new ModNetwork.DecayZoneSync(id, min, max, code, positions));
    }
}
