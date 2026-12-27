package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where the groups of a closed controller would be once open, what stands in their way and where their hinges are.
 * Only the one who looks at the settings is told; nothing is changed to find it out.
 */
public record Preview(List<Ghost> ghosts, List<BlockPos> blocked, List<Hinge> hinges) {
    public record Ghost(BlockPos at, BlockState state) {
        static final Codec<Ghost> CODEC = RecordCodecBuilder.create(ghost -> ghost.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Ghost::at),
                BlockState.CODEC.fieldOf("state").forGetter(Ghost::state)).apply(ghost, Ghost::new));
    }

    public record Hinge(BlockPos at, Direction axis) {
        static final Codec<Hinge> CODEC = RecordCodecBuilder.create(hinge -> hinge.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Hinge::at),
                Direction.CODEC.fieldOf("axis").forGetter(Hinge::axis)).apply(hinge, Hinge::new));
    }

    /** So many ghosts are shown at the most. */
    static final int SHOWN = 1024;

    static final Codec<Preview> CODEC = RecordCodecBuilder.create(preview -> preview.group(
            Ghost.CODEC.listOf().fieldOf("ghosts").forGetter(Preview::ghosts),
            BlockPos.CODEC.listOf().fieldOf("blocked").forGetter(Preview::blocked),
            Hinge.CODEC.listOf().fieldOf("hinges").forGetter(Preview::hinges)).apply(preview, Preview::new));

    static Preview of(List<Moving.Drawn> drawn, List<BlockPos> blocked, ControllerBlockEntity controller) {
        // What goes into a floor is shown on the floor: inside it nothing would be seen.
        List<Ghost> ghosts = drawn.stream().limit(SHOWN).map(one -> new Ghost(one.floor().orElse(one.to()),
                one.turn().map(turn -> turn.of(one.state())).orElse(one.state()))).toList();
        List<Hinge> hinges = new ArrayList<>();
        for (ControllerBlockEntity.Group group : controller.groups()) {
            if (group.kind().hinged() && group.marks().size() == 1) {
                hinges.add(new Hinge(controller.world(group.marks().keySet().iterator().next()).immutable(),
                        controller.way(group)));
            }
        }
        return new Preview(ghosts, blocked, hinges);
    }
}
