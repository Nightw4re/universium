package com.universium.astraporta.gate;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Settings;
import com.universium.astraporta.core.energy.EnergyBuffer;
import com.universium.astraporta.core.security.Access;
import com.universium.astraporta.core.security.KeyRing;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jspecify.annotations.Nullable;

/** Everything the server knows about one gate. The Core block and the Core item only point to it. */
public final class GateRecord {
    public enum Kind {
        /** Built by a player: taken apart it is only unavailable. */
        PLAYER,
        /** Made by the world: dialed while broken, it is made again where it first stood. */
        GENERATED
    }

    /** A place in the world. */
    public record Place(String dimension, BlockPos pos) {
    }

    public enum State {
        /** Its Core stands in the world. */
        PLACED,
        /** Its Core is an item. */
        CARRIED,
        /** A destination that waits to be generated. */
        RESERVED
    }

    public final UUID id;
    public final String address;
    private State state = State.PLACED;
    private String dimension = "minecraft:overworld";
    private BlockPos pos = BlockPos.ZERO;
    /** The ID of the one Core that is valid now. */
    private UUID core;
    private Kind kind = Kind.PLAYER;
    /** A Core of this gate seen elsewhere while its own place was not loaded: moved there, or a copy. */
    private @Nullable Place pending;
    /** What a gate of the world is restored from. */
    private @Nullable Blueprint blueprint;
    /** Keys of other gates imported from access cards, by their address. */
    public final Map<String, String> cards = new LinkedHashMap<>();
    public final Access access = new Access();
    public final KeyRing keys = new KeyRing();
    public final EnergyBuffer energy = new EnergyBuffer(0);
    public final EnergyBuffer shield = new EnergyBuffer(0);
    public final List<Upgrade> upgrades = new ArrayList<>();
    public boolean shieldOn = true;
    /** Percent of external energy that goes to the shield storage first. */
    public int shieldShare = 20;
    /** Zero lets travellers in from both sides, otherwise only those moving this way along the normal. */
    public int entrySide;
    public int exitSide = 1;
    /** Whether this gate may be seen through from the gates that dial it, where that can be shown. */
    public boolean viewable = true;
    /** Whether this gate, with a vision module, looks through; on unless somebody turned it off. */
    public boolean lookThrough = true;
    public int color = 0x3F76E4;
    public Appearance appearance = Appearance.DEFAULT;
    /** The reserved gate definition this came from, or empty. */
    public String definition = "";
    /** Blocks switched to their active look, so that a restart can switch them back. */
    public final List<BlockPos> lit = new ArrayList<>();
    /** What a security module saw, newest last. */
    public final List<String> log = new ArrayList<>();
    /** Addresses last dialed, the newest first; kept only while there is a memory module. */
    public final List<String> recent = new ArrayList<>();
    /** Wall clock, in milliseconds, up to which the Zero Point Module has charged the gate, or -1 while it does not. */
    private long chargedAt = -1;
    private final Runnable changed;

    GateRecord(UUID id, String address, Runnable changed) {
        this.id = id;
        this.core = id;
        this.address = address;
        this.changed = changed;
        resize();
    }

    public State state() {
        return state;
    }

    public String dimension() {
        return dimension;
    }

    public BlockPos pos() {
        return pos;
    }

    public UUID core() {
        return core;
    }

    /** Takes the ID of a Core that is already in the world, for a registry that is older than the world. */
    void core(UUID value) {
        core = value;
        changed();
    }

    /** Revokes every Core there is of this gate; the next one is another. */
    public void renew() {
        core = UUID.randomUUID();
        pending = null;
        changed();
    }

    public @Nullable Blueprint blueprint() {
        return blueprint;
    }

    public void blueprint(Blueprint value) {
        blueprint = value;
        changed();
    }

    public Kind kind() {
        return kind;
    }

    public void kind(Kind value) {
        kind = value;
        changed();
    }

    public @Nullable Place pending() {
        return pending;
    }

    public void pending(@Nullable Place value) {
        if (!java.util.Objects.equals(pending, value)) {
            pending = value;
            changed();
        }
    }

