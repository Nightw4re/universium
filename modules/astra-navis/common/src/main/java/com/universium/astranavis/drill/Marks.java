package com.universium.astranavis.drill;

import com.mojang.serialization.Codec;
import com.universium.astranavis.Content;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The blocks of one dimension that the assembly drill has joined: only these can become parts of a ship. Single
 * places are kept and not boxes, so that what grows or is built into the empty space of a box stays out.
 */
public final class Marks extends SavedData {
    public static final Codec<Marks> CODEC = Codec.LONG.listOf().xmap(Marks::new,
            marks -> Arrays.stream(marks.places.toLongArray()).boxed().toList());
    private static final SavedDataType<Marks> TYPE = new SavedDataType<>(Content.id("marks"), Marks::new, CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final LongOpenHashSet places = new LongOpenHashSet();

    private Marks() {
    }

    private Marks(java.util.List<Long> saved) {
        saved.forEach(places::add);
    }

    public static Marks of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean has(BlockPos pos) {
        return places.contains(pos.asLong());
    }

    public void add(BlockPos pos) {
        if (places.add(pos.asLong())) {
            setDirty();
        }
    }

    public void remove(BlockPos pos) {
        if (places.remove(pos.asLong())) {
            setDirty();
        }
    }

    public int size() {
        return places.size();
    }

    LongOpenHashSet places() {
        return places;
    }
}
