package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.core.Edges;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;

/** The edges drawn around what has been picked, for the one who holds the drill. */
public record Outline(List<Bar> bars) {
    /** What a bar is drawn around. */
    public static final int EDITED = 0;
    public static final int OTHER = 1;
    public static final int MARK = 2;
    public static final int CORNER = 3;
    public static final int CONTROLLER = 4;

    /** So many bars at the most. */
    private static final int MOST = 3000;

    public record Bar(BlockPos from, int axis, int length, int around) {
        static final Codec<Bar> CODEC = RecordCodecBuilder.create(bar -> bar.group(
                BlockPos.CODEC.fieldOf("from").forGetter(Bar::from),
                Codec.INT.fieldOf("axis").forGetter(Bar::axis),
                Codec.INT.fieldOf("length").forGetter(Bar::length),
                Codec.INT.fieldOf("around").forGetter(Bar::around)).apply(bar, Bar::new));
    }

    static final Codec<Outline> CODEC = Bar.CODEC.listOf().xmap(Outline::new, Outline::bars);

    /** Adds the edges around some places, as far as there is room. */
    static void around(List<Bar> bars, Collection<BlockPos> places, int what) {
        List<Edges.Cell> cells = new ArrayList<>();
        places.forEach(pos -> cells.add(new Edges.Cell(pos.getX(), pos.getY(), pos.getZ())));
        for (Edges.Edge edge : Edges.of(cells)) {
            if (bars.size() >= MOST) {
                return;
            }
            bars.add(new Bar(new BlockPos(edge.x(), edge.y(), edge.z()), edge.axis(), edge.length(), what));
        }
    }
}
