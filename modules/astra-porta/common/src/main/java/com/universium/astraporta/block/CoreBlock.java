package com.universium.astraporta.block;

import com.universium.astraporta.Content;
import com.universium.astraporta.core.security.Access.Permission;
import com.universium.astraporta.item.ItemData;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.ui.GateControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** The control unit of a gate and the carrier of its identity. */
public class CoreBlock extends GateBlock {
    public CoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoreEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CoreEntity core
                && core.bind(stack.get(Content.gateRef.get()),
                        placer instanceof Player player ? player.getUUID() : null) == null
                && placer instanceof ServerPlayer player) {
            if (core.resolve() == CoreEntity.Standing.REVOKED) {
                // Put there past the item, which would have refused it.
                level.setBlock(pos, Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                player.sendOverlayMessage(Component.translatable("astraporta.core.recreated"));
            } else {
                explain(core, player);
            }
        }
    }

    /** The gate of the Core there, telling the player why when it has none. */
    private static @Nullable GateRecord gateOf(Level level, BlockPos pos, ServerPlayer player) {
        if (!(level.getBlockEntity(pos) instanceof CoreEntity core)) {
            return null;
        }
        GateRecord record = core.record();
        if (record == null) {
            explain(core, player);
        }
        return record;
    }

    private static void explain(CoreEntity core, ServerPlayer player) {
        CoreEntity.Standing standing = core.resolve();
        if (standing == CoreEntity.Standing.UNVERIFIED) {
            core.verify();
        }
        if (standing != CoreEntity.Standing.VALID) {
            player.sendOverlayMessage(
                    Component.translatable("astraporta.core." + standing.name().toLowerCase(Locale.ROOT)));
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Content.accessCard.get())) {
            if (player instanceof ServerPlayer serverPlayer
                    && gateOf(level, pos, serverPlayer) instanceof GateRecord record) {
                importCard(record, stack, serverPlayer);
            }
            return InteractionResult.SUCCESS;
        }
        for (var entry : Content.upgrades.entrySet()) {
            if (stack.is(entry.getValue().get())) {
                if (player instanceof ServerPlayer serverPlayer
                        && gateOf(level, pos, serverPlayer) instanceof GateRecord record) {
                    insert(record, entry.getKey(), stack, serverPlayer);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** The gate keeps the key and offers it to the destination that asks for it. */
    private static void importCard(GateRecord record, ItemStack stack, ServerPlayer player) {
        var data = ItemData.read(stack);
        String address = data.getStringOr("address", "");
        if (!GateControl.permits(record, player, Permission.CONFIGURE)) {
            player.sendOverlayMessage(Component.translatable("astraporta.fail.no_permission"));
        } else if (!address.isEmpty() && record.cards.size() < 64) {
            record.cards.put(address, data.getStringOr("secret", ""));
            record.changed();
            player.sendOverlayMessage(Component.translatable("astraporta.card.imported"));
        }
    }

    private static void insert(GateRecord record, Upgrade upgrade, ItemStack stack, ServerPlayer player) {
        if (!GateControl.permits(record, player, Permission.CONFIGURE)) {
            player.sendOverlayMessage(Component.translatable("astraporta.fail.no_permission"));
        } else if (record.insert(upgrade)) {
            if (!player.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
        } else {
            player.sendOverlayMessage(Component.translatable("astraporta.fail.no_slot"));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        InteractionResult camo = super.useWithoutItem(state, level, pos, player, hit);
        if (camo != InteractionResult.PASS) {
            return camo;
        }
        if (player instanceof ServerPlayer serverPlayer
                && gateOf(level, pos, serverPlayer) instanceof GateRecord record) {
            GateControl.openCore(serverPlayer, record);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        ItemStack stack = new ItemStack(this);
        // A copy made in creative mode names the address but takes over nothing while the original stands.
        if (level.getBlockEntity(pos) instanceof CoreEntity core && core.ref() != null) {
            stack.set(Content.gateRef.get(), core.ref());
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("block.astraporta.portal_core"));
        }
        return stack;
    }
}