    public boolean at(String dimension, BlockPos pos) {
        return state == State.PLACED && this.dimension.equals(dimension) && this.pos.equals(pos);
    }

    public void place(String dimension, BlockPos pos) {
        this.pending = null;
        this.state = State.PLACED;
        this.dimension = dimension;
        this.pos = pos.immutable();
        changed();
    }

    public void state(State value) {
        state = value;
        changed();
    }

    /** Call after anything was changed, so that it is saved. */
    public void changed() {
        changed.run();
    }

    /**
     * Adds what the Zero Point Module has gathered since the last call. It goes by the wall clock, so the gate need not
     * be loaded and the server need not run; a gate without the module or without a standing Core gathers nothing to be
     * had later.
     */
    public void recharge(long now) {
        // Turned off counts as not there: the time it is off is not to be had later.
        if (count(Upgrade.ZERO_POINT) == 0 || state != State.PLACED
                || AstraPorta.settings().zeroPointPerSecond() == 0) {
            if (chargedAt >= 0) {
                chargedAt = -1;
                changed();
            }
        } else if (chargedAt < 0 || now < chargedAt) {
            // Just begun, or the clock of the computer was set back.
            chargedAt = now;
            changed();
        } else {
            long gathered = (long) ((double) (now - chargedAt) * AstraPorta.settings().zeroPointPerSecond() / 1000);
            // Less than a unit stays counted for the next call.
            if (gathered > 0) {
                chargedAt = now;
                if (energy.add(gathered) > 0) {
                    changed();
                }
            }
        }
    }

    /** Keeps a destination for quick dialing, where there is a memory module to keep it. */
    public void remember(String address, int most) {
        if (count(Upgrade.MEMORY) == 0) {
            return;
        }
        recent.remove(address);
        recent.addFirst(address);
        while (recent.size() > most) {
            recent.removeLast();
        }
        changed();
    }

    /** Notes an event when a security module is there to see it. */
    public void note(String event) {
        if (count(Upgrade.SECURITY) == 0) {
            return;
        }
        log.add(event);
        while (log.size() > 16) {
            log.removeFirst();
        }
        changed();
    }

    public int count(Upgrade upgrade) {
        return (int) upgrades.stream().filter(u -> u == upgrade).count();
    }

    private long sum(Upgrade upgrade) {
        return count(upgrade) * upgrade.value;
    }

    private long capacityOf(List<Upgrade> list) {
        return AstraPorta.settings().baseCapacity()
                + list.stream().filter(Upgrade::capacitor).mapToLong(u -> u.value).sum();
    }

    private long shieldCapacityOf(List<Upgrade> list) {
        if (!list.contains(Upgrade.SHIELD_MODULE)) {
            return 0;
        }
        return AstraPorta.settings().shieldCapacity()
                + list.stream().filter(u -> u == Upgrade.SHIELD_CAPACITOR).count() * Upgrade.SHIELD_CAPACITOR.value;
    }

    private void resize() {
        // A capacity below the stored energy, after the configuration changed, keeps the energy.
        energy.resize(Math.max(capacityOf(upgrades), energy.amount()));
        shield.resize(Math.max(shieldCapacityOf(upgrades), shield.amount()));
    }

    public long input() {
        return AstraPorta.settings().baseInput() + sum(Upgrade.INPUT);
    }

    public int efficiency() {
        return (int) Math.min(50, sum(Upgrade.EFFICIENCY));
    }

    public int wirelessRange(int base) {
        return (int) Math.min(512, base + sum(Upgrade.RANGE));
    }

    /**
     * Whether dialing {@code destination} shows it in this opening: this gate needs a vision module, and only a
     * destination that has one too can refuse to be seen.
     */
    public boolean seesInto(GateRecord destination) {
        return count(Upgrade.VISION) > 0 && lookThrough
                && (destination.count(Upgrade.VISION) == 0 || destination.viewable);
    }

