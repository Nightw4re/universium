package com.universium.astrafabrica.machine;

/** The machines that work recipes: what their recipes are called and how much room they have. */
public enum MachineKind {
    /** b09 of the assignment. */
    PRESS("alloy_press", "pressing", 3, 1, 100_000);

    public final String block;
    /** The name of the recipe type. */
    public final String recipes;
    public final int inputs;
    public final int outputs;
    public final long energy;

    MachineKind(String block, String recipes, int inputs, int outputs, long energy) {
        this.block = block;
        this.recipes = recipes;
        this.inputs = inputs;
        this.outputs = outputs;
        this.energy = energy;
    }
}
