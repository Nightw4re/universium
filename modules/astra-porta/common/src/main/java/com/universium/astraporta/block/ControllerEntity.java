package com.universium.astraporta.block;

import com.universium.astraporta.Content;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class ControllerEntity extends BlockEntity {
    private @Nullable UUID gate;

    public ControllerEntity(BlockPos pos, BlockState state) {
        super(Content.controllerEntity.get(), pos, state);
    }

    public @Nullable UUID gate() {
        return gate;
    }

    public void pair(@Nullable UUID value) {
        gate = value;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("gate", UUIDUtil.CODEC, gate);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gate = input.read("gate", UUIDUtil.CODEC).orElse(null);
    }
}
