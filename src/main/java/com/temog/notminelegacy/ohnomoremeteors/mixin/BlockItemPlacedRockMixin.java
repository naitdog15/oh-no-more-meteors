package com.temog.notminelegacy.ohnomoremeteors.mixin;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import me.emafire003.dev.ohmymeteors.blocks.MeteoricRockBlock;
import me.emafire003.dev.ohmymeteors.blocks.RockTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Placed meteoric rock starts cold, layer 1 of 2 (meteoricRock.meteoricRockPlacedCold; FINDINGS S2-03, S2-17).
 *
 * Oh My, Meteors! meteoric rock's default state is HOT and Silk Touch drops the rock itself, so every placement would
 * hand out fresh HOT rock (unlimited imprints). This hooks the two states every BlockItem placement goes through, so it
 * also covers callers that use BlockItem#place directly and never fire Forge's place event (Quark's "dispensers place
 * blocks", other automation):
 * - BlockItem#getPlacementState: the state placed first. Client and server compute the same state, so the client shows
 *   no HOT flash.
 * - BlockItem#updateBlockStateFromTag: vanilla re-applies an item's BlockStateTag after placing, which could restore
 *   rock_temperature:"hot". Its result is cooled again (same flag 2 vanilla uses for that write).
 * Preserved rock is cooled too: a tagged preserved HOT rock could otherwise be placed and then unpreserved with an echo
 * shard. imprint.PlacedRockCooling (the Forge place event) stays as a backstop.
 *
 * Landing rock (OMM sets defaultBlockState with setBlockAndUpdate), crater building and /setblock never use a BlockItem,
 * so they keep their heat. Both targets are vanilla, so the names go through the refmap.
 */
@Mixin(BlockItem.class)
public abstract class BlockItemPlacedRockMixin {

    @Inject(method = "getPlacementState", at = @At("RETURN"), cancellable = true, require = 1)
    private void onmm$placeMeteoricRockCold(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
        BlockState state = cir.getReturnValue();
        if (onmm$needsCooling(state)) {
            cir.setReturnValue(state.setValue(MeteoricRockBlock.ROCK_TEMPERATURE, RockTemperature.NORMAL));
        }
    }

    @Inject(method = "updateBlockStateFromTag", at = @At("RETURN"), cancellable = true, require = 1)
    private void onmm$keepTaggedRockCold(BlockPos pos, Level level, ItemStack stack, BlockState placed,
                                         CallbackInfoReturnable<BlockState> cir) {
        BlockState state = cir.getReturnValue();
        if (onmm$needsCooling(state)) {
            BlockState cold = state.setValue(MeteoricRockBlock.ROCK_TEMPERATURE, RockTemperature.NORMAL);
            level.setBlock(pos, cold, 2);
            cir.setReturnValue(cold);
        }
    }

    /** Meteoric rock (preserved or not) that is not NORMAL, while the rule is on. */
    @Unique
    private static boolean onmm$needsCooling(BlockState state) {
        if (state == null || !(state.getBlock() instanceof MeteoricRockBlock)
                || state.getValue(MeteoricRockBlock.ROCK_TEMPERATURE) == RockTemperature.NORMAL) {
            return false;
        }
        try {
            return Config.METEORIC_ROCK_PLACED_COLD.get();
        } catch (RuntimeException e) {
            // Config not loaded yet: keep the rule on (the default).
            return true;
        }
    }
}
