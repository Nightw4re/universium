package com.universium.astrafabrica.motion;

import net.minecraft.core.GlobalPos;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/** A group on its way: since which game time, for how many ticks, whether it is opening, and its blocks. */
public record Moving(GlobalPos controller, long start, int duration, boolean open, List<Journal.Step> steps) {
    static final Codec<Moving> CODEC = RecordCodecBuilder.create(moving -> moving.group(
            GlobalPos.CODEC.fieldOf("controller").forGetter(Moving::controller),
            Codec.LONG.fieldOf("start").forGetter(Moving::start),
            Codec.INT.fieldOf("duration").forGetter(Moving::duration),
            Codec.BOOL.fieldOf("open").forGetter(Moving::open),
            Journal.Step.CODEC.listOf().fieldOf("steps").forGetter(Moving::steps)).apply(moving, Moving::new));

    public long end() {
        return start + duration;
    }

    /** How much of the way is behind at a time, slow to start and to stop. */
    public float progress(double time) {
        float part = (float) Math.clamp((time - start) / duration, 0, 1);
        return part * part * (3 - 2 * part);
    }

    /** The same way back, from where the blocks are now. */
    public Moving back(long now) {
        long done = Math.clamp(now - start, 0, duration);
        return new Moving(controller, now - (duration - done), duration, !open,
                steps.stream().map(step -> new Journal.Step(step.to(), step.from(), step.state())).toList());
    }
}
