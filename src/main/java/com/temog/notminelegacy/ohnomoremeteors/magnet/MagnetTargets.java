package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * What a magnet may move.
 *
 * <ul>
 *   <li>Items: item entities whose stack is in the item tag {@code ohnomoremeteors:metallic}.</li>
 *   <li>Living things: a metal mob (entity tag {@code ohnomoremeteors:metallic}, iron golems) weighs 1.0; any other mob
 *   weighs 0.2 per metal armour piece and 0.1 per metal item in a hand (same item tag), capped at 1.0. Weight 0 is
 *   never moved.</li>
 *   <li>Never moved: entity tag {@code ohnomoremeteors:magnet_immune} (bosses), anything that is not a {@link Mob} or a
 *   player (armour stands and other display entities), mobs without AI (decorations), leashed mobs, riders and
 *   vehicles, and pets or mounts owned by the magnet's user.</li>
 *   <li>Players: only with {@code magnetAffectsPlayers}, and only when the user could hurt them (server PvP on, not
 *   on the same team without friendly fire). Creative and spectator players are never moved.</li>
 * </ul>
 */
public final class MagnetTargets {

    public static final TagKey<Item> METALLIC_ITEMS = ItemTags.create(OhNoMoreMeteors.id("metallic"));
    public static final TagKey<EntityType<?>> METALLIC_ENTITIES = TagKey.create(Registries.ENTITY_TYPE, OhNoMoreMeteors.id("metallic"));
    public static final TagKey<EntityType<?>> MAGNET_IMMUNE = TagKey.create(Registries.ENTITY_TYPE, OhNoMoreMeteors.id("magnet_immune"));

    private MagnetTargets() {
    }

    /** A loose item a magnet may move (metal, gravity on: no-gravity items are usually displays). */
    public static boolean movableItem(ItemEntity item) {
        return item.isAlive() && !item.isNoGravity() && item.getItem().is(METALLIC_ITEMS);
    }

    /** Metal weight of a living thing, 0.0 - 1.0. */
    public static double weight(LivingEntity entity) {
        if (entity.getType().is(METALLIC_ENTITIES)) {
            return 1.0D;
        }
        double weight = 0.0D;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.is(METALLIC_ITEMS)) {
                weight += slot.getType() == EquipmentSlot.Type.ARMOR ? 0.2D : 0.1D;
            }
        }
        return Math.min(1.0D, weight);
    }

    /**
     * True when {@code source}'s magnet may move {@code target} at all (weight is checked separately).
     */
    public static boolean canMove(LivingEntity target, LivingEntity source) {
        if (target == source || !target.isAlive() || target.getType().is(MAGNET_IMMUNE)) {
            return false;
        }
        if (target.isPassenger() || target.isVehicle() || source.getVehicle() == target || target.getVehicle() == source) {
            return false;
        }
        if (target instanceof Player player) {
            if (!Config.MAGNET_AFFECTS_PLAYERS.get() || player.isCreative() || player.isSpectator()) {
                return false;
            }
            if (source instanceof ServerPlayer user) {
                return user.canHarmPlayer(player); // server PvP setting + team friendly fire
            }
            return !source.isAlliedTo(player);
        }
        if (!(target instanceof Mob mob) || !Config.MAGNET_AFFECTS_MOBS.get()) {
            return false;
        }
        if (mob.isNoAi() || mob.isLeashed() || source.isAlliedTo(mob)) {
            return false;
        }
        if (mob instanceof OwnableEntity ownable) {
            UUID owner = ownable.getOwnerUUID();
            if (owner != null && owner.equals(source.getUUID())) {
                return false;
            }
        }
        return true;
    }

    /**
     * True when a placed magnet block (no source entity) may move {@code target} (weight is checked separately).
     * Never: bosses, riders, vehicles, mobs without AI, leashed mobs, any owned pet or mount, non-mob entities.
     * Mobs need both mob keys; players need all three player conditions and are never in creative or spectator.
     */
    public static boolean canMoveByBlock(LivingEntity target) {
        if (!target.isAlive() || target.getType().is(MAGNET_IMMUNE) || target.isPassenger() || target.isVehicle()) {
            return false;
        }
        if (target instanceof Player player) {
            if (!Config.MAGNET_BLOCK_AFFECTS_PLAYERS.get() || !Config.MAGNET_AFFECTS_PLAYERS.get()
                    || player.isCreative() || player.isSpectator()) {
                return false;
            }
            return player.getServer() != null && player.getServer().isPvpAllowed();
        }
        if (!(target instanceof Mob mob) || !Config.MAGNET_BLOCK_AFFECTS_MOBS.get() || !Config.MAGNET_AFFECTS_MOBS.get()) {
            return false;
        }
        if (mob.isNoAi() || mob.isLeashed()) {
            return false;
        }
        return !(mob instanceof OwnableEntity ownable) || ownable.getOwnerUUID() == null;
    }
}
