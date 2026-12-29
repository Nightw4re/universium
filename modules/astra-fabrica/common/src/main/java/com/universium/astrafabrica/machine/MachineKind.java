package com.universium.astrafabrica.machine;

import com.universium.astrafabrica.research.ResearchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The machines that work recipes: what their recipes are called and how much room they have. */
public enum MachineKind {
    /** b09 of the assignment. */
    PRESS("alloy_press", "pressing", 3, 1, 1, 0, 0, 100_000),
    /** b08 of the assignment. */
    PROCESSOR("fluid_processor", "processing", 3, 1, 2, 1, 0, 100_000),
    /** b10 of the assignment: the machine that needs cards. */
    FABRICATOR("molecular_fabricator", "fabricating", 9, 4, 2, 0, 8, 8_000_000),
    /** b07 of the assignment: a template that stays, a blank card that is written. */
    SCANNER("data_scanner", "scanning", 2, 1, 0, 0, 0, 100_000),
    /** b11 of the assignment: experiments by the fields of {@code astrafabrica:research}. */
    LABORATORY("research_laboratory", "research", 6, 1, 1, 0, 0, 100_000);

    public final String block;
    /** The name of the recipe type. */
    public final String recipes;
    public final int inputs;
    public final int outputs;
    /** Tanks filled from outside, and tanks of what the machine makes. */
    public final int fluidInputs;
    public final int fluidOutputs;
    /** Places for technology cards. */
    public final int cards;

    /** The block entity of a machine of the kind. */
    public MachineBlockEntity create(BlockPos pos, BlockState state) {
        return this == LABORATORY ? new ResearchBlockEntity(pos, state) : new MachineBlockEntity(this, pos, state);
    }
    public final long energy;

    MachineKind(String block, String recipes, int inputs, int outputs, int fluidInputs, int fluidOutputs,
                int cards, long energy) {
        this.block = block;
        this.recipes = recipes;
        this.inputs = inputs;
        this.outputs = outputs;
        this.fluidInputs = fluidInputs;
        this.fluidOutputs = fluidOutputs;
        this.cards = cards;
        this.energy = energy;
    }
}
