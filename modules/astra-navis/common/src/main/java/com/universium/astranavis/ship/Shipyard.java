package com.universium.astranavis.ship;

import com.universium.astrafabrica.block.ThermalDynamoBlock;
import com.universium.astrafabrica.air.Signal;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.sounds.SoundEvent;
import com.universium.astrafabrica.shield.ShieldBlock;
import com.universium.astrafabrica.core.Load;
import com.universium.astrafabrica.api.Windows;
import net.minecraft.world.entity.decoration.ArmorStand;
import com.universium.astrafabrica.motion.ControllerBlock;
import com.universium.astrafabrica.turret.Bullet;
import com.universium.astrafabrica.api.Camouflages;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.decoration.Cushion;
import java.util.stream.Collectors;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import com.universium.astrafabrica.core.Rooms;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.shield.ShieldBlockEntity;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.world.item.Item;
import com.universium.astranavis.item.ShipShieldCard;
import com.universium.astranavis.Content;
import com.universium.astrafabrica.block.AirBlock;
import com.universium.astrafabrica.block.CannonBlock;
import com.universium.astranavis.ShipApi;
import com.universium.astranavis.block.HelmBlock;
import com.universium.astranavis.block.JumpBeaconBlock;
import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astranavis.block.PowerBankBlock;
import com.universium.astranavis.block.HeavyBlock;
import com.universium.astranavis.block.UpgradeBlock;
import com.universium.astranavis.block.ModuleBlock;
import com.universium.astranavis.core.ModuleKind;
import com.universium.astranavis.core.ShipWorld;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.function.BooleanSupplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.universium.astranavis.drill.AssemblyDrill;
import com.universium.astranavis.drill.Marks;
import java.util.LinkedHashSet;
import com.universium.astrafabrica.block.EnergyInterfaceBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * All ships of a server. A flying ship has its blocks in a plot of the shipyard dimension and its body in the physics
 * of the dimension it flies in. Used from the server thread only.
 */
