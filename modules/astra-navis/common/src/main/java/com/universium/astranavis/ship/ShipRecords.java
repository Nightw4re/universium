package com.universium.astranavis.ship;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astranavis.Content;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The ships of a world as they are saved. Their blocks are in the shipyard dimension. */
final class ShipRecords extends SavedData {
    /** One ship: where its blocks are within its plot, and the state of its physics as bytes. */
    static final class Ship {
        final int id;
        ResourceKey<Level> dimension;
        final List<BlockPos> cells;
        byte[] state;
        /** The box around the ship where it was last: least and greatest x, then z. Empty when not known. */
        List<Double> around = List.of();

        Ship(int id, ResourceKey<Level> dimension, List<BlockPos> cells, byte[] state) {
            this.id = id;
            this.dimension = dimension;
            this.cells = List.copyOf(cells);
            this.state = state;
        }

        private static final Codec<byte[]> BYTES = Codec.BYTE_BUFFER.xmap(buffer -> {
            byte[] bytes = new byte[buffer.remaining()];
            buffer.duplicate().get(bytes);
            return bytes;
        }, ByteBuffer::wrap);

        static final Codec<Ship> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("id").forGetter(ship -> ship.id),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(ship -> ship.dimension),
                BlockPos.CODEC.listOf().fieldOf("cells").forGetter(ship -> ship.cells),
                BYTES.fieldOf("state").forGetter(ship -> ship.state),
                Codec.DOUBLE.listOf().optionalFieldOf("around", List.of()).forGetter(ship -> ship.around)
        ).apply(instance, (id, dimension, cells, state, around) -> {
            Ship ship = new Ship(id, dimension, cells, state);
            ship.around = around;
            return ship;
        }));
    }

    private static final Codec<ShipRecords> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("next").forGetter(records -> records.next),
            Ship.CODEC.listOf().fieldOf("ships").forGetter(records -> records.ships)
    ).apply(instance, ShipRecords::new));

    static final SavedDataType<ShipRecords> TYPE = new SavedDataType<>(Content.id("ships"), ShipRecords::new, CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    /** The number of the next ship; a number is never used twice, so that no two ships share a plot. */
    int next = 1;
    final List<Ship> ships = new ArrayList<>();

    ShipRecords() {
    }

    private ShipRecords(int next, List<Ship> ships) {
        this.next = next;
        this.ships.addAll(ships);
    }
}
