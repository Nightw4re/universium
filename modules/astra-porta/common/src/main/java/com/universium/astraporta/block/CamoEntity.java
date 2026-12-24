package com.universium.astraporta.block;

import com.universium.astraporta.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** The borrowed looks of one construction block. It does not tick. */
public class CamoEntity extends BlockEntity {
    private @Nullable BlockState inactive;
    private @Nullable BlockState active;

    public CamoEntity(BlockPos pos, BlockState state) {
        this(Content.camoEntity.get(), pos, state);
    }

    protected CamoEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** What the block looks like now, or null for its own look. */
    public @Nullable BlockState look(boolean lit) {
        return lit && active != null ? active : inactive;
    }

    public void look(boolean lit, @Nullable BlockState look) {
        if (lit) {
            active = look;
        } else {
            inactive = look;
        }
        update();
    }

    public void clearLooks() {
        inactive = null;
        active = null;
        update();
    }

    /** Saves and sends the block entity, and hides the block's own model while it borrows one. */
    public void update() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            BlockState shown = state.setValue(GateBlock.CAMO, look(state.getValue(GateBlock.ACTIVE)) != null);
            level.setBlock(worldPosition, shown, 2);
            level.sendBlockUpdated(worldPosition, state, shown, 2);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("inactive", BlockState.CODEC, inactive);
        output.storeNullable("active", BlockState.CODEC, active);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        inactive = input.read("inactive", BlockState.CODEC).orElse(null);
        active = input.read("active", BlockState.CODEC).orElse(null);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
