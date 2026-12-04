package com.temog.notminelegacy.ohnomoremeteors.mixin;

import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintCarry;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Imprint carry-through for the smithing table (build stage S3).
 *
 * Only smithing upgrades (SmithingTransformRecipe, such as netherite) carry: the template slot is left out whatever it
 * is, and the base and the addition count one each. The base is gear and never carries an imprint, so an imprinted
 * addition is 1 of 2 = Magnetism II; Magnetism the base already has is copied by the recipe and kept when higher.
 *
 * Armour trims never carry: a trim material is decoration, and counting it would give Magnetism II on any armour for a
 * single imprinted ingot, much cheaper than crafting (a chestplate needs 4 of 8 imprinted ingots for II).
 *
 * createResult runs on both sides (the client predicts the result), so the change is a pure function of the slots.
 */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuImprintMixin extends ItemCombinerMenu {

    protected SmithingMenuImprintMixin(@Nullable MenuType<?> type, int containerId, Inventory inventory,
                                       ContainerLevelAccess access) {
        super(type, containerId, inventory, access);
    }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void onmm$carryImprint(CallbackInfo ci) {
        ItemStack result = this.resultSlots.getItem(0);
        if (result.isEmpty()) {
            return;
        }
        ItemStack template = this.inputSlots.getItem(0);
        ItemStack base = this.inputSlots.getItem(1);
        ItemStack addition = this.inputSlots.getItem(2);
        if (!Imprint.has(template) && !Imprint.has(base) && !Imprint.has(addition)) {
            return;
        }
        ItemStack out;
        if (this.resultSlots.getRecipeUsed() instanceof SmithingTransformRecipe) {
            out = ImprintCarry.apply(ImprintCarry.Source.SMITHING, List.of(base, addition), null, result);
        } else {
            out = ImprintCarry.stripCopied(List.of(template, base, addition), result);
        }
        if (out != result) {
            this.resultSlots.setItem(0, out);
        }
    }
}
