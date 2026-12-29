package com.universium.astrafabrica.archive;

import com.universium.astrafabrica.block.FacingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public class ArchiveBlock extends FacingBlock implements EntityBlock {
    public ArchiveBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArchiveBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof ArchiveBlockEntity archive) {
            archive.own(Owner.of(player));
        }
    }

    /** Opens only to those it serves. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof ArchiveBlockEntity archive) {
            if (archive.serves(Owner.of(player))) {
                server.openMenu(new SimpleMenuProvider((id, inventory, user) -> new ArchiveMenu(id, inventory, archive),
                        Component.translatable("block.astrafabrica.blueprint_archive")));
            } else {
                server.sendOverlayMessage(Component.translatable("astrafabrica.archive.locked"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
