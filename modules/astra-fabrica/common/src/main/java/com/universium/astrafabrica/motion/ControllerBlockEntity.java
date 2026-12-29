package com.universium.astrafabrica.motion;

import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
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
import com.universium.astrafabrica.api.Movers;
import com.universium.astrafabrica.core.Spin;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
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
    /**
     * The blocks that move together, and the places marked for them: the floors a hiding group goes into, or the blocks
     * a shifting group may take the place of, each as it was when marked.
     */
    public static final class Group {
        private record Mark(BlockPos pos, BlockState state) {
            static final Codec<Mark> CODEC = RecordCodecBuilder.create(mark -> mark.group(
                    BlockPos.CODEC.fieldOf("pos").forGetter(Mark::pos),
                    BlockState.CODEC.fieldOf("state").forGetter(Mark::state)).apply(mark, Mark::new));
        }

        /** Ticks to go one block: four blocks a second. */
        private static final int SPEED = 5;

        static final Codec<Group> CODEC = RecordCodecBuilder.create(group -> group.group(
                BlockPos.CODEC.listOf().fieldOf("blocks").forGetter(one -> new ArrayList<>(one.blocks)),
                Mark.CODEC.listOf().optionalFieldOf("marks", List.of()).forGetter(one -> one.marks.entrySet().stream()
                        .map(mark -> new Mark(mark.getKey(), mark.getValue())).toList()),
                Direction.CODEC.optionalFieldOf("way").forGetter(one -> Optional.of(one.way)),
                Codec.INT.optionalFieldOf("distance").forGetter(one -> Optional.of(one.distance)),
                Codec.STRING.optionalFieldOf("kind").forGetter(one -> Optional.of(one.kind.name())),
                Codec.BOOL.optionalFieldOf("hides").forGetter(one -> Optional.empty()),
                Codec.INT.optionalFieldOf("thickness", 1).forGetter(one -> one.thickness),
                Codec.INT.optionalFieldOf("delay", 0).forGetter(one -> one.delay),
                Codec.INT.optionalFieldOf("speed", SPEED).forGetter(one -> one.speed)).apply(group, Group::new));

        private final Set<BlockPos> blocks = new LinkedHashSet<>();
        private final Map<BlockPos, BlockState> marks = new LinkedHashMap<>();
        /** Which way the group goes, as the controller faces north, and how far. */
        private Direction way = Direction.DOWN;
        private int distance = 1;
        private Kind kind = Kind.SHIFT;
        /** How many blocks deep a slat of a telescope is. */
        private int thickness = 1;
        /** Ticks it waits after the signal on opening, and ticks it takes for a block. */
        private int delay;
        private int speed = SPEED;
        /** Read from a save of before groups had their own way. */
        private boolean old;

        private Group() {
        }

        private Group(List<BlockPos> blocks, List<Mark> marks, Optional<Direction> way, Optional<Integer> distance,
                      Optional<String> kind, Optional<Boolean> hides, int thickness, int delay, int speed) {
            this.blocks.addAll(blocks);
            marks.forEach(mark -> this.marks.put(mark.pos(), mark.state()));
            this.old = way.isEmpty();
            this.way = way.orElse(Direction.DOWN);
            this.distance = distance.orElse(1);
            this.kind = kind.map(Kind::valueOf).orElse(hides.orElse(false) ? Kind.HIDE : Kind.SHIFT);
            this.thickness = Math.max(1, thickness);
            this.delay = delay;
            this.speed = Math.max(1, speed);
        }

        public Set<BlockPos> blocks() {
            return blocks;
        }

        public Map<BlockPos, BlockState> marks() {
            return marks;
        }

        public Kind kind() {
            return kind;
        }

        public boolean hides() {
            return kind == Kind.HIDE;
        }

        public int thickness() {
            return thickness;
        }

        public int distance() {
            return distance;
        }

        public int delay() {
            return delay;
        }

        public int speed() {
            return speed;
        }
    }

    /** What a group does: goes aside, goes into its marked floors, slides into itself, or turns. */
    public enum Kind {
        SHIFT, HIDE, TELESCOPE,
        /** Turns about its marked hinge; its way is the axis, its distance the quarter turns. */
        ROTATE,
        /** Goes round about its hinge for as long as there is a signal; its blocks stay where they are. */
        SPIN,
        /** A turret: turns after the eyes of whoever steers it, about its hinge; its blocks stay where they are. */
        AIM;

        /** Whether its blocks never leave their places. */
        boolean stays() {
            return this == SPIN || this == AIM;
        }

        /** Whether it goes about a hinge, which may be one of its own blocks. */
        boolean hinged() {
            return this == ROTATE || stays();
        }
    }

    /** As many groups as a controller may have. */
    public static final int MOST_GROUPS = 8;
    public static final int MOST_DELAY = 200;
    public static final int MOST_SPEED = 40;
    public static final int MOST_THICKNESS = 16;

    private final List<Group> groups = new ArrayList<>(List.of(new Group()));
    /** The group that the drill and the empty hand change. */
    private int editing;
    private @Nullable UUID owner;
    private String ownerName = "AstraFabrica";
    private boolean open;
    private boolean powered;
    private boolean held;
    private @Nullable Preview preview;
    private @Nullable Outline outline;
    private long outlinedAt;
    private @Nullable Moving moving;
    /** What is out of the world while the group is open. */
    private @Nullable Stored stored;
    /** On a client: what to draw, and the movement that just ended, drawn a little longer. */
    private @Nullable View view;
    private @Nullable View arrived;
    private long arrivedAt;
    private static final int LINGER = 5;
    /** A signal waiting to be followed, and from which game time. */
    /** What stood in the way of the last movement that could not start. */
    private List<BlockPos> blocking = List.of();
    private boolean asked;
    private long due;
    /** Game time the spinning groups started at, or -1 while they stand. */
    private long spinSince = -1;
    /** Ticks after that at which they were told to stop, or {@link Spin#RUNNING}. */
    private long spinStop = Spin.RUNNING;
    /** Who steers the turret, and from which game time it may shoot again; neither is kept over a restart. */
    private @Nullable UUID pilot;
    private long nextShot;
    /** On a client: when it was last drawn, and what it keeps out of the level. */
    private long seen;
    private final Set<BlockPos> hidden = new LinkedHashSet<>();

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

    /** As {@link #own(UUID)}, keeping the name too, which claims may show. */
    public void own(Player player) {
        ownerName = player.getGameProfile().name();
        own(player.getUUID());
    }

    String ownerName() {
        return ownerName;
    }

    public List<Group> groups() {
        return groups;
    }

    /** The group the drill edits. */
    public Group group() {
        return groups.get(editing);
    }

    public int editing() {
        return editing;
    }

    /** Goes to a group to change, making it when it is the one after the last. */
    public void edit(int index) {
        if (index == groups.size() && index < MOST_GROUPS) {
            groups.add(new Group());
        }
        editing = Math.clamp(index, 0, groups.size() - 1);
        setChanged();
    }

    /** Takes away the edited group, unless it is the only one or anything is out of place. */
    public void delete() {
        if (groups.size() > 1 && !busy()) {
            groups.remove(editing);
            editing = Math.min(editing, groups.size() - 1);
            setChanged();
        }
    }

    /** Whether the groups are open only while there is a signal, instead of each signal changing them. */
    public boolean held() {
        return held;
    }

    public void held(boolean now) {
        held = now;
        setChanged();
        // Held, it follows its signal at once; switching waits for the next one, also of a request still waiting.
        if (!now) {
            asked = false;
        } else if (level != null && !level.isClientSide()) {
            powered = level.hasNeighborSignal(worldPosition);
            ask(level.getGameTime() + 1);
        }
    }

    /** On a client: the preview to draw, while its settings are looked at. */
    public @Nullable Preview preview() {
        return preview;
    }

    /** On a client: the outline of what is picked, gone soon after the server stops telling it. */
    public @Nullable Outline outline(long time) {
        return time - outlinedAt > 10 ? null : outline;
    }

    void outline(ServerPlayer player, Outline edges) {
        CompoundTag tag = new CompoundTag();
        tag.put("outline", Outline.CODEC.encodeStart(
                player.registryAccess().createSerializationContext(NbtOps.INSTANCE), edges).getOrThrow());
        player.connection.send(ClientboundBlockEntityDataPacket.create(this, (entity, registries) -> tag));
    }

    /** Shows one player a preview, or with null takes it away. */
    void show(ServerPlayer player, @Nullable Preview seen) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("preview_shown", true);
        if (seen != null) {
            tag.put("preview", Preview.CODEC.encodeStart(
                    player.registryAccess().createSerializationContext(NbtOps.INSTANCE), seen).getOrThrow());
        }
        player.connection.send(ClientboundBlockEntityDataPacket.create(this, (entity, registries) -> tag));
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

    public @Nullable Stored stored() {
        return stored;
    }

    public boolean hides() {
        return group().hides();
    }

    public void hides(boolean now) {
        kind(now ? Kind.HIDE : Kind.SHIFT);
    }

    public void kind(Kind now) {
        group().kind = now;
        // A hinge may be a block of its group; no other mark may.
        if (!now.hinged()) {
            group().marks.keySet().removeAll(group().blocks);
        }
        setChanged();
    }

    public void thickness(int blocks) {
        group().thickness = Math.clamp(blocks, 1, MOST_THICKNESS);
        setChanged();
    }

    /** How long the edited group waits on opening, and how long it takes for a block, in ticks. */
    public void timing(int delay, int speed) {
        group().delay = Math.clamp(delay, 0, MOST_DELAY);
        group().speed = Math.clamp(speed, 1, MOST_SPEED);
        setChanged();
    }

    public List<BlockPos> blocking() {
        return blocking;
    }

    void blocking(List<BlockPos> places) {
        blocking = List.copyOf(places);
    }

    /** On a client: what to draw now. */
    public @Nullable View view() {
        return view;
    }

    /** On a client: for a moment after a movement ended, what it drew. */
    public @Nullable View arrived(long now) {
        return arrived != null && now - arrivedAt < LINGER ? arrived : null;
    }

    /**
     * Forgets what a controller elsewhere set off or holds, as after being copied, and leaves the world as it is: none
     * of that is this controller's.
     */
    void dropForeign(ServerLevel in) {
        GlobalPos here = GlobalPos.of(in.dimension(), worldPosition);
        boolean foreign = moving != null && !moving.controller().equals(here)
                || stored != null && !stored.controller().equals(here);
        if (foreign) {
            settle(false, null);
        }
    }

    /** At rest, open or closed. */
    void settle(boolean isOpen, @Nullable Stored holds) {
        open = isOpen;
        stored = holds;
        moving(null);
    }

    /** Also tells those who see the controller, who draw the movement. */
    void moving(@Nullable Moving now) {
        moving = now;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether every block picked for a group that leaves its place is in the world. */
    public boolean whole() {
        return level != null && groups.stream().anyMatch(group -> !group.kind().stays() && !group.blocks().isEmpty())
                && groups.stream().filter(group -> !group.kind().stays())
                .flatMap(group -> group.blocks().stream()).map(this::world)
                .allMatch(pos -> level.isLoaded(pos) && !level.getBlockState(pos).isAir());
    }

    /** Whether a group is away from where it was picked, or spinning. */
    public boolean busy() {
        return open || moving != null || spinning() || pilot != null;
    }

    public @Nullable UUID pilot() {
        return pilot;
    }

    /** Puts the turret into a player's hands, or with null takes it out, and tells those who draw it. */
    void pilot(@Nullable UUID player) {
        pilot = player;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    long nextShot() {
        return nextShot;
    }

    void nextShot(long time) {
        nextShot = time;
    }

    public boolean spinning() {
        return spinSince >= 0;
    }

    public long spinSince() {
        return spinSince;
    }

    public long spinStop() {
        return spinStop;
    }

    /** Sets the spinning going, standing or stopping, and tells those who draw it. */
    void spin(long since, long stop) {
        spinSince = since;
        spinStop = stop;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public long seen() {
        return seen;
    }

    public void seen(long now) {
        seen = now;
    }

    Set<BlockPos> hidden() {
        return hidden;
    }

    /** On a client: what is out of its level comes back when the controller goes, also with its chunk. */
    @Override
    public void setRemoved() {
        if (level != null && level.isClientSide()) {
            Spinning.showAll(level, this);
        }
        super.setRemoved();
    }

    /** Drops a signal or a retry still waiting, so that it does not undo what is commanded now. */
    public void forgetRequest() {
        asked = false;
        setChanged();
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
            boolean opening = controller.moving.open();
            Motion.finish(server, controller);
            // Told here only: not where a breaking controller settles, and not when it turned back instead.
            if (controller.moving == null) {
                Movers.arrived(server, pos, opening);
            }
        }
        if (controller.spinning()) {
            Motion.spun(server, controller);
        }
        if (Turret.has(controller)) {
            Turret.known(controller);
        }
        if (controller.pilot() == null && controller.getBlockState().getValue(ControllerBlock.MANNED)) {
            Turret.vacate(server, controller);
        }
        if (controller.pilot != null) {
            Turret.tick(server, controller);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) {
            Motion.broken(server, this);
        }
    }

    @Override
    CompoundTag shown() {
        CompoundTag tag = new CompoundTag();
        // Never empty, or a client keeps what it had.
        tag.putBoolean("shown", true);
        List<View.Spinner> going = new ArrayList<>(Motion.spinners(this));
        if (level instanceof ServerLevel server) {
            going.addAll(Turret.aimed(server, this));
        }
        View now = View.of(moving, stored, going);
        if (now != null) {
            tag.put("view", View.CODEC.encodeStart(NbtOps.INSTANCE, now).getOrThrow());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Which way the edited group goes in the level. */
    public Direction way() {
        return way(group());
    }

    Direction way(Group group) {
        return turn().rotate(group.way);
    }

    public int distance() {
        return group().distance;
    }

    /** Sets where the edited group goes: a way of the level and a number of blocks. */
    public void moves(Direction towards, int blocks) {
        group().way = back().rotate(towards);
        group().distance = blocks;
        setChanged();
    }

    /** From where a block of the edited group is when closed to where it is when open. */
    public Vec3i offset() {
        return offset(group());
    }

    Vec3i offset(Group group) {
        return way(group).getUnitVec3i().multiply(group.distance);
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
        var edges = input.read("outline", Outline.CODEC);
        if (edges.isPresent()) {
            outline = edges.get();
            outlinedAt = level == null ? 0 : level.getGameTime();
            return;
        }
        if (input.getBooleanOr("preview_shown", false)) {
            preview = input.read("preview", Preview.CODEC).orElse(null);
            return;
        }
        if (input.getBooleanOr("shown", false)) {
            View now = input.read("view", View.CODEC).orElse(null);
            // What ends is drawn a little longer: the real blocks are not there yet.
            if (level != null && view != null && (view.from().length > 0 && (now == null || now.from().length == 0)
                    || !view.spins().isEmpty() && (now == null || now.spins().isEmpty()))) {
                arrived = view;
                arrivedAt = level.getGameTime();
            }
            view = now;
            return;
        }
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        ownerName = input.getStringOr("owner_name", "AstraFabrica");
        open = input.getBooleanOr("open", false);
        powered = input.getBooleanOr("powered", false);
        held = input.getBooleanOr("held", false);
        moving = input.read("moving", Moving.CODEC).orElse(null);
        stored = input.read("stored", Stored.CODEC).orElse(null);
        asked = input.getBooleanOr("asked", false);
        due = input.getLongOr("due", 0);
        spinSince = input.getLongOr("spin_since", -1);
        spinStop = input.getLongOr("spin_stop", Spin.RUNNING);
        List<Group> read = input.read("groups", Group.CODEC.listOf()).orElse(List.of());
        groups.clear();
        groups.addAll(read);
        if (groups.isEmpty()) {
            groups.add(new Group());
        }
        // A save of before groups had their own way kept one for the controller.
        for (Group group : groups) {
            if (group.old) {
                group.way = input.read("way", Direction.CODEC).orElse(Direction.DOWN);
                group.distance = input.getIntOr("distance", 1);
                group.kind = input.getBooleanOr("hides", false) ? Kind.HIDE : Kind.SHIFT;
                group.old = false;
            }
        }
        editing = Math.clamp(input.getIntOr("editing", 0), 0, groups.size() - 1);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putString("owner_name", ownerName);
        output.putInt("editing", editing);
        output.putBoolean("open", open);
        output.putBoolean("powered", powered);
        output.storeNullable("moving", Moving.CODEC, moving);
        output.storeNullable("stored", Stored.CODEC, stored);
        output.putBoolean("asked", asked);
        output.putLong("due", due);
        output.putBoolean("held", held);
        output.putLong("spin_since", spinSince);
        output.putLong("spin_stop", spinStop);
        output.store("groups", Group.CODEC.listOf(), groups);
    }
}
