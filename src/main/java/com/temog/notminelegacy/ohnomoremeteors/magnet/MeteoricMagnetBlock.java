package com.temog.notminelegacy.ohnomoremeteors.magnet;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.client.MagnetBlockClientFx;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModFrostery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Meteoric Magnet: a placed block that pulls or pushes nearby metal item entities and metal-clad mobs (the
 * ohnomoremeteors:metallic tags), like Meteoric gear's field but fixed in place.
 *
 * <ul>
 *   <li>Mode (Off / Pull / Push) and the redstone state are block state, so the client sees them with no packet, the
 *   model shows the mode, and an Off or powered magnet has no ticker at all.</li>
 *   <li>Right-click with an empty main hand cycles Off -> Pull -> Push -> Off (8-tick cooldown). Any other click passes,
 *   so blocks still place against it. Any redstone signal turns it off; the mode is kept.</li>
 *   <li>The work is in {@link MagnetBlockTicker}. The block has no inventory, so it only changes motion.</li>
 * </ul>
 */
public class MeteoricMagnetBlock extends BaseEntityBlock {

    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    /** Block event id for the switch effects (parameter: the new mode id). */
    public static final int EVENT_SWITCH = 1;
    public static final int HAND_COOLDOWN_TICKS = 8;

    public MeteoricMagnetBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(MODE, Mode.OFF).setValue(POWERED, false));
    }

    /** The block-state form of {@link MagnetMode}. */
    public enum Mode implements StringRepresentable {
        OFF(MagnetMode.OFF), PULL(MagnetMode.PULL), PUSH(MagnetMode.PUSH);

        private final MagnetMode magnet;

        Mode(MagnetMode magnet) {
            this.magnet = magnet;
        }

        public MagnetMode magnet() {
            return magnet;
        }

        public static Mode of(MagnetMode mode) {
            return values()[mode.ordinal()];
        }

        public Mode next() {
            return of(magnet.next());
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MODE, POWERED);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // A placed magnet is always Off (a broken one drops as a plain item).
        return defaultBlockState().setValue(MODE, Mode.OFF)
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MeteoricMagnetBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(MODE) == Mode.OFF || state.getValue(POWERED)) {
            return null; // Off or powered: no ticker at all
        }
        if (level.isClientSide) {
            BlockEntityTicker<MeteoricMagnetBlockEntity> client = (l, p, s, be) ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MagnetBlockClientFx.tick(l, p, s));
            return createTickerHelper(type, ModFrostery.METEORIC_MAGNET_BLOCK_ENTITY.get(), client);
        }
        return createTickerHelper(type, ModFrostery.METEORIC_MAGNET_BLOCK_ENTITY.get(), MagnetBlockTicker::serverTick);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        syncPowered(state, level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MeteoricMagnetBlockEntity magnet) {
            magnet.resetCharge(); // a copied block (item with block entity data) starts uncharged
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
        syncPowered(state, level, pos);
    }

    private static void syncPowered(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        boolean signal = level.hasNeighborSignal(pos);
        if (state.getValue(POWERED) != signal) {
            if (signal && level.getBlockEntity(pos) instanceof MeteoricMagnetBlockEntity magnet) {
                magnet.resetCharge(); // a redstone signal stops the field: the meteor charge starts again
            }
            level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS; // a held block still places, held items keep their use
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof MeteoricMagnetBlockEntity magnet)) {
            return InteractionResult.CONSUME;
        }
        long now = level.getGameTime();
        if (now - magnet.lastSwitchTick < HAND_COOLDOWN_TICKS) {
            return InteractionResult.CONSUME;
        }
        magnet.lastSwitchTick = now;
        Mode next = state.getValue(MODE).next();
        magnet.resetCharge(); // every mode change starts the meteor charge again
        level.setBlock(pos, state.setValue(MODE, next), Block.UPDATE_ALL);
        level.blockEvent(pos, this, EVENT_SWITCH, next.magnet().id());
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable("message.ohnomoremeteors.meteoric_magnet.mode",
                    Component.translatable(next.magnet().langKey())), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        if (id == EVENT_SWITCH) {
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MagnetBlockClientFx.onSwitch(level, pos, MagnetMode.fromId(param)));
            }
            return true; // must be true on the server too, or the event never reaches clients
        }
        return super.triggerEvent(state, level, pos, id, param);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ohnomoremeteors.meteoric_magnet").withStyle(ChatFormatting.GRAY));
    }

    /** The configured field radius (its own limit, independent of the armour field). */
    public static double effectiveRange() {
        return Config.MAGNET_BLOCK_RANGE.get();
    }

    /** The configured field size (never more than the armour field cap). */
    public static double effectiveStrength() {
        return Math.min(Config.MAGNET_BLOCK_STRENGTH.get(), Config.MAGNET_ARMOUR_FIELD_CAP.get());
    }
}
