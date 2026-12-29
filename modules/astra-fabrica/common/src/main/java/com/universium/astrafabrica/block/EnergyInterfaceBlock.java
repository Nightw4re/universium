package com.universium.astrafabrica.block;

import java.util.Locale;
import net.minecraft.core.Direction;
import com.universium.astrafabrica.Content;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jspecify.annotations.Nullable;
import net.minecraft.server.level.ServerLevel;
import com.universium.astrafabrica.api.Windows;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Where power comes in, for air holders and for ships: generators and cables of other mods feed it. It makes none itself. */
public class EnergyInterfaceBlock extends FacingBlock implements EntityBlock {
    public EnergyInterfaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyInterfaceBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (level.isClientSide() || type != Content.energyInterface.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<EnergyInterfaceBlockEntity>)
                (where, pos, now, port) -> port.pass();
    }

    /** An empty hand reads what is kept; sneaking it switches the side. A full one is left to place or use what it holds. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof EnergyInterfaceBlockEntity port) {
            if (player.isShiftKeyDown() && player.mayBuild()) {
                Direction side = hit.getDirection();
                var next = EnergyInterfaceBlockEntity.Way.values()[(port.way(side).ordinal() + 1) % 3];
                port.way(side, next);
                server.sendOverlayMessage(Component.translatable("astrafabrica.machine.face",
                        Component.translatable("astrafabrica.side." + side.getSerializedName()),
                        Component.translatable("astrafabrica.way." + next.name().toLowerCase(Locale.ROOT))));
                return InteractionResult.SUCCESS;
            }
            Windows.Reading aboard = Windows.reading((ServerLevel) level, pos);
            server.sendOverlayMessage(Component.translatable("astrafabrica.energy.stored",
                    aboard == null ? port.stored() : aboard.stored(),
                    aboard == null ? EnergyInterfaceBlockEntity.CAPACITY : aboard.capacity()));
        }
        return InteractionResult.SUCCESS;
    }
}
