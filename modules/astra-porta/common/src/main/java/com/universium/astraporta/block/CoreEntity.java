package com.universium.astraporta.block;

import com.universium.astraporta.gate.Upgrade;
import com.mojang.serialization.Codec;
import com.universium.astraporta.gate.Appearance;
import net.minecraft.nbt.CompoundTag;
import com.universium.astraporta.Content;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.ScanResult;
import com.universium.astraporta.gate.Blueprint;
import com.universium.astraporta.gate.CoreCheck;
import com.universium.astraporta.gate.CoreRules;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRef;
import com.universium.astraporta.gate.GateRegistry;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The Core in the world. It remembers only which gate it is; everything else is in the registry, so that copying the
 * block or its data copies nothing.
 */
public class CoreEntity extends CamoEntity {
    /** The water surface a client draws while the gate is connected. */
    public record Surface(int plane, int w, int uMin, int vMin, int width, int height, long[] open, int color,
                          Appearance look, boolean clear) {
        /** Clear means that the other side is shown in the opening, so a client that shows it draws no water. */
        public static Surface of(GateShape shape, int color, Appearance look, boolean clear) {
            return new Surface(shape.plane().ordinal(), shape.w(), shape.uMin(), shape.vMin(), shape.width(),
                    shape.height(), shape.open().toLongArray(), color, look, clear);
        }
    }

    /** What this Core is to the registry. */
    public enum Standing {
        /** The Core of its gate, where the registry has it. */
        VALID,
        /** The gate has a newer Core. */
        REVOKED,
        /** Its gate stands elsewhere with the same Core. */
        COPY,
        /** Its gate was elsewhere, in a place that is not loaded; dialing decides. */
        UNVERIFIED,
        /** A Core of the world outside its dimension. */
        FOREIGN,
        /** A Core of the world away from its place, on a server that does not let such Cores move. */
        FIXED
    }

    /** Cores that appeared in a world and wait for the end of the tick; a chunk must not be read while it loads. */
    private static final Queue<CoreEntity> APPEARED = new ConcurrentLinkedQueue<>();
    /** Cores of generated gates whose chunks were not all there to take the blueprint; tried again now and then. */
    private static final Queue<CoreEntity> UNREAD = new ConcurrentLinkedQueue<>();
    private static final int READ_AGAIN = 100;

    private @Nullable UUID gate;
    private @Nullable UUID core;
    private String address = "";
    private @Nullable Surface surface;
    /** Set by structures: a gate made of this Core belongs to the world. */
    private boolean generated;
    /**
     * Seen while its gate stood elsewhere with the same Core. It does not take over when that one is mined; it is the
     * gate again only if the other turns out to have been moved away.
     */
    private boolean copy;
    /** Upgrades a structure puts into a new gate, by id. */
    private String preinstalled = "";
    /** Client only: the game time the surface was first drawn at, for its fade in. */
    public float shownSince = -1;

    public CoreEntity(BlockPos pos, BlockState state) {
        super(Content.coreEntity.get(), pos, state);
    }

    /**
     * Called when a placement is finished. The identity of the placed item is taken over, and the registry decides
     * what that Core is worth; an item without one makes a new gate.
     */
    public @Nullable GateRecord bind(@Nullable GateRef ref, @Nullable UUID placer) {
        if (ref != null) {
            identify(ref.id(), ref.core(), ref.address());
        } else {
            create();
        }
        GateRecord record = resolve() == Standing.VALID ? bound() : null;
        if (record != null && record.access.owner() == null && placer != null) {
            record.access.owner(placer);
            record.changed();
        }
        return record;
    }

    /**
     * The gate of this Core, or null when it is not the valid Core of one. A Core put there by a command or a structure
     * gets its identity here; a Core that has one never gets another.
     */
    public @Nullable GateRecord record() {
        if (gate == null) {
            create();
        }
        return resolve() == Standing.VALID ? bound() : null;
    }

    private void create() {
        GateRegistry registry = GateRegistry.get(((ServerLevel) level).getServer());
        GateRecord record = registry.create();
        if (generated) {
            record.kind(GateRecord.Kind.GENERATED);
            record.insert(Upgrade.ZERO_POINT);
        }
        for (String id : preinstalled.split(",")) {
            Upgrade upgrade = Upgrade.byId(id);
            if (upgrade != null) {
                record.insert(upgrade);
            }
        }
        preinstalled = "";
        record.place(dimension(), worldPosition);
        take(record);
    }

    private String dimension() {
        return level.dimension().identifier().toString();
    }