public final class Shipyard {
    /** The most blocks in one ship. */
    public static final int MOST_BLOCKS = 300_000;
    /** How far from where a ship would arrive a beacon of its owner takes it over, in blocks. */
    private static final int BEACON_REACH = 512;
    private SpeedLimits.Profile allowed;
    /** Not before this tick is a ship that could not leave tried again. */
    private final Map<Integer, Long> stuck = new HashMap<>();
    /** Past this much ground among what hangs together, the ship is taken to stand on the world. */
    private static final int MOST_GROUND = 20_000;
    /** The warnings of {@code rust/src/ship/warnings.rs}, in the order of their bits. */
    private static final String[] WARNINGS = {"no_power", "weak_power", "no_charge", "no_upright",
            "upright_one_sided", "too_heavy", "no_drive", "drive_one_sided", "overpowered"};
    private static final double GRAVITY = 9.81;
    /** How long a ship lies fallen over before it is set down, in ticks. */
    private static final int FALLEN = 100;
    /** How many block places may be looked at to find room for a ship. */
    private static final int BUDGET = 5_000_000;
    /** The ways a leaning ship may be moved to find room, the nearest first. */
    private static final List<BlockPos> AROUND = BlockPos.betweenClosedStream(-8, -8, -8, 8, 32, 8)
            .map(BlockPos::immutable)
            .sorted(java.util.Comparator.<BlockPos>comparingInt(at -> 4 * (at.getX() * at.getX() + at.getZ() * at.getZ())
                    + at.getY() * at.getY()).thenComparingInt(at -> -at.getY()))
            .toList();
    private static final double DRAG = 0.5;
    /** The most speed braking takes off a ship, in blocks a second each second. */
    private static final double BRAKES = 20;
    /** For how many ticks after a use changes are looked for, and how far from the block that was used. */
    private static final int WATCHED = 200;
    private static final int WIRED = 8;
    /** How wide an electronic block blows up, and how wide when what destroyed it was an explosive shot. */
    private static final float SPARK = 3;
    private static final float SPARK_OF_A_BLAST = 5;
    /** What was in the chests of a ship lies where it blew up, and is not to go up with it. */
    private static final ExplosionDamageCalculator SPARES_ITEMS = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
            return !(entity instanceof ItemEntity) && super.shouldDamageEntity(explosion, entity);
        }
    };
    /** How a message about the blocks of a ship reaches a player; each loader sets its own. */
    private static BiConsumer<ServerPlayer, CustomPacketPayload> network = (player, message) -> {
    };
    private static final int PLOT = 1024;
    private static final int PLOT_HEIGHT = 256;
    /** How far around a ship the ground has to be loaded for it to move. */
    private static final int MARGIN = 8;
    /** How far past a piloted ship chunks are asked for, so that they are there before it needs them. */
    private static final int AHEAD = 32;

    private static final Map<MinecraftServer, Shipyard> OPEN = new HashMap<>();

    /** What came of putting a ship together or setting it down. */
    public record Result(boolean done, int ship, Component message) {
        private static Result refused(String why, Object... with) {
            return new Result(false, 0, Component.translatable("astranavis.ship." + why, with));
        }
    }

    /** The physics of one dimension. */
    private static final class Space {
        final ShipWorld world;
        /** The blocks of the ground the physics knows about, with their shape. */
        Long2ObjectMap<AABB> ground = new Long2ObjectOpenHashMap<>();

        Space(ShipWorld world) {
            this.world = world;
        }
    }

    private final MinecraftServer server;
    private final ShipRecords records;
    private final Map<ResourceKey<Level>, Space> spaces = new HashMap<>();
    /** The ships whose body is in the physics now, with their entity. */
    private final Map<Integer, ShipEntity> awake = new HashMap<>();
    private final Cushions cushions = new Cushions();
    private final Guns guns = new Guns();
    private final ShipTurrets turrets = new ShipTurrets(guns);
    /** The ships of this game, in one memory: they move between its dimensions. */
    private final ShipWorld.Library physics = ShipWorld.Library.load();
    private final ShieldWalls walls = new ShieldWalls();
    private final ShipHold hold = new ShipHold(physics);
    /** The window of a block of a ship that each player has open. */
    private final Map<UUID, Aboard.Open> opened = new HashMap<>();
    /** By ship, where a block of it was used lately. */
    private final Map<Integer, Used> used = new HashMap<>();

    private record Used(BlockPos around, int until) {
    }
    private final Map<Integer, Autopilot> autos = new HashMap<>();
    /** The orders each ship flies by this tick. */
    private final Map<Integer, ShipWorld.Input> given = new HashMap<>();
    /** The most the shields of each ship hold, and whether its upright engines work, looked up now and then. */
    private final Map<Integer, double[]> looks = new HashMap<>();
    /** The air holders of the ships that are awake. */
    private final Map<Integer, List<Holder>> holders = new HashMap<>();
    /** The energy interfaces of the ships that are awake, and the chunks of their plots, to keep those ticking. */
    private final Map<Integer, Inlets> inlets = new HashMap<>();
    private int ticks;
    /** The players seen last tick; one who was not has just joined. */
    private Set<UUID> online = Set.of();
    /** Those who joined and are being put back aboard. */
    private final Map<UUID, Return> returning = new HashMap<>();
    /** How long one who came back is held in place while their client learns the blocks of the ship. */
    private static final int SETTLE = 60;
    private static final int GIVE_UP = 600;
    /** A client shows a ship about this many ticks after the server has it there; more for a slow connection. */
    private static final int LAG = 3;
    private static final int MOST_LAG = 8;

    /** Where the entity of a ship stood and how it was turned. */
    private record Past(Vec3 origin, Quaternionf turn) {
    }

    /** The latest places of the ships, newest first. */
    private final Map<Integer, ArrayDeque<Past>> history = new HashMap<>();
    /** Pilots who travelled with their ship and take the helm again once they have arrived. */
    private final Map<UUID, Arrival> arriving = new HashMap<>();
    /** Orders for ships nobody sits at, such as from a test. */
    private final Map<Integer, ShipWorld.Input> helm = new HashMap<>();
    /** What players hold of the mod's own keys. */
    private final Map<java.util.UUID, ShipKeys> pressed = new java.util.HashMap<>();
    /** Who sat at the helm of each ship in the last tick. */
    private final Map<Integer, UUID> pilots = new java.util.HashMap<>();
    /** No player has this. */
    private static final UUID NOBODY = new UUID(0, 0);
    /** For how many ticks each ship has lain fallen over. */
    private final Map<Integer, Integer> lain = new java.util.HashMap<>();

    private Shipyard(MinecraftServer server) {
        this.server = server;
        this.speeds = new SpeedLimits.File(server.getServerDirectory().resolve("config/astranavis-server.json"));
        speeds.look();
        this.records = server.overworld().getDataStorage().computeIfAbsent(ShipRecords.TYPE);
        rehome();
    }

    public static Shipyard of(MinecraftServer server) {
        return OPEN.computeIfAbsent(server, Shipyard::new);
    }

    public static void network(BiConsumer<ServerPlayer, CustomPacketPayload> send) {
        network = send;
    }

    /** Called by the loader after every server tick. */
    public static void tick(MinecraftServer server) {
        AssemblyDrill.tick(server);
        of(server).tick();
    }

    /** Called by the loader before the world is saved for the last time. */
    public static void stopping(MinecraftServer server) {
        Shipyard yard = OPEN.get(server);
        if (yard != null) {
            yard.remember();
        }
    }

    /** Called by the loader when the server is gone. */
    public static void stopped(MinecraftServer server) {
        Shipyard yard = OPEN.remove(server);
        if (yard != null) {
            yard.spaces.values().forEach(space -> space.world.close());
        }
    }

    private Space space(ResourceKey<Level> dimension) {
        return spaces.computeIfAbsent(dimension, key -> new Space(new ShipWorld(physics,
                Content.weightless(key) ? 0 : GRAVITY, Content.weightless(key) ? 0 : DRAG)));
    }

    private ShipRecords.Ship record(int id) {
        for (ShipRecords.Ship ship : records.ships) {
            if (ship.id == id) {
                return ship;
            }
        }
        return null;
    }

    public List<Integer> ships() {
        return records.ships.stream().map(ship -> ship.id).toList();
    }

    /** Where a ship is and how it moves, or null when it is not moving now. */
    public ShipWorld.State state(int id) {
        ShipRecords.Ship ship = record(id);
        return ship != null && awake.containsKey(id) ? space(ship.dimension).world.state(id) : null;
    }

    public ShipEntity entity(int id) {
        return awake.get(id);
    }

    /** Steers a ship while nobody sits at its helm, until given {@link ShipWorld.Input#NONE}. */
    public void steer(int id, ShipWorld.Input orders) {
        helm.put(id, orders);
    }

    private record Arrival(int ship, int since) {
    }

    /** A ship that was moved and stands still until its pilot sits again; the speed it then has back. */
    private record Held(ShipWorld.Pose speed, int since) {
    }

    private final Map<Integer, Held> held = new HashMap<>();
    /** Electronic blocks that blow up in the next tick, so that one sets off another in turn and not at once. */
    private final List<Charge> charges = new ArrayList<>();
    /** Set while an explosive shot bursts on a hull. */
    private boolean explosiveShot;

    /** Set while an electronic block blows up. */
    private boolean charged;

    private record Charge(int ship, BlockPos local, float power) {
    }
    /** The highest speed of ships by dimension, in blocks a second. */
    private final Map<ResourceKey<Level>, Double> limits = new HashMap<>();

    /** Since when one is coming back, and since when the ship has been there for them; -1 while it is not. */
    private record Return(int since, int there) {
    }

    /**
     * Notes who is on which ship, and puts those who join again back where they were aboard, wherever the ship is
     * now. When the ship is no more, they go where they would respawn.
     */
    private void passengers() {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        Set<UUID> now = new HashSet<>();
        for (ServerPlayer player : players) {
            UUID id = player.getUUID();
            now.add(id);
            if (!online.contains(id) && records.aboard.containsKey(id)) {
                returning.put(id, new Return(ticks, -1));
            }
            if (returning.containsKey(id)) {
                bring(player);
            } else if (!arriving.containsKey(id)) {
                note(player);
            }
        }
        returning.keySet().retainAll(now);
        pressed.keySet().retainAll(now);
        online = now;
    }

    private void note(ServerPlayer player) {
        ShipRecords.Aboard found = null;
        if (player.isAlive() && player.getRootVehicle() instanceof ShipEntity ship) {
            // At a turret they sit on the ship, but not at its helm.
            found = new ShipRecords.Aboard(player.getUUID(), ship.ship(), ship.toShip(player.position()),
                    !(player.getVehicle() instanceof ArmorStand));
        } else if (player.isAlive() && !player.isSpectator() && !player.getAbilities().flying) {
            for (Map.Entry<Integer, ShipEntity> entry : awake.entrySet()) {
                Vec3 at = entry.getValue().level() == player.level() ? standing(entry.getKey(), player) : null;
                if (at != null) {
                    found = new ShipRecords.Aboard(player.getUUID(), entry.getKey(), at, false);
                    break;
                }
            }
        }
        ShipRecords.Aboard before = found == null ? records.aboard.remove(player.getUUID())
                : records.aboard.put(player.getUUID(), found);
        if (!java.util.Objects.equals(before, found)) {
            records.setDirty();
        }
    }

    /**
     * Where on a ship a player stands, or null when not on it. Their position is where their client has the ship, which
     * is behind where it is here: on a fast ship by blocks. So the places where the ship just was count as well.
     */
    private Vec3 standing(int id, ServerPlayer player) {
        ShipEntity ship = awake.get(id);
        Vec3 sunk = null;
        for (Past past : history.getOrDefault(id, new ArrayDeque<>())) {
            Vec3 at = ship.toShip(player.position(), past.origin(), past.turn());
            if (ship.over(at)) {
                // The latest in which they are not under the deck.
                if (at.y > -0.1) {
                    return at;
                }
                sunk = sunk == null ? at : sunk;
            }
        }
        return sunk;
    }

    private void bring(ServerPlayer player) {
        UUID id = player.getUUID();
        Return back = returning.get(id);
        ShipRecords.Aboard place = records.aboard.get(id);
        ShipRecords.Ship ship = place == null ? null : record(place.ship());
        ServerLevel level = ship == null ? null : server.getLevel(ship.dimension);
        if (level == null) {
            returning.remove(id);
            if (place != null) {
                records.aboard.remove(id);
                records.setDirty();
                player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
                player.resetFallDistance();
                player.sendSystemMessage(Component.translatable("astranavis.ship.gone"));
            }
            return;
        }
        ShipEntity entity = awake.get(ship.id);
        int there = entity == null ? -1 : back.there() < 0 ? ticks : back.there();
        ShipWorld.Pose pose = pose(ship);
        if (pose == null) {
            returning.remove(id);
            return;
        }
        Quaterniond rotation = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw());
        Vector3d seen = new Vector3d(pose.x(), pose.y(), pose.z());
        // Where their client is going to see the ship.
        Past past = history.getOrDefault(ship.id, new ArrayDeque<>()).stream().limit(LAG + 1).reduce((a, b) -> b)
                .orElse(null);
        if (entity != null && past != null) {
            rotation = new Quaterniond(past.turn());
            Vector3d corner = rotation.transform(new Vector3d(0.5, 0.0, 0.5));
            seen = new Vector3d(past.origin().x, past.origin().y, past.origin().z).sub(corner);
        }
        // A little up, not to start inside the deck.
        Vector3d to = rotation.transform(new Vector3d(place.at().x, place.at().y + 0.05, place.at().z)).add(seen);
        Vector3d is = rotation.conjugate(new Quaterniond())
                .transform(new Vector3d(player.getX() - seen.x, player.getY() - seen.y, player.getZ() - seen.z));
        // Until their client knows the blocks they fall; put them back when they have got away from the place.
        if (player.level() != level || is.y < place.at().y - 0.5
                || Math.hypot(is.x - place.at().x, is.z - place.at().z) > 2) {
            player.teleportTo(level, to.x, to.y, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
        }
        player.resetFallDistance();
        player.connection.resetFlyingTicks();
        if (there >= 0 && ticks - there >= SETTLE) {
            returning.remove(id);
            if (place.seated() && entity.pilot() == null) {
                player.startRiding(entity);
            }
        } else if (ticks - back.since() > GIVE_UP) {
            returning.remove(id);
        } else {
            returning.put(id, new Return(back.since(), there));
        }
    }

    /** Where a resting ship is, and the saved state that was read from. */
    private record Resting(Object state, ShipWorld.Pose pose) {
    }

    private final Map<Integer, Resting> resting = new HashMap<>();

    /** Where a ship is, also while it rests because nothing around it is loaded; null when its state is unreadable. */
    private ShipWorld.Pose pose(ShipRecords.Ship ship) {
        ShipWorld world = space(ship.dimension).world;
        if (awake.containsKey(ship.id)) {
            return world.state(ship.id).pose();
        }
        // Reading a big ship takes long, and this is asked every tick while someone is coming back to it.
        Resting known = resting.get(ship.id);
        if (known != null && known.state() == ship.state) {
            return known.pose();
        }
        if (!world.load(ship.id, ship.state)) {
            return null;
        }
        ShipWorld.Pose pose = world.state(ship.id).pose();
        world.removeShip(ship.id);
        resting.put(ship.id, new Resting(ship.state, pose));
        return pose;
    }

    private record Inlets(List<BlockPos> ports, Set<ChunkPos> chunks) {
    }

    private static Inlets inlets(int id, List<ShipBlocks.Part> parts) {
        BlockPos plot = plot(id);
        List<BlockPos> ports = parts.stream()
                // A dynamo keeps what it makes as an interface does, and needs none beside it.
                .filter(part -> part.state().getBlock() instanceof EnergyInterfaceBlock
                        || part.state().getBlock() instanceof ThermalDynamoBlock)
                .map(part -> plot.offset(part.at()))
                .toList();
        Set<ChunkPos> chunks = new HashSet<>();
        if (!ports.isEmpty()) {
            parts.forEach(part -> chunks.add(ChunkPos.containing(plot.offset(part.at()))));
        }
        return new Inlets(ports, chunks);
    }

    /**
     * Empties the interfaces of a flying ship into its store. Its plot is kept ticking, so that generators and cables
     * aboard go on working although nobody is in the shipyard.
     */
    private void charge(int id, ShipWorld world) {
        Inlets found = inlets.get(id);
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        if (found == null || found.ports().isEmpty() || shipyard == null) {
            return;
        }
        // The tickets run out by themselves shortly after the ship is gone.
        if (ticks % 20 == 0 || !shipyard.isPositionEntityTicking(found.ports().getFirst())) {
            found.chunks().forEach(chunk -> shipyard.getChunkSource()
                    .addTicketWithRadius(TicketType.ENDER_PEARL, chunk, 2));
        }
        for (BlockPos at : found.ports()) {
            if (shipyard.getBlockEntity(at) instanceof EnergyInterfaceBlockEntity port && port.stored() > 0) {
                double taken = world.charge(id, (double) port.stored() / EnergyInterfaceBlockEntity.PER_SHIP_UNIT);
                port.store(port.stored() - (long) Math.ceil(taken * EnergyInterfaceBlockEntity.PER_SHIP_UNIT));
            }
        }
    }

    /** Puts what a ship has stored back into its interfaces, before their blocks leave the shipyard. */
    private void keepCharge(int id, ServerLevel shipyard) {
        Inlets found = inlets.get(id);
        ShipWorld.State state = state(id);
        if (state == null) {
            return;
        }
        long left = (long) (state.energy() * EnergyInterfaceBlockEntity.PER_SHIP_UNIT);
        for (BlockPos at : found == null ? List.<BlockPos>of() : found.ports()) {
            if (shipyard.getBlockEntity(at) instanceof EnergyInterfaceBlockEntity port) {
                left -= port.insert(left);
            }
        }
        // Then the banks, which keep what they hold in their state.
        for (BlockPos cell : record(id).cells) {
            BlockPos at = plot(id).offset(cell);
            BlockState there = shipyard.getBlockState(at);
            if (there.getBlock() instanceof PowerBankBlock) {
                int steps = (int) Math.clamp(left / PowerBankBlock.STEP, 0, PowerBankBlock.STEPS);
                left -= (long) steps * PowerBankBlock.STEP;
                shipyard.setBlock(at, there.setValue(PowerBankBlock.CHARGE, steps), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** A block of a ship as clients are told of it, with the look it was given. */
    private static ShipBlocks.Part part(ServerLevel shipyard, BlockPos local, BlockPos at) {
        BlockState state = shipyard.getBlockState(at);
        BlockState look = Camouflages.look(shipyard, at);
        return new ShipBlocks.Part(local, state, look == null ? state : look);
    }

    public static BlockPos plot(int id) {
        return new BlockPos(id * PLOT, PLOT_HEIGHT, 0);
    }

    private List<ShipWorld.Cell> connected(ServerLevel level, BlockPos helm, boolean[] unloaded,
                                                  Predicate<BlockPos> takes) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        return physics.connected(helm.getX(), helm.getY(), helm.getZ(), MOST_BLOCKS, (x, y, z) -> {
            pos.set(x, y, z);
            if (level.isOutsideBuildHeight(pos)) {
                return false;
            }
            if (!level.isLoaded(pos)) {
                unloaded[0] = true;
                return false;
            }
            return takes.test(pos);
        });
    }

    /**
     * The helm and the joined blocks that hang together with it, with the other halves of doors and beds. Empty when
     * there are too many.
     */
    private List<ShipWorld.Cell> joined(ServerLevel level, BlockPos helm, boolean[] unloaded) {
        Marks marks = Marks.of(level);
        List<ShipWorld.Cell> found = connected(level, helm, unloaded, pos -> pos.equals(helm)
                || marks.has(pos) && AssemblyDrill.joins(level, pos));
        Set<BlockPos> all = found.stream().map(cell -> new BlockPos(cell.x(), cell.y(), cell.z()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (BlockPos pos : List.copyOf(all)) {
            BlockState state = level.getBlockState(pos);
            state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).ifPresent(half -> other(level, all, state,
                    half == DoubleBlockHalf.UPPER ? pos.below() : pos.above()));
            state.getOptionalValue(BlockStateProperties.BED_PART).ifPresent(part -> other(level, all, state,
                    pos.relative(part == BedPart.HEAD
                            ? state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite()
                            : state.getValue(BlockStateProperties.HORIZONTAL_FACING))));
        }
        return all.stream().map(pos -> new ShipWorld.Cell(pos.getX(), pos.getY(), pos.getZ())).toList();
    }

    private static void other(ServerLevel level, Set<BlockPos> all, BlockState half, BlockPos at) {
        if (level.getBlockState(at).is(half.getBlock())) {
            all.add(at);
        }
    }

    /** What the one who put a ship together should hear about it: what it weighs, holds and lacks. */
    public List<Component> assemblyReport(int id) {
        ShipRecords.Ship ship = record(id);
        if (ship == null) {
            return List.of();
        }
        ShipWorld world = space(ship.dimension).world;
        ShipWorld.Report report = world.report(id);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("astranavis.report.mass", Math.round(report.mass()),
                Math.round(report.lift() / 9.81)));
        Inlets found = inlets.getOrDefault(id, new Inlets(List.of(), Set.of()));
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        boolean empty = shipyard != null && found.ports().stream()
                .allMatch(at -> !(shipyard.getBlockEntity(at) instanceof EnergyInterfaceBlockEntity port)
                        || port.stored() == 0);
        int wrong = world.warnings(id, !found.ports().isEmpty(), empty);
        for (int i = 0; i < WARNINGS.length; i++) {
            if ((wrong & 1 << i) != 0) {
                lines.add(WARNINGS[i].equals("weak_power")
                        ? warning(WARNINGS[i], Math.round(report.need()), Math.round(report.supply()))
                        : WARNINGS[i].equals("overpowered")
                        ? Component.translatable("astranavis.report.overpowered").withStyle(ChatFormatting.GRAY)
                        : warning(WARNINGS[i]));
            }
        }
        return lines;
    }

    private static Component warning(String what, Object... with) {
        return Component.translatable("astranavis.report." + what, with).withStyle(ChatFormatting.YELLOW);
    }

    /** Puts the blocks connected to the helm at {@code helm} together into a ship. */
    public Result assemble(ServerLevel level, BlockPos helm) {
        return assemble(level, helm, null);
    }

    /** As above, asked by a player, who may only take what they are allowed to; null asks nobody. */
    public Result assemble(ServerLevel level, BlockPos helm, ServerPlayer asker) {
        BlockState helmState = level.getBlockState(helm);
        if (level.dimension() == Content.SHIPYARD || !(helmState.getBlock() instanceof HelmBlock)) {
            return Result.refused("no_helm");
        }
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        if (shipyard == null) {
            return Result.refused("no_shipyard");
        }
        boolean[] unloaded = {false};
        List<ShipWorld.Cell> found = joined(level, helm, unloaded);
        if (unloaded[0]) {
            return Result.refused("unloaded");
        }
        if (found.isEmpty()) {
            return Result.refused("too_large", MOST_BLOCKS);
        }
        if (found.size() == 1) {
            return Result.refused("not_joined");
        }
        // Moving parts of Astra Fabrica keep where they are going; taken along half way they would lose it.
        for (ShipWorld.Cell cell : found) {
            BlockPos at = new BlockPos(cell.x(), cell.y(), cell.z());
            BlockState there = level.getBlockState(at);
            if (there.is(com.universium.astrafabrica.Content.movingPart.get())
                    || there.is(com.universium.astrafabrica.Content.folded.get())
                    || level.getBlockEntity(at) instanceof ControllerBlockEntity controller
                    && (controller.moving() != null || controller.stored() != null
                    || controller.spinning())) {
                return Result.refused("moving");
            }
        }
        List<Component> stays = found.stream()
                .map(cell -> level.getBlockState(new BlockPos(cell.x(), cell.y(), cell.z())))
                .filter(state -> state.is(Content.NOT_PORTABLE))
                .map(state -> state.getBlock())
                .distinct()
                .<Component>map(block -> block.getName())
                .toList();
        if (!stays.isEmpty()) {
            return Result.refused("not_portable",
                    ComponentUtils.formatList(stays, Component.literal(", ")));
        }
        if (asker != null) {
            long kept = found.stream()
                    .filter(cell -> !ShipApi.mayTake(asker, new BlockPos(cell.x(), cell.y(), cell.z())))
                    .count();
            if (kept > 0) {
                return Result.refused("protected", kept);
            }
        }
        SpeedLimits.Profile allowed = profile();
        if (allowed.maxMass() > 0 && found.size() > allowed.maxMass()) {
            return Result.refused("over_mass", found.size(), allowed.maxMass());
        }
        if (allowed.maxEngines() > 0) {
            var all = ModuleData.read(server);
            long engines = found.stream()
                    .map(cell -> level.getBlockState(new BlockPos(cell.x(), cell.y(), cell.z())))
                    .filter(state -> Upgrades.kind(all, Upgrades.upgraded(state)) instanceof ModuleKind.Engine)
                    .count();
            if (engines > allowed.maxEngines()) {
                return Result.refused("too_many_engines", engines, allowed.maxEngines());
            }
        }
        // A heavy module of an earlier version goes aboard as what it is now.
        for (ShipWorld.Cell cell : found) {
            BlockPos at = new BlockPos(cell.x(), cell.y(), cell.z());
            BlockState there = level.getBlockState(at);
            if (there.getBlock() instanceof HeavyBlock) {
                level.setBlock(at, Upgrades.upgraded(there), Block.UPDATE_CLIENTS);
            }
        }
        Direction front = helmState.getValue(ModuleBlock.FACING);
        // Within the ship the front is south; this is the turn from the ship to the world.
        Rotation out = turn(front);
        Rotation in = inverse(out);
        int id = records.next;
        BlockPos plot = plot(id);
        List<BlockPos> cells = new ArrayList<>();
        List<BlockMover.Move> moves = new ArrayList<>();
        int helms = 0;
        for (ShipWorld.Cell cell : found) {
            BlockPos from = new BlockPos(cell.x(), cell.y(), cell.z());
            BlockState state = level.getBlockState(from);
            if (state.getBlock() instanceof HelmBlock) {
                helms++;
            }
            BlockPos local = from.subtract(helm).rotate(in);
            // A plot reaches this far; further out a block would be lost or land in the next ship's plot.
            if (local.getY() < -PLOT_HEIGHT || local.getY() >= PLOT_HEIGHT || Math.abs(local.getX()) >= PLOT / 2
                    || Math.abs(local.getZ()) >= PLOT / 2) {
                return Result.refused("too_far", PLOT_HEIGHT - 1);
            }
            cells.add(local);
            moves.add(new BlockMover.Move(from, plot.offset(local), state.rotate(in)));
        }
        if (helms > 1) {
            return Result.refused("two_helms");
        }
        var modules = ModuleData.read(server);
        records.next++;
        records.setDirty();
        List<Cushion> lying = Cushions.on(level, moves.stream().map(BlockMover.Move::from).collect(Collectors.toSet()));
        if (!BlockMover.move(level, shipyard, moves)) {
            return Result.refused("not_moved");
        }

        Marks marks = Marks.of(level);
        moves.forEach(move -> marks.remove(move.from()));
        Space space = space(level.dimension());
        double half = Math.toRadians(yaw(out)) / 2;
        Quaterniond rotation = new Quaterniond(0, Math.sin(half), 0, Math.cos(half));
        Vector3d middle = rotation.transform(new Vector3d(0.5, 0.5, 0.5));
        space.world.addShip(id, helm.getX() + 0.5, helm.getY() + 0.5, helm.getZ() + 0.5);
        int module = 1;
        List<BlockPos> fitted = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            BlockPos at = cells.get(i);
            BlockState state = moves.get(i).state();
            space.world.setBlock(id, at.getX(), at.getY(), at.getZ(), 1.0);
            ModuleKind kind = Upgrades.kind(modules, state);
            if (kind != null) {
                Direction facing = state.hasProperty(ModuleBlock.FACING) ? state.getValue(ModuleBlock.FACING)
                        : Direction.UP;
                space.world.fit(id, module++, kind, at.getX(), at.getY(), at.getZ(), facing.get3DDataValue());
                fitted.add(at);
            }
        }
        space.world.rebuild(id);
        // What the banks were set down with goes back into the ship.
        long banked = moves.stream().filter(move -> move.state().getBlock() instanceof PowerBankBlock)
                .mapToLong(move -> (long) move.state().getValue(PowerBankBlock.CHARGE) * PowerBankBlock.STEP).sum();
        if (banked > 0) {
            space.world.charge(id, (double) banked / EnergyInterfaceBlockEntity.PER_SHIP_UNIT);
        }
        space.world.setPose(id, new ShipWorld.Pose(helm.getX() + 0.5 - middle.x, helm.getY() + 0.5 - middle.y,
                helm.getZ() + 0.5 - middle.z, 0, rotation.y, 0, rotation.w, 0, 0, 0, 0, 0, 0));
        ShipRecords.Ship ship = new ShipRecords.Ship(id, level.dimension(), cells, space.world.save(id));
        ship.fitted = List.copyOf(fitted);
        records.ships.add(ship);
        records.setDirty();
        awake.put(id, spawn(level, ship, space.world.state(id)));
        Cushions.take(awake.get(id), ship, lying);
        cushions.board(awake.get(id), ship);
        records.setDirty();
        level.playSound(null, helm, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.3F);
        return new Result(true, id, Component.translatable("astranavis.ship.assembled", cells.size()));
    }

    /**
     * Sets a ship down as blocks, level and turned to the nearest quarter. A leaning ship may go to the nearest free
     * place around: it has an end in the ground, and without power it cannot level itself. Nothing changes when
     * there is no room.
     */
    public Result disassemble(int id) {
        ShipRecords.Ship ship = record(id);
        ShipWorld.State state = state(id);
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        if (ship == null || state == null || shipyard == null) {
            return Result.refused("not_here");
        }
        ServerLevel level = server.getLevel(ship.dimension);
        ShipWorld.Pose pose = state.pose();
        Quaterniond rotation = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw());
        if (pose.vx() * pose.vx() + pose.vy() * pose.vy() + pose.vz() * pose.vz() > 4) {
            return Result.refused("moving");
        }
        Vector3d ahead = rotation.transform(new Vector3d(0, 0, 1));
        Rotation out = turn(Direction.getApproximateNearest(ahead.x, 0, ahead.z));
        Vector3d middle = rotation.transform(new Vector3d(0.5, 0.5, 0.5)).add(pose.x(), pose.y(), pose.z());
        BlockPos helm = BlockPos.containing(middle.x, middle.y, middle.z);
        // A level ship goes where it is or not at all.
        BlockPos taken = blocked(level, ship, helm, out);
        if (taken != null && rotation.transform(new Vector3d(0, 1, 0)).y < 0.999) {
            BlockPos free = around(level, ship, helm, out);
            if (free != null) {
                helm = free;
                taken = null;
            }
        }
        if (taken != null) {
            return Result.refused("no_room", taken.getX(), taken.getY(), taken.getZ());
        }
        BlockPos plot = plot(id);
        ShipEntity entity = awake.get(id);
        Map<ServerPlayer, Vec3> aboard = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Vec3 at = player.getVehicle() == entity ? entity.standUp()
                    : player.getRootVehicle() == entity ? entity.toShip(player.position())
                    : player.level() == level && !player.getAbilities().flying ? standing(id, player) : null;
            if (at != null) {
                aboard.put(player, at);
            }
        }
        turrets.release(id).forEach((player, at) -> aboard.put(player, entity.over(at) ? at : entity.standUp()));
        Map<Entity, Vec3> others = new HashMap<>();
        for (Entity other : others(entity)) {
            others.put(other, entity.toShip(other.position()));
        }
        List<BlockMover.Move> moves = new ArrayList<>();
        keepCharge(id, shipyard);
        for (BlockPos local : ship.cells) {
            BlockPos to = helm.offset(local.rotate(out));
            BlockPos from = plot.offset(local);
            moves.add(new BlockMover.Move(from, to, shipyard.getBlockState(from).rotate(out)));
        }
        if (!BlockMover.move(shipyard, level, moves)) {
            // The ship flies on with its store, so the copy in its interfaces goes.
            inlets.get(id).ports().forEach(at -> {
                if (shipyard.getBlockEntity(at) instanceof EnergyInterfaceBlockEntity port) {
                    port.store(0);
                }
            });
            return Result.refused("not_moved");
        }
        // What was one ship stays joined, to be put together again as it is.
        moves.forEach(move -> Marks.of(level).add(move.to()));
        // Moved blocks are not told that they were placed; the air holders need their ticks.
        for (BlockMover.Move move : moves) {
            if (move.state().getBlock() instanceof AirBlock) {
                level.scheduleTick(move.to(), move.state().getBlock(), 1);
            }
        }
        BlockPos down = helm;
        Cushions.land(level, ship, at -> {
            Vec3 turned = squared(at, out);
            return new Vec3(down.getX() + 0.5 + turned.x, down.getY() + at.y, down.getZ() + 0.5 + turned.z);
        }, out.rotate(Direction.SOUTH).toYRot());
        forget(ship);
        // Among the blocks as they are now, which may be turned or lifted from where they were in the air.
        for (Map.Entry<ServerPlayer, Vec3> one : aboard.entrySet()) {
            Vec3 at = one.getValue();
            Vec3 turned = squared(at, out);
            ServerPlayer player = one.getKey();
            player.stopRiding();
            player.teleportTo(level, helm.getX() + 0.5 + turned.x, helm.getY() + Math.max(0, at.y) + 0.05,
                    helm.getZ() + 0.5 + turned.z, Set.of(), player.getYRot(), player.getXRot(), true);
            player.resetFallDistance();
        }
        for (Map.Entry<Entity, Vec3> one : others.entrySet()) {
            Vec3 turned = squared(one.getValue(), out);
            one.getKey().setPos(helm.getX() + 0.5 + turned.x, helm.getY() + Math.max(0, one.getValue().y) + 0.05,
                    helm.getZ() + 0.5 + turned.z);
        }
        level.playSound(null, helm, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return new Result(true, id, Component.translatable("astranavis.ship.disassembled", moves.size()));
    }

    /** The first place the ship's blocks cannot go with its helm at {@code helm}, or null when all can. */
    private static BlockPos blocked(ServerLevel level, ShipRecords.Ship ship, BlockPos helm, Rotation out) {
        for (BlockPos local : ship.cells) {
            BlockPos to = helm.offset(local.rotate(out));
            if (level.isOutsideBuildHeight(to) || !level.isLoaded(to) || !level.getBlockState(to).canBeReplaced()) {
                return to;
            }
        }
        return null;
    }

    /** The nearest place around {@code helm} where all of a ship fits, up or down rather than aside, or null. */
    private static BlockPos around(ServerLevel level, ShipRecords.Ship ship, BlockPos helm, Rotation out) {
        // A big ship in a crowded place would be tried block by block for minutes.
        int tries = Math.max(1, BUDGET / Math.max(1, ship.cells.size()));
        for (BlockPos by : AROUND) {
            if (tries-- == 0) {
                break;
            }
            if (blocked(level, ship, helm.offset(by), out) == null) {
                return helm.offset(by);
            }
        }
        return null;
    }

    /**
     * Sets down the ships that have fallen over and stay so: nobody sits at the helm and they have not righted
     * themselves. Their blocks can then be put right.
     */
    private void fallen() {
        for (int id : List.copyOf(awake.keySet())) {
            ShipWorld.State state = state(id);
            ShipWorld.Pose pose = state.pose();
            boolean lying = !(awake.get(id).pilot() instanceof ServerPlayer)
                    && new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw()).transform(new Vector3d(0, 1, 0)).y < 0.9
                    && pose.vx() * pose.vx() + pose.vy() * pose.vy() + pose.vz() * pose.vz() < 0.01;
            if (!lying) {
                lain.remove(id);
                continue;
            }
            if (lain.merge(id, 1, Integer::sum) < FALLEN) {
                continue;
            }
            lain.remove(id);
            ShipEntity entity = awake.get(id);
            Result result = disassemble(id);
            if (result.done()) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (player.level() == entity.level() && player.distanceToSqr(entity) < 128 * 128) {
                        player.sendSystemMessage(Component.translatable("astranavis.ship.fell"));
                    }
                }
            }
        }
    }

    /** What stands on a ship and is not a player. */
    private static List<Entity> others(ShipEntity ship) {
        return ship.level().getEntities(ship, ship.getBoundingBox().inflate(ship.radius() * 2 + 4),
                other -> !(other instanceof Player) && !(other instanceof ShipEntity)
                        && !(other instanceof Projectile) && !other.isPassenger()
                        && ship.over(ship.toShip(other.position())));
    }

    private void forget(ShipRecords.Ship ship) {
        space(ship.dimension).world.removeShip(ship.id);
        cushions.clear(ship.id);
        turrets.release(ship.id);
        autos.remove(ship.id);
        ShipEntity entity = awake.remove(ship.id);
        if (entity != null) {
            entity.discard();
        }
        history.remove(ship.id);
        resting.remove(ship.id);
        holders.remove(ship.id);
        shieldCards.remove(ship.id);
        inlets.remove(ship.id);
        walls.forget(ship.id);
        helm.remove(ship.id);
        records.ships.remove(ship);
        records.setDirty();
    }

    /**
     * A block of a flying ship that a shot got through to. It drops, with what was in it. When it is the helm, that is
     * the end of the ship.
     */
    public void hit(int id, BlockPos local) {
        hit(id, List.of(local));
    }

    /** Breaks blocks off a ship at once; with the helm among them the ship is destroyed. */
    public void hit(int id, List<BlockPos> blocks) {
        ShipRecords.Ship ship = record(id);
        if (ship == null || !awake.containsKey(id)) {
            return;
        }
        Set<BlockPos> gone = new HashSet<>(blocks);
        gone.retainAll(new HashSet<>(ship.cells));
        if (gone.contains(BlockPos.ZERO)) {
            destroy(ship);
        } else if (!gone.isEmpty()) {
            knockOut(server.getLevel(ship.dimension), ship, gone);
        }
    }

    /** Destroys blocks by a shot or a blast: the electronic ones among them blow up. */
    private void blowUp(int id, List<BlockPos> blocks, float power) {
        ShipEntity entity = awake.get(id);
        // With the helm among them the ship is no more, and its wreck stays whole.
        if (entity != null && !blocks.contains(BlockPos.ZERO)) {
            for (BlockPos local : blocks) {
                BlockState state = entity.blocks().get(local);
                if (state != null && state.is(Content.VOLATILE)) {
                    charges.add(new Charge(id, local, power));
                }
            }
        }
        hit(id, blocks);
    }

    private void detonate() {
        List<Charge> now = List.copyOf(charges);
        charges.clear();
        for (Charge charge : now) {
            // Where the ship has taken the spot since. A ship that is no more takes its charges with it.
            ShipEntity entity = awake.get(charge.ship());
            if (entity == null) {
                continue;
            }
            Vec3 at = entity.toWorld(Vec3.atCenterOf(charge.local()), entity.position(), entity.turning());
            charged = true;
            try {
                ((ServerLevel) entity.level()).explode(null, null, SPARES_ITEMS, at.x, at.y, at.z, charge.power(),
                        false, Level.ExplosionInteraction.MOB);
            } finally {
                charged = false;
            }
        }
    }

    /** Called for every explosion: it breaks the blocks of ships near it, which are not in the world. */
    public static void explosion(ServerLevel level, Vec3 center, float radius) {
        Shipyard yard = OPEN.get(level.getServer());
        if (yard != null) {
            yard.blast(level, center, radius);
        }
    }

    private void blast(ServerLevel level, Vec3 center, float radius) {
        for (int id : List.copyOf(awake.keySet())) {
            ShipEntity ship = awake.get(id);
            if (ship == null || ship.level() != level
                    || ship.position().distanceTo(center) > ship.radius() * 2 + radius + 1) {
                continue;
            }
            Vec3 at = ship.toShip(center);
            List<BlockPos> broken = space(record(id).dimension).world.blast(id, at.x, at.y, at.z, radius, charged)
                    .stream().map(cell -> new BlockPos(cell.x(), cell.y(), cell.z())).toList();
            if (!broken.isEmpty()) {
                blowUp(id, broken, explosiveShot ? SPARK_OF_A_BLAST : SPARK);
            }
        }
    }

    /** What moves what is not a player on a server: the blocks of the ships around stop it. */
    public static Vec3 collide(Entity entity, Vec3 movement) {
        if (!(entity.level() instanceof ServerLevel level) || entity instanceof Player || entity instanceof ShipEntity
                || entity instanceof Projectile || entity.isPassenger() || entity.noPhysics) {
            return movement;
        }
        Shipyard yard = OPEN.get(level.getServer());
        if (yard != null) {
            for (ShipEntity ship : yard.awake.values()) {
                if (ship.level() == level && ship.position().distanceTo(entity.position()) < ship.radius() * 2 + 4) {
                    movement = Hull.collide(ship, entity, movement);
                }
            }
        }
        return movement;
    }

    /** Takes along what stands on a ship and is not a player: a client moves its own. */
    private void carry(ShipEntity ship, Past before) {
        AABB around = ship.getBoundingBox().inflate(ship.radius() * 2 + 4);
        for (Entity entity : ship.level().getEntities(ship, around, other -> !(other instanceof Player)
                && !(other instanceof ShipEntity) && !(other instanceof Projectile) && !other.isPassenger()
                && !other.noPhysics)) {
            Vec3 local = ship.toShip(entity.position(), before.origin(), before.turn());
            if (ship.over(local)) {
                Vec3 to = ship.toWorld(local, ship.position(), ship.turning());
                entity.setPos(to.x, to.y, to.z);
                entity.resetFallDistance();
            }
        }
    }

    /**
     * Stops what is shot at a ship on its hull. Looked at before the shot moves in the next tick; one that would
     * reach somebody in front of the hull is left to hit them.
     */
    private void shields(ShipEntity ship, Vec3 moved) {
        ServerLevel level = (ServerLevel) ship.level();
        AABB around = ship.getBoundingBox().inflate(ship.radius() * 2 + 8);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, around)) {
            int own = Guns.marked(shot, Guns.FROM, 0);
            if (own == ship.ship() && shot.tickCount < 10) {
                continue;
            }
            // As the ship sees it coming.
            Vec3 way = shot.getDeltaMovement().subtract(moved);
            if (shot.getDeltaMovement().lengthSqr() < 0.01) {
                continue;
            }
            Vec3 from = shot.position();
            Vec3 met = null;
            int steps = (int) Math.ceil(way.length() / 0.2);
            for (int i = 1; i <= steps && met == null; i++) {
                Vec3 at = from.add(way.scale((double) i / steps));
                Vec3 local = ship.toShip(at);
                BlockState state = ship.blocks().get(BlockPos.containing(local));
                if (state != null && !state.getCollisionShape(level, BlockPos.ZERO).isEmpty()) {
                    met = at;
                }
            }
            if (met == null) {
                continue;
            }
            Vec3 end = met;
            boolean somebody = !level.getEntities(shot, new AABB(from, end).inflate(1), other -> other.isPickable()
                    && !(other instanceof ShipEntity) && other != shot.getOwner()
                    && other.getBoundingBox().inflate(0.3).clip(from, end).isPresent()).isEmpty();
            if (somebody) {
                continue;
            }
            if (shot instanceof AbstractHurtingProjectile) {
                explosiveShot = true;
                try {
                    level.explode(shot.getOwner(), end.x, end.y, end.z, Guns.marked(shot, Guns.BLAST, 1),
                            Level.ExplosionInteraction.MOB);
                } finally {
                    explosiveShot = false;
                }
            } else {
                level.playSound(null, end.x, end.y, end.z, SoundEvents.ARROW_HIT, SoundSource.NEUTRAL, 1.0F, 1.0F);
                if (shot instanceof AbstractArrow arrow && arrow.pickup == AbstractArrow.Pickup.ALLOWED) {
                    ItemStack item = arrow.getPickResult();
                    if (item != null && !item.isEmpty()) {
                        level.addFreshEntity(new ItemEntity(level, end.x, end.y, end.z, item));
                    }
                }
            }
            shot.discard();
            // A cannon's shot wrecks what is electronic, once the shields are down; a stray arrow does not.
            if (!(shot instanceof AbstractHurtingProjectile)
                    && (shot instanceof Bullet || Guns.marked(shot, Guns.FROM, -1) >= 0)) {
                strike(ship, BlockPos.containing(ship.toShip(end)));
            }
            if (ship.isRemoved()) {
                return;
            }
        }
    }

    private void strike(ShipEntity ship, BlockPos local) {
        BlockState state = ship.blocks().get(local);
        ShipRecords.Ship record = record(ship.ship());
        if (state != null && state.is(Content.VOLATILE) && record != null
                && space(record.dimension).world.strike(record.id)) {
            blowUp(record.id, List.of(local), SPARK);
        }
    }

    /**
     * Breaks what a ship hit something with: the harder, the more blocks off the side that struck. Its shields take
     * the blow first. The ground is not harmed.
     */
    private void crash(ShipWorld.Event impact) {
        int id = impact.ship();
        ShipRecords.Ship ship = record(id);
        ShipEntity entity = awake.get(id);
        if (ship == null || entity == null) {
            return;
        }
        Vector3d side = new Quaterniond(entity.turning()).conjugate()
                .transform(new Vector3d(impact.dx(), impact.dy(), impact.dz()));
        List<BlockPos> struck = space(ship.dimension).world.crash(id, impact.x(), side.x, side.y, side.z).stream()
                .map(cell -> new BlockPos(cell.x(), cell.y(), cell.z())).toList();
        if (struck.isEmpty()) {
            return;
        }
        server.getLevel(ship.dimension).playSound(null, entity.blockPosition(), SoundEvents.ANVIL_LAND,
                SoundSource.BLOCKS, 1.0F, 0.6F);
        hit(id, struck);
    }

    /**
     * What is left of a destroyed ship stays where it was as blocks, turned to the nearest quarter, containers full as
     * they were. The helm, and whatever has no room there, drops as items. Those aboard stay on the wreck.
     */
    private void destroy(ShipRecords.Ship ship) {
        ShipEntity entity = awake.get(ship.id);
        ServerLevel level = server.getLevel(ship.dimension);
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        if (shipyard == null) {
            return;
        }
        cushions.wreck(ship);
        ShipWorld.Pose pose = space(ship.dimension).world.state(ship.id).pose();
        Quaterniond rotation = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw());
        Vector3d ahead = rotation.transform(new Vector3d(0, 0, 1));
        Rotation out = turn(Direction.getApproximateNearest(ahead.x, 0, ahead.z));
        Vector3d middle = rotation.transform(new Vector3d(0.5, 0.5, 0.5)).add(pose.x(), pose.y(), pose.z());
        BlockPos helm = BlockPos.containing(middle.x, middle.y, middle.z);
        BlockPos plot = plot(ship.id);

        Map<ServerPlayer, Vec3> aboard = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Vec3 at = player.getRootVehicle() == entity ? entity.toShip(player.position())
                    : player.level() == level && !player.getAbilities().flying ? standing(ship.id, player) : null;
            if (at != null) {
                aboard.put(player, at);
            }
        }

        turrets.release(ship.id).forEach((player, at) -> aboard.put(player, at));
        keepCharge(ship.id, shipyard);
        List<BlockMover.Move> moves = new ArrayList<>();
        List<BlockPos> loose = new ArrayList<>();
        for (BlockPos local : ship.cells) {
            BlockPos to = helm.offset(local.rotate(out));
            if (!local.equals(BlockPos.ZERO) && !level.isOutsideBuildHeight(to)
                    && level.getChunk(to.getX() >> 4, to.getZ() >> 4).getBlockState(to).canBeReplaced()) {
                BlockPos from = plot.offset(local);
                moves.add(new BlockMover.Move(from, to, shipyard.getBlockState(from).rotate(out)));
            } else {
                loose.add(local);
            }
        }
        if (BlockMover.move(shipyard, level, moves)) {
            moves.forEach(move -> Marks.of(level).add(move.to()));
            for (BlockMover.Move move : moves) {
                if (move.state().getBlock() instanceof AirBlock) {
                    level.scheduleTick(move.to(), move.state().getBlock(), 1);
                }
            }
        } else {
            // Nothing may be lost: what could not stand as blocks drops.
            loose = ship.cells;
        }
        for (BlockPos local : loose) {
            spill(level, helm.offset(local.rotate(out)), shipyard, plot.offset(local));
        }
        forget(ship);

        aboard.forEach((player, at) -> {
            // Where the same spot of the deck is now that the ship is squared up.
            Vec3 turned = squared(at, out);
            player.stopRiding();
            player.teleportTo(level, helm.getX() + 0.5 + turned.x, helm.getY() + turned.y + 0.1,
                    helm.getZ() + 0.5 + turned.z, Set.of(), player.getYRot(), player.getXRot(), true);
            player.resetFallDistance();
            player.sendSystemMessage(Component.translatable("astranavis.ship.destroyed"));
        });
    }

    /** Takes a block out of the shipyard and leaves it at a place as items, with what was in it. */
    private static void spill(ServerLevel level, BlockPos at, ServerLevel shipyard, BlockPos from) {
        BlockState state = shipyard.getBlockState(from);
        BlockEntity kept = shipyard.getBlockEntity(from);
        // The other half of a door or a bed gives no second one.
        boolean half = state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF)
                .filter(value -> value == DoubleBlockHalf.UPPER).isPresent()
                || state.getOptionalValue(BlockStateProperties.BED_PART).filter(value -> value == BedPart.HEAD)
                .isPresent();
        ItemStack block = half ? ItemStack.EMPTY : new ItemStack(state.getBlock());
        if (state.getBlock() instanceof UpgradeBlock) {
            UpgradeBlock.cards(state).forEach(card -> drop(level, at, card));
        }
        if (kept instanceof Container container && !(kept instanceof ShulkerBoxBlockEntity)) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                drop(level, at, container.getItem(slot).copy());
            }
        } else if (kept != null && !block.isEmpty()) {
            // A shulker box keeps its contents, a banner its pattern.
            block.applyComponents(kept.collectComponents());
        }
        drop(level, at, block);
        shipyard.removeBlockEntity(from);
        shipyard.setBlock(from, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
                | Block.UPDATE_SUPPRESS_DROPS);
    }

    private static void drop(ServerLevel level, BlockPos at, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemEntity item = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, stack);
        // There is nothing under space to fall onto.
        if (Content.weightless(level.dimension())) {
            item.setNoGravity(true);
            item.setDeltaMovement(Vec3.ZERO);
        }
        level.addFreshEntity(item);
    }

    private static Rotation turn(Direction front) {
        return switch (front) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private static Rotation inverse(Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
    }

    /** The angle about the upward axis, from south towards east. */
    /** A point of the ship's grid from the middle of the floor of the helm, turned as the blocks set down are. */
    private static Vec3 squared(Vec3 at, Rotation out) {
        Vec3 from = new Vec3(at.x - 0.5, at.y, at.z - 0.5);
        return switch (out) {
            case CLOCKWISE_90 -> new Vec3(-from.z, from.y, from.x);
            case COUNTERCLOCKWISE_90 -> new Vec3(from.z, from.y, -from.x);
            case CLOCKWISE_180 -> new Vec3(-from.x, from.y, -from.z);
            default -> from;
        };
    }

    private static double yaw(Rotation rotation) {
        return switch (rotation) {
            case NONE -> 0;
            case COUNTERCLOCKWISE_90 -> 90;
            case CLOCKWISE_180 -> 180;
            case CLOCKWISE_90 -> -90;
        };
    }

    /** An air holder of a ship: its module, where it sits and the air around it. */
    private record Holder(int module, BlockPos at, Set<BlockPos> room, double radius) {
    }

    /** A flying ship does not change, so its rooms are found once. */
    private List<Holder> holders(ShipRecords.Ship ship, List<ShipBlocks.Part> parts) {
        // The numbers the physics knows them by; a module shot off leaves a gap.
        Map<BlockPos, Integer> numbers = new HashMap<>();
        ship.fitted.forEach(at -> numbers.put(at, numbers.size() + 1));
        var modules = ModuleData.read(server);
        Set<BlockPos> walls = new HashSet<>();
        for (ShipBlocks.Part part : parts) {
            if (part.state().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                walls.add(part.at());
            }
        }
        List<Holder> found = new ArrayList<>();
        int module = 1;
        for (ShipBlocks.Part part : parts) {
            ModuleKind kind = modules.get(BuiltInRegistries.BLOCK.getKey(part.state().getBlock()));
            if (kind == null) {
                continue;
            }
            if (kind instanceof ModuleKind.Oxygen oxygen) {
                BlockPos at = part.at();
                Set<BlockPos> room = new HashSet<>();
                Rooms.sealed(at.getX(), at.getY(), at.getZ(), (int) oxygen.volume(),
                                (x, y, z) -> !walls.contains(new BlockPos(x, y, z)))
                        .forEach(cell -> room.add(new BlockPos(cell.x(), cell.y(), cell.z())));
                found.add(new Holder(numbers.getOrDefault(at, module), at, room, 0));
            } else if (kind instanceof ModuleKind.Containment containment) {
                found.add(new Holder(numbers.getOrDefault(part.at(), module), part.at(), Set.of(), containment.radius()));
            }
            module++;
        }
        return found;
    }

    /** How a ship is doing, as its pilot is shown it; null when it is not flying. */
    public ShipStatus status(int id) {
        ShipRecords.Ship ship = record(id);
        ShipEntity entity = awake.get(id);
        if (ship == null || entity == null) {
            return null;
        }
        ShipWorld world = space(ship.dimension).world;
        ShipWorld.Report report = world.report(id);
        ShipWorld.Pose pose = world.state(id).pose();
        Set<BlockPos> there = new HashSet<>(ship.cells);
        int lost = (int) ship.fitted.stream().filter(at -> !there.contains(at)).count();
        List<Holder> air = holders.getOrDefault(id, List.of());
        int airOn = (int) air.stream().filter(holder -> world.powered(id, holder.module())).count();
        double weight = report.mass() * (Content.weightless(ship.dimension) ? 0 : GRAVITY);
        double speed = Math.sqrt(pose.vx() * pose.vx() + pose.vy() * pose.vy() + pose.vz() * pose.vz());
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        int[] stock = shipyard == null ? new int[4] : Guns.stock(shipyard, plot(id), ship.cells);
        return new ShipStatus(entity.getId(), (float) speed, (float) report.energy(), (float) report.storage(),
                (float) report.made(), (float) report.used(), (float) weight, (float) report.upright(),
                (float) report.lift(), (float) report.shield(), (float) report.shieldCapacity(),
                (float) report.charge(), lost, airOn, air.size(), ship.group, stock[0], stock[1], stock[2], stock[3],
                autos.containsKey(id) ? autos.get(id).mode.ordinal() + 1 : 0);
    }

    /** Where a ship is, also one away from everybody; null when there is no such ship. */
    public GlobalPos whereabouts(int id) {
        ShipRecords.Ship ship = record(id);
        if (ship == null) {
            return null;
        }
        ShipEntity entity = awake.get(id);
        if (entity != null) {
            return GlobalPos.of(ship.dimension, entity.blockPosition());
        }
        // Away from everybody only the box it takes up is known, without its height.
        List<Double> around = ship.around;
        return around.size() < 4 ? null : GlobalPos.of(ship.dimension, BlockPos.containing(
                (around.get(0) + around.get(2)) / 2, 0, (around.get(1) + around.get(3)) / 2));
    }

    /** Tells those who see a ship what its engines and shields are doing. */
    private void show(int id, ShipEntity entity) {
        ShipWorld world = space(record(id).dimension).world;
        double[] look = looks.get(id);
        if (look == null || ticks % 10 == 0) {
            ShipWorld.Report report = world.report(id);
            boolean weight = !Content.weightless(record(id).dimension);
            look = new double[] {report.shieldCapacity(), weight && report.lift() > 0 && report.used() > 0 ? 1 : 0};
            looks.put(id, look);
        }
        ShipWorld.Input orders = given.getOrDefault(id, ShipWorld.Input.NONE);
        entity.thrust(new Thrust((int) Math.signum(orders.forward()), (int) Math.signum(orders.turn()),
                (int) Math.signum(orders.vertical()), look[1] > 0));
        entity.shield(look[0] > 0 ? (float) Math.min(1, world.state(id).shield() / look[0]) : 0);
    }

    /** Whether a ship holds air at a point of a dimension: in a ball with {@code bubble}, else in a sealed room. */
    public boolean air(ServerLevel level, Vec3 point, boolean bubble) {
        for (Map.Entry<Integer, ShipEntity> entry : awake.entrySet()) {
            int id = entry.getKey();
            if (record(id).dimension != level.dimension()) {
                continue;
            }
            ShipWorld world = space(level.dimension()).world;
            ShipWorld.Pose pose = world.state(id).pose();
            Vector3d local = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw()).conjugate()
                    .transform(new Vector3d(point.x - pose.x(), point.y - pose.y(), point.z - pose.z()));
            for (Holder holder : holders.getOrDefault(id, List.of())) {
                boolean inside = bubble
                        ? holder.radius() > 0 && local.distance(holder.at().getX() + 0.5, holder.at().getY() + 0.5,
                                holder.at().getZ() + 0.5) < holder.radius()
                        : holder.room().contains(BlockPos.containing(local.x, local.y, local.z));
                if (inside && world.powered(id, holder.module())) {
                    return true;
                }
            }
        }
        return false;
    }

    private ShipEntity spawn(ServerLevel level, ShipRecords.Ship ship, ShipWorld.State state) {
        ShipEntity entity = new ShipEntity(Content.ship.get(), level);
        entity.ship(ship.id);
        // Read from the shipyard, so that they are right after a restart too.
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        BlockPos plot = plot(ship.id);
        for (BlockPos cell : ship.cells) {
            BlockState there = shipyard.getBlockState(plot.offset(cell));
            if (there.getBlock() instanceof HeavyBlock) {
                shipyard.setBlock(plot.offset(cell), Upgrades.upgraded(there), Block.UPDATE_CLIENTS);
            }
        }
        entity.parts(ship.cells.stream()
                .map(cell -> part(shipyard, cell, plot.offset(cell)))
                .toList());
        holders.put(ship.id, holders(ship, entity.parts()));
        inlets.put(ship.id, inlets(ship.id, entity.parts()));
        history.remove(ship.id);
        place(entity, state.pose());
        level.addFreshEntity(entity);
        tune(ship, entity);
        cushions.board(entity, ship);
        listGuns(ship, entity);
        return entity;
    }

    /** The entity stands in the middle of the floor of the helm. */
    private static void place(ShipEntity entity, ShipWorld.Pose pose) {
        Quaterniond rotation = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw());
        Vector3d at = rotation.transform(new Vector3d(0.5, 0.0, 0.5)).add(pose.x(), pose.y(), pose.z());
        entity.setPos(at.x, at.y, at.z);
        entity.rotation(new Quaternionf(rotation));
    }

    private void keep(ShipRecords.Ship ship, ShipWorld world) {
        ship.state = world.save(ship.id);
        world.bounds(ship.id).ifPresent(box -> ship.around = List.of(box.minX(), box.minZ(), box.maxX(), box.maxZ()));
        records.setDirty();
    }

    /**
     * Keeps the chunks under a ship with a pilot loaded, and some way beyond, however far that is from them. The
     * tickets run out by themselves shortly after the pilot stands up.
     */
    private void hold() {
        autos.forEach((id, auto) -> {
            ShipRecords.Ship ship = record(id);
            if (ship != null && !awake.containsKey(id) && ship.around.size() == 4) {
                List<Double> around = ship.around;
                ServerLevel level = server.getLevel(ship.dimension);
                for (int x = Mth.floor(around.get(0) - 16) >> 4; x <= Mth.floor(around.get(2) + 16) >> 4; x++) {
                    for (int z = Mth.floor(around.get(1) - 16) >> 4; z <= Mth.floor(around.get(3) + 16) >> 4; z++) {
                        level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(x, z), 2);
                        level.getChunk(x, z);
                    }
                }
            }
        });
        awake.forEach((id, entity) -> {
            if (!(entity.pilot() instanceof ServerPlayer) && !autos.containsKey(id)) {
                return;
            }
            ShipRecords.Ship ship = record(id);
            ServerLevel level = server.getLevel(ship.dimension);
            var box = space(ship.dimension).world.bounds(id).orElseThrow();
            // And where it will be in two seconds, so that the ground there is ready in time.
            var pose = space(ship.dimension).world.state(id).pose();
            double onX = pose.vx() * 2;
            double onZ = pose.vz() * 2;
            for (int x = Mth.floor(box.minX() + Math.min(0, onX) - AHEAD) >> 4;
                    x <= Mth.floor(box.maxX() + Math.max(0, onX) + AHEAD) >> 4; x++) {
                for (int z = Mth.floor(box.minZ() + Math.min(0, onZ) - AHEAD) >> 4;
                        z <= Mth.floor(box.maxZ() + Math.max(0, onZ) + AHEAD) >> 4; z++) {
                    level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(x, z), 2);
                }
            }
        });
    }

    /** A cannon fired: it takes its ammunition from the stores of the ship and sends it off. */
    private void shoot(ResourceKey<Level> dimension, ShipWorld.Event shot) {
        ShipRecords.Ship ship = record(shot.ship());
        ShipEntity entity = awake.get(shot.ship());
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        BlockPos local = ship == null ? null : ship.fitted.size() < shot.module() ? null
                : ship.fitted.get(shot.module() - 1);
        if (entity == null || shipyard == null || local == null || !entity.blocks().containsKey(local)) {
            return;
        }
        boolean bullets = bulletCannon(entity.blocks().get(local));
        ItemStack ammunition = Guns.ammunition(shipyard, plot(ship.id), ship.cells, bullets);
        if (ammunition == null) {
            return;
        }
        ShipWorld.Pose pose = space(dimension).world.state(ship.id).pose();
        Vec3 way = new Vec3(event(shot, 0), event(shot, 1), event(shot, 2)).normalize();
        guns.shoot(server.getLevel(dimension), ship.id,
                entity.pilot() instanceof ServerPlayer pilot ? pilot : null, ammunition.split(1),
                new Vec3(shot.x(), shot.y(), shot.z()), way,
                new Vec3(pose.vx(), pose.vy(), pose.vz()).scale(0.05), 1);
    }

    private static boolean bulletCannon(BlockState state) {
        return state.getBlock() == com.universium.astrafabrica.Content.arrowCannon.get();
    }

    private static boolean isCannon(BlockState state) {
        return state.getBlock() instanceof CannonBlock;
    }

    /**
     * The places of the ship that a turret of Astra Fabrica holds: the blocks of a turret group with its hinge, as
     * that mod tells a turret from a half made one. A cannon there is the turret's, not the pilot's.
     */
    private Set<BlockPos> turretCells(ShipRecords.Ship ship) {
        Set<BlockPos> held = new HashSet<>();
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        BlockPos plot = plot(ship.id);
        for (BlockPos local : ship.cells) {
            if (shipyard != null
                    && shipyard.getBlockEntity(plot.offset(local)) instanceof ControllerBlockEntity controller) {
                for (ControllerBlockEntity.Group group : controller.groups()) {
                    if (group.kind() == ControllerBlockEntity.Kind.AIM && group.marks().size() == 1) {
                        group.blocks().forEach(block -> held.add(controller.world(block).subtract(plot)));
                    }
                }
            }
        }
        return held;
    }

    private static int groups(ShipRecords.Ship ship, int fitted) {
        return fitted < ship.groups.size() ? ship.groups.get(fitted) : 1;
    }

    /** Tells those who see a ship which cannons its pilot has and in which groups. */
    private void listGuns(ShipRecords.Ship ship, ShipEntity entity) {
        List<ShipEntity.Gun> guns = new ArrayList<>();
        Set<BlockPos> turrets = turretCells(ship);
        for (int i = 0; i < ship.fitted.size(); i++) {
            BlockState state = entity.blocks().get(ship.fitted.get(i));
            if (state != null && isCannon(state) && !turrets.contains(ship.fitted.get(i))) {
                guns.add(new ShipEntity.Gun(ship.fitted.get(i), groups(ship, i)));
            }
        }
        entity.guns(guns);
    }

    /** Called by the entry point of the loader when a pilot's client sets something about the weapons. */
    public static void guns(ServerPlayer player, ShipGuns told) {
        if (player.getVehicle() instanceof ShipEntity entity && entity.pilot() == player) {
            of(player.level().getServer()).arm(entity.ship(), told);
        }
    }

    /** Called by the entry point of the loader when a player uses a block of a flying ship. */
    public static void use(ServerPlayer player, ShipUse told) {
        if (of(player.level().getServer()).open(player, told.entity(), told.at())) {
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
    }

    /** Uses a block of a flying ship, which stands in the shipyard, as it would be used in the world. */
    public boolean open(ServerPlayer player, int entity, BlockPos local) {
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        for (Map.Entry<Integer, ShipEntity> entry : awake.entrySet()) {
            int id = entry.getKey();
            ShipRecords.Ship ship = record(id);
            if (entry.getValue().getId() != entity || shipyard == null || player.isSpectator()
                    || !ship.cells.contains(local) || !within(player, id, local)) {
                continue;
            }
            BlockPos at = plot(id).offset(local);
            BlockState state = shipyard.getBlockState(at);
            if (state.getBlock() instanceof ControllerBlock) {
                return turrets.take(player, ship, entry.getValue(), shipyard, at, local);
            }
            if (!Aboard.used(state)) {
                return false;
            }
            keepTicking(shipyard, at);
            List<BlockPos> cells = new ArrayList<>(List.of(local));
            // The other half of a double chest shows in the same window.
            if (state.getBlock() instanceof ChestBlock
                    && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                cells.add(local.relative(ChestBlock.getConnectedDirection(state)));
            }
            var before = player.containerMenu;
            BlockHitResult met = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
            InteractionResult result = state.useItemOn(player.getMainHandItem(), shipyard, player,
                    InteractionHand.MAIN_HAND, met);
            if (result instanceof InteractionResult.TryEmptyHandInteraction) {
                result = state.useWithoutItem(shipyard, player, met);
            }
            if (player.containerMenu != before) {
                opened.put(player.getUUID(), new Aboard.Open(player.containerMenu, id, cells,
                        cells.stream().map(cell -> shipyard.getBlockEntity(plot(id).offset(cell))).toList()));
            }
            // What was used may have changed, at once or a while later, and so may what it is wired to.
            used.put(id, new Used(local, ticks + WATCHED));
            refresh(ship, local);
            return result.consumesAction() || player.containerMenu != before;
        }
        return false;
    }

    private static void keepTicking(ServerLevel shipyard, BlockPos at) {
        shipyard.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, ChunkPos.containing(at), 2);
    }

    /** Tells the ship and those who see it which blocks near one that was used are other ones now. */
    private void refresh(ShipRecords.Ship ship, BlockPos around) {
        ShipEntity entity = awake.get(ship.id);
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        if (entity == null || shipyard == null) {
            return;
        }
        BlockPos plot = plot(ship.id);
        keepTicking(shipyard, plot.offset(around));
        List<ShipBlocks.Part> changed = new ArrayList<>();
        List<BlockPos> gone = new ArrayList<>();
        for (BlockPos cell : BlockPos.betweenClosed(around.offset(-WIRED, -WIRED, -WIRED),
                around.offset(WIRED, WIRED, WIRED))) {
            BlockState was = entity.blocks().get(cell);
            if (was == null) {
                continue;
            }
            BlockState now = shipyard.getBlockState(plot.offset(cell));
            listen(ship, shipyard, cell.immutable(), now);
            if (now.isAir() && !was.isAir()) {
                gone.add(cell.immutable());
            } else if (now != was) {
                changed.add(part(shipyard, cell.immutable(), plot.offset(cell)));
            }
        }
        if (!changed.isEmpty()) {
            boolean refit = changed.stream().anyMatch(one -> one.state().getBlock() instanceof UpgradeBlock);
            entity.change(changed);
            if (refit) {
                tune(ship, entity);
            }
            ShipBlocks told = ShipBlocks.changed(entity.getId(), changed);
            for (ServerPlayer player : ((ServerLevel) entity.level()).players()) {
                network.accept(player, told);
            }
        }
        // Eaten up or popped off: no longer a part of the ship.
        if (!gone.isEmpty()) {
            hit(ship.id, gone);
        }
    }

    /** Looks again at what was used lately, and keeps what has an open window running. */
    private void watch() {
        used.entrySet().removeIf(entry -> entry.getValue().until() < ticks);
        used.forEach((id, one) -> {
            ShipRecords.Ship ship = record(id);
            if (ship != null) {
                refresh(ship, one.around());
            }
        });
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        for (Map.Entry<UUID, Aboard.Open> entry : List.copyOf(opened.entrySet())) {
            Aboard.Open open = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            boolean still = player != null && player.containerMenu == open.menu();
            if (still && shipyard != null) {
                keepTicking(shipyard, plot(open.ship()).offset(open.cells().getFirst()));
            }
            // What a window sets takes hold while it is open, and once more after it was closed.
            ShipRecords.Ship ship = record(open.ship());
            if (ship != null) {
                refresh(ship, open.cells().getFirst());
                cardsMoved(ship, open.cells().getFirst());
            }
            if (!still) {
                opened.remove(entry.getKey(), open);
            }
        }
    }

    /** Whether a player reaches a block of a ship, where it is or was a moment ago, as their client shows it. */
    private boolean within(ServerPlayer player, int id, BlockPos local) {
        ShipEntity ship = awake.get(id);
        if (ship.level() != player.level()) {
            return false;
        }
        double reach = player.blockInteractionRange() + 2;
        Vec3 middle = Vec3.atCenterOf(local);
        if (player.getEyePosition().distanceTo(ship.toWorld(middle, ship.position(), ship.turning())) <= reach) {
            return true;
        }
        return history.getOrDefault(id, new ArrayDeque<>()).stream().anyMatch(past ->
                player.getEyePosition().distanceTo(ship.toWorld(middle, past.origin(), past.turn())) <= reach);
    }

    /** Whether a window of a machine aboard is good, for the machines that ask for themselves. */
    public static boolean reaches(AbstractContainerMenu menu, Player player) {
        if (!(player instanceof ServerPlayer one)) {
            return false;
        }
        Shipyard yard = OPEN.get(one.level().getServer());
        Aboard.Open open = yard == null ? null : yard.opened.get(one.getUUID());
        return open != null && open.menu() == menu && stillValid(menu, player, () -> false);
    }

    /** What a machine aboard a flying ship runs on; null for one that is not aboard. */
    public static Windows.Reading reading(ServerLevel level, BlockPos pos) {
        Shipyard yard = level.dimension() == Content.SHIPYARD ? OPEN.get(level.getServer()) : null;
        return yard == null ? null : yard.read(level, pos);
    }

    /** The ship whose plot a place of the shipyard is in; plots reach both ways from their helm. */
    private static int plotted(double x) {
        return Math.floorDiv((int) Math.floor(x) + PLOT / 2, PLOT);
    }

    private final SpeedLimits.File speeds;

    /** The numbers of the modules, for open windows; read again once a second. */
    private Map<Identifier, ModuleKind> modules;

    private Windows.Reading read(ServerLevel shipyard, BlockPos pos) {
        int id = plotted(pos.getX());
        BlockPos local = pos.subtract(plot(id));
        ShipRecords.Ship ship = record(id);
        ShipEntity entity = awake.get(id);
        BlockState state = entity == null ? null : entity.blocks().get(local);
        if (ship == null || state == null) {
            return null;
        }
        ShipWorld world = space(ship.dimension).world;
        ShipWorld.Report report = world.report(id);
        long stored = (long) (report.energy() * EnergyInterfaceBlockEntity.PER_SHIP_UNIT);
        long capacity = (long) (report.storage() * EnergyInterfaceBlockEntity.PER_SHIP_UNIT);
        int module = ship.fitted.indexOf(local) + 1;
        if (modules == null || ticks % 20 == 0) {
            modules = ModuleData.read(server);
        }
        ModuleKind kind = module(modules, state, shield(shipyard, entity, local));
        ShieldBlock.State works = module > 0 && world.powered(id, module)
                ? ShieldBlock.State.WORKING : ShieldBlock.State.NO_POWER;
        long blocks = 0;
        double power = 0;
        double recharge = 0;
        if (kind instanceof ModuleKind.Oxygen oxygen) {
            power = oxygen.power();
            blocks = holders.getOrDefault(id, List.of()).stream().filter(holder -> holder.at().equals(local))
                    .mapToLong(holder -> holder.room().size()).sum();
            if (works == ShieldBlock.State.WORKING && blocks == 0) {
                works = ShieldBlock.State.LEAKING;
            }
        } else if (kind instanceof ModuleKind.Containment containment) {
            power = containment.power();
            blocks = Load.surface(containment.radius());
        } else if (kind instanceof ModuleKind.Shield shield) {
            power = shield.power();
            recharge = shield.recharge();
            blocks = ship.cells.size();
            works = module > 0 && report.shield() > 0 ? ShieldBlock.State.WORKING : ShieldBlock.State.NO_POWER;
        }
        if (state.hasProperty(Signal.PROPERTY)
                && !state.getValue(Signal.PROPERTY).works(shipyard.hasNeighborSignal(pos))) {
            works = ShieldBlock.State.SWITCHED_OFF;
        }
        // Modules count by the second, the windows by the tick.
        double aTick = EnergyInterfaceBlockEntity.PER_SHIP_UNIT / 20.0;
        return new Windows.Reading(stored, capacity, works.ordinal(), blocks, Math.round(power * aTick),
                (long) (report.shield() * EnergyInterfaceBlockEntity.PER_SHIP_UNIT),
                (long) (report.shieldCapacity() * EnergyInterfaceBlockEntity.PER_SHIP_UNIT),
                Math.round(recharge * aTick));
    }

    /** Sends a sound made in the shipyard to where the block is that made it. True when it was. */
    public static boolean heard(ServerLevel level, double x, double y, double z, net.minecraft.core.Holder<SoundEvent> sound,
                                SoundSource source, float volume, float pitch, long seed) {
        Shipyard yard = level.dimension() == Content.SHIPYARD ? OPEN.get(level.getServer()) : null;
        if (yard == null) {
            return false;
        }
        int id = plotted(x);
        ShipEntity entity = yard.awake.get(id);
        if (entity == null) {
            return false;
        }
        BlockPos plot = plot(id);
        Vec3 at = entity.toWorld(new Vec3(x - plot.getX(), y - plot.getY(), z - plot.getZ()),
                entity.position(), entity.turning());
        // Nobody is left out: whoever used the block did not hear it from their own game.
        ((ServerLevel) entity.level()).playSeededSound(null, at.x, at.y, at.z, sound, source, volume, pitch, seed);
        return true;
    }

    /** The cards in the energy shields of each ship when it was last tuned. */
    private final Map<Integer, List<Item>> shieldCards = new HashMap<>();

    /**
     * What a module of a ship is, with what is in it. The cards of an energy shield raise what it takes in and how fast
     * it fills, by as much as on the ground; the card of a large ship puts other numbers in their place.
     */
    private ModuleKind module(Map<Identifier, ModuleKind> modules, BlockState state, BlockEntity kept) {
        ModuleKind kind = Upgrades.kind(modules, state);
        if (!(kind instanceof ModuleKind.Shield shield) || !(kept instanceof ShieldBlockEntity emitter)) {
            return kind;
        }
        Breathing breathing = Breathing.of(server);
        double capacity = (double) emitter.capacity(breathing) / Math.max(1, breathing.shieldCharge(0));
        double recharge = (double) emitter.recharge(breathing) / Math.max(1, breathing.shieldRecharge(0));
        Identifier large = BuiltInRegistries.BLOCK.getKey(state.getBlock()).withSuffix("/ship");
        if (cards(emitter).anyMatch(card -> card instanceof ShipShieldCard)
                && modules.get(large) instanceof ModuleKind.Shield ship) {
            // It sits where a capacity card would, so there is nothing else to raise the capacity by.
            shield = ship;
            capacity = 1;
        }
        return new ModuleKind.Shield(shield.capacity() * capacity, shield.recharge() * recharge,
                shield.power() * recharge);
    }

    private static Stream<Item> cards(ShieldBlockEntity emitter) {
        return IntStream.range(0, emitter.cards().getContainerSize())
                .mapToObj(slot -> emitter.cards().getItem(slot))
                .filter(stack -> !stack.isEmpty())
                .map(ItemStack::getItem);
    }

    /**
     * The block of an energy shield aboard, else null. Only those are asked for in the shipyard: asking reads its chunk.
     */
    private static BlockEntity shield(ServerLevel shipyard, ShipEntity ship, BlockPos at) {
        BlockState state = ship.blocks().get(at);
        return state != null && state.getBlock() instanceof ShieldBlock
                ? shipyard.getBlockEntity(plot(ship.ship()).offset(at)) : null;
    }

    /** The cards in the energy shields of a ship. */
    private static List<Item> held(ServerLevel shipyard, ShipRecords.Ship ship, ShipEntity entity) {
        return ship.fitted.stream()
                .map(at -> shield(shipyard, entity, at))
                .filter(kept -> kept instanceof ShieldBlockEntity)
                .flatMap(kept -> cards((ShieldBlockEntity) kept))
                .toList();
    }

    /** A card moved in the window of a shield changes no block, so the cards are compared with those last seen. */
    private void cardsMoved(ShipRecords.Ship ship, BlockPos at) {
        ShipEntity entity = awake.get(ship.id);
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        if (entity != null && shipyard != null && shield(shipyard, entity, at) != null
                && !held(shipyard, ship, entity).equals(shieldCards.get(ship.id))) {
            tune(ship, entity);
        }
    }

    /**
     * Tells the physics what the modules of a ship are now: with their cards, on or off as redstone has them, and how
     * fast the best of its engines may take it where it is.
     */
    private void tune(ShipRecords.Ship ship, ShipEntity entity) {
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        ShipWorld world = space(ship.dimension).world;
        var modules = ModuleData.cached(server);
        int best = 0;
        for (int i = 0; i < ship.fitted.size(); i++) {
            BlockPos at = ship.fitted.get(i);
            BlockState state = entity.blocks().get(at);
            ModuleKind kind = state == null ? null
                    : module(modules, state, shield(shipyard, entity, at));
            if (kind == null) {
                continue;
            }
            Direction facing = state.hasProperty(ModuleBlock.FACING) ? state.getValue(ModuleBlock.FACING)
                    : Direction.UP;
            world.fit(ship.id, i + 1, kind, at.getX(), at.getY(), at.getZ(), facing.get3DDataValue());
            if (kind instanceof ModuleKind.Engine) {
                best = Math.max(best, Upgrades.strength(state));
            }
            listen(ship, shipyard, at, state);
        }
        shieldCards.put(ship.id, held(shipyard, ship, entity));
        world.setTopSpeed(ship.id, speeds.limits().limit(ship.dimension.identifier().toString(),
                Content.weightless(ship.dimension), best));
    }

    /** The most an engine with a card of a tier takes a ship to in space, as the window of an engine says it. */
    public double spaceSpeed(int tier) {
        return speeds.limits().limit("astramundis:space", true, tier);
    }

    /** Switches the module of a block that listens to redstone, as the block and its wires now say. */
    private void listen(ShipRecords.Ship ship, ServerLevel shipyard, BlockPos local, BlockState state) {
        int module = ship.fitted.indexOf(local) + 1;
        if (module > 0 && state.hasProperty(Signal.PROPERTY)) {
            BlockPos at = plot(ship.id).offset(local);
            space(ship.dimension).world.setEnabled(ship.id, module,
                    state.getValue(Signal.PROPERTY).works(shipyard.hasNeighborSignal(at)));
        }
    }

    /**
     * Whether a window is still good. The game asks by where the block is, which for a ship is far away in the
     * shipyard; for the window of such a block it is asked here instead.
     */
    public static boolean stillValid(AbstractContainerMenu menu, Player player, BooleanSupplier otherwise) {
        if (!(player instanceof ServerPlayer one)) {
            return otherwise.getAsBoolean();
        }
        Shipyard yard = OPEN.get(one.level().getServer());
        Aboard.Open open = yard == null ? null : yard.opened.get(one.getUUID());
        if (open == null || open.menu() != menu) {
            return otherwise.getAsBoolean();
        }
        ShipRecords.Ship ship = yard.record(open.ship());
        ServerLevel shipyard = yard.server.getLevel(Content.SHIPYARD);
        if (ship == null || shipyard == null || !yard.awake.containsKey(open.ship())
                || !yard.within(one, open.ship(), open.cells().getFirst())) {
            return false;
        }
        for (int i = 0; i < open.cells().size(); i++) {
            BlockPos cell = open.cells().get(i);
            if (!ship.cells.contains(cell)
                    || shipyard.getBlockEntity(plot(open.ship()).offset(cell)) != open.kept().get(i)) {
                return false;
            }
        }
        return true;
    }

    /** Puts a cannon into weapon groups, or passes to the next group. */
    public void arm(int id, ShipGuns told) {
        ShipRecords.Ship ship = record(id);
        ShipEntity entity = awake.get(id);
        if (ship == null || entity == null) {
            return;
        }
        if (told.mask() == ShipGuns.NEXT) {
            ship.group = (ship.group + 1) % ShipGuns.GROUPS;
        } else {
            int at = ship.fitted.indexOf(told.at());
            if (at < 0) {
                return;
            }
            List<Integer> groups = new ArrayList<>(ship.fitted.size());
            for (int i = 0; i < ship.fitted.size(); i++) {
                groups.add(i == at ? told.mask() & (1 << ShipGuns.GROUPS) - 1 : groups(ship, i));
            }
            ship.groups = groups;
            listGuns(ship, entity);
        }
        records.setDirty();
        if (entity.pilot() instanceof ServerPlayer pilot) {
            network.accept(pilot, status(id));
        }
    }

    /** Called by the entry point of the loader when a client asks for the autopilot. */
    public static void auto(ServerPlayer player, ShipAuto asked) {
        Shipyard yard = of(player.level().getServer());
        int called = asked.what() == ShipAuto.RECALL
                ? Math.max(ShipCompass.ship(player.getMainHandItem()), ShipCompass.ship(player.getOffhandItem()))
                : player.getVehicle() instanceof ShipEntity ridden ? ridden.ship() : 0;
        // Stopping is always allowed.
        if (asked.what() != ShipAuto.STOP && yard.awake.get(called) != null
                && !yard.obeys(yard.awake.get(called), player)) {
            player.sendOverlayMessage(Component.translatable("astranavis.ship.helm_refused"));
            return;
        }
        if (asked.what() == ShipAuto.RECALL) {
            int id = called;
            player.sendOverlayMessage(Component.translatable("astranavis.auto." + yard.recall(id, player)));
        } else if (player.getVehicle() instanceof ShipEntity entity && entity.pilot() == player) {
            player.sendOverlayMessage(Component.translatable("astranavis.auto."
                    + (asked.what() == ShipAuto.STOP ? yard.stop(entity.ship()) : yard.cycle(entity.ship()))));
        }
    }

    /** Whether the property rules let the player give the helm of the ship orders. */
    private boolean obeys(ShipEntity ship, ServerPlayer player) {
        // Within the ship its helm is at the origin.
        BlockState helmState = ship.blocks().get(BlockPos.ZERO);
        return helmState == null
                || PlayerProperties.mayUse(player, new ItemStack(helmState.getBlock()));
    }

    /** Whether nothing stands where the blocks of the ship would be with its middle there. */
    private static boolean free(ServerLevel level, ShipEntity ship, Vec3 at, ShipWorld.Pose pose) {
        Quaterniond turned = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw());
        Vector3d point = new Vector3d();
        for (BlockPos cell : ship.blocks().keySet()) {
            turned.transform(point.set(cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5));
            BlockPos there = BlockPos.containing(at.x + point.x, at.y + point.y, at.z + point.z);
            if (!level.getBlockState(there).getCollisionShape(level, there).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Puts a beacon down for its owner. */
    public void mark(ServerLevel level, BlockPos pos, UUID owner) {
        records.beacons.removeIf(one -> one.dimension() == level.dimension() && one.pos().equals(pos));
        records.beacons.add(new ShipRecords.Beacon(level.dimension(), pos.immutable(), owner));
        records.setDirty();
    }

    /** Calls a ship to a beacon, for who owns both. Returns what to tell them. */
    public Component call(int id, ServerPlayer player, ServerLevel level, BlockPos pos) {
        boolean own = records.beacons.stream().anyMatch(one -> one.dimension() == level.dimension()
                && one.pos().equals(pos) && one.owner().equals(player.getUUID()));
        if (!own) {
            return Component.translatable("astranavis.beacon.not_yours");
        }
        if (awake.get(id) != null && !obeys(awake.get(id), player)) {
            return Component.translatable("astranavis.ship.helm_refused");
        }
        return Component.translatable("astranavis.auto." + recall(id, player, Vec3.atBottomCenterOf(pos.above())));
    }

    /** The nearest beacon of the owner within reach of a place; those that are gone are forgotten. */
    private BlockPos beacon(ServerLevel level, UUID owner, Vec3 near) {
        BlockPos found = null;
        for (var each = records.beacons.iterator(); each.hasNext(); ) {
            ShipRecords.Beacon one = each.next();
            if (one.dimension() != level.dimension() || !one.owner().equals(owner)) {
                continue;
            }
            double away = Math.hypot(one.pos().getX() - near.x, one.pos().getZ() - near.z);
            if (away > BEACON_REACH || found != null
                    && away >= Math.hypot(found.getX() - near.x, found.getZ() - near.z)) {
                continue;
            }
            if (level.getBlockState(one.pos()).getBlock() instanceof JumpBeaconBlock) {
                found = one.pos();
            } else {
                each.remove();
                records.setDirty();
            }
        }
        return found;
    }

    /** Takes the place of the limits of the file until it is given null; for tests. */
    public void allow(SpeedLimits.Profile profile) {
        allowed = profile;
    }

    private SpeedLimits.Profile profile() {
        return allowed != null ? allowed : speeds.limits().profile();
    }

    /** Brings a ship to a standstill, whatever it was doing, until it stands or its pilot steers again. */
    public String stop(int id) {
        if (!awake.containsKey(id)) {
            return "off";
        }
        autos.put(id, Autopilot.stop(physics));
        return "stop";
    }

    /**
     * One tick of braking, as the engines would push the other way round, in every direction. A ship without power or
     * engines cannot.
     */
    private boolean brake(int id, ShipWorld world) {
        return world.brake(id, BRAKES);
    }

    /** Puts who assembled a ship down as the one who may call it. */
    public void own(int id, UUID player) {
        ShipRecords.Ship ship = record(id);
        if (ship != null) {
            ship.owner = player;
            records.setDirty();
        }
    }

    /** A ship from before owners were kept belongs to the first who takes a compass at its helm. */
    public void claim(int id, UUID player) {
        ShipRecords.Ship ship = record(id);
        if (ship != null && ship.owner == null) {
            own(id, player);
        }
    }

    /** From steering to holding, to landing and back to steering. Returns what it is now. */
    public String cycle(int id) {
        ShipEntity entity = awake.get(id);
        if (entity == null) {
            return "off";
        }
        Autopilot now = autos.get(id);
        if (now == null) {
            autos.put(id, Autopilot.hold(physics, space(record(id).dimension).world.state(id).pose(),
                    Hull.yaw(entity.turning())));
            return "hold";
        }
        if (now.mode == Autopilot.Mode.HOLD) {
            now.mode = Autopilot.Mode.LAND;
            return "land";
        }
        autos.remove(id);
        return "off";
    }

    /** Sends a ship without a pilot to whoever calls it. Returns what comes of it. */
    public String recall(int id, ServerPlayer player) {
        return recall(id, player, player.position());
    }

    private String recall(int id, ServerPlayer player, Vec3 target) {
        ShipRecords.Ship ship = record(id);
        if (ship == null) {
            return "no_compass";
        }
        if (!player.getUUID().equals(ship.owner)) {
            return "not_yours";
        }
        if (ship.dimension != player.level().dimension()) {
            return "elsewhere";
        }
        ShipEntity entity = awake.get(id);
        if (entity != null && entity.pilot() != null) {
            return "flown";
        }
        // One ship at a time comes to a player.
        autos.entrySet().removeIf(other -> other.getValue().mode != Autopilot.Mode.HOLD
                && record(other.getKey()) != null && player.getUUID().equals(record(other.getKey()).owner)
                && (awake.get(other.getKey()) == null || awake.get(other.getKey()).pilot() == null));
        autos.put(id, Autopilot.come(physics, target, entity == null ? 0 : Hull.yaw(entity.turning())));
        return "coming";
    }

    /** The orders of a ship this tick: of its autopilot, unless its pilot takes over, else of the pilot. */
    private ShipWorld.Input orders(int id, ShipEntity entity) {
        ShipWorld.Input keys = entity.pilot() instanceof ServerPlayer ? orders(entity)
                : helm.getOrDefault(id, ShipWorld.Input.NONE);
        if (entity.pilot() instanceof ServerPlayer one && !obeys(entity, one)) {
            // Whoever the helm of a city no longer answers to can still bring it down.
            keys = new ShipWorld.Input(0, 0, Math.min(0, keys.vertical()), 0, false, false);
        }
        Autopilot auto = autos.get(id);
        if (auto == null) {
            return keys;
        }
        ShipRecords.Ship ship = record(id);
        ShipWorld world = space(ship.dimension).world;
        ShipWorld.Input flown = null;
        // Holding on with nobody left aboard would fly without end.
        boolean deserted = auto.mode == Autopilot.Mode.HOLD && entity.pilot() == null && records.aboard.values()
                .stream().noneMatch(one -> one.ship() == id && server.getPlayerList().getPlayer(one.player()) != null);
        if (!deserted && !auto.takenOver(keys)) {
            ShipWorld.Report report = world.report(id);
            double brakes = Math.clamp(report.drive() / Math.max(1, report.mass()), 0.5, 15);
            flown = auto.steer(server.getLevel(ship.dimension), world.state(id).pose(),
                    world.bounds(id).orElseThrow(), Hull.yaw(entity.turning()), brakes);
        }
        if (flown == null) {
            autos.remove(id);
            if (entity.pilot() instanceof ServerPlayer pilot) {
                // Braking ends by itself only when the ship stands; a key pressed takes over like from an autopilot.
                pilot.sendOverlayMessage(Component.translatable(auto.mode == Autopilot.Mode.STOP && keys.forward() == 0
                        && keys.turn() == 0 && keys.vertical() == 0 ? "astranavis.auto.stopped" : "astranavis.auto.off"));
            }
            return keys;
        }
        if (auto.mode == Autopilot.Mode.STOP && !brake(id, world)) {
            autos.remove(id);
            if (entity.pilot() instanceof ServerPlayer pilot) {
                pilot.sendOverlayMessage(Component.translatable("astranavis.auto.powerless"));
            }
            return keys;
        }
        // Less than a full order: an autopilot climbs and sinks at the plain rate, which it is made for.
        return new ShipWorld.Input(flown.forward(), 0, Math.clamp(flown.vertical(), -0.99, 0.99), flown.turn(),
                keys.fire(), keys.travel());
    }

    /** A cannon without its ammunition aboard is not to shoot, and takes no power and no recoil for trying. */
    private void load(ShipRecords.Ship ship, ShipEntity entity, ShipWorld world) {
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        Boolean rockets = null;
        Boolean bullets = null;
        Set<BlockPos> turrets = null;
        for (int i = 0; i < ship.fitted.size(); i++) {
            BlockState state = entity.blocks().get(ship.fitted.get(i));
            if (state == null) {
                continue;
            }
            if (!isCannon(state)) {
                continue;
            }
            turrets = turrets != null ? turrets : turretCells(ship);
            if (turrets.contains(ship.fitted.get(i))) {
                world.setEnabled(ship.id, i + 1, false);
            } else if (bulletCannon(state)) {
                bullets = bullets != null ? bullets
                        : Guns.ammunition(shipyard, plot(ship.id), ship.cells, true) != null;
                world.setEnabled(ship.id, i + 1, bullets && (groups(ship, i) & 1 << ship.group) != 0);
            } else {
                rockets = rockets != null ? rockets
                        : Guns.ammunition(shipyard, plot(ship.id), ship.cells, false) != null;
                world.setEnabled(ship.id, i + 1, rockets && (groups(ship, i) & 1 << ship.group) != 0);
            }
        }
    }

    private static double event(ShipWorld.Event shot, int axis) {
        return axis == 0 ? shot.dx() : axis == 1 ? shot.dy() : shot.dz();
    }

    private void knockOut(ServerLevel level, ShipRecords.Ship ship, java.util.Collection<BlockPos> gone) {
        int id = ship.id;
        ShipEntity entity = awake.get(id);
        ServerLevel shipyard = server.getLevel(Content.SHIPYARD);
        if (shipyard == null) {
            return;
        }
        ShipWorld world = space(ship.dimension).world;
        cushions.knockOut(entity, ship, Set.copyOf(gone));
        for (BlockPos local : gone) {
            spill(level, BlockPos.containing(entity.toWorld(Vec3.atCenterOf(local),
                    entity.position(), entity.turning())), shipyard, plot(id).offset(local));
            world.removeBlock(id, local.getX(), local.getY(), local.getZ());
        }
        world.rebuild(id);
        ship.cells = ship.cells.stream().filter(cell -> !gone.contains(cell)).toList();
        entity.parts(entity.parts().stream().filter(part -> !gone.contains(part.at())).toList());
        // The best engine may be among what is gone.
        tune(ship, entity);
        holders.put(id, holders(ship, entity.parts()));
        inlets.put(id, inlets(id, entity.parts()));
        keep(ship, world);
        ShipBlocks told = ShipBlocks.gone(entity.getId(), gone.stream()
                .map(local -> new ShipBlocks.Part(local, Blocks.AIR.defaultBlockState())).toList());
        for (ServerPlayer player : level.players()) {
            network.accept(player, told);
        }
        listGuns(ship, entity);
    }

    /** A travel drive has no destination of its own: space is where Astra Mundis takes those who climb high enough. */
    private void travel(int id) {
        ShipEntity entity = awake.get(id);
        if (entity != null && entity.pilot() instanceof ServerPlayer pilot) {
            pilot.sendOverlayMessage(Component.translatable("astranavis.ship.no_destination"));
        }
    }

    /**
     * Moves a ship with everyone aboard to a dimension, so that the given player ends at the given place. It keeps its
     * way and speed, once the pilot sits again.
     */
    public boolean move(int id, ServerPlayer player, ServerLevel level, Vec3 at) {
        // One step of one tick: the ship is in one dimension or the other in whatever is saved.
        ShipRecords.Ship ship = record(id);
        ShipEntity old = awake.get(id);
        if (ship == null || old == null || ship.dimension == level.dimension()
                || ticks < stuck.getOrDefault(id, 0L)) {
            return false;
        }
        if (!obeys(old, player)) {
            player.sendOverlayMessage(Component.translatable("astranavis.ship.helm_refused"));
            stuck.put(id, ticks + 100L);
            return false;
        }
        ShipWorld from = space(ship.dimension).world;
        ShipWorld.Pose pose = from.state(id).pose();
        var box = from.bounds(id).orElseThrow();
        Vec3 shift = at.subtract(player.position());
        // Above the build limit is fine, as ships fly there; below the floor of the world is not.
        double y = Math.max(level.getMinY() + pose.y() - box.minY() + 1, pose.y() + shift.y);
        shift = new Vec3(shift.x, y - pose.y(), shift.z);
        long reserve = profile().travelReserve();
        if (from.state(id).energy() * EnergyInterfaceBlockEntity.PER_SHIP_UNIT < reserve) {
            player.sendOverlayMessage(Component.translatable("astranavis.travel.reserve", reserve));
            stuck.put(id, ticks + 100L);
            return false;
        }
        // A beacon of the owner nearby is where the ship arrives.
        BlockPos beacon = ship.owner == null ? null : beacon(level, ship.owner, at);
        if (beacon != null) {
            y = beacon.getY() + 2 + pose.y() - box.minY();
            shift = new Vec3(beacon.getX() + 0.5 - pose.x(), y - pose.y(), beacon.getZ() + 0.5 - pose.z());
        }
        // Not into what stands there: higher up, where there is room.
        double lift = 0;
        while (!free(level, old, new Vec3(pose.x() + shift.x, y + lift, pose.z() + shift.z), pose)) {
            lift += 8;
            if (lift > 256) {
                player.sendOverlayMessage(Component.translatable("astranavis.travel.no_room"));
                stuck.put(id, ticks + 100L);
                return false;
            }
        }
        y += lift;
        shift = new Vec3(shift.x, y - pose.y(), shift.z);
        byte[] state = from.save(id);
        ShipWorld target = space(level.dimension()).world;
        if (!target.load(id, state)) {
            return false;
        }
        target.setPose(id, new ShipWorld.Pose(pose.x() + shift.x, y, pose.z() + shift.z,
                pose.qx(), pose.qy(), pose.qz(), pose.qw(), 0, 0, 0, 0, 0, 0));
        for (int x = Mth.floor(box.minX() + shift.x - AHEAD) >> 4; x <= Mth.floor(box.maxX() + shift.x + AHEAD) >> 4; x++) {
            for (int z = Mth.floor(box.minZ() + shift.z - AHEAD) >> 4; z <= Mth.floor(box.maxZ() + shift.z + AHEAD) >> 4; z++) {
                level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(x, z), 2);
                level.getChunk(x, z);
            }
        }
        // Who sits or stands on it comes along, to the same place aboard.
        Entity pilot = old.pilot();
        List<ServerPlayer> aboard = server.getPlayerList().getPlayers().stream()
                .filter(one -> one == pilot
                        || one.level() == old.level() && old.over(old.toShip(one.position())))
                .toList();
        if (pilot != null) {
            pilot.stopRiding();
        }
        List<Entity> others = others(old);
        turrets.release(id);
        from.removeShip(id);
        cushions.clear(id);
        old.discard();
        ship.dimension = level.dimension();
        keep(ship, target);
        awake.put(id, spawn(level, ship, target.state(id)));
        held.putIfAbsent(id, new Held(pose, ticks));
        for (Entity other : others) {
            other.teleportTo(level, other.getX() + shift.x, other.getY() + shift.y + 0.1, other.getZ() + shift.z,
                    Set.of(), other.getYRot(), other.getXRot(), true);
        }
        for (ServerPlayer one : aboard) {
            one.teleportTo(level, one.getX() + shift.x, one.getY() + shift.y + 0.1, one.getZ() + shift.z, Set.of(),
                    one.getYRot(), one.getXRot(), true);
            if (one == pilot) {
                arriving.put(one.getUUID(), new Arrival(id, ticks));
            }
        }
        return true;
    }

    /** Puts back, standing still, the ships whose step a shield does not let through. */
    private void stopAtShields(ServerLevel level, ShipWorld world, Map<Integer, ShipWorld.Pose> were) {
        were.forEach((id, was) -> {
            if (level != null && walls.stops(level, record(id), was, world.state(id).pose())) {
                world.setPose(id, new ShipWorld.Pose(was.x(), was.y(), was.z(), was.qx(), was.qy(), was.qz(), was.qw(),
                        0, 0, 0, 0, 0, 0));
            }
        });
    }

    /** Gives moved ships their speed back. */
    private void release() {
        held.entrySet().removeIf(entry -> {
            int id = entry.getKey();
            if (ticks - entry.getValue().since() < 20
                    || arriving.values().stream().anyMatch(arrival -> arrival.ship() == id)) {
                return false;
            }
            ShipRecords.Ship ship = record(id);
            if (ship != null && awake.containsKey(id)) {
                ShipWorld world = space(ship.dimension).world;
                ShipWorld.Pose now = world.state(id).pose();
                ShipWorld.Pose was = entry.getValue().speed();
                world.setPose(id, new ShipWorld.Pose(now.x(), now.y(), now.z(), now.qx(), now.qy(), now.qz(), now.qw(),
                        was.vx(), was.vy(), was.vz(), was.spinX(), was.spinY(), was.spinZ()));
            }
            return true;
        });
    }

    public void limitSpeed(ResourceKey<Level> dimension, double blocksPerSecond) {
        limits.put(dimension, blocksPerSecond);
    }

    /** Takes what is over the limit off the speed of ships. */
    private void slow() {
        for (ShipRecords.Ship ship : records.ships) {
            Double limit = limits.get(ship.dimension);
            if (limit == null || !awake.containsKey(ship.id)) {
                continue;
            }
            space(ship.dimension).world.limitSpeed(ship.id, limit);
        }
    }

    /** Ships left in the space this mod once had move to the one of Astra Mundis, or home. */
    private void rehome() {
        for (ShipRecords.Ship ship : records.ships) {
            if (ship.dimension.identifier().equals(Content.id("space"))) {
                ResourceKey<Level> space = ResourceKey.create(Registries.DIMENSION,
                        Identifier.fromNamespaceAndPath("astramundis", "space"));
                ship.dimension = server.getLevel(space) != null ? space : Level.OVERWORLD;
                records.setDirty();
            }
        }
    }

    /** The ship a player sits or stands on, or null. */
    public Integer aboard(ServerPlayer player) {
        for (Map.Entry<Integer, ShipEntity> entry : awake.entrySet()) {
            ShipEntity ship = entry.getValue();
            if (ship.level() == player.level()
                    && (player.getVehicle() == ship || ship.over(ship.toShip(player.position())))) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** Whose place counts for a ship: the pilot's, or that of one of those standing on it. */
    public ServerPlayer captain(int id) {
        ShipEntity ship = awake.get(id);
        if (ship == null) {
            return null;
        }
        if (ship.pilot() instanceof ServerPlayer pilot) {
            return pilot;
        }
        return server.getPlayerList().getPlayers().stream()
                .filter(player -> Integer.valueOf(id).equals(aboard(player)))
                .min(java.util.Comparator.comparing(ServerPlayer::getUUID))
                .orElse(null);
    }

    /** Seats pilots at the helm again, a little after they arrived, when their client knows the ship. */
    private void arrive() {
        arriving.entrySet().removeIf(entry -> {
            Arrival arrival = entry.getValue();
            if (ticks - arrival.since() < 20) {
                return false;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            ShipEntity ship = awake.get(arrival.ship());
            boolean seated = player != null && ship != null && player.level() == ship.level()
                    && player.startRiding(ship);
            return seated || player == null || ticks - arrival.since() > 200;
        });
    }

    /** Keeps the latest state of the ships in what is saved. */
    private void remember() {
        for (ShipRecords.Ship ship : records.ships) {
            if (awake.containsKey(ship.id)) {
                keep(ship, space(ship.dimension).world);
            }
        }
    }

    private static boolean loaded(ServerLevel level, double minX, double minZ, double maxX, double maxZ) {
        for (int x = Mth.floor(minX - MARGIN) >> 4; x <= Mth.floor(maxX + MARGIN) >> 4; x++) {
            for (int z = Mth.floor(minZ - MARGIN) >> 4; z <= Mth.floor(maxZ + MARGIN) >> 4; z++) {
                if (!level.hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Wakes the ships whose surroundings are loaded and puts the others to rest, where they stay. */
    private void wake() {
        for (ShipRecords.Ship ship : records.ships) {
            ServerLevel level = server.getLevel(ship.dimension);
            if (level == null) {
                continue;
            }
            Space space = space(ship.dimension);
            boolean is = awake.containsKey(ship.id);
            if (!is) {
                // Reading a ship back to see where it is costs; once a second is soon enough.
                if (ticks % 20 != 1) {
                    continue;
                }
                // A big ship is not read back only to learn that its surroundings are still away.
                List<Double> around = ship.around;
                if (around.size() == 4 && !loaded(level, around.get(0), around.get(1), around.get(2), around.get(3))) {
                    continue;
                }
                if (!space.world.load(ship.id, ship.state)) {
                    continue;
                }
                var box = space.world.bounds(ship.id).orElse(null);
                if (box == null || !loaded(level, box.minX(), box.minZ(), box.maxX(), box.maxZ())) {
                    if (box != null) {
                        ship.around = List.of(box.minX(), box.minZ(), box.maxX(), box.maxZ());
                        records.setDirty();
                    }
                    space.world.removeShip(ship.id);
                    continue;
                }
                awake.put(ship.id, spawn(level, ship, space.world.state(ship.id)));
                continue;
            }
            var box = space.world.bounds(ship.id).orElseThrow();
            ServerPlayer pilot = server.getPlayerList().getPlayer(pilots.getOrDefault(ship.id, NOBODY));
            if (pilot != null && pilot.getVehicle() == awake.get(ship.id)) {
                // Faster than the tickets of hold(): the ground is brought in under them.
                if (!loaded(level, box.minX(), box.minZ(), box.maxX(), box.maxZ())) {
                    for (int x = Mth.floor(box.minX()) >> 4; x <= Mth.floor(box.maxX()) >> 4; x++) {
                        for (int z = Mth.floor(box.minZ()) >> 4; z <= Mth.floor(box.maxZ()) >> 4; z++) {
                            level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(x, z), 2);
                            level.getChunk(x, z);
                        }
                    }
                }
            }
            if (!loaded(level, box.minX(), box.minZ(), box.maxX(), box.maxZ())) {
                keep(ship, space.world);
                turrets.release(ship.id);
                space.world.removeShip(ship.id);
                cushions.clear(ship.id);
                ShipEntity entity = awake.remove(ship.id);
                entity.discard();
            } else if (awake.get(ship.id).isRemoved()) {
                awake.put(ship.id, spawn(level, ship, space.world.state(ship.id)));
                UUID was = pilots.remove(ship.id);
                if (was != null) {
                    arriving.put(was, new Arrival(ship.id, ticks));
                }
            }
        }
    }

    /** Gives the physics the blocks ships could hit this tick. */
    private void ground(ResourceKey<Level> dimension, Space space) {
        ServerLevel level = server.getLevel(dimension);
        Long2ObjectMap<AABB> near = new Long2ObjectOpenHashMap<>();
        for (ShipRecords.Ship ship : records.ships) {
            if (ship.dimension != dimension || !awake.containsKey(ship.id)) {
                continue;
            }
            var box = space.world.bounds(ship.id).orElseThrow();
            var motion = space.world.state(ship.id).pose();
            int reach = 1 + Mth.ceil(Math.max(Math.abs(motion.vx()), Math.max(Math.abs(motion.vy()),
                    Math.abs(motion.vz()))) / 20);
            int low = Math.max(level.getMinY(), Mth.floor(box.minY()) - reach);
            int high = Math.min(level.getMaxY(), Mth.floor(box.maxY()) + reach);
            if (low > high) {
                // All of it is above or below the world.
                continue;
            }
            around(level, new BoundingBox(Mth.floor(box.minX()) - reach, low, Mth.floor(box.minZ()) - reach,
                    Mth.floor(box.maxX()) + reach, high, Mth.floor(box.maxZ()) + reach), near);
        }
        // Only what changed is told, a big ship over the ground has a lot of it below.
        near.long2ObjectEntrySet().forEach(entry -> {
            AABB solid = entry.getValue();
            if (!solid.equals(space.ground.get(entry.getLongKey()))) {
                space.world.addTerrain(entry.getLongKey(), solid.minX, solid.minY, solid.minZ,
                        solid.maxX, solid.maxY, solid.maxZ);
            }
        });
        space.ground.keySet().forEach((long key) -> {
            if (!near.containsKey(key)) {
                space.world.removeTerrain(key);
            }
        });
        space.ground = near;
    }

    /** The solid blocks in a box that have an open side. Sections of nothing but air are passed over whole. */
    private static void around(ServerLevel level, BoundingBox box, Long2ObjectMap<AABB> into) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int cy = box.minY() >> 4; cy <= box.maxY() >> 4; cy++) {
                    if (chunk.getSection(level.getSectionIndexFromSectionY(cy)).hasOnlyAir()) {
                        continue;
                    }
                    for (int x = Math.max(box.minX(), cx << 4); x <= Math.min(box.maxX(), (cx << 4) + 15); x++) {
                        for (int y = Math.max(box.minY(), cy << 4); y <= Math.min(box.maxY(), (cy << 4) + 15); y++) {
                            for (int z = Math.max(box.minZ(), cz << 4); z <= Math.min(box.maxZ(), (cz << 4) + 15); z++) {
                                pos.set(x, y, z);
                                BlockState state = level.getBlockState(pos);
                                if (state.isAir()) {
                                    continue;
                                }
                                VoxelShape shape = state.getCollisionShape(level, pos);
                                if (!shape.isEmpty() && !buried(level, pos)) {
                                    into.put(pos.asLong(), shape.bounds().move(x, y, z));
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean buried(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            side.setWithOffset(pos, direction);
            if (!level.getBlockState(side).isCollisionShapeFullBlock(level, side)) {
                return false;
            }
        }
        return true;
    }

    /** Called by the loader when a player's client tells which of the mod's keys they hold. */
    public static void keys(ServerPlayer player, ShipKeys keys) {
        of(player.level().getServer()).pressed.put(player.getUUID(), keys);
    }

    public ShipKeys keys(java.util.UUID player) {
        return pressed.getOrDefault(player, ShipKeys.NONE);
    }

    /** The orders of whoever sits at the helm: forward and back, turn left and right, jump up, sprint down; fire and travel have keys of their own. */
    private ShipWorld.Input orders(ShipEntity entity) {
        Entity rider = entity.pilot();
        if (!(rider instanceof ServerPlayer pilot)) {
            return ShipWorld.Input.NONE;
        }
        Input keys = pilot.getLastClientInput();
        return new ShipWorld.Input((keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0), 0,
                (keys.jump() ? 1 : 0) - (keys.sprint() ? 1 : 0), (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0),
                keys(pilot.getUUID()).fire(), keys(pilot.getUUID()).travel());
    }

    private void tick() {
        detonate();
        if (records.ships.isEmpty() && records.aboard.isEmpty()) {
            return;
        }
        ticks++;
        if (ticks % 20 == 0) {
            hold();
        }
        if (ticks % 5 == 0) {
            watch();
        }
        // A changed file of speeds takes hold in flight.
        if (ticks % 100 == 0 && speeds.look()) {
            awake.forEach((id, entity) -> tune(record(id), entity));
        }
        wake();
        List<Integer> travelling = new ArrayList<>();
        List<Map.Entry<ResourceKey<Level>, ShipWorld.Event>> shots = new ArrayList<>();
        List<ShipWorld.Event> impacts = new ArrayList<>();
        for (Map.Entry<ResourceKey<Level>, Space> entry : spaces.entrySet()) {
            Space space = entry.getValue();
            ground(entry.getKey(), space);
            Map<Integer, ShipWorld.Pose> were = new HashMap<>();
            awake.forEach((id, entity) -> {
                if (record(id).dimension == entry.getKey()) {
                    ShipWorld.Input asked = orders(id, entity);
                    given.put(id, asked);
                    charge(id, space.world);
                    if (asked.fire()) {
                        load(record(id), entity, space.world);
                    }
                    space.world.setInput(id, asked);
                    were.put(id, space.world.state(id).pose());
                }
            });
            for (ShipWorld.Event event : space.world.tick()) {
                if (event.type() == ShipWorld.EventType.TRAVEL) {
                    travelling.add(event.ship());
                } else if (event.type() == ShipWorld.EventType.FIRE) {
                    shots.add(Map.entry(entry.getKey(), event));
                } else if (event.type() == ShipWorld.EventType.IMPACT) {
                    impacts.add(event);
                }
            }
            stopAtShields(server.getLevel(entry.getKey()), space.world, were);
        }
        // After the loop: going somewhere may open the physics of another dimension.
        shots.forEach(shot -> shoot(shot.getKey(), shot.getValue()));
        impacts.forEach(this::crash);
        guns.tick();
        travelling.forEach(this::travel);
        arrive();
        release();
        slow();
        fallen();
        if (ticks % 20 == 0) {
            server.getPlayerList().getPlayers().forEach(player -> ShipCompass.tell(this, player));
        }
        if (ticks % 10 == 0) {
            awake.forEach((id, entity) -> {
                if (entity.pilot() instanceof ServerPlayer pilot) {
                    network.accept(pilot, status(id));
                }
            });
            // Who only stands on a ship reads about it too.
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.getVehicle() instanceof ShipEntity) {
                    continue;
                }
                awake.keySet().stream()
                        .filter(id -> awake.get(id).level() == player.level() && standing(id, player) != null)
                        .findFirst().ifPresent(id -> network.accept(player, status(id)));
            }
        }
        // A copy, as a shot may be the end of a ship.
        List.copyOf(awake.entrySet()).forEach(one -> {
            int id = one.getKey();
            ShipEntity entity = one.getValue();
            if (awake.get(id) != entity) {
                return;
            }
            place(entity, space(record(id).dimension).world.state(id).pose());
            ArrayDeque<Past> was = history.computeIfAbsent(id, key -> new ArrayDeque<>());
            Past before = was.peekFirst();
            if (before != null) {
                carry(entity, before);
                shields(entity, entity.position().subtract(before.origin()));
            } else {
                shields(entity, Vec3.ZERO);
            }
            if (awake.get(id) != entity) {
                return;
            }
            hold.tick(entity);
            was.addFirst(new Past(entity.position(), entity.turning()));
            while (was.size() > MOST_LAG + 1) {
                was.removeLast();
            }
            // Now, and not when the entity ticks: a fast ship may stand where entities do not tick yet, and the
            // pilot has to get there for them to start.
            turrets.tick(entity, record(id), server.getLevel(Content.SHIPYARD), plot(id),
                    space(record(id).dimension).world, ticks);
            entity.getPassengers().forEach(entity::positionRider);
            entity.getPassengers().forEach(seat -> seat.getPassengers().forEach(seat::positionRider));
            show(id, entity);
            if (cushions.tick(entity, record(id))) {
                records.setDirty();
            }
            if (entity.pilot() instanceof ServerPlayer pilot) {
                pilots.put(id, pilot.getUUID());
            } else if (!entity.isRemoved()) {
                pilots.remove(id);
            }
        });
        // Standing on a ship looks like floating to the server, which does not know its blocks.
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            awake.forEach((id, entity) -> {
                if (entity.level() == player.level() && standing(id, player) != null) {
                    player.connection.resetFlyingTicks();
                }
            });
        }
        passengers();
        if (ticks % 20 == 0) {
            remember();
        }
    }
}