    /** False when there is no free slot, or the module is there already. */
    public boolean insert(Upgrade upgrade) {
        if (!canInsert(upgrade)) {
            return false;
        }
        upgrades.add(upgrade);
        resize();
        changed();
        return true;
    }

    public boolean canInsert(Upgrade upgrade) {
        Settings settings = AstraPorta.settings();
        boolean once = upgrade == Upgrade.SHIELD_MODULE || upgrade == Upgrade.SCANNER || upgrade == Upgrade.WIRELESS
                || upgrade == Upgrade.SECURITY || upgrade == Upgrade.AUTOMATION
                || upgrade == Upgrade.VISION || upgrade == Upgrade.MEMORY || upgrade == Upgrade.ZERO_POINT;
        return upgrades.size() < settings.upgradeSlots() && !(once && upgrades.contains(upgrade));
    }

    /** Refused while the energy stored would not fit any more, so that none is lost. */
    public boolean remove(Upgrade upgrade) {
        if (!canRemove(upgrade)) {
            return false;
        }
        if (upgrade == Upgrade.MEMORY) {
            recent.clear();
        }
        if (upgrade == Upgrade.ZERO_POINT) {
            chargedAt = -1;
        }
        upgrades.remove(upgrade);
        resize();
        changed();
        return true;
    }

