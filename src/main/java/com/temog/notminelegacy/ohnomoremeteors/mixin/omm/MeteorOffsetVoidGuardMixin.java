package com.temog.notminelegacy.ohnomoremeteors.mixin.omm;

import me.emafire003.dev.ohmymeteors.entities.MeteorProjectileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Server hang guard for Oh My Meteors' structure offset search.
 *
 * MeteorProjectileEntity.getOffset() walks down from the landing point with
 * {@code while (state.isAir() || state.is(FIRE)) pos = pos.below();} and no lower bound. Under the world's minimum
 * height Level.getBlockState() returns void air for ever, so a meteor that detonates over a column with no ground
 * (the End void, a hole down to the void, a cleared area) freezes the server thread.
 *
 * Every block read inside getOffset() is redirected: below the level's minimum build height it reads as bedrock, so
 * the walk stops at the bottom of the world. Inside the world nothing changes.
 */
@Mixin(value = MeteorProjectileEntity.class, remap = false)
public abstract class MeteorOffsetVoidGuardMixin {

    @Redirect(method = "getOffset",
            at = @At(value = "INVOKE", remap = true,
                    target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"),
            require = 1)
    private BlockState onmm$stopAtWorldBottom(Level level, BlockPos pos) {
        if (pos.getY() < level.getMinBuildHeight()) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        return level.getBlockState(pos);
    }
}
