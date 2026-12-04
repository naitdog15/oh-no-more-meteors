package com.temog.notminelegacy.ohnomoremeteors.mixin;

import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintCarry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Imprint carry-through for the crafting grids (imprint.ImprintCarry, build stage S3).
 *
 * CraftingMenu#slotChangedCraftingGrid computes the result of the crafting table AND of the 2x2 inventory grid
 * (InventoryMenu#slotsChanged calls the same static method). It runs only on the server, on every grid change, so
 * shift-click crafting (each take shrinks the grid and recomputes), the recipe book and JEI transfers all pass here.
 *
 * The result local is changed just before its first read (the ResultContainer#setItem argument), so the result slot,
 * the remote-slot copy and the slot packet all get the same stack (no client desync). Counts are never changed. The grid is remembered at HEAD,
 * server side only: the 2x2 grid also calls this method on the client thread, which must never touch the field.
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuImprintMixin {

    /** The grid of the running server-side call (server thread only; the method never nests). */
    @Unique
    private static CraftingContainer onmm$grid;
    @Unique
    private static ResultContainer onmm$result;

    @Inject(method = "slotChangedCraftingGrid", at = @At("HEAD"))
    private static void onmm$rememberGrid(AbstractContainerMenu menu, Level level, Player player, CraftingContainer grid,
                                          ResultContainer result, CallbackInfo ci) {
        if (!level.isClientSide) {
            onmm$grid = grid;
            onmm$result = result;
        }
    }

    /*
     * LOAD #0 of the result local is the setItem argument (the local is never read before that). The value is changed
     * before that load, so setItem, setRemoteSlot and the packet all read the new stack. NOT @At("INVOKE") of setItem:
     * a ModifyVariable there runs after the argument is already on the stack, so the server slot would keep the plain
     * stack while the client is shown the enchanted one.
     */
    @ModifyVariable(method = "slotChangedCraftingGrid", at = @At(value = "LOAD", ordinal = 0), ordinal = 0)
    private static ItemStack onmm$carryImprint(ItemStack stack) {
        CraftingContainer grid = onmm$grid;
        if (stack.isEmpty() || grid == null) {
            return stack;
        }
        List<ItemStack> inputs = grid.getItems();
        boolean anyImprint = false;
        for (ItemStack input : inputs) {
            if (Imprint.has(input)) {
                anyImprint = true;
                break;
            }
        }
        if (!anyImprint) {
            // Hot path: almost every craft has no imprint at all.
            return stack;
        }
        return ImprintCarry.apply(ImprintCarry.Source.CRAFTING, inputs, onmm$remainders(grid, onmm$result), stack);
    }

    @Inject(method = "slotChangedCraftingGrid", at = @At("RETURN"))
    private static void onmm$forgetGrid(AbstractContainerMenu menu, Level level, Player player, CraftingContainer grid,
                                        ResultContainer result, CallbackInfo ci) {
        if (!level.isClientSide) {
            onmm$grid = null;
            onmm$result = null;
        }
    }

    /**
     * What each slot leaves behind after this craft (buckets, kept tools): such slots are not consumed, so they neither
     * count nor dilute. The recipe was set on the result container just before (setRecipeUsed succeeded, or the result
     * would be empty). A recipe that throws without a crafting player falls back to the items' own remainders.
     */
    @Unique
    private static List<ItemStack> onmm$remainders(CraftingContainer grid, ResultContainer result) {
        Recipe<?> recipe = result == null ? null : result.getRecipeUsed();
        if (recipe instanceof CraftingRecipe crafting) {
            try {
                return crafting.getRemainingItems(grid);
            } catch (RuntimeException ignored) {
                // fall through
            }
        }
        List<ItemStack> items = grid.getItems();
        ItemStack[] remainders = new ItemStack[items.size()];
        for (int i = 0; i < remainders.length; i++) {
            ItemStack input = items.get(i);
            remainders[i] = !input.isEmpty() && input.hasCraftingRemainingItem()
                    ? input.getCraftingRemainingItem() : ItemStack.EMPTY;
        }
        return List.of(remainders);
    }
}
