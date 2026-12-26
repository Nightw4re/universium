package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** What a place holds before a movement and after it. */
public record Change(BlockPos pos, BlockState before, BlockState after) {
    static final Codec<Change> CODEC = RecordCodecBuilder.create(change -> change.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Change::pos),
            BlockState.CODEC.fieldOf("before").forGetter(Change::before),
            BlockState.CODEC.fieldOf("after").forGetter(Change::after)).apply(change, Change::new));

    Change reversed() {
        return new Change(pos, after, before);
    }
}
