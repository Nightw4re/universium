package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * What a client is told to draw: blocks on their way, or the floors an open group hid in. Each kind of block is sent
 * once and the places as numbers, so that the largest group still fits a packet.
 */
public record View(long start, int duration, List<BlockState> palette, long[] from, long[] to, long[] floor,
                   int[] state, int[] delay, int[] length, int[] way, long[] floors, int[] floorState, int[] edge,
                   int[] floorWay) {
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
            longs().fieldOf("floors").forGetter(View::floors),
            ints().fieldOf("floor_state").forGetter(View::floorState),
            ints().fieldOf("edge").forGetter(View::edge),
            ints().fieldOf("floor_way").forGetter(View::floorWay)).apply(view, View::new));

    /** Null when there is nothing to draw. */
    public static @Nullable View of(@Nullable Moving moving, @Nullable Stored stored) {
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
        if (drawn.isEmpty() && floors.isEmpty()) {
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
        for (int i = 0; i < drawn.size(); i++) {
            Moving.Drawn one = drawn.get(i);
            from[i] = one.from().asLong();
            to[i] = one.to().asLong();
            floor[i] = one.floor().map(BlockPos::asLong).orElse(NONE);
            state[i] = palette.computeIfAbsent(one.state(), key -> palette.size());
            delay[i] = one.delay();
            length[i] = one.length();
            way[i] = one.way().get3DDataValue();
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
                new ArrayList<>(palette.keySet()), from, to, floor, state, delay, length, way, places, looks, edges,
                floorWay);
    }

    /** How much of its way a block has behind it at a time, slow to start and to stop. */
    public float progress(int block, double time) {
        float part = (float) Math.clamp((time - start - delay[block]) / length[block], 0, 1);
        return part * part * (3 - 2 * part);
    }
}
