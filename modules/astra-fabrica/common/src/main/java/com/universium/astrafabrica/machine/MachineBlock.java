package com.universium.astrafabrica.machine;

import net.minecraft.world.item.Items;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astrafabrica.archive.Owner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.FacingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** The block of a machine that works recipes. */
public class MachineBlock extends FacingBlock implements EntityBlock {
    private final MachineKind kind;

    public MachineBlock(MachineKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return kind.create(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (level.isClientSide() || type != Content.machines.get(kind).get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<MachineBlockEntity>)
                (where, pos, now, machine) -> machine.tick();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.own(Owner.of(player));
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BucketItem && player.mayBuild()
                && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            if (player instanceof ServerPlayer server && !PlayerProperties.mayUseMachine(server, state.getBlock())
                    && !stack.is(Items.BUCKET)) {
                // Drawing fluid out stays free; pouring in does not.
                server.sendOverlayMessage(Component.translatable("astrafabrica.property.machine"));
                return InteractionResult.SUCCESS;
            }
            if (!level.isClientSide()) {
                machine.tanks().bucket(player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            boolean may = PlayerProperties.mayUseMachine(server, state.getBlock());
            if (may && player.isShiftKeyDown() && player.mayBuild()) {
                Direction side = hit.getDirection();
                Face next = Face.values()[(machine.face(side).ordinal() + 1) % Face.values().length];
                machine.face(side, next);
                server.sendOverlayMessage(Component.translatable("astrafabrica.machine.face",
                        Component.translatable("astrafabrica.side." + side.getSerializedName()),
                        Component.translatable("astrafabrica.face." + next.name().toLowerCase(Locale.ROOT))));
                return InteractionResult.SUCCESS;
            }
            if (!may) {
                server.sendOverlayMessage(Component.translatable("astrafabrica.property.machine"));
            }
            server.openMenu(machine.menus());
        }
        return InteractionResult.SUCCESS;
    }
}
