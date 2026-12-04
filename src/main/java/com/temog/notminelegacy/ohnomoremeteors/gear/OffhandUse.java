package com.temog.notminelegacy.ohnomoremeteors.gear;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Method;

/**
 * What an offhand item would do on a right-click, for the sneak-click abilities that take over the main hand's click
 * (magnet switching in the air, Veyrite decay corners on blocks). Cancelling the main hand's click stops the offhand
 * from being used at all, so these abilities step aside while the offhand item has a click of its own.
 *
 * Overrides are looked up once per item class through {@link ObfuscationReflectionHelper} with the SRG names
 * (checked in the 1.20.1 mcp tsrg: Item#use = m_7203_, Item#useOn = m_6225_) and cached in a {@link ClassValue}.
 * If a lookup fails, every offhand item counts as having its own click (conservative).
 */
public final class OffhandUse {

    private static final Method ITEM_USE = find("m_7203_", "use", Level.class, Player.class, InteractionHand.class);
    private static final Method ITEM_USE_ON = find("m_6225_", "useOn", UseOnContext.class);

    private static final ClassValue<Boolean> OVERRIDES_USE = overrides(ITEM_USE);
    private static final ClassValue<Boolean> OVERRIDES_USE_ON = overrides(ITEM_USE_ON);

    private OffhandUse() {
    }

    private static Method find(String srg, String name, Class<?>... params) {
        try {
            return ObfuscationReflectionHelper.findMethod(Item.class, srg, params);
        } catch (RuntimeException e) {
            OhNoMoreMeteors.LOGGER.warn("[ohnomoremeteors] Could not look up Item#{}; sneak-click abilities step aside for any offhand item.", name, e);
            return null;
        }
    }

    private static ClassValue<Boolean> overrides(Method method) {
        return new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                if (method == null) {
                    return Boolean.TRUE;
                }
                try {
                    return type.getMethod(method.getName(), method.getParameterTypes()).getDeclaringClass() != Item.class;
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    return Boolean.TRUE;
                }
            }
        };
    }

    /**
     * Right-click in the air: the item has a use duration (shield, bow, food) or its own Item#use (pearl, firework,
     * bucket, fishing rod...). Blocks and torches do not count.
     */
    public static boolean hasOwnUse(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getUseDuration() > 0 || OVERRIDES_USE.get(stack.getItem().getClass());
    }

    /**
     * Right-click on a block: the item places a block (torches, blocks, seeds), has its own Item#useOn (bone meal,
     * flint and steel...) or its own right-click (as {@link #hasOwnUse}). A shield does not count: raising it on a
     * block click is not worth losing the click for.
     */
    public static boolean actsOnBlock(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof ShieldItem) {
            return false;
        }
        return stack.getItem() instanceof BlockItem || OVERRIDES_USE_ON.get(stack.getItem().getClass()) || hasOwnUse(stack);
    }
}