    public boolean canRemove(Upgrade upgrade) {
        List<Upgrade> without = new ArrayList<>(upgrades);
        // A charged shield module may leave; the shield keeps its energy for when one returns.
        return without.remove(upgrade) && capacityOf(without) >= energy.amount()
                && (upgrade == Upgrade.SHIELD_MODULE || shieldCapacityOf(without) >= shield.amount());
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id.toString());
        tag.putString("address", address);
        tag.putString("state", state.name());
        tag.putString("dimension", dimension);
        tag.putLong("pos", pos.asLong());
        tag.putString("core", core.toString());
        tag.putString("kind", kind.name());
        if (blueprint != null) {
            tag.put("blueprint", blueprint.save());
        }
        if (pending != null) {
            tag.putString("pendingDimension", pending.dimension());
            tag.putLong("pendingPos", pending.pos().asLong());
        }
        if (access.owner() != null) {
            tag.putString("owner", access.owner().toString());
        }
        tag.putBoolean("open", access.open());
        CompoundTag members = new CompoundTag();
        access.members().forEach((player, permissions) -> members.putString(player.toString(),
                String.join(",", permissions.stream().map(Enum::name).toList())));
        tag.put("members", members);
        CompoundTag secrets = new CompoundTag();
        keys.keys().forEach(secrets::putString);
        tag.put("keys", secrets);
        CompoundTag imported = new CompoundTag();
        cards.forEach(imported::putString);
        tag.put("cards", imported);
        tag.putLong("energy", energy.amount());
        tag.putLong("chargedAt", chargedAt);
        // A gate of the world saved without this is older than the module and gets one when read.
        tag.putBoolean("zeroPointGiven", true);
        tag.putLong("shield", shield.amount());
        ListTag list = new ListTag();
        upgrades.forEach(u -> list.add(net.minecraft.nbt.StringTag.valueOf(u.id)));
        tag.put("upgrades", list);
        ListTag events = new ListTag();
        log.forEach(event -> events.add(net.minecraft.nbt.StringTag.valueOf(event)));
        tag.put("log", events);
        ListTag dialed = new ListTag();
        recent.forEach(address -> dialed.add(net.minecraft.nbt.StringTag.valueOf(address)));
        tag.put("recent", dialed);
        tag.putBoolean("shieldOn", shieldOn);
        tag.putInt("shieldShare", shieldShare);
        tag.putInt("entrySide", entrySide);
        tag.putInt("exitSide", exitSide);
        tag.putBoolean("viewable", viewable);
        tag.putBoolean("lookThrough", lookThrough);
        tag.putInt("color", color);
        tag.put("appearance", appearance.save());
        tag.putString("definition", definition);
        tag.putLongArray("lit", lit.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    static GateRecord load(CompoundTag tag, Runnable changed) {
        GateRecord record = new GateRecord(UUID.fromString(tag.getStringOr("id", "")),
                tag.getStringOr("address", ""), changed);
        record.state = State.valueOf(tag.getStringOr("state", State.PLACED.name()));
        record.dimension = tag.getStringOr("dimension", "minecraft:overworld");
        record.pos = BlockPos.of(tag.getLongOr("pos", 0));
        tag.getString("core").ifPresent(core -> record.core = UUID.fromString(core));
        // Before gates had a kind, only those of a definition came from the world.
        record.kind = Kind.valueOf(tag.getStringOr("kind",
                tag.getStringOr("definition", "").isEmpty() ? Kind.PLAYER.name() : Kind.GENERATED.name()));
        tag.getCompound("blueprint").ifPresent(plan -> record.blueprint = Blueprint.load(plan));
        tag.getString("pendingDimension").ifPresent(dimension -> record.pending =
                new Place(dimension, BlockPos.of(tag.getLongOr("pendingPos", 0))));
        tag.getString("owner").ifPresent(owner -> record.access.owner(UUID.fromString(owner)));
        record.access.open(tag.getBooleanOr("open", false));
        CompoundTag members = tag.getCompoundOrEmpty("members");
        for (String player : members.keySet()) {
            EnumSet<Access.Permission> permissions = EnumSet.noneOf(Access.Permission.class);
            for (String name : members.getStringOr(player, "").split(",")) {
                if (!name.isEmpty()) {
                    permissions.add(Access.Permission.valueOf(name));
                }
            }
            record.access.grant(UUID.fromString(player), permissions);
        }
        CompoundTag secrets = tag.getCompoundOrEmpty("keys");
        for (String name : secrets.keySet()) {
            record.keys.keys().put(name, secrets.getStringOr(name, ""));
        }
        CompoundTag imported = tag.getCompoundOrEmpty("cards");
        for (String name : imported.keySet()) {
            record.cards.put(name, imported.getStringOr(name, ""));
        }
        for (Tag entry : tag.getListOrEmpty("upgrades")) {
            Upgrade upgrade = entry.asString().map(Upgrade::byId).orElse(null);
            if (upgrade != null) {
                record.upgrades.add(upgrade);
            }
        }
        for (Tag entry : tag.getListOrEmpty("recent")) {
            entry.asString().ifPresent(record.recent::add);
        }
        for (Tag entry : tag.getListOrEmpty("log")) {
            entry.asString().ifPresent(record.log::add);
        }
        record.energy.resize(Long.MAX_VALUE);
        record.shield.resize(Long.MAX_VALUE);
        record.energy.set(tag.getLongOr("energy", 0));
        record.shield.set(tag.getLongOr("shield", 0));
        record.resize();
        record.chargedAt = tag.getLongOr("chargedAt", -1);
        record.shieldOn = tag.getBooleanOr("shieldOn", true);
        record.shieldShare = Math.clamp(tag.getIntOr("shieldShare", 20), 0, 100);
        record.entrySide = tag.getIntOr("entrySide", 0);
        record.exitSide = tag.getIntOr("exitSide", 1) < 0 ? -1 : 1;
        record.viewable = tag.getBooleanOr("viewable", true);
        record.lookThrough = tag.getBooleanOr("lookThrough", true);
        record.color = tag.getIntOr("color", 0x3F76E4);
        record.appearance = Appearance.load(tag.getCompoundOrEmpty("appearance"));
        record.definition = tag.getStringOr("definition", "");
        for (long pos : tag.getLongArray("lit").orElse(new long[0])) {
            record.lit.add(BlockPos.of(pos));
        }
        // Once: a module taken out afterwards stays out. A gate not built yet gets its module when it is built.
        if (record.kind == Kind.GENERATED && record.state != State.RESERVED
                && !tag.getBooleanOr("zeroPointGiven", false) && record.canInsert(Upgrade.ZERO_POINT)) {
            record.upgrades.add(Upgrade.ZERO_POINT);
        }
        return record;
    }
}
