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
public record View(long start, int duration, Direction way, List<BlockState> palette, long[] from, long[] to,
                   long[] floor, int[] state, long[] floors, int[] floorState, int[] edge) {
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
            Direction.CODEC.fieldOf("way").forGetter(View::way),
            BlockState.CODEC.listOf().fieldOf("palette").forGetter(View::palette),
            longs().fieldOf("from").forGetter(View::from),
            longs().fieldOf("to").forGetter(View::to),
            longs().fieldOf("floor").forGetter(View::floor),
            ints().fieldOf("state").forGetter(View::state),
            longs().fieldOf("floors").forGetter(View::floors),
            ints().fieldOf("floor_state").forGetter(View::floorState),
            ints().fieldOf("edge").forGetter(View::edge)).apply(view, View::new));

    /** Null when there is nothing to draw. */
    public static @Nullable View of(@Nullable Moving moving, @Nullable Stored stored) {
        List<Moving.Drawn> drawn = moving == null ? List.of() : moving.drawn();
        // On the way the floors are either still in the world or back in it.
        List<Stored.Held> floors = moving != null || stored == null ? List.of()
                : stored.held().stream().filter(held -> held.kind() == Stored.Kind.FLOOR).toList();
        if (drawn.isEmpty() && floors.isEmpty()) {
            return null;
        }
        Stored about = moving == null ? stored : moving.opened().orElse(null);
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        long[] from = new long[drawn.size()];
        long[] to = new long[drawn.size()];
        long[] floor = new long[drawn.size()];
        int[] state = new int[drawn.size()];
        for (int i = 0; i < drawn.size(); i++) {
            Moving.Drawn one = drawn.get(i);
            from[i] = one.from().asLong();
            to[i] = one.to().asLong();
            floor[i] = one.floor().map(BlockPos::asLong).orElse(NONE);
            state[i] = palette.computeIfAbsent(one.state(), key -> palette.size());
        }
        long[] places = new long[floors.size()];
        int[] looks = new int[floors.size()];
        int[] edges = new int[floors.size()];
        for (int i = 0; i < floors.size(); i++) {
            Stored.Held one = floors.get(i);
            places[i] = one.pos().asLong();
            looks[i] = palette.computeIfAbsent(one.state(), key -> palette.size());
            edges[i] = palette.computeIfAbsent(one.edge().orElse(one.state()), key -> palette.size());
        }
        return new View(moving == null ? 0 : moving.start(), moving == null ? 1 : moving.duration(),
                about == null ? Direction.DOWN : about.way(), new ArrayList<>(palette.keySet()), from, to, floor, state,
                places, looks, edges);
    }

    /** How much of the way is behind at a time, slow to start and to stop. */
    public float progress(double time) {
        float part = (float) Math.clamp((time - start) / duration, 0, 1);
        return part * part * (3 - 2 * part);
    }
}
