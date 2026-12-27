package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.Content;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

/** The block that will move groups of ordinary blocks. It faces whoever placed it. */
public class ControllerBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ControllerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ControllerBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller) {
            controller.own(player.getUUID());
        }
    }

    /** A signal that comes on opens a closed group and closes an open one. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   @Nullable Orientation orientation, boolean moved) {
        if (level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller) {
            boolean signal = server.hasNeighborSignal(pos);
            if (signal != controller.powered()) {
                controller.powered(signal);
                // Spinning follows the signal itself; its loss is seen by the tick.
                if (signal) {
                    controller.ask(level.getGameTime() + 1);
                }
            }
        }
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                           BlockEntityType<T> type) {
        if (type != Content.controller.get()) {
            return null;
        }
        return level.isClientSide()
                ? (in, pos, at, entity) -> Spinning.tick(in, (ControllerBlockEntity) entity)
                : (in, pos, at, entity) -> ControllerBlockEntity.tick(in, pos, at, (ControllerBlockEntity) entity);
    }

    /** Until the controller has a screen: a use with an empty hand turns the way, a sneaking one adds distance. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer one
                && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller) {
            if (!Selection.mayChange(one.level(), one, controller)) {
                one.sendOverlayMessage(Component.translatable("astrafabrica.motion.not_yours"));
            } else if (controller.busy()) {
                one.sendOverlayMessage(Component.translatable("astrafabrica.motion.close_first"));
            } else {
                Direction way = controller.way();
                int distance = controller.distance();
                if (player.isShiftKeyDown()) {
                    // A turn is a quarter or a half.
                    distance = distance % (controller.group().kind() == ControllerBlockEntity.Kind.ROTATE ? 2
                            : Motion.farthest(one.level().getServer())) + 1;
                } else {
                    way = Direction.values()[(way.ordinal() + 1) % Direction.values().length];
                    // After all six ways comes the next kind of movement.
                    if (way == Direction.DOWN) {
                        var kinds = ControllerBlockEntity.Kind.values();
                        controller.kind(kinds[(controller.group().kind().ordinal() + 1) % kinds.length]);
                    }
                }
                controller.moves(way, distance);
                Component towards = Component.translatable("astrafabrica.motion.way." + way.getSerializedName());
                one.sendOverlayMessage(switch (controller.group().kind()) {
                    case SHIFT -> Component.translatable("astrafabrica.motion.moves", towards, distance);
                    case HIDE -> Component.translatable("astrafabrica.motion.hides", towards);
                    case TELESCOPE -> Component.translatable("astrafabrica.motion.telescopes", towards);
                    case ROTATE -> Component.translatable("astrafabrica.motion.turns", towards,
                            Math.min(distance, 2) * 90);
                    case SPIN -> Component.translatable("astrafabrica.motion.spins", towards);
                });
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
