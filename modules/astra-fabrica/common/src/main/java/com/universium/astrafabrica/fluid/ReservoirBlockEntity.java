package com.universium.astrafabrica.fluid;

import com.universium.astrafabrica.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** 32 buckets of one fluid, which stay with the block when it is mined. */
public class ReservoirBlockEntity extends BlockEntity implements FluidStore {
    public static final int CAPACITY = 32 * Tanks.BUCKET;

    private final Tanks tanks = new Tanks(1, 0, CAPACITY, true, this::setChanged);

    public ReservoirBlockEntity(BlockPos pos, BlockState state) {
        super(Content.reservoir.get(), pos, state);
    }

    @Override
    public Tanks tanks() {
        return tanks;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tanks.load(input);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tanks.save(output);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        ReservoirContents contents = components.get(Content.reservoirContents.get());
        if (contents != null) {
            tanks.set(0, contents.held());
            tanks.only(contents.only());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tanks.held(0).isEmpty() || tanks.only() != Fluids.EMPTY) {
            components.set(Content.reservoirContents.get(), new ReservoirContents(tanks.held(0), tanks.only()));
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("tanks");
        output.discard("only");
    }
}
