package com.universium.astranavis.ship;

import com.universium.astranavis.block.HeavyBlock;
import com.universium.astranavis.block.UpgradeBlock;
import com.universium.astranavis.core.ModuleKind;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a block does with the cards in it. The numbers of a tier of strength are those of
 * {@code ship_module/<block>/<tier>.json}; a block without one of its own stays as it is.
 */
public final class Upgrades {
    /** The share of the power a module takes with each tier of efficiency. */
    private static final double[] SHARE = {1, 0.8, 0.65, 0.5};

    private Upgrades() {
    }

    public static BlockState upgraded(BlockState state) {
        return state.getBlock() instanceof HeavyBlock heavy ? heavy.upgraded(state) : state;
    }

    public static int strength(BlockState state) {
        return state.hasProperty(UpgradeBlock.STRENGTH) ? state.getValue(UpgradeBlock.STRENGTH) : 0;
    }

    /** Null for a block that is no module. */
    public static ModuleKind kind(Map<Identifier, ModuleKind> modules, BlockState state) {
        Identifier block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        ModuleKind kind = modules.get(block);
        if (kind == null || !state.hasProperty(UpgradeBlock.STRENGTH)) {
            return kind;
        }
        int tier = strength(state);
        if (tier > 0) {
            kind = modules.getOrDefault(block.withSuffix("/" + tier), kind);
        }
        return kind.thrifty(SHARE[state.getValue(UpgradeBlock.EFFICIENCY)]);
    }
}
