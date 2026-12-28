package com.universium.astrafabrica.block;

import com.universium.astrafabrica.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * What an energy interface was given and has not passed on yet, in the energy unit of the loader (FE and the like).
 * A flying ship of Astra Navis empties it into its store every tick, so how fast it charges depends only on the source.
 */
public class EnergyInterfaceBlockEntity extends BlockEntity implements EnergyStore {
    /** External units that make one unit of ship energy. */
    public static final int PER_SHIP_UNIT = 10;
    public static final long CAPACITY = 100_000;

    private long stored;

    public EnergyInterfaceBlockEntity(BlockPos pos, BlockState state) {
        this(Content.energyInterface.get(), pos, state);
    }

    protected EnergyInterfaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public long capacity() {
        return CAPACITY;
    }

    public long stored() {
        return stored;
    }

    /** Sets what is kept, within what fits. Also how a loader takes back an insert that was not committed. */
    public void store(long amount) {
        stored = Math.clamp(amount, 0, CAPACITY);
        setChanged();
    }

    /** Takes in as much of {@code amount} as fits and returns that. */
    public long insert(long amount) {
        long taken = Math.clamp(amount, 0, CAPACITY - stored);
        if (taken > 0) {
            store(stored + taken);
        }
        return taken;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        stored = input.getLongOr("energy", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("energy", stored);
    }
}
