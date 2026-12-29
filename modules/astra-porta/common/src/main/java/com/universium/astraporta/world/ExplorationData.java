package com.universium.astraporta.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.core.energy.Costs;
import com.universium.astraporta.gate.Upgrade;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * What data packs say about the world: where dimensions lie ({@code astraporta/dimensions}) and which gates wait to be
 * found ({@code astraporta/reserved_gates}).
 */
public final class ExplorationData {
    private record Dimension(String dimension, String galaxy, double x, double y, double z) {
        static final Codec<Dimension> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("dimension").forGetter(Dimension::dimension),
                Codec.STRING.optionalFieldOf("galaxy", "home").forGetter(Dimension::galaxy),
                Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(Dimension::x),
                Codec.DOUBLE.optionalFieldOf("y", 0.0).forGetter(Dimension::y),
                Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(Dimension::z)).apply(i, Dimension::new));
    }

    private record Gate(String dimension, BlockPos origin, String plane, List<String> rows, List<String> upgrades,
                        long energy, String address, String description, String hint, int fragments, int room,
                        String history, String warning, String puzzle,
                        String property) {
        static final Codec<Gate> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("dimension").forGetter(Gate::dimension),
                BlockPos.CODEC.fieldOf("origin").forGetter(Gate::origin),
                Codec.STRING.optionalFieldOf("plane", "xy").forGetter(Gate::plane),
                Codec.STRING.listOf().fieldOf("rows").forGetter(Gate::rows),
                Codec.STRING.listOf().optionalFieldOf("upgrades", List.of()).forGetter(Gate::upgrades),
                Codec.LONG.optionalFieldOf("energy", 0L).forGetter(Gate::energy),
                Codec.STRING.optionalFieldOf("address", "").forGetter(Gate::address),
                Codec.STRING.optionalFieldOf("description", "").forGetter(Gate::description),
                Codec.STRING.optionalFieldOf("hint", "").forGetter(Gate::hint),
                Codec.INT.optionalFieldOf("fragments", 1).forGetter(Gate::fragments),
                Codec.intRange(0, 16).optionalFieldOf("room", 0).forGetter(Gate::room),
                Codec.STRING.optionalFieldOf("history", "").forGetter(Gate::history),
                Codec.STRING.optionalFieldOf("warning", "").forGetter(Gate::warning),
                Codec.STRING.optionalFieldOf("puzzle", "").forGetter(Gate::puzzle),
                Codec.STRING.optionalFieldOf("property", "").forGetter(Gate::property)).apply(i, Gate::new));
    }

    private static volatile Map<String, Costs.Point> points = Map.of();

    private ExplorationData() {
    }

    private abstract static class Listener<T> extends SimpleJsonResourceReloadListener<T> {
        Listener(Codec<T> codec, String folder) {
            super(codec, FileToIdConverter.json(AstraPorta.MOD_ID + "/" + folder));
        }
    }

    /** Hands the loader what has to run when data packs are read. */
    public static void listeners(BiConsumer<Identifier, PreparableReloadListener> add) {
        add.accept(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "dimensions"),
                new Listener<>(Dimension.CODEC, "dimensions") {
                    @Override
                    protected void apply(Map<Identifier, Dimension> files, ResourceManager manager,
                                         ProfilerFiller profiler) {
                        Map<String, Costs.Point> loaded = new HashMap<>();
                        files.values().forEach(d -> loaded.put(d.dimension(),
                                new Costs.Point(d.galaxy(), d.x(), d.y(), d.z())));
                        points = loaded;
                    }
                });
        add.accept(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "reserved_gates"),
                new Listener<>(Gate.CODEC, "reserved_gates") {
                    @Override
                    protected void apply(Map<Identifier, Gate> files, ResourceManager manager,
                                         ProfilerFiller profiler) {
                        ReservedGates.define(files.entrySet().stream()
                                .sorted(Map.Entry.comparingByKey())
                                .map(e -> definition(e.getKey(), e.getValue()))
                                .toList());
                    }
                });
    }

    private static ReservedGates.Definition definition(Identifier id, Gate gate) {
        List<Upgrade> upgrades = gate.upgrades().stream().map(Upgrade::byId).filter(u -> u != null).toList();
        return new ReservedGates.Definition(id.toString(), gate.dimension(), gate.origin(), gate.plane(), gate.rows(),
                upgrades, gate.energy(), gate.address(), gate.description(), gate.hint(), gate.fragments(), gate.room(),
                gate.history(), gate.warning(), gate.puzzle(), gate.property());
    }

    /** A dimension that no data pack places gets a point of its own near home, the same every time. */
    public static Costs.Point point(String dimension) {
        Costs.Point point = points.get(dimension);
        if (point != null) {
            return point;
        }
        int hash = dimension.hashCode();
        return new Costs.Point("home", 10 + Math.floorMod(hash, 90), 0, Math.floorMod(hash / 90, 90));
    }
}
