package com.universium.astrafabrica.stellar;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.FacingBlock;
import com.universium.astrafabrica.fluid.ReservoirBlock;
import com.universium.astrafabrica.fluid.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public class StellarGeneratorBlock extends FacingBlock implements EntityBlock {
    public StellarGeneratorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StellarGeneratorBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (level.isClientSide() || type != Content.stellarGenerator.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<StellarGeneratorBlockEntity>)
                (where, pos, now, generator) -> generator.tick();
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BucketItem && player.mayBuild()
                && level.getBlockEntity(pos) instanceof StellarGeneratorBlockEntity generator) {
            if (!level.isClientSide()) {
                generator.tanks().bucket(player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof StellarGeneratorBlockEntity generator) {
            Tanks.Held held = generator.tanks().held(0);
            server.sendOverlayMessage(Component.translatable("astrafabrica.stellar.state", generator.stored(),
                    held.isEmpty() ? Component.translatable("astrafabrica.reservoir.nothing")
                            : Component.translatable("astrafabrica.machine.tank", ReservoirBlock.name(held.fluid()),
                                    held.amount())));
        }
        return InteractionResult.SUCCESS;
    }
}
