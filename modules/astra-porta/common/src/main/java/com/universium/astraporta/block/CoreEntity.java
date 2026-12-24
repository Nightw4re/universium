package com.universium.astraporta.block;

import com.universium.astraporta.gate.Upgrade;
import com.mojang.serialization.Codec;
import com.universium.astraporta.gate.Appearance;
import net.minecraft.nbt.CompoundTag;
import com.universium.astraporta.Content;
import com.universium.astraporta.core.geometry.GateShape;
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

    private @Nullable UUID gate;
    private String address = "";
    private int generation;
    private @Nullable Surface surface;
    private boolean checked;
    /** Upgrades a structure puts into a new gate, by id. */
    private String preinstalled = "";
    /** Client only: the game time the surface was first drawn at, for its fade in. */
    public float shownSince = -1;

    public CoreEntity(BlockPos pos, BlockState state) {
        super(Content.coreEntity.get(), pos, state);
    }

    /** Takes over the identity of the placed item when that may be done, else becomes a new gate. */
    public void bind(@Nullable GateRef ref, @Nullable UUID placer) {
        ServerLevel server = (ServerLevel) level;
        GateRegistry registry = GateRegistry.get(server.getServer());
        GateRecord record = ref == null ? null : registry.byId(ref.id());
        if (record == null || record.state() != GateRecord.State.CARRIED || record.generation != ref.generation()) {
            record = registry.create();
            for (String id : preinstalled.split(",")) {
                Upgrade upgrade = Upgrade.byId(id);
                if (upgrade != null) {
                    record.insert(upgrade);
                }
            }
        }
        preinstalled = "";
        if (record.access.owner() == null) {
            record.access.owner(placer);
        }
        // Items made for an earlier placement are worthless from now on.
        record.generation++;
        record.place(server.dimension().identifier().toString(), worldPosition);
        take(record);
    }

    /** The gate of this Core. A Core put there by a command or a structure gets its identity here. */
    public GateRecord record() {
        ServerLevel server = (ServerLevel) level;
        GateRegistry registry = GateRegistry.get(server.getServer());
        GateRecord record = gate == null ? null : registry.byId(gate);
        if (record == null || !stands(record)) {
            bind(null, null);
            record = registry.byId(gate);
        }
        return record;
    }

    private boolean stands(GateRecord record) {
        return record.state() == GateRecord.State.PLACED && record.pos().equals(worldPosition)
                && record.dimension().equals(level.dimension().identifier().toString());
    }

    /** The gate this Core is now, or null before it has one. Asking creates nothing. */
    public @Nullable GateRecord bound() {
        if (gate == null || isRemoved() || !(level instanceof ServerLevel server)) {
            return null;
        }
        GateRecord record = GateRegistry.get(server.getServer()).byId(gate);
        return record != null && stands(record) ? record : null;
    }

    /** Makes this Core the given gate, which must not stand anywhere else. */
    public void take(GateRecord record) {
        // Something that asked too early may have given this Core an identity already; it must not live on.
        if (gate != null && !gate.equals(record.id) && level instanceof ServerLevel server) {
            GateRegistry registry = GateRegistry.get(server.getServer());
            GateRecord held = registry.byId(gate);
            if (held != null && stands(held)) {
                registry.delete(held);
            }
        }
        gate = record.id;
        address = record.address;
        generation = record.generation;
        checked = false;
        setChanged();
    }

    public @Nullable GateRef ref() {
        return gate == null ? null : new GateRef(gate, generation, address);
    }

    public @Nullable Surface surface() {
        return surface;
    }

    public void surface(@Nullable Surface value) {
        surface = value;
        update();
    }

    /** Once after loading: an identity, and no active look left over from before a restart. */
    void serverTick() {
        if (!checked) {
            checked = true;
            ServerLevel server = (ServerLevel) level;
            GateRecord record = record();
            GateRegistry.get(server.getServer()).connections(server.getServer()).settle(record, this);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // Closing the connection below must not rewrite, and so restore, the block that is being removed.
        surface = null;
        if (!(level instanceof ServerLevel server) || gate == null) {
            return;
        }
        GateRegistry registry = GateRegistry.get(server.getServer());
        GateRecord record = registry.byId(gate);
        if (record == null || !stands(record)) {
            return;
        }
        registry.connections(server.getServer()).removed(record);
        record.state(GateRecord.State.CARRIED);
        ItemStack stack = new ItemStack(Content.core.get());
        stack.set(Content.gateRef.get(), new GateRef(record.id, record.generation, record.address));
        stack.set(DataComponents.LORE,
                new ItemLore(List.of(Component.translatable("astraporta.item.address", record.address))));
        Block.popResource(server, pos, stack);
    }

    /** Clients get the looks and the water surface; which gate this is stays on the server. */
    @Override
    protected void trimUpdateTag(CompoundTag tag) {
        tag.remove("gate");
        tag.remove("address");
        tag.remove("generation");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("gate", UUIDUtil.CODEC, gate);
        output.putString("address", address);
        output.putInt("generation", generation);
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
        address = input.getStringOr("address", "");
        generation = input.getIntOr("generation", 0);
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
