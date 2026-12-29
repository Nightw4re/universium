package com.universium.astrafabrica.block;

import com.universium.astrafabrica.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Burns what a furnace burns into energy: the first source of power a world has. */
public class ThermalDynamoBlock extends FacingBlock implements EntityBlock {
    public ThermalDynamoBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThermalDynamoBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (level.isClientSide() || type != Content.dynamo.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<ThermalDynamoBlockEntity>)
                (where, pos, now, dynamo) -> dynamo.tick();
    }

    /** Fuel in the hand goes in, as much as fits. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!ThermalDynamoBlockEntity.isFuel(stack)
                || !(level.getBlockEntity(pos) instanceof ThermalDynamoBlockEntity dynamo)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            dynamo.feed(stack);
            say((ServerPlayer) player, dynamo);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof ThermalDynamoBlockEntity dynamo) {
            say(server, dynamo);
        }
        return InteractionResult.SUCCESS;
    }

    private static void say(ServerPlayer player, ThermalDynamoBlockEntity dynamo) {
        player.sendOverlayMessage(Component.translatable("astrafabrica.dynamo.state", dynamo.stored(),
                ThermalDynamoBlockEntity.CAPACITY, dynamo.getItem(0).getCount()));
    }
}
