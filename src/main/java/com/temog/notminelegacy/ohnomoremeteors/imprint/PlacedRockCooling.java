package com.temog.notminelegacy.ohnomoremeteors.imprint;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.fix.OmmFixes;
import me.emafire003.dev.ohmymeteors.blocks.MeteoricRockBlock;
import me.emafire003.dev.ohmymeteors.blocks.RockTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Placed meteoric rock starts cold (meteoricRock.meteoricRockPlacedCold, default on), layer 2 of 2: the backstop.
 * Layer 1 is mixin.BlockItemPlacedRockMixin (every BlockItem placement, including automation that never fires this
 * event); this event also catches a placement that re-applied HOT from item NBT (BlockStateTag) after that.
 *
 * Oh My, Meteors! meteoric rock's default block state is HOT and its loot table drops the rock itself to Silk Touch. So
 * without this, Silk Touch + place would hand out fresh HOT rock forever and make imprints unlimited, against D2 ("HOT
 * rock only comes from landings"). An entity placement (player, fake player, deployer...) of meteoric rock, preserved or not,
 * is set to NORMAL right after it lands. Landing rock (OMM sets it with setBlockAndUpdate), crater building and structure
 * placement never fire this event, so they keep their heat.
 *
 * LOWEST priority and not receiving cancelled events, so a protection mod that cancels the placement runs first and
 * the block is never touched for a refused placement.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlacedRockCooling {

    private PlacedRockCooling() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        LevelAccessor level = event.getLevel();
        if (level.isClientSide() || !(event.getPlacedBlock().getBlock() instanceof MeteoricRockBlock)) {
            return;
        }
        try {
            if (!Config.METEORIC_ROCK_PLACED_COLD.get()) {
                return;
            }
            BlockPos pos = event.getPos();
            // Read the world, not the snapshot: the rock must really be there now (an enderman fires this event before
            // it places its block).
            BlockState current = level.getBlockState(pos);
            // Preserved rock too (FINDINGS S2-17): a preserved HOT rock could be unpreserved with an echo shard later.
            if (!(current.getBlock() instanceof MeteoricRockBlock)
                    || current.getValue(MeteoricRockBlock.ROCK_TEMPERATURE) == RockTemperature.NORMAL) {
                return;
            }
            level.setBlock(pos, current.setValue(MeteoricRockBlock.ROCK_TEMPERATURE, RockTemperature.NORMAL), Block.UPDATE_ALL);
        } catch (RuntimeException ex) {
            OmmFixes.warnOnce("meteoricRockPlacedCold", "Cooling a placed meteoric rock failed; it keeps its heat.", ex);
        }
    }
}