    /** Compares this Core with the registry and updates the registry. It loads no chunk and changes no block. */
    public Standing resolve() {
        ServerLevel server = (ServerLevel) level;
        GateRegistry registry = GateRegistry.get(server.getServer());
        GateRecord record = registry.byId(gate);
        if (record == null) {
            record = registry.adopt(gate, core, address);
            if (record == null) {
                return Standing.REVOKED;
            }
            if (generated) {
                record.kind(GateRecord.Kind.GENERATED);
            }
            record.place(dimension(), worldPosition);
        }
        if (!record.core().equals(core)) {
            return Standing.REVOKED;
        }
        String refusal = CoreRules.refusal(record, dimension(), worldPosition);
        if (refusal != null) {
            return Standing.valueOf(refusal.toUpperCase(Locale.ROOT));
        }
        if (record.at(dimension(), worldPosition)) {
            copied(false);
            return Standing.VALID;
        }
        if (copy && record.state() != GateRecord.State.PLACED && !lastPlace(record)) {
            return Standing.COPY;
        }
        if (record.state() == GateRecord.State.PLACED) {
            ServerLevel there = CoreCheck.level(server.getServer(), record.dimension());
            GateRecord.Place home = new GateRecord.Place(record.dimension(), record.pos());
            if (there != null) {
                if (!there.isLoaded(home.pos())) {
                    record.pending(new GateRecord.Place(dimension(), worldPosition.immutable()));
                    return Standing.UNVERIFIED;
                }
                if (CoreCheck.holds(there, home, record)) {
                    copied(true);
                    return Standing.COPY;
                }
            }
            registry.connections(server.getServer()).removed(record);
        }
        copied(false);
        record.place(dimension(), worldPosition);
        return Standing.VALID;
    }

    private boolean lastPlace(GateRecord record) {
        return record.dimension().equals(dimension()) && record.pos().equals(worldPosition);
    }

    private void copied(boolean value) {
        if (copy != value) {
            copy = value;
            setChanged();
        }
    }

    /** Whether, taken away now, this would be a second Core of a gate that has its own. */
    private boolean secondCore(GateRecord record) {
        if (record.state() != GateRecord.State.PLACED) {
            return copy && !lastPlace(record);
        }
        ServerLevel there = CoreCheck.level(((ServerLevel) level).getServer(), record.dimension());
        return !lastPlace(record) && there != null && there.isLoaded(record.pos())
                && CoreCheck.holds(there, new GateRecord.Place(record.dimension(), record.pos()), record);
    }

    /** Has the place of this Core's gate loaded, so that an unverified Core is decided about. */
    public void verify() {
        ServerLevel server = (ServerLevel) level;
        GateRegistry registry = GateRegistry.get(server.getServer());
        GateRecord record = gate == null ? null : registry.byId(gate);
        if (record != null) {
            registry.connections(server.getServer()).verify(record);
        }
    }

    /** Whether this Core was ever one of that gate, valid or not. */
    public boolean belongsTo(GateRecord record) {
        return record.id.equals(gate);
    }

    /** Whether this block holds the valid Core of that gate, wherever the registry has it. */
    public boolean is(GateRecord record) {
        return !isRemoved() && record.id.equals(gate) && record.core().equals(core) && (!copy || lastPlace(record));
    }

    /** The gate this Core is now, or null. Asking changes nothing. */
    public @Nullable GateRecord bound() {
        if (gate == null || isRemoved() || !(level instanceof ServerLevel server)) {
            return null;
        }
        GateRecord record = GateRegistry.get(server.getServer()).byId(gate);
        return record != null && record.core().equals(core) && record.at(dimension(), worldPosition) ? record : null;
    }

    private void identify(UUID gate, UUID core, String address) {
        // Something that asked too early may have given this Core a gate of its own; that one must not live on.
        if (this.gate != null && !this.gate.equals(gate) && level instanceof ServerLevel server) {
            GateRegistry registry = GateRegistry.get(server.getServer());
            GateRecord held = registry.byId(this.gate);
            if (held != null && held.at(dimension(), worldPosition)) {
                registry.delete(held);
            }
        }
        this.gate = gate;
        this.core = core;
        this.address = address;
        setChanged();
    }

    /** Makes this Core the valid Core of the given gate, which must not stand anywhere else. */
    public void take(GateRecord record) {
        identify(record.id, record.core(), record.address);
    }

    public @Nullable GateRef ref() {
        return gate == null ? null : new GateRef(gate, core, address);
    }

    public @Nullable Surface surface() {
        return surface;
    }

    public void surface(@Nullable Surface value) {
        surface = value;
        update();
    }

