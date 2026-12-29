package com.universium.astranavis.ship;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astranavis.Content;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/** The ships of a world as they are saved. Their blocks are in the shipyard dimension. */
final class ShipRecords extends SavedData {
    /** A cushion on a ship: where in the grid, turned how against the ship's front, and its colour. */
    record Seat(Vec3 at, float yaw, DyeColor color) {
        static final Codec<Seat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.fieldOf("at").forGetter(Seat::at),
                Codec.FLOAT.fieldOf("yaw").forGetter(Seat::yaw),
                DyeColor.CODEC.fieldOf("color").forGetter(Seat::color)
        ).apply(instance, Seat::new));
    }

    /** One ship: where its blocks are within its plot, and the state of its physics as bytes. */
    static final class Ship {
        final int id;
        ResourceKey<Level> dimension;
        List<BlockPos> cells;
        byte[] state;
        /** The box around the ship where it was last: least and greatest x, then z. Empty when not known. */
        List<Double> around = List.of();
        /** Where the modules were fitted, in the order of their numbers in the physics, also after some are gone. */
        List<BlockPos> fitted = List.of();
        /** The cushions on board. */
        List<Seat> cushions = List.of();
        /** The weapon groups of each module in the order of {@link #fitted}, as bits; the first group when missing. */
        List<Integer> groups = List.of();
        /** Which group fires, from 0. */
        int group;
        /** Who put it together; only they may call it. Null in older saves. */
        UUID owner;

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
                Codec.DOUBLE.listOf().optionalFieldOf("around", List.of()).forGetter(ship -> ship.around),
                BlockPos.CODEC.listOf().optionalFieldOf("fitted", List.of()).forGetter(ship -> ship.fitted),
                Seat.CODEC.listOf().optionalFieldOf("cushions", List.of()).forGetter(ship -> ship.cushions),
                Codec.INT.listOf().optionalFieldOf("groups", List.of()).forGetter(ship -> ship.groups),
                Codec.INT.optionalFieldOf("group", 0).forGetter(ship -> ship.group),
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(ship -> Optional.ofNullable(ship.owner))
        ).apply(instance, (id, dimension, cells, state, around, fitted, cushions, groups, group, owner) -> {
            Ship ship = new Ship(id, dimension, cells, state);
            ship.around = around;
            ship.fitted = fitted;
            ship.cushions = cushions;
            ship.groups = groups;
            ship.group = group;
            ship.owner = owner.orElse(null);
            return ship;
        }));
    }

    /** A block that marks where the ships of its owner may land. */
    record Beacon(ResourceKey<Level> dimension, BlockPos pos, UUID owner) {
        static final Codec<Beacon> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Beacon::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Beacon::pos),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Beacon::owner)
        ).apply(instance, Beacon::new));
    }

    /** A player on a ship: where aboard, in the grid of its blocks, and whether at the helm. */
    record Aboard(UUID player, int ship, Vec3 at, boolean seated) {
        static final Codec<Aboard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(Aboard::player),
                Codec.INT.fieldOf("ship").forGetter(Aboard::ship),
                Vec3.CODEC.fieldOf("at").forGetter(Aboard::at),
                Codec.BOOL.fieldOf("seated").forGetter(Aboard::seated)
        ).apply(instance, Aboard::new));
    }

    private static final Codec<ShipRecords> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("next").forGetter(records -> records.next),
            Ship.CODEC.listOf().fieldOf("ships").forGetter(records -> records.ships),
            Aboard.CODEC.listOf().optionalFieldOf("aboard", List.of())
                    .forGetter(records -> List.copyOf(records.aboard.values())),
            Beacon.CODEC.listOf().optionalFieldOf("beacons", List.of()).forGetter(records -> records.beacons)
    ).apply(instance, ShipRecords::new));

    static final SavedDataType<ShipRecords> TYPE = new SavedDataType<>(Content.id("ships"), ShipRecords::new, CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    /** The number of the next ship; a number is never used twice, so that no two ships share a plot. */
    int next = 1;
    final List<Ship> ships = new ArrayList<>();
    /** Kept for those who left while aboard, so that they come back to the ship wherever it has gone. */
    final Map<UUID, Aboard> aboard = new HashMap<>();

    final List<Beacon> beacons = new ArrayList<>();

    ShipRecords() {
    }

    private ShipRecords(int next, List<Ship> ships, List<Aboard> aboard, List<Beacon> beacons) {
        this.beacons.addAll(beacons);
        this.next = next;
        this.ships.addAll(ships);
        aboard.forEach(entry -> this.aboard.put(entry.player(), entry));
    }
}
