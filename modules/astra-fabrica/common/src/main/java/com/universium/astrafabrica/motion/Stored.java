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

/**
 * What an open controller holds that is not in the world, and where it belongs. Bound to the place of the controller:
 * anywhere else it is a copy and worth nothing, or blocks would come out of nowhere.
 *
 * @param way which way the group went
 * @param distance how many blocks it went
 */
public record Stored(GlobalPos controller, Direction way, int distance, List<Held> held) {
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
    public record Held(Kind kind, BlockPos pos, BlockState state, Optional<BlockPos> other, Optional<BlockState> edge) {
        static final Codec<Held> CODEC = RecordCodecBuilder.create(held -> held.group(
                StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(Held::kind),
                BlockPos.CODEC.fieldOf("pos").forGetter(Held::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Held::state),
                BlockPos.CODEC.optionalFieldOf("other").forGetter(Held::other),
                BlockState.CODEC.optionalFieldOf("edge").forGetter(Held::edge)).apply(held, Held::new));
    }

    static final Codec<Stored> CODEC = RecordCodecBuilder.create(stored -> stored.group(
            GlobalPos.CODEC.fieldOf("controller").forGetter(Stored::controller),
            Direction.CODEC.fieldOf("way").forGetter(Stored::way),
            Codec.INT.fieldOf("distance").forGetter(Stored::distance),
            Held.CODEC.listOf().fieldOf("held").forGetter(Stored::held)).apply(stored, Stored::new));

    public boolean hides() {
        return held.stream().anyMatch(one -> one.kind() == Kind.HIDDEN);
    }
}
