package com.temog.notminelegacy.ohnomoremeteors.imprint;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.fix.OmmFixes;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModEnchantments;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModSounds;
import me.emafire003.dev.ohmymeteors.blocks.MeteoricRockBlock;
import me.emafire003.dev.ohmymeteors.blocks.RockTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Imprinting on HOT meteoric rock (plan v2 section 2, build stage S2).
 *
 * A loose item that could carry an imprint (item tag ohnomoremeteors:imprintable, see {@link Imprint#imprintable}), or a
 * plain book, that rests for imprint.imprintTicks on HOT, unpreserved Oh My, Meteors! meteoric rock is imprinted:
 * exactly ONE item of the stack becomes an imprinted single (level 3; the level rule lives at craft time) or, for a book,
 * an enchanted book of Magnetism. The rock then drops straight from HOT to NORMAL, so one landing rock gives one imprint.
 *
 * Tracking: item entities are registered when they join a server level (also when loaded from disk) and only when
 * their stack is a candidate, so the watched set stays small; they leave the set once they are really removed (a
 * chunk that is only hidden keeps its entities, and Forge fires no new join when it shows again). The set is
 * capped per level (imprint.imprintMaxTrackedPerLevel). Once a second, offset per dimension, every watched entity is
 * checked; there are no area scans and no chunk loads.
 *
 * Progress resets when the item moves more than 0.25 blocks sideways between checks, rests on a different block, is in
 * water, or its stack changes (count or item: a merge). Water poured next to the rock also quenches it to NORMAL
 * (MeteoricRockQuenchMixin), which the next check sees. Items with a pickup delay still running after the wait (display
 * or "never pick up" items from other mods) are never imprinted.
 *
 * Count safety: a stack of one is changed in place (no new entity). A larger stack spawns the imprinted single first and
 * only shrinks the original once that spawn has succeeded, so an item is never created or lost.
 *
 * Server thread only. All state is in memory and rebuilt from the world (entities re-join on load).
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RockImprinting {

    /** Checks run once per this many ticks. */
    private static final int CHECK_INTERVAL = 20;
    /** Sideways movement (blocks) between two checks that restarts the wait. */
    private static final double MAX_DRIFT_SQR = 0.25D * 0.25D;
    /** Imprint level given to a single material (SPEC-03: a single imprinted material is a "full" input). */
    private static final int MATERIAL_LEVEL = Imprint.MAX_LEVEL;
    /** Checks in a row an entity may be missing from the level's visible entities before it is forgotten (5 minutes). */
    private static final int MISSING_LIMIT = 300;

    /** Watched item entities per level. Keys are identity (Entity does not override equals). */
    private static final Map<Level, Map<ItemEntity, Progress>> TRACKED = new IdentityHashMap<>();

    /**
     * Entities that are registered but not visible in the level right now (hidden chunk, cancelled join). They are kept
     * apart so they neither count against the watched cap nor get lost: they come back once the level shows them again.
     * Only a long stretch of invisibility (MISSING_LIMIT checks) forgets them.
     */
    private static final Map<Level, Map<ItemEntity, Progress>> DORMANT = new IdentityHashMap<>();

    /** How long a refused (denied) imprint on the same rock for the same owner is not asked again (5 minutes). */
    private static final long DENIAL_BACKOFF_TICKS = 6000L;

    /**
     * Levels whose cap overflow was already logged, with the cap value in force then (OI-05, 2026-12-01). Per level, and
     * re-armed when the watched set falls below the cap itself or the configured cap changes, so a later overflow in the
     * same run is never silent.
     */
    private static final Map<Level, Integer> CAP_WARNED = new IdentityHashMap<>();

    /**
     * Candidates the cap let go of (an evicted idle entry) or turned away (every entry mid-wait), per level, oldest first
     * (OI-08, 2026-12-01). They get no second join event, so without this they could never imprint. Bounded by the cap
     * (the oldest is forgotten first); the once-a-second check looks at up to {@link #REQUEUE_PER_CHECK} of them and lets
     * one back in when there is room, or in place of an idle watched entry once it rests on HOT rock.
     */
    private static final Map<Level, LinkedHashMap<ItemEntity, Boolean>> WAITING = new IdentityHashMap<>();

    /** Waiting candidates looked at per check (bounds the work; the rest rotate to the next check). */
    private static final int REQUEUE_PER_CHECK = 16;

    private RockImprinting() {
    }

    /** Progress of one watched item entity. start < 0 means "not resting on hot rock right now". */
    private static final class Progress {
        long start = -1L;
        BlockPos rock;
        double lastX;
        double lastZ;
        int count;
        Item item;
        int missing;
        /** Denial backoff: while now < deniedUntil, the same rock and owner are not offered to a BreakEvent again. */
        long deniedUntil = -1L;
        BlockPos deniedRock;
        UUID deniedOwner;

        void reset() {
            start = -1L;
            rock = null;
        }

        void clearDenial() {
            deniedUntil = -1L;
            deniedRock = null;
            deniedOwner = null;
        }
    }

    // ---- tracking ----

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.isCanceled() || event.getLevel().isClientSide() || !(event.getEntity() instanceof ItemEntity item)) {
            return;
        }
        try {
            if (!isCandidate(item.getItem())) {
                return;
            }
            Map<ItemEntity, Progress> tracked = TRACKED.computeIfAbsent(event.getLevel(), l -> new LinkedHashMap<>());
            Map<ItemEntity, Progress> dormant = DORMANT.get(event.getLevel());
            if (tracked.containsKey(item) || (dormant != null && dormant.containsKey(item))) {
                return;
            }
            int cap = Config.IMPRINT_MAX_TRACKED_PER_LEVEL.get();
            if (tracked.size() >= cap) {
                // Hidden entries move aside first (they come back when visible), then the oldest idle entry is let go. An
                // entry that is mid-wait is never evicted; only when every entry is mid-wait is the new item not watched.
                moveHiddenToDormant(event.getLevel(), tracked);
                if (tracked.size() >= cap) {
                    warnCap(event.getLevel(), tracked, cap);
                    ItemEntity idle = null;
                    for (Map.Entry<ItemEntity, Progress> e : tracked.entrySet()) {
                        if (e.getValue().start < 0L) {
                            idle = e.getKey();
                            break;
                        }
                    }
                    if (idle == null) {
                        // Every watched entry is mid-wait: this one waits outside and is let in later (OI-08).
                        queueWaiting(event.getLevel(), item);
                        return;
                    }
                    tracked.remove(idle);
                    queueWaiting(event.getLevel(), idle);
                }
            }
            tracked.put(item, new Progress());
        } catch (RuntimeException ex) {
            OmmFixes.warnOnce("rockImprintJoin", "Meteoric imprint tracking failed for an item; it will not be imprinted.", ex);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ItemEntity item)) {
            return;
        }
        // Forge also fires this when the entity's chunk merely stops being visible (onTrackingEnd) while the entity stays
        // loaded, and fires no join event when it becomes visible again. So only forget entities that are really gone
        // (killed, picked up, merged, unloaded to disk: all set a removal reason first); hidden ones are skipped by the
        // check instead.
        if (!item.isRemoved()) {
            return;
        }
        Map<ItemEntity, Progress> tracked = TRACKED.get(event.getLevel());
        if (tracked != null) {
            tracked.remove(item);
        }
        Map<ItemEntity, Progress> dormant = DORMANT.get(event.getLevel());
        if (dormant != null) {
            dormant.remove(item);
        }
        Map<ItemEntity, Boolean> waiting = WAITING.get(event.getLevel());
        if (waiting != null) {
            waiting.remove(item);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide()) {
            TRACKED.remove(level);
            DORMANT.remove(level);
            WAITING.remove(level);
            CAP_WARNED.remove(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TRACKED.clear();
        DORMANT.clear();
        WAITING.clear();
        CAP_WARNED.clear();
    }

    // ---- the once-a-second check ----

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        Map<ItemEntity, Progress> tracked = TRACKED.get(level);
        Map<ItemEntity, Progress> dormantNow = DORMANT.get(level);
        // Re-arm the cap warning before the early return below, so a level whose tracking emptied out still re-arms it.
        Integer warnedCap = CAP_WARNED.get(level);
        if (warnedCap != null) {
            int capNow = Config.IMPRINT_MAX_TRACKED_PER_LEVEL.get();
            if (capNow != warnedCap || tracked == null || tracked.size() < capNow) {
                CAP_WARNED.remove(level);
            }
        }
        Map<ItemEntity, Boolean> waitingNow = WAITING.get(level);
        if ((tracked == null || tracked.isEmpty()) && (dormantNow == null || dormantNow.isEmpty())
                && (waitingNow == null || waitingNow.isEmpty())) {
            return;
        }
        long now = level.getGameTime();
        int offset = level.dimension().location().hashCode();
        if (Math.floorMod(now + offset, CHECK_INTERVAL) != 0) {
            return;
        }
        try {
            boolean enabled = Config.IMPRINT_ENABLED.get();
            int imprintTicks = Config.IMPRINT_TICKS.get();
            // Snapshot: spawning the imprinted single fires EntityJoinLevelEvent, and other mods may add or discard
            // entities in reaction to our block change, so the live map can change while we work.
            if (tracked == null) {
                tracked = TRACKED.computeIfAbsent(level, l -> new LinkedHashMap<>());
            }
            List<Map.Entry<ItemEntity, Progress>> entries = new ArrayList<>(tracked.entrySet());
            for (Map.Entry<ItemEntity, Progress> entry : entries) {
                ItemEntity item = entry.getKey();
                Progress progress = entry.getValue();
                if (item.isRemoved()) {
                    tracked.remove(item);
                    continue;
                }
                // Not visible in the level: its chunk is hidden (not ticking), or a later join listener of another mod
                // cancelled its join (such an entity never leaves, so it would sit here forever). Move it to the dormant
                // set, where it is forgotten after MISSING_LIMIT checks in a row and re-registered when visible again.
                if (level.getEntity(item.getId()) != item) {
                    tracked.remove(item);
                    progress.reset();
                    progress.missing = 0;
                    addDormant(level, item, progress);
                    continue;
                }
                progress.missing = 0;
                ItemStack stack = item.getItem();
                if (!isCandidate(stack)) {
                    // Already imprinted, emptied, or changed into something else: stop watching it.
                    tracked.remove(item);
                    continue;
                }
                if (!enabled) {
                    progress.reset();
                    continue;
                }
                try {
                    if (check(level, item, stack, progress, now, imprintTicks)) {
                        // The original entity now holds the imprinted single (stack of one) or the plain remainder; either
                        // way it is re-tested next time (the remainder may be imprinted later on another hot rock).
                        progress.reset();
                    }
                } catch (RuntimeException ex) {
                    // One bad entity (another mod's item, a broken stack) must not stop the others.
                    progress.reset();
                    OmmFixes.warnOnce("rockImprintItem", "Meteoric imprinting failed for one item; it stays as it is.", ex);
                }
            }
            reviveDormant(level, tracked);
            readmitWaiting(level, tracked);
        } catch (RuntimeException ex) {
            OmmFixes.warnOnce("rockImprintTick", "Meteoric imprinting failed this check; items stay as they are.", ex);
        }
    }

    /** One check of one watched entity. Returns true when it was imprinted this check. */
    private static boolean check(ServerLevel level, ItemEntity item, ItemStack stack, Progress progress, long now,
                                 int imprintTicks) {
        // Only where the item (and the rock) are really simulated. A chunk outside simulation distance can still hold
        // accessible, non-ticking (Visibility.TRACKED) entities: there the item's onGround is frozen and the rock never
        // cools, while game time runs on (FINDINGS S2-18). The wait restarts once it ticks again.
        if (!level.isPositionEntityTicking(item.blockPosition())) {
            progress.reset();
            return false;
        }
        if (!item.onGround() || item.isInWater() || item.isInLava()) {
            progress.reset();
            return false;
        }
        // The block the item really rests on (vanilla's supporting-block lookup), so an item lying over a rock's edge
        // counts, and an item on a carpet or snow layer on top of the rock does not.
        BlockPos rockPos = item.getOnPos();
        if (!level.isLoaded(rockPos) || !level.isPositionEntityTicking(rockPos) || !isHotRock(level.getBlockState(rockPos))) {
            progress.reset();
            return false;
        }
        double dx = item.getX() - progress.lastX;
        double dz = item.getZ() - progress.lastZ;
        boolean moved = dx * dx + dz * dz > MAX_DRIFT_SQR;
        boolean changed = stack.getCount() != progress.count || stack.getItem() != progress.item;
        progress.lastX = item.getX();
        progress.lastZ = item.getZ();
        progress.count = stack.getCount();
        progress.item = stack.getItem();
        if (moved || changed || !rockPos.equals(progress.deniedRock)) {
            progress.clearDenial();
        }
        if (progress.start < 0L || moved || changed || !rockPos.equals(progress.rock)) {
            progress.start = now;
            progress.rock = rockPos.immutable();
            return false;
        }
        if (now - progress.start < imprintTicks) {
            return false;
        }
        // A pickup delay still running after the whole wait means a display / never-pick-up item: leave it alone.
        if (item.hasPickUpDelay()) {
            return false;
        }
        // Re-read the rock right before using it up (another item on the same rock may have taken it this check).
        BlockState rock = level.getBlockState(rockPos);
        if (!isHotRock(rock)) {
            progress.reset();
            return false;
        }
        ItemStack result = imprinted(stack);
        if (result.isEmpty()) {
            progress.reset();
            return false;
        }
        // A refusal for this rock and owner is remembered, so a claim mod that cancels the event is not asked every check.
        Entity ownerEntity = item.getOwner();
        UUID ownerUuid = ownerEntity != null ? ownerEntity.getUUID() : null;
        if (now < progress.deniedUntil && rockPos.equals(progress.deniedRock) && Objects.equals(ownerUuid, progress.deniedOwner)) {
            return false;
        }
        progress.clearDenial();
        int countBefore = stack.getCount();
        Item itemBefore = stack.getItem();
        // Using up the rock's heat changes the block, so the thrower needs permission to modify it (hunt round 4).
        if (!mayUseRock(level, item, rockPos, rock)) {
            progress.deniedUntil = now + DENIAL_BACKOFF_TICKS;
            progress.deniedRock = rockPos.immutable();
            progress.deniedOwner = ownerUuid;
            return false;
        }
        // Event listeners ran: another mod may have picked the item up, swapped or shrunk the stack, or changed the rock.
        if (item.isRemoved() || item.getItem() != stack || stack.getCount() != countBefore || stack.getItem() != itemBefore) {
            progress.reset();
            return false;
        }
        BlockState current = level.getBlockState(rockPos);
        if (!isHotRock(current)) {
            progress.reset();
            return false;
        }
        if (!giveImprint(level, item, stack, result)) {
            return false;
        }
        level.setBlockAndUpdate(rockPos, current.setValue(MeteoricRockBlock.ROCK_TEMPERATURE, RockTemperature.NORMAL));
        effects(level, item);
        return true;
    }

    /**
     * Permission to cool the rock. A thrown item is checked for its thrower (who must be online in this level): spawn
     * protection, world border, adventure mode, then a synthetic BreakEvent for claim mods. Ownerless drops (death
     * drops, dispensers) are refused inside the spawn-protection radius (dedicated server with ops only, as in vanilla)
     * and outside the world border, and allowed elsewhere.
     */
    private static boolean mayUseRock(ServerLevel level, ItemEntity item, BlockPos pos, BlockState rock) {
        Entity owner = item.getOwner();
        if (owner instanceof net.minecraft.server.level.ServerPlayer player) {
            if (player.level() != level || !level.mayInteract(player, pos)
                    || player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())) {
                return false;
            }
            net.minecraftforge.event.level.BlockEvent.BreakEvent event =
                    new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, pos, rock, player);
            event.setExpToDrop(0);
            com.temog.notminelegacy.ohnomoremeteors.veyrite.DecayZones.postSynthetic(event);
            return !event.isCanceled();
        }
        if (owner != null || hasThrower(item)) {
            // Thrown by a non-player entity, or by a player who is offline / elsewhere: refuse.
            return false;
        }
        net.minecraft.server.MinecraftServer server = level.getServer();
        return ownerlessMayUse(server.isDedicatedServer(), !server.getPlayerList().getOps().isEmpty(),
                server.getSpawnProtectionRadius(), level.dimension() == Level.OVERWORLD, pos, level.getSharedSpawnPos(),
                level.getWorldBorder().isWithinBounds(pos));
    }

    /**
     * The ownerless-drop policy as a pure function (a test seam, no behaviour of its own). Outside the world border:
     * refused. Same conditions as vanilla DedicatedServer#isUnderSpawnProtection: only a dedicated server with ops has
     * spawn protection, in the overworld, with a radius above 0, square distance max(dx, dz) <= radius. MinecraftServer's
     * base radius is 16 even in singleplayer and the game-test server, where vanilla protects nothing, so the radius
     * alone must not refuse there.
     */
    public static boolean ownerlessMayUse(boolean dedicated, boolean hasOps, int radius, boolean overworld,
                                          BlockPos pos, BlockPos spawn, boolean withinBorder) {
        if (!withinBorder) {
            return false;
        }
        if (dedicated && hasOps && radius > 0 && overworld) {
            int dx = Math.abs(pos.getX() - spawn.getX());
            int dz = Math.abs(pos.getZ() - spawn.getZ());
            if (Math.max(dx, dz) <= radius) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasThrower(ItemEntity item) {
        CompoundTag data = new CompoundTag();
        item.addAdditionalSaveData(data);
        return data.hasUUID("Thrower");
    }

    /** The imprinted single for one item of {@code stack}, or EMPTY when it cannot be imprinted. Does not change stack. */
    private static ItemStack imprinted(ItemStack stack) {
        // Books first: minecraft:book is also in ohnomoremeteors:imprintable (for recipes), but on the rock it becomes
        // an enchanted book instead of an imprinted book.
        if (stack.is(Items.BOOK)) {
            if (!Config.IMPRINT_BOOKS.get()) {
                return ItemStack.EMPTY;
            }
            Enchantment magnetism = ModEnchantments.MAGNETISM.get();
            int bookLevel = Math.max(1, Math.min(magnetism.getMaxLevel(), Config.IMPRINT_BOOK_LEVEL.get()));
            return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(magnetism, bookLevel));
        }
        if (Imprint.imprintable(stack) && !Imprint.has(stack)) {
            return Imprint.withLevel(stack.copyWithCount(1), MATERIAL_LEVEL);
        }
        return ItemStack.EMPTY;
    }

    /**
     * Puts the imprinted single into the world. A stack of one is replaced in place (owner, age and pickup target kept).
     * A larger stack spawns a new entity at the same spot first and only then takes one item off the original. Returns
     * false (and changes nothing) when the new entity could not be added.
     */
    private static boolean giveImprint(ServerLevel level, ItemEntity item, ItemStack stack, ItemStack result) {
        if (stack.getCount() <= 1) {
            item.setItem(result);
            return true;
        }
        ItemEntity single = new ItemEntity(level, item.getX(), item.getY(), item.getZ(), result, 0.0D, 0.0D, 0.0D);
        single.setDefaultPickUpDelay();
        copyOwnership(item, single);
        Entity spawn = single;
        // An item with its own entity class: Forge's join handler (ForgeInternalHandler#onEntityJoinWorld) would cancel
        // a plain ItemEntity's join, so addFreshEntity returns false, AND schedule the replacement for the next tick. We
        // would then keep the stack and the HOT rock while an imprinted copy still appears (FINDINGS S2-16). So make the
        // replacement here and spawn that instead.
        Item resultItem = result.getItem();
        if (resultItem.hasCustomEntity(result)) {
            Entity custom = resultItem.createEntity(level, single, result);
            if (custom != null) {
                if (custom.getClass() == ItemEntity.class) {
                    // Forge would replace it again on join: never spawn something we cannot see succeed.
                    return false;
                }
                if (custom instanceof ItemEntity customItem) {
                    copyOwnership(item, customItem);
                }
                spawn = custom;
            }
        }
        if (!level.addFreshEntity(spawn)) {
            return false;
        }
        // A fresh stack object: SynchedEntityData skips an update when it is handed the same object, so shrinking the
        // live stack in place would leave clients showing the old count.
        item.setItem(stack.copyWithCount(stack.getCount() - 1));
        return true;
    }

    /** Copies the thrower and the pickup target (only that player may pick it up) to the new single. */
    private static void copyOwnership(ItemEntity from, ItemEntity to) {
        // ItemEntity has no getters for these; addAdditionalSaveData is public on ItemEntity and cheap (rare path).
        CompoundTag data = new CompoundTag();
        from.addAdditionalSaveData(data);
        UUID thrower = data.hasUUID("Thrower") ? data.getUUID("Thrower") : null;
        UUID target = data.hasUUID("Owner") ? data.getUUID("Owner") : null;
        to.setThrower(thrower);
        to.setTarget(target);
    }

    /**
     * PLACEHOLDER sound and particles (FINDINGS S2-10, S7): the add-on's own block.meteoric_rock.imprint event (sounds.json
     * points it at the vanilla amethyst chime for now) + electric sparks until the sound/art pass.
     */
    private static void effects(ServerLevel level, Entity item) {
        level.playSound(null, item.getX(), item.getY(), item.getZ(), ModSounds.METEORIC_ROCK_IMPRINT.get(), SoundSource.BLOCKS,
                1.0F, 1.2F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, item.getX(), item.getY() + 0.2D, item.getZ(),
                8, 0.15D, 0.1D, 0.15D, 0.05D);
    }

    // ---- predicates ----

    /** A stack worth watching: a plain book, or an imprintable material that is not imprinted yet. */
    static boolean isCandidate(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.BOOK)) {
            return true;
        }
        return Imprint.imprintable(stack) && !Imprint.has(stack);
    }

    /** HOT, unpreserved Oh My, Meteors! meteoric rock. */
    static boolean isHotRock(BlockState state) {
        return state.getBlock() instanceof MeteoricRockBlock
                && !state.getValue(MeteoricRockBlock.PRESERVED)
                && state.getValue(MeteoricRockBlock.ROCK_TEMPERATURE) == RockTemperature.HOT;
    }

    /** Removed entities are dropped; entities not visible right now (hidden chunks, cancelled joins) move to DORMANT. */
    private static void moveHiddenToDormant(Level level, Map<ItemEntity, Progress> tracked) {
        List<Map.Entry<ItemEntity, Progress>> entries = new ArrayList<>(tracked.entrySet());
        for (Map.Entry<ItemEntity, Progress> e : entries) {
            ItemEntity item = e.getKey();
            if (item.isRemoved()) {
                tracked.remove(item);
            } else if (level instanceof ServerLevel server && server.getEntity(item.getId()) != item) {
                tracked.remove(item);
                e.getValue().reset();
                e.getValue().missing = 0;
                addDormant(level, item, e.getValue());
            }
        }
    }

    private static void addDormant(Level level, ItemEntity item, Progress progress) {
        Map<ItemEntity, Progress> dormant = DORMANT.computeIfAbsent(level, l -> new LinkedHashMap<>());
        int cap = Config.IMPRINT_MAX_TRACKED_PER_LEVEL.get();
        while (dormant.size() >= cap && !dormant.isEmpty()) {
            dormant.remove(dormant.keySet().iterator().next());
        }
        dormant.put(item, progress);
    }

    /** Brings dormant entities back once the level shows them again; forgets the ones that stay invisible for too long. */
    private static void reviveDormant(ServerLevel level, Map<ItemEntity, Progress> tracked) {
        Map<ItemEntity, Progress> dormant = DORMANT.get(level);
        if (dormant == null || dormant.isEmpty()) {
            return;
        }
        int cap = Config.IMPRINT_MAX_TRACKED_PER_LEVEL.get();
        List<Map.Entry<ItemEntity, Progress>> entries = new ArrayList<>(dormant.entrySet());
        for (Map.Entry<ItemEntity, Progress> e : entries) {
            ItemEntity item = e.getKey();
            Progress progress = e.getValue();
            if (item.isRemoved()) {
                dormant.remove(item);
            } else if (level.getEntity(item.getId()) == item) {
                if (tracked.size() < cap) {
                    dormant.remove(item);
                    progress.reset();
                    progress.missing = 0;
                    tracked.put(item, progress);
                }
            } else if (++progress.missing >= MISSING_LIMIT) {
                dormant.remove(item);
            }
        }
    }

    /** Remembers a candidate the cap let go of or turned away; the oldest is forgotten when the queue is full. */
    private static void queueWaiting(Level level, ItemEntity item) {
        LinkedHashMap<ItemEntity, Boolean> waiting = WAITING.computeIfAbsent(level, l -> new LinkedHashMap<>());
        waiting.remove(item);
        int cap = Math.max(1, Config.IMPRINT_MAX_TRACKED_PER_LEVEL.get());
        while (waiting.size() >= cap && !waiting.isEmpty()) {
            waiting.remove(waiting.keySet().iterator().next());
        }
        waiting.put(item, Boolean.TRUE);
    }

    /**
     * Lets waiting candidates back in (OI-08). Up to REQUEUE_PER_CHECK of them, oldest first: gone or no longer a candidate
     * = forgotten; room under the cap = watched again; at the cap, one resting on HOT rock takes the place of the oldest
     * idle watched entry (which waits in turn); otherwise it moves to the back of the queue.
     */
    private static void readmitWaiting(ServerLevel level, Map<ItemEntity, Progress> tracked) {
        LinkedHashMap<ItemEntity, Boolean> waiting = WAITING.get(level);
        if (waiting == null || waiting.isEmpty()) {
            return;
        }
        int cap = Config.IMPRINT_MAX_TRACKED_PER_LEVEL.get();
        List<ItemEntity> batch = new ArrayList<>(Math.min(REQUEUE_PER_CHECK, waiting.size()));
        for (ItemEntity item : waiting.keySet()) {
            if (batch.size() >= REQUEUE_PER_CHECK) {
                break;
            }
            batch.add(item);
        }
        Map<ItemEntity, Progress> dormant = DORMANT.get(level);
        for (ItemEntity item : batch) {
            waiting.remove(item);
            if (item.isRemoved() || !isCandidate(item.getItem()) || tracked.containsKey(item)
                    || (dormant != null && dormant.containsKey(item))) {
                continue;
            }
            if (level.getEntity(item.getId()) != item) {
                waiting.put(item, Boolean.TRUE); // hidden right now: keep it, at the back
                continue;
            }
            if (tracked.size() < cap) {
                tracked.put(item, new Progress());
                continue;
            }
            if (item.onGround() && isHotRock(level.getBlockState(item.getOnPos()))) {
                ItemEntity idle = null;
                for (Map.Entry<ItemEntity, Progress> e : tracked.entrySet()) {
                    if (e.getValue().start < 0L) {
                        idle = e.getKey();
                        break;
                    }
                }
                if (idle != null) {
                    tracked.remove(idle);
                    tracked.put(item, new Progress());
                    queueWaiting(level, idle);
                    continue;
                }
            }
            waiting.put(item, Boolean.TRUE);
        }
    }

    /** Read-only: whether this item entity is in its level's watched set right now (tests and diagnostics). */
    public static boolean isWatched(ItemEntity item) {
        Map<ItemEntity, Progress> tracked = TRACKED.get(item.level());
        return tracked != null && tracked.containsKey(item);
    }

    /** Read-only: how many candidates wait outside the cap to be let back in (tests and diagnostics). */
    public static int waitingCount(Level level) {
        Map<ItemEntity, Boolean> waiting = WAITING.get(level);
        return waiting == null ? 0 : waiting.size();
    }

    /** Read-only: how many loose imprintable items are watched in a level right now (tests and diagnostics). */
    public static int trackedCount(Level level) {
        Map<ItemEntity, Progress> tracked = TRACKED.get(level);
        return tracked == null ? 0 : tracked.size();
    }

    /** Read-only: how many registered items are set apart as not visible (tests and diagnostics). */
    public static int dormantCount(Level level) {
        Map<ItemEntity, Progress> dormant = DORMANT.get(level);
        return dormant == null ? 0 : dormant.size();
    }

    private static void warnCap(Level level, Map<ItemEntity, Progress> tracked, int cap) {
        if (!CAP_WARNED.containsKey(level)) {
            CAP_WARNED.put(level, cap);
            Map<ItemEntity, Progress> dormant = DORMANT.get(level);
            OhNoMoreMeteors.LOGGER.warn("Meteoric imprint: {} loose imprintable items watched (cap {}) and {} dormant in {}; idle ones"
                    + " are let go and new ones wait when every watched item is mid-wait; waiting items are let back in"
                    + " when there is room or once they rest on HOT rock (imprint.imprintMaxTrackedPerLevel).", tracked.size(), cap, dormant == null ? 0 : dormant.size(),
                    level.dimension().location());
        }
    }
}
