package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A group on its way: since which game time, for how many ticks, and whether it is opening.
 *
 * @param drawn the blocks a client shows on the way
 * @param changes places that are held on the way and change on arrival
 * @param floors the floors of a hiding group, told as for opening; they change on arriving open, and are put back as
 *               soon as closing starts
 * @param opened what the controller holds while the group is open
 */
public record Moving(GlobalPos controller, long start, int duration, boolean open, List<Drawn> drawn,
                     List<Change> changes, List<Change> floors, Optional<Stored> opened) {
    /**
     * One block on its way; with a floor it is seen only until it is past the face of that.
     *
     * @param delay ticks after the start of the movement at which it sets off
     * @param length ticks it is on its way
     * @param way the way its group opens
     * @param lag blocks the group goes before this one is taken along, in a telescope
     * @param slat which slat of a telescope it is of, from the end it slides to
     * @param turn for a turning block the turn; its state is then the one of the closed group
     */
    public record Drawn(BlockPos from, BlockPos to, BlockState state, Optional<BlockPos> floor, int delay, int length,
                        Direction way, int lag, int slat, Optional<Turn> turn) {
        public Drawn(BlockPos from, BlockPos to, BlockState state, Optional<BlockPos> floor, int delay, int length,
                     Direction way, int lag, int slat) {
            this(from, to, state, floor, delay, length, way, lag, slat, Optional.empty());
        }

        public Drawn(BlockPos from, BlockPos to, BlockState state, Optional<BlockPos> floor, int delay, int length,
              Direction way) {
            this(from, to, state, floor, delay, length, way, 0, 0);
        }

        static final Codec<Drawn> CODEC = RecordCodecBuilder.create(drawn -> drawn.group(
                BlockPos.CODEC.fieldOf("from").forGetter(Drawn::from),
                BlockPos.CODEC.fieldOf("to").forGetter(Drawn::to),
                BlockState.CODEC.fieldOf("state").forGetter(Drawn::state),
                BlockPos.CODEC.optionalFieldOf("floor").forGetter(Drawn::floor),
                Codec.INT.fieldOf("delay").forGetter(Drawn::delay),
                Codec.INT.fieldOf("length").forGetter(Drawn::length),
                Direction.CODEC.fieldOf("way").forGetter(Drawn::way),
                Codec.INT.optionalFieldOf("lag", 0).forGetter(Drawn::lag),
                Codec.INT.optionalFieldOf("slat", 0).forGetter(Drawn::slat),
                Turn.CODEC.optionalFieldOf("turn").forGetter(Drawn::turn)).apply(drawn, Drawn::new));
    }

    static final Codec<Moving> CODEC = RecordCodecBuilder.create(moving -> moving.group(
            GlobalPos.CODEC.fieldOf("controller").forGetter(Moving::controller),
            Codec.LONG.fieldOf("start").forGetter(Moving::start),
            Codec.INT.fieldOf("duration").forGetter(Moving::duration),
            Codec.BOOL.fieldOf("open").forGetter(Moving::open),
            Drawn.CODEC.listOf().fieldOf("drawn").forGetter(Moving::drawn),
            Change.CODEC.listOf().fieldOf("changes").forGetter(Moving::changes),
            Change.CODEC.listOf().fieldOf("floors").forGetter(Moving::floors),
            Stored.CODEC.optionalFieldOf("opened").forGetter(Moving::opened)).apply(moving, Moving::new));

    public long end() {
        return start + duration;
    }

    /** All that differs between the start of the way and its end. */
    List<Change> all() {
        var all = new java.util.ArrayList<>(changes);
        floors.forEach(floor -> all.add(open ? floor : floor.reversed()));
        return all;
    }

    /** The same way back, from where the blocks are now. */
    public Moving back(long now) {
        long done = Math.clamp(now - start, 0, duration);
        return new Moving(controller, now - (duration - done), duration, !open,
                // Time runs backwards: who set off last is first now.
                drawn.stream().map(one -> new Drawn(one.to(), one.from(), one.state(), one.floor(),
                        duration - one.delay() - one.length(), one.length(), one.way(), one.lag(), one.slat(),
                        one.turn()))
                        .toList(),
                changes.stream().map(Change::reversed).toList(), floors, opened);
    }
}
