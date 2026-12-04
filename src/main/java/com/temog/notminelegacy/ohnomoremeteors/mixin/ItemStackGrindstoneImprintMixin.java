package com.temog.notminelegacy.ohnomoremeteors.mixin;

import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintStrip;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Lets imprinted materials into the grindstone (build stage S3, imprint.ImprintStrip).
 *
 * The grindstone's two input slots (and its shift-click, which goes through the same slot check) only accept damageable
 * items, enchanted books, enchanted items, or a stack whose Forge IForgeItemStack#canGrindstoneRepair() is true. A plain
 * imprinted ingot is none of these, so it could never be stripped. ItemStack does not declare canGrindstoneRepair()
 * itself (it inherits the interface default), so this mixin ADDS the method to ItemStack, which overrides the default:
 * the same body as Forge's default (ask the item), plus imprinted materials. The grindstone is the only caller in Forge
 * 47.4.10. A Forge method, not a vanilla one, so the name is never obfuscated and needs no refmap entry.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackGrindstoneImprintMixin {

    public boolean canGrindstoneRepair() {
        ItemStack self = (ItemStack) (Object) this;
        return self.getItem().canGrindstoneRepair(self) || ImprintStrip.strippable(self);
    }
}
