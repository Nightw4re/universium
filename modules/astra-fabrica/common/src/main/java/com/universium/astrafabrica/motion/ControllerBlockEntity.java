package com.universium.astrafabrica.motion;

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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Who placed a controller and which blocks its groups hold. Places are kept relative to the controller and to the way
 * it faces, so that a build that is moved or turned keeps its groups.
 */
public class ControllerBlockEntity extends BlockEntity {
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
        output.store("groups", Group.CODEC.listOf(), groups);
    }
}
