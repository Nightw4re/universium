package com.universium.astranavis.air;

import com.google.gson.JsonParser;
import com.universium.astranavis.block.AirBlock;
import com.universium.astranavis.block.EnergyInterfaceBlockEntity;
import com.universium.astranavis.Content;
import com.universium.astranavis.core.ModuleKind;
import com.universium.astranavis.core.ShipWorld;
import com.universium.astranavis.ship.ModuleData;
import com.universium.astranavis.ship.Shipyard;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
 * Where there is air to breathe and where it is cold. {@code config/astranavis.json} says it for dimensions and biomes,
 * a biome before its dimension. Data may list airless dimensions too: {@code data/<mod>/airless/*.json} with a list
 * under {@code dimensions}. Everywhere else has air and is not cold. Air held by a generator or a shield, in the world
 * or on a ship, is also warm. Used from the server thread only.
 */
public final class Breathing {
    /** How long a player lasts without air before it hurts, in ticks: as long as under water. */
    public static final int BREATH = 300;
    private static final int REREAD = 200;

    private static final Map<MinecraftServer, Breathing> OPEN = new HashMap<>();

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
    private Map<Identifier, ModuleKind> modules = Map.of();
    private long read = Long.MIN_VALUE;

    private Breathing(MinecraftServer server) {
        this.server = server;
    }

    public static Breathing of(MinecraftServer server) {
        return OPEN.computeIfAbsent(server, Breathing::new);
    }

    /** Called by the loader after every server tick. */
    public static void tick(MinecraftServer server) {
        Breathing breathing = of(server);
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

    private void refresh() {
        long now = server.overworld().getGameTime();
        if (read != Long.MIN_VALUE && now - read < REREAD) {
            return;
        }
        read = now;
        reread();
        modules = ModuleData.read(server);
        airless.clear();
        server.getResourceManager().listResources("airless", id -> id.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    try (Reader reader = resource.openAsReader()) {
                        JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("dimensions")
                                .forEach(entry -> airless.add(entry.getAsString()));
                    } catch (IOException | RuntimeException e) {
                        throw new IllegalStateException("Wrong list of airless dimensions " + file, e);
                    }
                });
    }

    /** Reads the config file now, and not only at the next look. */
    public void reread() {
        climate.read(server.getServerDirectory().resolve("config").resolve("astranavis.json"));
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

    /** Whether the place itself is cold enough to freeze. */
    public boolean cold(ServerLevel level, BlockPos pos) {
        refresh();
        Boolean cold = climate.biome(biome(level, pos)).cold();
        if (cold == null) {
            cold = climate.dimension(level.dimension().identifier().toString()).cold();
        }
        return cold != null && cold;
    }

    /** A block that holds air looks around again, or gives up when no reactor touches it. */
    public void look(ServerLevel level, BlockPos pos, BlockState state) {
        refresh();
        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        ModuleKind kind = modules.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        boolean powered = false;
        EnergyInterfaceBlockEntity port = null;
        // What one look costs an energy interface: two seconds of what the holder draws aboard a ship.
        double draw = kind instanceof ModuleKind.Oxygen oxygen ? oxygen.power()
                : kind instanceof ModuleKind.Containment containment ? containment.power() : 0;
        long cost = (long) Math.ceil(draw * AirBlock.PERIOD / 20 * EnergyInterfaceBlockEntity.PER_SHIP_UNIT);
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (!level.isLoaded(beside)) {
                continue;
            }
            if (level.getBlockEntity(beside) instanceof EnergyInterfaceBlockEntity found) {
                if (found.stored() >= cost) {
                    port = found;
                }
            } else {
                powered |= modules.get(BuiltInRegistries.BLOCK.getKey(level.getBlockState(beside).getBlock()))
                        instanceof ModuleKind.Power power && power.output() > 0;
            }
        }
        if (!powered && port != null) {
            port.store(port.stored() - cost);
            powered = true;
        }
        // It looks again before this runs out.
        long until = level.getGameTime() + 60;
        if (powered && kind instanceof ModuleKind.Oxygen oxygen) {
            Set<Long> room = new HashSet<>();
            ShipWorld.Library.bundled().sealedRoom(pos.getX(), pos.getY(), pos.getZ(), (int) oxygen.volume(),
                    (x, y, z) -> {
                        BlockPos at = new BlockPos(x, y, z);
                        return level.isLoaded(at) && !level.isOutsideBuildHeight(at)
                                && !level.getBlockState(at).isCollisionShapeFullBlock(level, at);
                    }).forEach(cell -> room.add(BlockPos.asLong(cell.x(), cell.y(), cell.z())));
            sources.put(key, new Source(room, 0, until));
        } else if (powered && kind instanceof ModuleKind.Containment containment) {
            sources.put(key, new Source(Set.of(), containment.radius(), until));
        } else {
            sources.remove(key);
        }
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
        return Shipyard.of(server).air(level, at, true);
    }

    private boolean room(ServerLevel level, Vec3 at) {
        long cell = BlockPos.containing(at).asLong();
        for (Map.Entry<GlobalPos, Source> entry : sources.entrySet()) {
            if (entry.getKey().dimension() == level.dimension() && entry.getValue().until() >= level.getGameTime()
                    && entry.getValue().room().contains(cell)) {
                return true;
            }
        }
        return Shipyard.of(server).air(level, at, false);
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
        boolean airless = airless(level, at);
        boolean cold = cold(level, at);
        if ((!airless && !cold) || room(level, eye) || bubble(level, eye)) {
            // The game itself fills the lungs again and thaws.
            breath.remove(entity.getUUID());
            frost.remove(entity.getUUID());
            return;
        }
        UUID id = entity.getUUID();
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
            player.sendOverlayMessage(Component.translatable(airless ? "astranavis.air.none" : "astranavis.air.cold"));
        }
    }
}
