package com.temog.notminelegacy.ohnomoremeteors.mixin;

import com.temog.notminelegacy.ohnomoremeteors.frostery.FrosteryBlockEntity;
import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintCarry;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Imprint carry-through for the furnace family (furnace, blast furnace, smoker; build stage S3). Separate from
 * AbstractFurnaceRepairMixin (Cindrite tempering), which it does not touch: repairable gear is never imprintable.
 *
 * - burn: the assembled result (second ItemStack local) gets the input's imprint through ImprintCarry (one input, one
 *   output, so an imprinted input gives an imprinted result; a recipe giving more items than that comes out plain).
 * - canBurn: vanilla only compares the output slot by item, and burn then grows the output stack, which keeps the tag
 *   already on it. One imprinted ingot left in the output would make every later plain ingot imprinted (and an
 *   imprinted result would vanish into a plain stack). So canBurn refuses whenever the next result's imprint level
 *   differs from the output slot's: the furnace waits, exactly as with a mismatched vanilla output. Only the imprint
 *   level is compared, never the whole tag, so other mods' NBT results behave as before. This guard is anti-exploit
 *   and stays on even when carry-through is turned off.
 *
 * The Frostery extends AbstractFurnaceBlockEntity: it never carries (not in the plan's station list), but keeps the
 * no-mix guard.
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceImprintMixin {

    @Shadow
    protected NonNullList<ItemStack> items;

    @SuppressWarnings("unchecked")
    @Inject(method = "canBurn", at = @At("RETURN"), cancellable = true)
    private void onmm$noImprintMix(RegistryAccess access, @Nullable Recipe<?> recipe, NonNullList<ItemStack> slots,
                                   int maxStackSize, CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue()) || recipe == null) {
            return;
        }
        ItemStack output = slots.get(2);
        if (output.isEmpty()) {
            return;
        }
        ItemStack input = slots.get(0);
        if (!Imprint.has(input) && !Imprint.has(output)) {
            // Hot path (twice per furnace tick): no imprint on either side, both levels are 0.
            return;
        }
        ItemStack expected = onmm$carry(input,
                ((Recipe<Container>) recipe).assemble((Container) (Object) this, access));
        if (Imprint.level(expected) != Imprint.level(output)) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "burn", at = @At("STORE"), ordinal = 1)
    private ItemStack onmm$carryIntoResult(ItemStack assembled) {
        return onmm$carry(this.items.get(0), assembled);
    }

    /** The result one smelt of {@code input} gives; shared by canBurn and burn so they always agree. */
    @Unique
    private ItemStack onmm$carry(ItemStack input, ItemStack assembled) {
        if (assembled.isEmpty() || (!Imprint.has(input) && !Imprint.has(assembled))) {
            return assembled;
        }
        List<ItemStack> inputs = List.of(input);
        // Vanilla-only boundary: only the vanilla furnace, blast furnace and smoker carry imprints through; the
        // Frostery and any other modded subclass reusing vanilla burn get copied imprints stripped (hunt round 4).
        net.minecraft.world.level.block.entity.BlockEntityType<?> type =
                ((net.minecraft.world.level.block.entity.BlockEntity) (Object) this).getType();
        if ((Object) this instanceof FrosteryBlockEntity
                || (type != net.minecraft.world.level.block.entity.BlockEntityType.FURNACE
                && type != net.minecraft.world.level.block.entity.BlockEntityType.BLAST_FURNACE
                && type != net.minecraft.world.level.block.entity.BlockEntityType.SMOKER)) {
            return ImprintCarry.stripCopied(inputs, assembled);
        }
        return ImprintCarry.apply(ImprintCarry.Source.FURNACE, inputs, null, assembled);
    }
}
