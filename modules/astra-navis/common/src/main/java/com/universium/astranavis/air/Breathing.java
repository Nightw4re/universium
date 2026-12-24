package com.universium.astranavis.air;

import com.google.gson.JsonParser;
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
 * Where there is air to breathe. Which dimensions have none is data: {@code data/<mod>/airless/*.json} lists them under
 * {@code dimensions}; every other one has air. Used from the server thread only.
 */
public final class Breathing {
    /** How long a player lasts without air before it hurts, in ticks. */
    public static final int BREATH = 200;
    private static final int REREAD = 200;

    private static final Map<MinecraftServer, Breathing> OPEN = new HashMap<>();

    /** Air held by a block standing in the world: the cells of a sealed room, or a ball around it. */
    private record Source(Set<Long> room, double radius, long until) {
    }

    private final MinecraftServer server;
    private final Map<GlobalPos, Source> sources = new HashMap<>();
    private final Map<UUID, Integer> holding = new HashMap<>();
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
            if (!player.isCreative() && !player.isSpectator()) {
                breathing.breathe(player);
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

    public boolean airless(ServerLevel level) {
        refresh();
        return airless.contains(level.dimension().identifier().toString());
    }

    /** A block that holds air looks around again, or gives up when no reactor touches it. */
    public void look(ServerLevel level, BlockPos pos, BlockState state) {
        refresh();
        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        ModuleKind kind = modules.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        boolean powered = false;
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            powered |= level.isLoaded(beside) && modules.get(BuiltInRegistries.BLOCK
                    .getKey(level.getBlockState(beside).getBlock())) instanceof ModuleKind.Power;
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

    /** One tick of breathing: under water inside a ball of air, and in a place without air outside any. */
    public void breathe(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 eye = entity.getEyePosition();
        if (entity.isEyeInFluid(FluidTags.WATER) && bubble(level, eye)) {
            entity.setAirSupply(entity.getMaxAirSupply());
        }
        if (!airless(level) || room(level, eye) || bubble(level, eye)) {
            holding.remove(entity.getUUID());
            return;
        }
        int held = holding.merge(entity.getUUID(), 1, Integer::sum);
        if (held % 20 == 1 && entity instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("astranavis.air.none"));
        }
        if (held > BREATH && held % 20 == 0) {
            entity.hurtServer(level, level.damageSources().drown(), 2.0F);
        }
    }
}
