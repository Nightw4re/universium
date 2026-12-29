package com.universium.astranavis.block;

import com.universium.astranavis.item.UpgradeCard;
import com.universium.astranavis.menu.UpgradeMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A module that takes upgrade cards: one that makes it stronger and one that makes it take less power. The cards in
 * it are part of its state, so that they travel with a ship like the block itself.
 */
public class UpgradeBlock extends ModuleBlock {
    public static final IntegerProperty STRENGTH = IntegerProperty.create("strength", 0, 6);
    public static final IntegerProperty EFFICIENCY = IntegerProperty.create("efficiency", 0, 3);

    private final int strongest;

    /** {@code strongest} is the highest tier of strength the module has numbers for. */
    public UpgradeBlock(Properties properties, Aim aim, int strongest) {
        super(properties, aim);
        this.strongest = strongest;
    }

    public boolean takes(UpgradeCard card) {
        return card.kind() != UpgradeCard.Kind.STRENGTH || card.tier() <= strongest;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STRENGTH, EFFICIENCY);
    }

    /** The cards a block of this kind holds, as items. */
    public static List<ItemStack> cards(BlockState state) {
        List<ItemStack> cards = new ArrayList<>();
        for (UpgradeCard.Kind kind : UpgradeCard.Kind.values()) {
            int tier = state.getValue(kind.property());
            if (tier > 0) {
                cards.add(UpgradeCard.stack(kind, tier));
            }
        }
        return cards;
    }

    /** A card in the hand goes in, and the one it replaces comes back. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof UpgradeCard card)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!takes(card)) {
            if (player instanceof ServerPlayer one) {
                one.sendOverlayMessage(Component.translatable("astranavis.upgrade.engine_only"));
            }
            return InteractionResult.CONSUME;
        }
        int before = state.getValue(card.kind().property());
        if (before == card.tier()) {
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(card.kind().property(), card.tier()), Block.UPDATE_CLIENTS);
            stack.consume(1, player);
            if (before > 0 && !player.hasInfiniteMaterials()) {
                ItemStack back = UpgradeCard.stack(card.kind(), before);
                if (!player.getInventory().add(back)) {
                    Block.popResource(level, pos, back);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** An empty hand opens the window. A full one is left to place or use what it holds. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer one && level instanceof ServerLevel server) {
            UpgradeMenu.open(one, server, pos, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        drops.addAll(cards(state));
        return drops;
    }

    /** Creative mode drops no block: the cards in it drop all the same, so that nothing put in is lost. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative()) {
            cards(state).forEach(card -> Block.popResource(level, pos, card));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
