package com.universium.astrafabrica.motion;

import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.Content;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Who placed a controller and which blocks its groups hold. Places are kept relative to the controller and to the way
 * it faces, so that a build that is moved or turned keeps its groups.
 */
public class ControllerBlockEntity extends ShownBlockEntity {
    /** The blocks that move together, and the blocks they may hide into. */
    public record Group(Set<BlockPos> blocks, Set<BlockPos> storage) {
        private static final Codec<Set<BlockPos>> PLACES =
                BlockPos.CODEC.listOf().xmap(LinkedHashSet::new, ArrayList::new);
        static final Codec<Group> CODEC = RecordCodecBuilder.create(group -> group.group(
                PLACES.fieldOf("blocks").forGetter(Group::blocks),
                PLACES.fieldOf("storage").forGetter(Group::storage)).apply(group, Group::new));

        Group() {
            this(new LinkedHashSet<>(), new LinkedHashSet<>());
        }

        // A decoded set is the codec's own; a group always has sets it may change.
        public Group {
            blocks = new LinkedHashSet<>(blocks);
            storage = new LinkedHashSet<>(storage);
        }
    }

    private final List<Group> groups = new ArrayList<>(List.of(new Group()));
    private @Nullable UUID owner;
    /** Which way the group goes, as the controller faces north, and how far. */
    private Direction way = Direction.DOWN;
    private int distance = 1;
    private boolean open;
    private boolean powered;
    private @Nullable Moving moving;
    /** On a client, the movement that just ended, drawn a little longer until the real blocks are drawn. */
    private @Nullable Moving arrived;
    private long arrivedAt;
    private static final int LINGER = 5;
    /** A signal waiting to be followed, and from which game time. */
    private boolean asked;
    private long due;

    public ControllerBlockEntity(BlockPos pos, BlockState state) {
        super(Content.controller.get(), pos, state);
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public void own(UUID player) {
        owner = player;
        setChanged();
    }

    /** The group the drill edits. There is one until the screen of the controller can add more. */
    public Group group() {
        return groups.getFirst();
    }

    public boolean open() {
        return open;
    }

    public void open(boolean now) {
        open = now;
        setChanged();
    }

    /** Whether it had a redstone signal when last asked. */
    boolean powered() {
        return powered;
    }

    void powered(boolean now) {
        powered = now;
        setChanged();
    }

    public @Nullable Moving moving() {
        return moving;
    }

    /** What a client draws at a time: the movement, or for a moment the one that just ended. */
    public @Nullable Moving drawn(long now) {
        return moving != null ? moving : arrived != null && now - arrivedAt < LINGER ? arrived : null;
    }

    /**
     * Forgets a movement that was set off by a controller elsewhere, as after being copied, and leaves the world as it
     * is: what that movement holds is not this controller's.
     */
    void dropForeign(ServerLevel in) {
        if (moving != null && !moving.controller().equals(GlobalPos.of(in.dimension(), worldPosition))) {
            moving(null);
        }
    }

    /** Also tells those who see the controller, who draw the movement. */
    void moving(@Nullable Moving now) {
        moving = now;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether the group is away from where it was picked. */
    public boolean busy() {
        return open || moving != null;
    }

    void ask(long from) {
        asked = true;
        due = from;
        setChanged();
    }

    /** Called every tick of the server. */
    static void tick(Level level, BlockPos pos, BlockState state, ControllerBlockEntity controller) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        long now = level.getGameTime();
        controller.dropForeign(server);
        if (controller.asked && now >= controller.due) {
            controller.asked = false;
            Motion.follow(server, controller);
        }
        if (controller.moving != null && now >= controller.moving.end()) {
            Motion.finish(server, controller);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server && moving != null) {
            Motion.finish(server, this);
        }
    }

    @Override
    CompoundTag shown() {
        CompoundTag tag = new CompoundTag();
        // Never empty, or a client keeps the movement it had.
        tag.putBoolean("shown", true);
        if (moving != null) {
            tag.put("moving", Moving.CODEC.encodeStart(NbtOps.INSTANCE, moving)
                    .getOrThrow());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Which way the group goes in the level. */
    public Direction way() {
        return turn().rotate(way);
    }

    public int distance() {
        return distance;
    }

    /** Sets where a closed group goes: a way of the level and a number of blocks. */
    public void moves(Direction towards, int blocks) {
        way = back().rotate(towards);
        distance = blocks;
        setChanged();
    }

    /** From where a block of the group is when closed to where it is when open. */
    public Vec3i offset() {
        return way().getUnitVec3i().multiply(distance);
    }

    private Rotation turn() {
        return switch (getBlockState().getValue(ControllerBlock.FACING)) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Where in the level a kept place is. */
    public BlockPos world(BlockPos local) {
        return worldPosition.offset(local.rotate(turn()));
    }

    /** The place to keep for a block of the level. */
    public BlockPos local(BlockPos world) {
        return world.subtract(worldPosition).rotate(back());
    }

    private Rotation back() {
        return switch (turn()) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            case CLOCKWISE_180 -> Rotation.CLOCKWISE_180;
            case NONE -> Rotation.NONE;
        };
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        way = input.read("way", Direction.CODEC).orElse(Direction.DOWN);
        distance = input.getIntOr("distance", 1);
        open = input.getBooleanOr("open", false);
        powered = input.getBooleanOr("powered", false);
        Moving now = input.read("moving", Moving.CODEC).orElse(null);
        if (level != null && level.isClientSide() && moving != null && now == null) {
            arrived = moving;
            arrivedAt = level.getGameTime();
        }
        moving = now;
        asked = input.getBooleanOr("asked", false);
        due = input.getLongOr("due", 0);
        List<Group> read = input.read("groups", Group.CODEC.listOf()).orElse(List.of());
        groups.clear();
        groups.addAll(read);
        if (groups.isEmpty()) {
            groups.add(new Group());
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.store("way", Direction.CODEC, way);
        output.putInt("distance", distance);
        output.putBoolean("open", open);
        output.putBoolean("powered", powered);
        output.storeNullable("moving", Moving.CODEC, moving);
        output.putBoolean("asked", asked);
        output.putLong("due", due);
        output.store("groups", Group.CODEC.listOf(), groups);
    }
}
