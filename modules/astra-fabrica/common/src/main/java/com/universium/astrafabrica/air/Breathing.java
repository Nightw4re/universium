package com.universium.astrafabrica.air;

import com.universium.astrafabrica.suit.Suits;
import org.jspecify.annotations.Nullable;
import com.google.gson.JsonParser;
import com.universium.astrafabrica.block.AirBlock;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.core.Load;
import com.universium.astrafabrica.core.Rooms;
import com.universium.astrafabrica.AstraFabrica;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where there is air to breathe and where it is cold. {@code config/astrafabrica.json} says it for dimensions and biomes,
 * a biome before its dimension. Data may list airless dimensions too: {@code data/<mod>/airless/*.json} with a list
 * under {@code dimensions}. Everywhere else has air and is not cold. Air held by a generator or a shield, or given by an
 * {@link AirSupply}, is also warm. Used from the server thread only.
 */
public final class Breathing {
    /** How long a player lasts without air before it hurts, in ticks: as long as under water. */
    public static final int BREATH = 300;
    private static final Logger LOG = LoggerFactory.getLogger(AstraFabrica.MOD_ID);
    private static final int REREAD = 200;

    private static final Map<MinecraftServer, Breathing> OPEN = new HashMap<>();
    private static final List<AirSupply> OTHERS = new ArrayList<>();

    /** Air held by a block standing in the world: the cells of a sealed room, or a ball around it. */
    private record Source(Set<Long> room, double radius, long until) {
    }

    private final MinecraftServer server;
    private final Map<GlobalPos, Source> sources = new HashMap<>();
    /** The air left and the frost gathered by who is out in it; the game gives back both between our turns. */
    private final Map<UUID, Integer> breath = new HashMap<>();
    private final Map<UUID, Integer> frost = new HashMap<>();
    private final Climate climate = new Climate();
    private final Set<String> airless = new HashSet<>();
    private final Set<String> vacuum = new HashSet<>();
    private Holders holders = new Holders(Map.of(), Set.of());
    private long read = Long.MIN_VALUE;

    private Breathing(MinecraftServer server) {
        this.server = server;
    }

    /** For another mod whose things hold air; called once, when it starts. */
    public static void supply(AirSupply air) {
        OTHERS.add(air);
    }

    public static Breathing of(MinecraftServer server) {
        return OPEN.computeIfAbsent(server, Breathing::new);
    }

    /** Called by the loader after every server tick. */
    public static void tick(MinecraftServer server) {
        Breathing breathing = of(server);
        if (server.getTickCount() % AirBlock.PERIOD == 0) {
            breathing.forget();
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isCreative() && !player.isSpectator() && player.isAlive()) {
                breathing.breathe(player);
            } else {
                breathing.breath.remove(player.getUUID());
                breathing.frost.remove(player.getUUID());
            }
        }
    }

    /** Called by the loader when the server is gone. */
    public static void stopped(MinecraftServer server) {
        OPEN.remove(server);
    }

    /** Drops the air of holders that did not look again: broken, or no longer loaded. */
    private void forget() {
        sources.entrySet().removeIf(entry -> {
            ServerLevel level = server.getLevel(entry.getKey().dimension());
            return level == null || entry.getValue().until() < level.getGameTime();
        });
    }

    /** How many blocks the holder at this place held air in when it last looked. */
    public long held(ServerLevel level, BlockPos pos) {
        Source source = sources.get(GlobalPos.of(level.dimension(), pos));
        return source == null ? 0 : source.radius() > 0 ? Load.surface(source.radius()) : source.room().size();
    }

    /** Whether a holder at this place has air out. */
    public boolean holds(ServerLevel level, BlockPos pos) {
        return sources.containsKey(GlobalPos.of(level.dimension(), pos));
    }

    private void refresh() {
        long now = server.overworld().getGameTime();
        if (read != Long.MIN_VALUE && now - read < REREAD) {
            return;
        }
        read = now;
        reread();
        holders = Holders.read(server);
        airless.clear();
        vacuum.clear();
        server.getResourceManager().listResources("airless", id -> id.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    try (Reader reader = resource.openAsReader()) {
                        var list = JsonParser.parseReader(reader).getAsJsonObject();
                        list.getAsJsonArray("dimensions").forEach(entry -> airless.add(entry.getAsString()));
                        if (list.has("vacuum")) {
                            list.getAsJsonArray("vacuum").forEach(entry -> vacuum.add(entry.getAsString()));
                        }
                    } catch (IOException | RuntimeException e) {
                        throw new IllegalStateException("Wrong list of airless dimensions " + file, e);
                    }
                });
    }

    /** How many blocks a group of a motion controller may hold, as the settings say. */
    public int largestGroup() {
        refresh();
        return climate.largestGroup();
    }

    /** How many blocks a group may be moved, as the settings say. */
    public int largestMove() {
        refresh();
        return climate.largestMove();
    }

    /** Seconds an energy shield stays down after it ran out of power, as the settings say. */
    public int shieldCooldown() {
        refresh();
        return climate.shieldCooldown();
    }

    /** What a shield with this many capacity cards takes in before it goes down, as the settings say. */
    public long shieldCharge(int cards) {
        refresh();
        return climate.charge(cards);
    }

    /** FE a shield with this many recharge cards takes into its charge each tick, as the settings say. */
    public long shieldRecharge(int cards) {
        refresh();
        return climate.recharge(cards);
    }

    /** Reads the config file now, and not only at the next look. */
    public void reread() {
        Path config = server.getServerDirectory().resolve("config");
        Path file = config.resolve("astrafabrica.json");
        // These settings used to be Astra Navis's; what was set there stays.
        Path old = config.resolve("astranavis.json");
        if (Files.notExists(file) && Files.exists(old)) {
            try {
                Files.copy(old, file);
            } catch (IOException e) {
                LOG.error("Cannot copy {} to {}", old, file, e);
            }
        }
        climate.read(file);
    }

    private static String biome(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().map(key -> key.identifier().toString()).orElse("");
    }

    /** Whether the place itself has no air. */
    public boolean airless(ServerLevel level, BlockPos pos) {
        refresh();
        String dimension = level.dimension().identifier().toString();
        Boolean air = climate.biome(biome(level, pos)).air();
        if (air == null) {
            air = climate.dimension(dimension).air();
        }
        return air == null ? airless.contains(dimension) : !air;
    }

    /** Whether the place without air is a vacuum too. */
    public boolean vacuum(ServerLevel level, BlockPos pos) {
        refresh();
        String dimension = level.dimension().identifier().toString();
        Boolean says = climate.biome(biome(level, pos)).vacuum();
        if (says == null) {
            says = climate.dimension(dimension).vacuum();
        }
        return says == null ? vacuum.contains(dimension) : says;
    }

    /** Whether the place itself is cold enough to freeze. */
    public boolean cold(ServerLevel level, BlockPos pos) {
        refresh();
        Boolean cold = climate.biome(biome(level, pos)).cold();
        if (cold == null) {
            cold = climate.dimension(level.dimension().identifier().toString()).cold();
        }
        return cold != null && cold;
    }

    /** FE one block of a shield or of held air costs each tick, as the settings say. */
    public double perBlock() {
        refresh();
        return climate.perBlock();
    }

    /** FE a shield pays for each block it spares from a blast, as the settings say. */
    public double perBlast() {
        refresh();
        return climate.perBlast();
    }

    /** What stands beside a place to feed it: what the energy interfaces hold, and whether something feeds for free. */
    public record Supply(long stored, long capacity, boolean endless) {
        /** Whether any power is there at all. */
        public boolean any() {
            return endless || stored > 0;
        }
    }

    public Supply supply(ServerLevel level, BlockPos pos) {
        refresh();
        long stored = 0;
        long capacity = 0;
        boolean endless = false;
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (!level.isLoaded(beside)) {
                continue;
            }
            if (level.getBlockEntity(beside) instanceof EnergyInterfaceBlockEntity port) {
                stored += port.stored();
                capacity += EnergyInterfaceBlockEntity.CAPACITY;
            } else {
                endless |= holders.sources().contains(
                        BuiltInRegistries.BLOCK.getKey(level.getBlockState(beside).getBlock()));
            }
        }
        return new Supply(stored, capacity, endless);
    }

    /** Takes the energy of one shot of a cannon, from what stands beside a place; false when there is not enough. */
    public boolean shoot(ServerLevel level, BlockPos beside, int units) {
        return draw(level, beside, (long) units * EnergyInterfaceBlockEntity.PER_SHIP_UNIT);
    }

    /**
     * Takes FE from the energy interfaces beside a place, all of them together; false, and nothing taken, when there is
     * not that much. A free source beside it pays anything.
     */
    public boolean draw(ServerLevel level, BlockPos pos, long cost) {
        Supply there = supply(level, pos);
        if (there.endless()) {
            return true;
        }
        if (there.capacity() == 0 || there.stored() < cost) {
            return false;
        }
        long left = cost;
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (left > 0 && level.isLoaded(beside)
                    && level.getBlockEntity(beside) instanceof EnergyInterfaceBlockEntity port) {
                long taken = Math.min(left, port.stored());
                port.store(port.stored() - taken);
                left -= taken;
            }
        }
        return true;
    }

    /** Whether the block fills rooms, as an oxygen generator does, and holds no ball. */
    public boolean fills(ServerLevel level, BlockState state) {
        refresh();
        Holders.Holder holder = holders.air().get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        return holder != null && holder.volume() > 0;
    }

    /** What a block that holds air did when it last looked. */
    public record Looked(boolean powered, long blocks, long cost) {
    }

    private static final Looked OFF = new Looked(false, 0, 0);

    /** A block that holds air looks around again, or gives up when it is switched off or no power reaches it. */
    public Looked look(ServerLevel level, BlockPos pos, BlockState state) {
        refresh();
        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        Holders.Holder holder = holders.air().get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (holder == null || !state.getValue(Signal.PROPERTY).works(level.hasNeighborSignal(pos))) {
            sources.remove(key);
            return OFF;
        }
        // It looks again before this runs out.
        long until = level.getGameTime() + 60;
        Set<Long> room = new HashSet<>();
        long blocks;
        if (holder.volume() > 0) {
            Rooms.sealed(pos.getX(), pos.getY(), pos.getZ(), (int) holder.volume(), (x, y, z) -> {
                BlockPos at = new BlockPos(x, y, z);
                return level.isLoaded(at) && !level.isOutsideBuildHeight(at)
                        && !level.getBlockState(at).isCollisionShapeFullBlock(level, at);
            }).forEach(cell -> room.add(BlockPos.asLong(cell.x(), cell.y(), cell.z())));
            blocks = room.size();
        } else {
            blocks = Load.surface(holder.radius());
        }
        long cost = Load.passive(blocks, AirBlock.PERIOD, climate.perBlock());
        boolean powered = supply(level, pos).any() && draw(level, pos, cost);
        if (powered) {
            sources.put(key, new Source(room, holder.volume() > 0 ? 0 : holder.radius(), until));
        } else {
            sources.remove(key);
        }
        return new Looked(powered, blocks, cost);
    }

    /** Whether a generator, a shield or another mod holds air at the point. Astra Mundis asks this by name. */
    public boolean holdsAir(ServerLevel level, Vec3 at) {
        return room(level, at) || bubble(level, at);
    }

    /** Whether a ball of air, which keeps water away from a breath too, covers the point. */
    private boolean bubble(ServerLevel level, Vec3 at) {
        for (Map.Entry<GlobalPos, Source> entry : sources.entrySet()) {
            Source source = entry.getValue();
            if (source.radius() > 0 && entry.getKey().dimension() == level.dimension()
                    && source.until() >= level.getGameTime() && !level.getBlockState(entry.getKey().pos()).isAir()
                    && Vec3.atCenterOf(entry.getKey().pos()).closerThan(at, source.radius())) {
                return true;
            }
        }
        return OTHERS.stream().anyMatch(other -> other.holds(level, at, true));
    }

    private boolean room(ServerLevel level, Vec3 at) {
        long cell = BlockPos.containing(at).asLong();
        for (Map.Entry<GlobalPos, Source> entry : sources.entrySet()) {
            if (entry.getKey().dimension() == level.dimension() && entry.getValue().until() >= level.getGameTime()
                    && entry.getValue().room().contains(cell)) {
                return true;
            }
        }
        return OTHERS.stream().anyMatch(other -> other.holds(level, at, false));
    }

    /**
     * One tick of breathing and of cold: under water inside a ball of air, and outside any held air in a place without
     * air or in a cold one.
     */
    public void breathe(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 eye = entity.getEyePosition();
        if (entity.isEyeInFluid(FluidTags.WATER) && bubble(level, eye)) {
            entity.setAirSupply(entity.getMaxAirSupply());
        }
        BlockPos at = BlockPos.containing(eye);
        boolean vacuum = vacuum(level, at);
        boolean airless = vacuum || airless(level, at);
        boolean cold = cold(level, at);
        if ((!airless && !cold) || room(level, eye) || bubble(level, eye)) {
            // The game itself fills the lungs again and thaws; what is worn fills too.
            Suits.refill(entity);
            breath.remove(entity.getUUID());
            frost.remove(entity.getUUID());
            return;
        }
        UUID id = entity.getUUID();
        if (!airless) {
            Suits.refill(entity);
        }
        // What is worn comes first: it keeps the lungs full and the frost off as long as it lasts.
        if (airless && Suits.breathe(entity, vacuum)) {
            airless = false;
            entity.setAirSupply(entity.getMaxAirSupply());
        }
        if (cold && Suits.warm(entity)) {
            cold = false;
        }
        if (airless) {
            int left = breath.getOrDefault(id, entity.getAirSupply()) - 1;
            if (left <= -20) {
                left = 0;
                entity.hurtServer(level, level.damageSources().drown(), 2.0F);
            }
            breath.put(id, left);
            entity.setAirSupply(Math.max(left, 0));
        } else {
            breath.remove(id);
        }
        if (cold && entity.canFreeze()) {
            // A little over frozen through: the game thaws by two before it looks whether to hurt.
            int frozen = Math.min(frost.getOrDefault(id, entity.getTicksFrozen()) + 1,
                    entity.getTicksRequiredToFreeze() + 2);
            frost.put(id, frozen);
            entity.setTicksFrozen(frozen);
        } else {
            frost.remove(id);
        }
        if (server.getTickCount() % 40 == 0 && entity instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable(airless ? "astrafabrica.air.none" : "astrafabrica.air.cold"));
        }
    }
}
