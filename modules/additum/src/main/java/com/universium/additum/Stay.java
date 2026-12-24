package com.universium.additum;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Where a companion was told to wait. Kept on its item, so it survives a relog.
 *
 * @param pose rest stage to take, or -1 to settle down by itself
 */
record Stay(String dimension, double x, double y, double z, float yaw, int pose) {
    static final Codec<Stay> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("dimension").forGetter(Stay::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(Stay::x),
            Codec.DOUBLE.fieldOf("y").forGetter(Stay::y),
            Codec.DOUBLE.fieldOf("z").forGetter(Stay::z),
            Codec.FLOAT.fieldOf("yaw").forGetter(Stay::yaw),
            Codec.INT.fieldOf("pose").forGetter(Stay::pose)).apply(instance, Stay::new));
}
