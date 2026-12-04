package com.temog.notminelegacy.ohnomoremeteors.mixin;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An imprinted material (imprint.Imprint) shows the enchantment glint. ItemStack#hasFoil runs for every rendered
 * item, so the check is one tag lookup; the config is only read for a stack that actually carries an imprint.
 * Common (not client-only): hasFoil is not @OnlyIn, and the result only changes rendering.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackImprintFoilMixin {

    @Inject(method = "hasFoil", at = @At("RETURN"), cancellable = true)
    private void onmm$imprintGlint(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (Imprint.has(self) && onmm$glintEnabled()) {
            cir.setReturnValue(true);
        }
    }

    @Unique
    private static boolean onmm$glintEnabled() {
        try {
            return Config.IMPRINT_ENABLED.get() && Config.IMPRINT_GLINT.get();
        } catch (IllegalStateException e) {
            return true; // config not loaded yet (early search-tree / tooltip building)
        }
    }
}
