package com.universium.astraporta.block;

import net.minecraft.nbt.CompoundTag;
import java.util.Objects;
import com.universium.astraporta.gate.Appearance;
import java.util.function.Supplier;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** The borrowed looks of one construction block. It does not tick. */
public class CamoEntity extends SyncedBlockEntity {
    private @Nullable BlockState inactive;
    private @Nullable BlockState active;
    /** Set while the gate is connected and its blocks are dressed for it. */
    private @Nullable Appearance appearance;
    private @Nullable GateRecord linked;
    private long linkedUntil = Long.MIN_VALUE;

    public CamoEntity(BlockPos pos, BlockState state) {
        this(Content.camoEntity.get(), pos, state);
    }

    protected CamoEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** For an interface: the gate it serves, remembered for a second. */
    GateRecord linkedGate(long now, Supplier<GateRecord> find) {
        if (now >= linkedUntil) {
            linked = find.get();
            linkedUntil = now + 20;
        }
        return linked;
    }

    public @Nullable Appearance appearance() {
        return appearance;
    }

    public void appearance(@Nullable Appearance value) {
        if (!Objects.equals(appearance, value)) {
            appearance = value;
            update();
        }
    }

    /** What the block looks like now, or null for its own look. */
    public @Nullable BlockState look(boolean lit) {
        return lit && active != null ? active : inactive;
    }

    /** What was set for the unlit or the lit block, without one standing in for the other. */
    public @Nullable BlockState own(boolean lit) {
        return lit ? active : inactive;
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
        if (appearance != null) {
            output.store("appearance", CompoundTag.CODEC, appearance.save());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        inactive = input.read("inactive", BlockState.CODEC).orElse(null);
        active = input.read("active", BlockState.CODEC).orElse(null);
        appearance = input.read("appearance", CompoundTag.CODEC).map(Appearance::load).orElse(null);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
