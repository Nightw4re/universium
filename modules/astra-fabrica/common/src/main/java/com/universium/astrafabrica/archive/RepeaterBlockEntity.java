package com.universium.astrafabrica.archive;

import com.universium.astrafabrica.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A repeater of the archives: it only stands there and is counted. */
public class RepeaterBlockEntity extends BlockEntity {
    public RepeaterBlockEntity(BlockPos pos, BlockState state) {
        super(Content.repeater.get(), pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level instanceof ServerLevel server) {
            ArchiveNetwork.add(server, worldPosition);
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level instanceof ServerLevel server) {
            ArchiveNetwork.add(server, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel server) {
            ArchiveNetwork.remove(server, worldPosition);
        }
    }
}
