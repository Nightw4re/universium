package com.universium.webcraft.essentials.players;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.function.Supplier;

final class SavedDataTypes {
    private SavedDataTypes() {}

    /** WebCraft's data has no older Minecraft format to upgrade; Fabric API accepts that as {@code null}. */
    static <T extends SavedData> SavedDataType<T> create(Identifier id, Supplier<T> constructor, Codec<T> codec) {
        return new SavedDataType<>(id, constructor, codec, null);
    }
}
