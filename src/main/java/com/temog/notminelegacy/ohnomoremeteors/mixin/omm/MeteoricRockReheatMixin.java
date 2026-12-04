package com.temog.notminelegacy.ohnomoremeteors.mixin.omm;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.fix.OmmFixes;
import me.emafire003.dev.ohmymeteors.blocks.MeteoricRockBlock;
import me.emafire003.dev.ohmymeteors.blocks.RockTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * D2: Oh My, Meteors! lets flint and steel or a fire charge reheat unpreserved meteoric rock for free (normal -> mid ->
 * hot), which would make HOT rock, and so meteoric imprints, unlimited. meteoricRock.meteoricRockReheat picks:
 *  - DISABLED (default): the click is consumed before OMM's code on both sides. Nothing heats, the item is not used, no
 *    fire is lit on the rock face (returning PASS would let the item's own useOn light fire and cost durability), and
 *    the server shows an actionbar hint when the rock is not already hot.
 *  - COST: OMM reheats as usual; at every return of OMM's use, the server compares the rock with the state the click
 *    started from and, when OMM changed it, charges the item (flint and steel durability, or one fire charge).
 *    Creative players pay nothing. The client returns CONSUME before OMM so it never predicts a fire placement.
 *  - VANILLA: OMM's behaviour, untouched.
 * Echo shard (preserve toggle) and snowball (cooling) are never touched; a PRESERVED rock is left to OMM.
 *
 * use(...) is a vanilla Block override declared in MeteoricRockBlock, so the name goes through the refmap (no
 * remap = false), like MeteoricRockQuenchMixin. RETURN (every return), not TAIL: the flint path returns early.
 */
@Mixin(MeteoricRockBlock.class)
public abstract class MeteoricRockReheatMixin {

    @Inject(
            method = "use(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void onmm$gateReheat(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        try {
            if (!onmm$isHeatItem(player.getItemInHand(hand)) || state.getValue(MeteoricRockBlock.PRESERVED)) {
                return;
            }
            Config.ReheatMode mode = Config.METEORIC_ROCK_REHEAT.get();
            if (mode == Config.ReheatMode.VANILLA) {
                return;
            }
            if (level.isClientSide()) {
                // OMM's client side returns PASS, which makes the client predict the item's own use (a ghost fire). The
                // server never lets the item act here (OMM or this mixin consumes the click), so agree with it.
                cir.setReturnValue(InteractionResult.CONSUME);
                return;
            }
            if (mode == Config.ReheatMode.DISABLED) {
                if (state.getValue(MeteoricRockBlock.ROCK_TEMPERATURE) != RockTemperature.HOT) {
                    player.displayClientMessage(
                            Component.translatable("message." + OhNoMoreMeteors.MODID + ".reheat_disabled"), true);
                }
                cir.setReturnValue(InteractionResult.CONSUME);
            }
            // COST: OMM runs; the RETURN inject charges for it.
        } catch (RuntimeException ex) {
            OmmFixes.warnOnce("meteoricRockReheat", "The meteoric rock reheat rule failed; Oh My, Meteors! behaviour is used.", ex);
        }
    }

    @Inject(
            method = "use(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("RETURN"), require = 1)
    private void onmm$chargeReheat(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                   BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        try {
            if (level.isClientSide()) {
                return;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (!onmm$isHeatItem(stack) || Config.METEORIC_ROCK_REHEAT.get() != Config.ReheatMode.COST) {
                return;
            }
            // `state` is the rock as the click found it; OMM only writes the block when it promoted the temperature.
            BlockState after = level.getBlockState(pos);
            if (after == state || !(after.getBlock() instanceof MeteoricRockBlock)
                    || after.getValue(MeteoricRockBlock.ROCK_TEMPERATURE) == state.getValue(MeteoricRockBlock.ROCK_TEMPERATURE)) {
                return;
            }
            if (player.getAbilities().instabuild) {
                return;
            }
            if (stack.is(Items.FLINT_AND_STEEL)) {
                int cost = Config.METEORIC_ROCK_REHEAT_DURABILITY_COST.get();
                if (cost > 0) {
                    stack.hurtAndBreak(cost, player, p -> p.broadcastBreakEvent(hand));
                }
            } else {
                stack.shrink(1);
            }
        } catch (RuntimeException ex) {
            OmmFixes.warnOnce("meteoricRockReheatCost", "Charging for a meteoric rock reheat failed; this reheat was free.", ex);
        }
    }

    @Unique
    private static boolean onmm$isHeatItem(ItemStack stack) {
        return stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE);
    }
}
