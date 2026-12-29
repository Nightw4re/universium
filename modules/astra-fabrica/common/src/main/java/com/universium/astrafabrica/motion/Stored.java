package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * What an open controller holds that is not in the world, and where it belongs. Bound to the place of the controller:
 * anywhere else it is a copy and worth nothing, or blocks would come out of nowhere.

 */
public record Stored(GlobalPos controller, List<Part> parts) {
    public enum Kind implements StringRepresentable {
        /** A block of the group that is out of the world; its place is the closed one. */
        HIDDEN,
        /** The block that a hidden group went into. */
        FLOOR,
        /** A block of the group that is in the world, elsewhere: from its closed place to {@link Held#other}. */
        MOVED,
        /** A block that stood where the group is now. */
        REPLACED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * One block.
     *
     * @param other for a hidden block the floor it went into, for a moved one where it is now
     * @param edge for a floor, the block of the group whose edge shows in it
     */
    public record Held(Kind kind, BlockPos pos, BlockState state, Optional<BlockPos> other, Optional<BlockState> edge,
                       int lag) {
        Held(Kind kind, BlockPos pos, BlockState state, Optional<BlockPos> other, Optional<BlockState> edge) {
            this(kind, pos, state, other, edge, 0);
        }

        static final Codec<Held> CODEC = RecordCodecBuilder.create(held -> held.group(
                StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(Held::kind),
                BlockPos.CODEC.fieldOf("pos").forGetter(Held::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Held::state),
                BlockPos.CODEC.optionalFieldOf("other").forGetter(Held::other),
                BlockState.CODEC.optionalFieldOf("edge").forGetter(Held::edge),
                Codec.INT.optionalFieldOf("lag", 0).forGetter(Held::lag)).apply(held, Held::new));
    }

    /**
     * What one group holds.
     *
     * @param way which way the group went
     * @param distance how many blocks it went
     */
    public record Part(int group, Direction way, int distance, List<Held> held) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(part -> part.group(
                Codec.INT.fieldOf("group").forGetter(Part::group),
                Direction.CODEC.fieldOf("way").forGetter(Part::way),
                Codec.INT.fieldOf("distance").forGetter(Part::distance),
                Held.CODEC.listOf().fieldOf("held").forGetter(Part::held)).apply(part, Part::new));

        public boolean hides() {
            return held.stream().anyMatch(one -> one.kind() == Kind.HIDDEN);
        }
    }

    private static final Codec<Stored> PARTS = RecordCodecBuilder.create(stored -> stored.group(
            GlobalPos.CODEC.fieldOf("controller").forGetter(Stored::controller),
            Part.CODEC.listOf().fieldOf("parts").forGetter(Stored::parts)).apply(stored, Stored::new));

    /** As a controller of one group saved it. */
    private static final Codec<Stored> ONE = RecordCodecBuilder.create(stored -> stored.group(
            GlobalPos.CODEC.fieldOf("controller").forGetter(Stored::controller),
            Direction.CODEC.fieldOf("way").forGetter(one -> one.parts().getFirst().way()),
            Codec.INT.fieldOf("distance").forGetter(one -> one.parts().getFirst().distance()),
            Held.CODEC.listOf().fieldOf("held").forGetter(one -> one.parts().getFirst().held()))
            .apply(stored, (controller, way, distance, held) ->
                    new Stored(controller, List.of(new Part(0, way, distance, held)))));

    static final Codec<Stored> CODEC = Codec.withAlternative(PARTS, ONE);

    public @Nullable Part part(int group) {
        return parts.stream().filter(part -> part.group() == group).findFirst().orElse(null);
    }

    /** Whether any group is inside a floor. */
    public boolean hides() {
        return parts.stream().anyMatch(Part::hides);
    }
}
