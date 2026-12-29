package com.universium.astrafabrica.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Fluid Reservoir, b36: one tank. A bucket fills or empties it, an empty hand is told what is in it, and sneaking
 * with an empty hand keeps it for the fluid that is in it, or lets it take any again.
 */
public class ReservoirBlock extends Block implements EntityBlock {
    public ReservoirBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ReservoirBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BucketItem && player.mayBuild()
                && level.getBlockEntity(pos) instanceof ReservoirBlockEntity reservoir) {
            if (!level.isClientSide()) {
                reservoir.tanks().bucket(player, hand);
                tell(player, reservoir.tanks());
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ReservoirBlockEntity reservoir) {
            Tanks tanks = reservoir.tanks();
            if (player.isShiftKeyDown() && player.mayBuild()) {
                tanks.only(tanks.only() == Fluids.EMPTY ? tanks.held(0).fluid() : Fluids.EMPTY);
            }
            tell(player, tanks);
        }
        return InteractionResult.SUCCESS;
    }

    private static void tell(Player player, Tanks tanks) {
        if (player instanceof ServerPlayer server) {
            Tanks.Held held = tanks.held(0);
            Component line = Component.translatable("astrafabrica.reservoir.holds",
                    held.isEmpty() ? Component.translatable("astrafabrica.reservoir.nothing") : name(held.fluid()),
                    held.amount(), tanks.capacity());
            if (tanks.only() != Fluids.EMPTY) {
                line = line.copy().append(" ")
                        .append(Component.translatable("astrafabrica.reservoir.only", name(tanks.only())));
            }
            server.sendSystemMessage(line, true);
        }
    }

    public static Component name(Fluid fluid) {
        var id = BuiltInRegistries.FLUID.getKey(fluid);
        return Component.translatable("fluid." + id.getNamespace() + "." + id.getPath());
    }
}
