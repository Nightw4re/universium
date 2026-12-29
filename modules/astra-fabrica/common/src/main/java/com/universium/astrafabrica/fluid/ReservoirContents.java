package com.universium.astrafabrica.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** What a mined reservoir carries: what was in it and what it is kept for. */
public record ReservoirContents(Tanks.Held held, Fluid only) {
    public static final Codec<ReservoirContents> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Tanks.Held.CODEC.optionalFieldOf("held", Tanks.Held.NOTHING).forGetter(ReservoirContents::held),
            BuiltInRegistries.FLUID.byNameCodec().optionalFieldOf("only", Fluids.EMPTY)
                    .forGetter(ReservoirContents::only)
    ).apply(fields, ReservoirContents::new));
}
