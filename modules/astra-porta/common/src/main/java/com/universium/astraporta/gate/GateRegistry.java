package com.universium.astraporta.gate;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.connection.Connections;
import com.universium.astraporta.core.address.Addresses;
import java.security.SecureRandom;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Every gate of a world, saved with it. Finding an address takes one lookup and loads no chunk. */
public final class GateRegistry extends SavedData {
    private static final SavedDataType<GateRegistry> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "gates"), GateRegistry::new,
            CompoundTag.CODEC.xmap(GateRegistry::load, GateRegistry::save),
            // There is nothing to convert yet; this fixer leaves unknown data as it is.
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<UUID, GateRecord> gates = new LinkedHashMap<>();
    private final Map<String, GateRecord> addresses = new HashMap<>();
    private final SecureRandom random = new SecureRandom();
    /** Each traveller's way back: the gate they last went through. */
    private final Map<UUID, UUID> returns = new HashMap<>();
    /** The connections of this server; they are not saved, so a restart closes all of them. */
    private Connections connections;

    public static GateRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Connections connections(MinecraftServer server) {
        if (connections == null) {
            connections = new Connections(server, this);
        }
        return connections;
    }

    public GateRecord byId(UUID id) {
        return gates.get(id);
    }

    public GateRecord byAddress(String address) {
        return addresses.get(address);
    }

    public Collection<GateRecord> all() {
        return gates.values();
    }

    public GateRecord create() {
        return create(Addresses.generate(random, addresses::containsKey));
    }

    /** A gate with a given free address, for destinations defined by data. */
    public GateRecord create(String address) {
        if (addresses.containsKey(address)) {
            throw new IllegalArgumentException("Address taken: " + address);
        }
        GateRecord record = new GateRecord(UUID.randomUUID(), address, this::setDirty);
        add(record);
        setDirty();
        return record;
    }

    /**
     * Takes back a gate that only the world still knows, after the registry was restored from an older backup. Null
     * when its address belongs to somebody else by now.
     */
    public GateRecord adopt(UUID id, UUID core, String address) {
        if (gates.containsKey(id) || Addresses.parse(address).filter(address::equals).isEmpty()
                || addresses.containsKey(address)) {
            return null;
        }
        GateRecord record = new GateRecord(id, address, this::setDirty);
        record.core(core);
        add(record);
        setDirty();
        return record;
    }

    /** For an identity that was never used. */
    public void delete(GateRecord record) {
        gates.remove(record.id);
        addresses.remove(record.address);
        setDirty();
    }

    public UUID returnOf(UUID player) {
        return returns.get(player);
    }

    public void remember(UUID player, UUID gate) {
        if (!gate.equals(returns.put(player, gate))) {
            setDirty();
        }
    }

    public SecureRandom random() {
        return random;
    }

    private void add(GateRecord record) {
        gates.put(record.id, record);
        addresses.put(record.address, record);
    }

    CompoundTag save() {
        ListTag list = new ListTag();
        gates.values().forEach(gate -> list.add(gate.save()));
        CompoundTag tag = new CompoundTag();
        tag.put("gates", list);
        CompoundTag back = new CompoundTag();
        returns.forEach((player, gate) -> back.putString(player.toString(), gate.toString()));
        tag.put("returns", back);
        return tag;
    }

    static GateRegistry load(CompoundTag tag) {
        GateRegistry registry = new GateRegistry();
        for (Tag entry : tag.getListOrEmpty("gates")) {
            entry.asCompound().ifPresent(gate -> registry.add(GateRecord.load(gate, registry::setDirty)));
        }
        CompoundTag back = tag.getCompoundOrEmpty("returns");
        back.keySet().forEach(player -> back.getString(player).ifPresent(
                gate -> registry.returns.put(UUID.fromString(player), UUID.fromString(gate))));
        return registry;
    }
}
