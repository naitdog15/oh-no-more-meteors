package com.temog.notminelegacy.ohnomoremeteors.imprint;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.GrindstoneEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The grindstone strips imprints and gives no experience for them (plan v2: "Grindstone strips it, no XP"; stage S3).
 *
 * - An imprinted material put ALONE (other slot empty) and as a SINGLE item comes out plain, with 0 experience. More
 *   than one is refused, as vanilla refuses stacks: Forge's take hook empties both input slots on any take, so a
 *   half-stack take (right click) or a partial shift-click would delete the rest of the stack. For the same reason any
 *   other layout holding an imprinted material (two matching singles would give vanilla's count-2 result) is refused
 *   by canceling the place event, which leaves the output empty. The grindstone slots
 *   only accept the material at all because ItemStackGrindstoneImprintMixin lets imprinted materials in.
 * - Gear and books go the vanilla way (Magnetism, a non-curse, is removed), but Magnetism adds no experience unless
 *   imprint.grindstoneXp is on: the take event recomputes the experience without it, so a stream of imprints can never
 *   become an XP farm. Other enchantments still pay as usual.
 *
 * Stripping always works, even with imprinting turned off, so players can clean items. Both events fire with the menu
 * on each side (the place event) or on the server only (the take event); both handlers are pure apart from the roll.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImprintStrip {

    private ImprintStrip() {
    }

    /**
     * True for an imprinted plain material the grindstone may strip: imprinted, no durability, not enchanted and not
     * an enchanted book (those already enter the grindstone and go the vanilla way).
     */
    public static boolean strippable(ItemStack stack) {
        return Imprint.has(stack) && !stack.isDamageableItem() && !stack.isEnchanted() && !stack.is(Items.ENCHANTED_BOOK);
    }

    @SubscribeEvent
    public static void onPlace(GrindstoneEvent.OnPlaceItem event) {
        if (!event.getOutput().isEmpty()) {
            return; // another mod already decided
        }
        ItemStack top = event.getTopItem();
        ItemStack bottom = event.getBottomItem();
        boolean topStrippable = strippable(top);
        boolean bottomStrippable = strippable(bottom);
        if (!topStrippable && !bottomStrippable) {
            return; // no imprinted material: vanilla
        }
        // Only one material, alone, as a single item is stripped. Every other layout with an imprinted material is
        // refused (canceling gives an empty output): vanilla would turn two matching single materials into a count-2,
        // still imprinted result, and a partial take of it (right click, or a shift-click with room for one) runs the
        // take hook, which empties both inputs and loses the rest.
        if (!top.isEmpty() && !bottom.isEmpty()) {
            event.setCanceled(true);
            return;
        }
        ItemStack only = topStrippable ? top : bottom;
        if (only.getCount() != 1) {
            event.setCanceled(true);
            return;
        }
        ItemStack plain = only.copy();
        Imprint.strip(plain);
        event.setOutput(plain);
        event.setXp(0);
    }

    @SubscribeEvent
    public static void onTake(GrindstoneEvent.OnTakeItem event) {
        if (event.getXp() <= 0 || ImprintCarry.read(Config.IMPRINT_GRINDSTONE_XP, false)) {
            return;
        }
        Enchantment magnetism = ImprintCarry.magnetism();
        if (magnetism == null) {
            return;
        }
        ItemStack top = event.getTopItem();
        ItemStack bottom = event.getBottomItem();
        if (ImprintCarry.magnetismLevel(top) <= 0 && ImprintCarry.magnetismLevel(bottom) <= 0) {
            return;
        }
        // Vanilla's formula (GrindstoneMenu result slot) with Magnetism left out.
        int cost = cost(top, magnetism) + cost(bottom, magnetism);
        int xp = 0;
        if (cost > 0) {
            int half = (int) Math.ceil(cost / 2.0D);
            xp = half + ThreadLocalRandom.current().nextInt(half);
        }
        event.setXp(Math.min(event.getXp(), xp));
    }

    /** Sum of the minimum enchanting costs of the non-curse enchantments other than Magnetism. */
    private static int cost(ItemStack stack, Enchantment magnetism) {
        if (stack.isEmpty()) {
            return 0;
        }
        int cost = 0;
        for (Map.Entry<Enchantment, Integer> entry : EnchantmentHelper.getEnchantments(stack).entrySet()) {
            Enchantment enchantment = entry.getKey();
            if (enchantment != magnetism && !enchantment.isCurse()) {
                cost += enchantment.getMinCost(entry.getValue());
            }
        }
        return cost;
    }
}
