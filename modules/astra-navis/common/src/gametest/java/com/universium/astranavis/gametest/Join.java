package com.universium.astranavis.gametest;

import com.universium.astranavis.Content;
import com.universium.astranavis.core.ShipWorld;
import com.universium.astranavis.drill.Marks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** For tests that are not about joining: joins what hangs together with a helm, without the ground under it. */
final class Join {
    private Join() {
    }

    static void all(ServerLevel level, BlockPos helm) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Marks marks = Marks.of(level);
        ShipWorld.Library.bundled().connected(helm.getX(), helm.getY(), helm.getZ(), 300_000, (x, y, z) -> {
            pos.set(x, y, z);
            if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos)) {
                return false;
            }
            BlockState state = level.getBlockState(pos);
            return !state.isAir() && !state.is(Blocks.BEDROCK) && !state.is(Content.NOT_SHIP);
        }).forEach(cell -> marks.add(new BlockPos(cell.x(), cell.y(), cell.z())));
    }

    /** The id of a block of a ship: of this mod, or else of Astra Fabrica, whose blocks ships are built with too. */
    static net.minecraft.resources.Identifier id(String name) {
        return switch (name) {
            case "oxygen_generator", "containment_shield", "energy_interface", "creative_energy_source" ->
                    com.universium.astrafabrica.Content.id(name);
            default -> com.universium.astranavis.Content.id(name);
        };
    }
}
