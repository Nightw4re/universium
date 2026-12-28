package com.universium.astrafabrica.machine;

/** The machines that work recipes: what their recipes are called and how much room they have. */
public enum MachineKind {
    /** b09 of the assignment. */
    PRESS("alloy_press", "pressing", 3, 1, 1, 0, 100_000),
    /** b08 of the assignment. */
    PROCESSOR("fluid_processor", "processing", 3, 1, 2, 1, 100_000);

    public final String block;
    /** The name of the recipe type. */
    public final String recipes;
    public final int inputs;
    public final int outputs;
    /** Tanks filled from outside, and tanks of what the machine makes. */
    public final int fluidInputs;
    public final int fluidOutputs;
    public final long energy;

    MachineKind(String block, String recipes, int inputs, int outputs, int fluidInputs, int fluidOutputs,
                long energy) {
        this.block = block;
        this.recipes = recipes;
        this.inputs = inputs;
        this.outputs = outputs;
        this.fluidInputs = fluidInputs;
        this.fluidOutputs = fluidOutputs;
        this.energy = energy;
    }
}
