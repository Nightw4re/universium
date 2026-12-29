package com.universium.astraporta.block;

import com.universium.astrafabrica.api.Camouflages;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.server.level.ServerLevel;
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

/**
 * The borrowed looks of one construction block, unlit and lit. Astra Fabrica draws a borrowed look; here it is only
 * remembered, so that it stays with the block, and handed over for the place the block stands at. It does not tick.
 */
public class CamoEntity extends SyncedBlockEntity {
    /** Blocks that came into a level and have yet to tell Astra Fabrica what they look like. */
    private static final Queue<CamoEntity> APPEARED = new ConcurrentLinkedQueue<>();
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

    /** Saves and sends the block entity, and shows the look that goes with the block's state. */
    public void update() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
            show();
        }
    }

    /** Loading and moving put a block at a place Astra Fabrica knows nothing of yet; it is told at the next tick. */
    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level != null && !level.isClientSide()) {
            APPEARED.add(this);
        }
    }

    /** To be run every server tick: not while a chunk loads, when its level may not be read. */
    public static void showAppeared() {
        List<CamoEntity> early = new ArrayList<>();
        for (CamoEntity entity = APPEARED.poll(); entity != null; entity = APPEARED.poll()) {
            if (entity.isRemoved()) {
                continue;
            }
            if (entity.level.isLoaded(entity.worldPosition)) {
                entity.show();
            } else {
                early.add(entity);
            }
        }
        // Not loaded yet: asked again at the next tick.
        APPEARED.addAll(early);
    }

    public static void forgetAppeared() {
        APPEARED.clear();
    }

    private void show() {
        if (level instanceof ServerLevel server) {
            BlockState wanted = look(getBlockState().getValue(GateBlock.ACTIVE));
            // Every change is sent to all players of the level, so only a real one is made.
            if (Camouflages.look(server, worldPosition) != wanted) {
                Camouflages.set(server, worldPosition, wanted);
            }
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