    /** Every way a Core comes into a world passes here: placing, loading, and mods that move blocks. */
    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (!level.isClientSide()) {
            APPEARED.add(this);
        }
    }

    /**
     * Checks the Cores that appeared since the last tick: an identity, the registry, and no active look left over
     * from before a restart.
     */
    public static void checkAppeared(MinecraftServer server) {
        if (server.getTickCount() % READ_AGAIN == 0) {
            for (int left = UNREAD.size(); left > 0; left--) {
                CoreEntity entity = UNREAD.poll();
                if (entity != null && !entity.isRemoved() && entity.level instanceof ServerLevel level
                        && level.getServer() == server && entity.bound() instanceof GateRecord record
                        && Blueprint.capture(level, record) == ScanResult.Status.UNAVAILABLE) {
                    UNREAD.add(entity);
                }
            }
        }
        for (int left = APPEARED.size(); left > 0; left--) {
            CoreEntity entity = APPEARED.poll();
            if (entity == null || entity.isRemoved() || !(entity.level instanceof ServerLevel level)
                    || level.getServer() != server) {
                continue;
            }
            if (!level.isLoaded(entity.worldPosition)) {
                APPEARED.add(entity);
                continue;
            }
            if (level.getBlockEntity(entity.worldPosition) != entity) {
                continue;
            }
            GateRecord record = entity.record();
            if (record != null) {
                GateRegistry.get(server).connections(server).settle(record, entity);
                if (Blueprint.capture(level, record) == ScanResult.Status.UNAVAILABLE) {
                    UNREAD.add(entity);
                }
            } else if (entity.surface != null) {
                entity.surface(null);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // Closing the connection below must not rewrite, and so restore, the block that is being removed.
        surface = null;
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (gate == null) {
            create();
        }
        GateRegistry registry = GateRegistry.get(server.getServer());
        GateRecord record = registry.byId(gate);
        UUID dropped = core;
        if (record != null && record.core().equals(core)) {
            GateRecord.Place here = new GateRecord.Place(dimension(), pos.immutable());
            if (record.at(here.dimension(), pos)) {
                registry.connections(server.getServer()).removed(record);
                // A Core waiting to be verified was a copy, since the gate's own is only going now.
                markCopy(server, record);
                record.state(GateRecord.State.CARRIED);
            } else if (here.equals(record.pending())) {
                record.pending(null);
            } else if (secondCore(record)) {
                // The item of a copy must not take the gate over either.
                dropped = UUID.randomUUID();
            }
        }
        // Whatever it is worth, the player gets back what stood there; the registry judges it when it is placed.
        ItemStack stack = new ItemStack(Content.core.get());
        stack.set(Content.gateRef.get(), new GateRef(gate, dropped, address));
        stack.set(DataComponents.LORE,
                new ItemLore(List.of(Component.translatable("astraporta.item.address", address))));
        Block.popResource(server, pos, stack);
    }

    private void markCopy(ServerLevel server, GateRecord record) {
        GateRecord.Place pending = record.pending();
        ServerLevel there = pending == null ? null : CoreCheck.level(server.getServer(), pending.dimension());
        if (there != null && there.isLoaded(pending.pos())
                && there.getBlockEntity(pending.pos()) instanceof CoreEntity other && other.is(record)) {
            other.copied(true);
        }
        record.pending(null);
    }

    /** Clients get the looks and the water surface; which gate this is stays on the server. */
    @Override
    protected void trimUpdateTag(CompoundTag tag) {
        tag.remove("gate");
        tag.remove("address");
        tag.remove("core");
        tag.remove("generated");
        tag.remove("copy");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("gate", UUIDUtil.CODEC, gate);
        output.storeNullable("core", UUIDUtil.CODEC, core);
        output.putString("address", address);
        if (generated) {
            output.putBoolean("generated", true);
        }
        if (copy) {
            output.putBoolean("copy", true);
        }
        if (!preinstalled.isEmpty()) {
            output.putString("preinstalled", preinstalled);
        }
        if (surface != null) {
            output.putIntArray("surface", new int[]{surface.plane(), surface.w(), surface.uMin(), surface.vMin(),
                    surface.width(), surface.height(), surface.color()});
            int[] bits = new int[surface.open().length * 2];
            for (int i = 0; i < surface.open().length; i++) {
                bits[2 * i] = (int) surface.open()[i];
                bits[2 * i + 1] = (int) (surface.open()[i] >>> 32);
            }
            output.putIntArray("open", bits);
            output.store("surfaceLook", CompoundTag.CODEC, surface.look().save());
            output.putBoolean("clear", surface.clear());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gate = input.read("gate", UUIDUtil.CODEC).orElse(null);
        core = input.read("core", UUIDUtil.CODEC).orElse(gate);
        address = input.getStringOr("address", "");
        generated = input.getBooleanOr("generated", false);
        copy = input.getBooleanOr("copy", false);
        preinstalled = String.join(",", input.listOrEmpty("preinstalled", Codec.STRING).stream().toList());
        if (preinstalled.isEmpty()) {
            preinstalled = input.getStringOr("preinstalled", "");
        }
        int[] head = input.getIntArray("surface").orElse(null);
        int[] bits = input.getIntArray("open").orElse(new int[0]);
        if (head == null || head.length != 7) {
            surface = null;
        } else {
            long[] open = new long[bits.length / 2];
            for (int i = 0; i < open.length; i++) {
                open[i] = bits[2 * i] & 0xffffffffL | (long) bits[2 * i + 1] << 32;
            }
            surface = new Surface(head[0], head[1], head[2], head[3], head[4], head[5], open, head[6],
                    Appearance.load(input.read("surfaceLook", CompoundTag.CODEC).orElse(null)),
                    input.getBooleanOr("clear", false));
        }
    }
}
