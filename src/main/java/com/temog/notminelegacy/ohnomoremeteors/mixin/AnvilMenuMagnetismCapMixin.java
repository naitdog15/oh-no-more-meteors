package com.temog.notminelegacy.ohnomoremeteors.mixin;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintCarry;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * No Magnetism promotion in the anvil (imprint.anvilPromotion, default off; build stage S3).
 *
 * Vanilla raises a shared enchantment by one when both sides have the same level (I + I = II). For Magnetism that
 * would turn imprints into a level ladder, so after the anvil computed its result the Magnetism level is capped at the
 * higher of the two inputs. Everything else of the vanilla result (other enchantments, repair, rename) is kept.
 *
 * RETURN (every return, not TAIL) so results set by other mods through AnvilUpdateEvent are capped too. Only an
 * actual promotion is capped: a result whose Magnetism did not come from the inputs (another mod adding it on
 * purpose) is left alone. The XP cost was already computed at the promoted level and is not lowered (known limit).
 * createResult runs on both sides, so the cap is a pure function of the slots.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMagnetismCapMixin extends ItemCombinerMenu {

    protected AnvilMenuMagnetismCapMixin(@Nullable MenuType<?> type, int containerId, Inventory inventory,
                                         ContainerLevelAccess access) {
        super(type, containerId, inventory, access);
    }

    @Inject(method = "createResult", at = @At("RETURN"))
    private void onmm$capMagnetism(CallbackInfo ci) {
        ItemStack result = this.resultSlots.getItem(0);
        if (result.isEmpty()) {
            return;
        }
        int resultLevel = ImprintCarry.magnetismLevel(result);
        if (resultLevel <= 0 || ImprintCarry.read(Config.IMPRINT_ANVIL_PROMOTION, false)) {
            return;
        }
        int inputLevel = Math.max(ImprintCarry.magnetismLevel(this.inputSlots.getItem(0)),
                ImprintCarry.magnetismLevel(this.inputSlots.getItem(1)));
        if (inputLevel <= 0 || resultLevel <= inputLevel) {
            return;
        }
        this.resultSlots.setItem(0, ImprintCarry.withMagnetismLevel(result, inputLevel));
        this.broadcastChanges();
    }
}
