package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * What a client is told to draw: blocks on their way, or the floors an open group hid in. Each kind of block is sent
 * once and the places as numbers, so that the largest group still fits a packet.
 */
public record View(long start, int duration, List<BlockState> palette, long[] from, long[] to, long[] floor,
                   int[] state, int[] delay, int[] length, int[] way, int[] lag, boolean open, Floors floors,
                   List<Turn> turns, int[] turn, List<Spinner> spins) {
    /**
     * Blocks that go round about an axis through the middle of the hinge, so many ticks a turn, from a game time;
     * {@code stop} as of {@link com.universium.astrafabrica.core.Spin}.
     */
    public record Spinner(long hinge, Direction axis, long[] blocks, int period, long since, long stop,
                          Optional<UUID> pilot, float rest) {
        /** One that goes round by itself. */
        Spinner(long hinge, Direction axis, long[] blocks, int period, long since, long stop) {
            this(hinge, axis, blocks, period, since, stop, Optional.empty(), 0);
        }

        static final Codec<Spinner> CODEC = RecordCodecBuilder.create(spinner -> spinner.group(
                Codec.LONG.fieldOf("hinge").forGetter(Spinner::hinge),
                Direction.CODEC.fieldOf("axis").forGetter(Spinner::axis),
                // Not View.longs(): a spinner made first would start View, which waits for this codec.
                Codec.LONG_STREAM.xmap(LongStream::toArray, LongStream::of).fieldOf("blocks").forGetter(Spinner::blocks),
                Codec.INT.fieldOf("period").forGetter(Spinner::period),
                Codec.LONG.fieldOf("since").forGetter(Spinner::since),
                Codec.LONG.fieldOf("stop").forGetter(Spinner::stop),
                UUIDUtil.CODEC.optionalFieldOf("pilot").forGetter(Spinner::pilot),
                Codec.FLOAT.optionalFieldOf("rest", 0.0F).forGetter(Spinner::rest)).apply(spinner, Spinner::new));
    }

    /** The floors of hidden groups: where, what they look like, whose edge shows, and which way it went in. */
    public record Floors(long[] at, int[] state, int[] edge, int[] way) {
        static final Codec<Floors> CODEC = RecordCodecBuilder.create(floors -> floors.group(
                longs().fieldOf("at").forGetter(Floors::at),
                ints().fieldOf("state").forGetter(Floors::state),
                ints().fieldOf("edge").forGetter(Floors::edge),
                ints().fieldOf("way").forGetter(Floors::way)).apply(floors, Floors::new));
    }

    /** No floor: the block is seen all the way. */
    public static final long NONE = Long.MIN_VALUE;

    private static Codec<long[]> longs() {
        return Codec.LONG_STREAM.xmap(LongStream::toArray, LongStream::of);
    }

    private static Codec<int[]> ints() {
        return Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of);
    }

    public static final Codec<View> CODEC = RecordCodecBuilder.create(view -> view.group(
            Codec.LONG.fieldOf("start").forGetter(View::start),
            Codec.INT.fieldOf("duration").forGetter(View::duration),
            BlockState.CODEC.listOf().fieldOf("palette").forGetter(View::palette),
            longs().fieldOf("from").forGetter(View::from),
            longs().fieldOf("to").forGetter(View::to),
            longs().fieldOf("floor").forGetter(View::floor),
            ints().fieldOf("state").forGetter(View::state),
            ints().fieldOf("delay").forGetter(View::delay),
            ints().fieldOf("length").forGetter(View::length),
            ints().fieldOf("way").forGetter(View::way),
            ints().fieldOf("lag").forGetter(View::lag),
            Codec.BOOL.fieldOf("open").forGetter(View::open),
            Floors.CODEC.fieldOf("floors").forGetter(View::floors),
            Turn.CODEC.listOf().fieldOf("turns").forGetter(View::turns),
            ints().fieldOf("turn").forGetter(View::turn),
            Spinner.CODEC.listOf().fieldOf("spins").forGetter(View::spins)).apply(view, View::new));

    /** Null when there is nothing to draw. */
    public static @Nullable View of(@Nullable Moving moving, @Nullable Stored stored, List<Spinner> spins) {
        List<Moving.Drawn> drawn = moving == null ? List.of() : moving.drawn();
        // On the way the floors are either still in the world or back in it.
        List<Stored.Held> floors = new ArrayList<>();
        List<Direction> ways = new ArrayList<>();
        if (moving == null && stored != null) {
            for (Stored.Part part : stored.parts()) {
                for (Stored.Held held : part.held()) {
                    if (held.kind() == Stored.Kind.FLOOR) {
                        floors.add(held);
                        ways.add(part.way());
                    }
                }
            }
        }
        if (drawn.isEmpty() && floors.isEmpty() && spins.isEmpty()) {
            return null;
        }
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        long[] from = new long[drawn.size()];
        long[] to = new long[drawn.size()];
        long[] floor = new long[drawn.size()];
        int[] state = new int[drawn.size()];
        int[] delay = new int[drawn.size()];
        int[] length = new int[drawn.size()];
        int[] way = new int[drawn.size()];
        int[] lag = new int[drawn.size()];
        List<Turn> turns = new ArrayList<>();
        int[] turn = new int[drawn.size()];
        for (int i = 0; i < drawn.size(); i++) {
            Moving.Drawn one = drawn.get(i);
            from[i] = one.from().asLong();
            to[i] = one.to().asLong();
            floor[i] = one.floor().map(BlockPos::asLong).orElse(NONE);
            state[i] = palette.computeIfAbsent(one.state(), key -> palette.size());
            delay[i] = one.delay();
            length[i] = one.length();
            // The slat of a telescope rides along with the way.
            way[i] = one.way().get3DDataValue() + 8 * one.slat();
            lag[i] = one.lag();
            turn[i] = -1;
            if (one.turn().isPresent()) {
                if (!turns.contains(one.turn().get())) {
                    turns.add(one.turn().get());
                }
                turn[i] = turns.indexOf(one.turn().get());
            }
        }
        long[] places = new long[floors.size()];
        int[] looks = new int[floors.size()];
        int[] edges = new int[floors.size()];
        int[] floorWay = new int[floors.size()];
        for (int i = 0; i < floors.size(); i++) {
            Stored.Held one = floors.get(i);
            places[i] = one.pos().asLong();
            looks[i] = palette.computeIfAbsent(one.state(), key -> palette.size());
            edges[i] = palette.computeIfAbsent(one.edge().orElse(one.state()), key -> palette.size());
            floorWay[i] = ways.get(i).get3DDataValue();
        }
        return new View(moving == null ? 0 : moving.start(), moving == null ? 1 : moving.duration(),
                new ArrayList<>(palette.keySet()), from, to, floor, state, delay, length, way, lag,
                moving == null || moving.open(), new Floors(places, looks, edges, floorWay), turns, turn, spins);
    }

    /**
     * Where between its two places a block is, as a part of the way between them. The blocks of a telescope set off
     * together and move as one; each stands once it has arrived.
     */
    public double along(int block, double time) {
        double eased = progress(block, time);
        if (lag[block] == 0) {
            return eased;
        }
        double blocks = BlockPos.of(from[block]).distManhattan(BlockPos.of(to[block]));
        if (blocks == 0) {
            return 0;
        }
        // How far the whole has gone: the lag is what this block has less to go than the farthest one.
        return Math.min(blocks, eased * (blocks + lag[block])) / blocks;
    }

    /** How much of its way a block has behind it at a time, slow to start and to stop. */
    public float progress(int block, double time) {
        float part = (float) Math.clamp((time - start - delay[block]) / length[block], 0, 1);
        return part * part * (3 - 2 * part);
    }
}
