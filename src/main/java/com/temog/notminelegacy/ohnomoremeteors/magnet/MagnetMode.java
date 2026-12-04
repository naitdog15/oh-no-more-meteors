package com.temog.notminelegacy.ohnomoremeteors.magnet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * The magnet mode of one gear piece: Off, Pull or Push. Stored on the stack as the byte {@link #KEY}
 * (0 off, 1 pull, 2 push). Off is stored as "no key": setting Off removes the key, and the whole tag when nothing
 * else is left, so a piece switched back to Off is the same as one that was never switched.
 *
 * Only a mode switch writes this key. Nothing else ever writes per-tick state onto the stack (every NBT change on a
 * held item restarts the hand's re-equip animation and can reset mining progress).
 */
public enum MagnetMode {
    OFF,
    PULL,
    PUSH;

    public static final String KEY = "ohnomoremeteors:magnet_mode";

    private static final MagnetMode[] VALUES = values();

    /** The mode for a stored byte; anything out of range reads as Off. */
    public static MagnetMode fromId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : OFF;
    }

    public byte id() {
        return (byte) ordinal();
    }

    /** Off -> Pull -> Push -> Off. */
    public MagnetMode next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    /** +1 for Pull, -1 for Push, 0 for Off. */
    public int sign() {
        return this == PULL ? 1 : this == PUSH ? -1 : 0;
    }

    /** The mode stored on a stack (Off when there is none). No allocation. */
    public static MagnetMode of(ItemStack stack) {
        if (stack.isEmpty()) {
            return OFF;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(KEY, Tag.TAG_ANY_NUMERIC)) {
            return OFF;
        }
        return fromId(tag.getByte(KEY));
    }

    /** Writes the mode onto the stack (Off removes the key, and the tag if it is left empty). */
    public static void set(ItemStack stack, MagnetMode mode) {
        if (stack.isEmpty()) {
            return;
        }
        if (mode == OFF) {
            CompoundTag tag = stack.getTag();
            if (tag != null) {
                tag.remove(KEY);
                if (tag.isEmpty()) {
                    stack.setTag(null);
                }
            }
            return;
        }
        stack.getOrCreateTag().putByte(KEY, mode.id());
    }

    /** Lang key of the mode name (magnet.ohnomoremeteors.mode.off / pull / push). */
    public String langKey() {
        return "magnet.ohnomoremeteors.mode." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
