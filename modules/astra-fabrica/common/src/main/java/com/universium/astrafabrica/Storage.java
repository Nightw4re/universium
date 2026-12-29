package com.universium.astrafabrica;

import java.util.List;

/**
 * Nine of a raw material, an ingot or a crystal as one block, and back. The mod itself asks for none of these blocks;
 * they are for building, and for other mods that work with them.
 */
public record Storage(String block, String item) {
    public static final List<Storage> ALL = List.of(
            new Storage("raw_ferrite_block", "raw_ferrite"),
            new Storage("raw_trinium_block", "raw_trinium"),
            new Storage("raw_asterium_block", "raw_asterium"),
            new Storage("ferrite_block", "ferrite_ingot"),
            new Storage("trinium_block", "trinium_ingot"),
            new Storage("asterium_block", "asterium_ingot"),
            new Storage("prism_quartz_block", "prism_quartz"),
            new Storage("cryonite_block", "cryonite"),
            new Storage("resin_glob_block", "resin_glob"),
            new Storage("pyrite_flux_block", "pyrite_flux"),
            new Storage("pressure_pearl_block", "pressure_pearl"),
            new Storage("memory_shard_block", "memory_shard"),
            new Storage("dense_galena_block", "dense_galena"),
            new Storage("resonium_block", "resonium"),
            new Storage("nyx_glass_block", "nyx_glass"),
            new Storage("voltaic_crystal_block", "voltaic_crystal"),
            new Storage("iridium_nodule_block", "iridium_nodule"));

    /** Whether it is of something smelted, which looks like a block of iron rather than of raw iron. */
    public boolean ofIngots() {
        return item.endsWith("_ingot");
    }
}
