package com.universium.astrafabrica;

import java.util.ArrayList;
import java.util.List;

/**
 * The materials of the assignment that are found in the world, besides the two metals: what is mined, what is carried
 * away from it and how it lies. Where each grows is data: the biome tag {@code has_<key>}; an empty tag stops it.
 */
public enum Source {
    HALITE("halite", "halite", "halite", Form.POCKET),
    PRISM_QUARTZ("prism_quartz", "prism_quartz_ore", "prism_quartz", Form.VEIN),
    SILICA_SAND("silica_sand", "silica_sand", "silica_sand", Form.POCKET),
    CRYONITE("cryonite", "cryonite_ore", "cryonite", Form.VEIN),
    RESIN_GLOB("resin_glob", "resin_bulb", "resin_glob", Form.REGROWS),
    PYRITE_FLUX("pyrite_flux", "pyrite_flux_cluster", "pyrite_flux", Form.CRYSTAL),
    PRESSURE_PEARL("pressure_pearl", "pressure_pearl_cluster", "pressure_pearl", Form.CRYSTAL),
    MEMORY_SHARD("memory_shard", "memory_wreck", "memory_shard", Form.REGROWS),
    DENSE_GALENA("dense_galena", "dense_galena_ore", "dense_galena", Form.VEIN),
    ASTERIUM("asterium", "asterium_ore", "raw_asterium", Form.VEIN),
    RESONIUM("resonium", "resonium_cluster", "resonium", Form.CRYSTAL),
    NYX_GLASS("nyx_glass", "nyx_glass_cluster", "nyx_glass", Form.CRYSTAL),
    VOLTAIC_CRYSTAL("voltaic_crystal", "voltaic_crystal_cluster", "voltaic_crystal", Form.CRYSTAL),
    COMET_ICE("comet_ice", "comet_ice", "comet_ice", Form.RARE),
    IRIDIUM("iridium", "iridium_ore", "iridium_nodule", Form.RARE);

    /** How it lies in the world. */
    public enum Form {
        /** A vein in stone, like any ore. */
        VEIN,
        /** A budding block in the rock, which grows its crystal again and again. */
        CRYSTAL,
        /** A rarer vein, of what mostly comes from asteroids. */
        RARE,
        /** A pocket by a shore, a block of its own. */
        POCKET,
        /** Picked by hand from where it stands, where it grows again. */
        REGROWS
    }

    public final String key;
    /** The name of the block in the world. */
    public final String block;
    /** The name of the item carried away. */
    public final String item;
    public final Form form;

    Source(String key, String block, String item, Form form) {
        this.key = key;
        this.block = block;
        this.item = item;
        this.form = form;
    }

    /** Whether the block stands in stone and so has one of deepslate beside it. */
    public boolean inStone() {
        return form == Form.VEIN || form == Form.RARE && !block.equals(item);
    }

    /** The name of the block that grows a crystal. */
    public String budding() {
        return "budding_" + key;
    }

    /** The names of what grows on it, smallest first; the last is {@link #block}. */
    public List<String> stages() {
        return List.of("small_" + key + "_bud", "medium_" + key + "_bud", "large_" + key + "_bud", block);
    }

    /** The names of its blocks. */
    public List<String> blocks() {
        if (form == Form.CRYSTAL) {
            List<String> all = new ArrayList<>(stages());
            all.add(0, budding());
            return all;
        }
        return inStone() ? List.of(block, "deepslate_" + block) : List.of(block);
    }
}
