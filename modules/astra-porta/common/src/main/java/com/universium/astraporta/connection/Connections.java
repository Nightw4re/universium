package com.universium.astraporta.connection;

import com.universium.astrafabrica.api.PlayerProperties;
import com.universium.astraporta.gate.Appearance;
import com.universium.astraporta.ui.GateControl;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Settings;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.block.GateBlock;
import com.universium.astraporta.core.address.Addresses;
import com.universium.astraporta.core.connection.Link;
import com.universium.astraporta.core.connection.Link.CloseReason;
import com.universium.astraporta.core.connection.Reservations;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.Pos;
import com.universium.astraporta.core.geometry.ScanResult;
import com.universium.astraporta.gate.Blueprint;
import com.universium.astraporta.gate.CoreCheck;
import com.universium.astraporta.world.Restoration;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.Gates;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.world.ReservedGates;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Dials, opens, holds and closes every connection of a server. */
public final class Connections {
    public enum Result {
        OK, BUSY, BAD_ADDRESS, UNKNOWN_ADDRESS, NOT_A_GATE, BLOCKED, NO_ENERGY, UNAVAILABLE, LIMIT, NOT_CONNECTED,
        NOT_YET, PROTECTED, NO_PROPERTY
    }

    private static final int LOAD_TIMEOUT = 600;
    private static final int RECHECK = 10;

    private final MinecraftServer server;
    private final GateRegistry registry;
    private final Reservations reservations = new Reservations();
    private final Map<UUID, Session> sessions = new LinkedHashMap<>();
    private final Tickets tickets = new Tickets();
    /** Gates whose place is being loaded to decide about a Core seen elsewhere. */
    private final Map<UUID, Verification> verifying = new LinkedHashMap<>();
    private boolean recheck;

    private record Verification(Tickets.Held held, long since) {
    }

    public Connections(MinecraftServer server, GateRegistry registry) {
        this.server = server;
        this.registry = registry;
    }

    private long now() {
        return server.getTickCount();
    }

    /** The session a gate is in, at either end. */
    public @Nullable Session session(UUID gate) {
        Session session = sessions.get(gate);
        if (session != null) {
            return session;
        }
        return sessions.values().stream().filter(s -> gate.equals(s.destination)).findFirst().orElse(null);
    }

    public int active() {
        return sessions.size();
    }

    public int loadedChunks() {
        return tickets.chunks();
    }

    /**
     * Loads the place where the registry has this gate and then decides whether the Core seen elsewhere is that gate
     * moved or a copy of it. Asking again while it loads does nothing.
     */
    public void verify(GateRecord gate) {
        ServerLevel level = level(gate);
        if (level == null || verifying.containsKey(gate.id)) {
            return;
        }
        Tickets.Held held = tickets.add(level, ChunkPos.containing(gate.pos()), 1, AstraPorta.settings().maxChunks());
        if (held != null) {
            verifying.put(gate.id, new Verification(held, now()));
        }
    }

    private void verifications() {
        verifying.entrySet().removeIf(entry -> {
            GateRecord gate = registry.byId(entry.getKey());
            Verification verification = entry.getValue();
            boolean done = gate == null || now() - verification.since() > LOAD_TIMEOUT
                    || verification.held().loaded() && CoreCheck.settle(server, gate);
            if (done) {
                tickets.remove(verification.held());
            }
            return done;
        });
    }

    /** A construction block was removed: look at every connection again this tick. */
    public void recheck() {
        recheck = true;
    }

    public Result dial(GateRecord origin, String input, @Nullable ServerPlayer actor) {
        String address = Addresses.parse(input).orElse(null);
        if (address == null || address.equals(origin.address)) {
            return Result.BAD_ADDRESS;
        }
        ServerLevel level = level(origin);
        if (level == null || origin.state() != GateRecord.State.PLACED || !level.isLoaded(origin.pos())) {
            return Result.UNAVAILABLE;
        }
        if (sessions.size() >= AstraPorta.settings().maxConnections()) {
            return Result.LIMIT;
        }
        if (!mayDial(address, actor)) {
            return Result.NO_PROPERTY;
        }
        CoreCheck.settle(server, origin);
        if (origin.state() != GateRecord.State.PLACED) {
            return Result.UNAVAILABLE;
        }
        ScanResult scan = Gates.scan(level, origin.pos());
        if (!scan.ok()) {
            return scan.status() == ScanResult.Status.OBSTRUCTED ? Result.BLOCKED : Result.NOT_A_GATE;
        }
        Blueprint.capture(level, origin);
        if (!reservations.dial(origin.id)) {
            return Result.BUSY;
        }
        Session session = new Session(origin.id, address, actor == null ? null : actor.getUUID(), now());
        session.nodes = scan.shape().nodes().stream().map(Gates::block).sorted().toList();
        sessions.put(origin.id, session);
        return Result.OK;
    }

    /**
     * Whether whoever dials has the property a destination asks for. It comes on top of the gates' own permissions,
     * never instead of them; a machine holds no property of anyone.
     */
    private boolean mayDial(String address, @Nullable ServerPlayer actor) {
        GateRecord destination = registry.byAddress(address);
        ReservedGates.Definition definition = destination == null ? null
                : ReservedGates.definition(destination.definition);
        if (definition == null || definition.property().isEmpty()) {
            return true;
        }
        if (actor == null) {
            return AstraPorta.settings().automationDialsProtected();
        }
        Identifier property = Identifier.tryParse(definition.property());
        return property != null && PlayerProperties.has(actor, property);
    }

    /** The origin may always close; the destination only after a real player came through. */
    public Result close(GateRecord gate) {
        Session session = session(gate.id);
        if (session == null) {
            return Result.NOT_CONNECTED;
        }
        boolean fromOrigin = session.origin.equals(gate.id);
        if (!fromOrigin && (session.link == null || !session.link.hasSuccessfulPlayerTransit())) {
            return Result.NOT_YET;
        }
        end(session, fromOrigin ? CloseReason.BY_ORIGIN : CloseReason.BY_DESTINATION);
        return Result.OK;
    }

    /** Switches the shield of the destination off for this connection, when the key is one of its own. */
    public boolean unlock(GateRecord origin, String secret) {
        Session session = sessions.get(origin.id);
        if (session == null || session.link == null) {
            return false;
        }
        GateRecord destination = registry.byId(session.destination);
        if (destination == null || !destination.keys.matches(secret)) {
            return false;
        }
        session.unlocked = true;
        return true;
    }

    public boolean shieldRaised(Session session) {
        GateRecord destination = session.destination == null ? null : registry.byId(session.destination);
        return session.link != null && destination != null && !session.unlocked && destination.shieldOn
                && destination.count(Upgrade.SHIELD_MODULE) > 0 && destination.shield.amount() > 0;
    }

    /** The Core of this gate is being taken away. */
    public void removed(GateRecord gate) {
        Session session = session(gate.id);
        if (session != null) {
            end(session, CloseReason.DAMAGED);
        }
        unlight(gate);
    }

    /** Takes the active look off a gate that was left with it, for instance by a restart. */
    public void settle(GateRecord gate, CoreEntity core) {
        if (session(gate.id) == null) {
            // A crash may save lit blocks without the list of them; the construction names them again.
            ServerLevel level = level(gate);
            if (level != null && core.getBlockState().getValue(GateBlock.ACTIVE)) {
                var scan = Gates.scan(level, core.getBlockPos());
                if (scan.shape() != null) {
                    scan.shape().blocks().forEach(pos -> active(level, Gates.block(pos), false, null));
                }
                active(level, core.getBlockPos(), false, null);
            }
            unlight(gate);
            core.surface(null);
        }
    }

    public void stop() {
        new ArrayList<>(sessions.values()).forEach(session -> end(session, CloseReason.SERVER_STOPPED));
        verifying.values().forEach(verification -> tickets.remove(verification.held()));
        verifying.clear();
    }

    private long nanos;
    private long worstNanos;
    private long ticked;

    /** Operating figures for the server's operator. */
    public String stats() {
        return "gates " + registry.all().size() + ", connections " + sessions.size() + ", loaded chunks "
                + tickets.chunks() + ", mean tick " + (ticked == 0 ? 0 : nanos / ticked / 1000) + " us, worst "
                + worstNanos / 1000 + " us";
    }

    public void tick() {
        long start = System.nanoTime();
        advance();
        long took = System.nanoTime() - start;
        nanos += took;
        worstNanos = Math.max(worstNanos, took);
        ticked++;
    }

    private void advance() {
        verifications();
        boolean all = recheck;
        recheck = false;
        for (Session session : new ArrayList<>(sessions.values())) {
            try {
                tick(session, all);
            } catch (RuntimeException e) {
                AstraPorta.LOGGER.error("Closing a connection after an error", e);
                end(session, CloseReason.ERROR);
            }
        }
    }

    private void tick(Session session, boolean all) {
        GateRecord origin = registry.byId(session.origin);
        if (origin == null || origin.state() != GateRecord.State.PLACED || level(origin) == null) {
            end(session, CloseReason.UNAVAILABLE);
            return;
        }
        switch (session.state) {
            case DIALING -> dialing(session, origin);
            case LOADING -> loading(session, origin);
            default -> open(session, origin, all);
        }
    }

    private void dialing(Session session, GateRecord origin) {
        int typed = (int) Math.min(session.address.length(),
                (now() - session.since) / Math.max(1, AstraPorta.settings().ticksPerCharacter()));
        if (typed > session.typed) {
            ServerLevel level = level(origin);
            for (int i = session.typed; i < Math.min(typed, session.nodes.size()); i++) {
                if (level.isLoaded(session.nodes.get(i))) {
                    origin.lit.add(session.nodes.get(i));
                    active(level, session.nodes.get(i), true, origin.appearance);
                    origin.changed();
                }
            }
            session.typed = typed;
            sound(origin, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0F + typed * 0.1F);
        }
        if (session.typed < session.address.length()) {
            return;
        }
        GateRecord destination = registry.byAddress(session.address);
        // A carried gate is looked for too: the registry may be older than the world.
        if (destination == null || level(destination) == null) {
            fail(session, Result.UNKNOWN_ADDRESS);
            return;
        }
        session.destination = destination.id;
        session.state = Link.State.LOADING;
        session.since = now();
        int reach = destination.state() == GateRecord.State.RESERVED ? ReservedGates.reach(destination) : 1;
        if (!hold(session, origin, 1) || !hold(session, destination, reach) || !holdPending(session, destination)) {
            fail(session, Result.LIMIT);
        }
    }

    /** Loads the place of a Core that waits to be verified. */
    private boolean holdPending(Session session, GateRecord gate) {
        GateRecord.Place pending = gate.pending();
        ServerLevel level = pending == null ? null : CoreCheck.level(server, pending.dimension());
        return level == null || hold(session, level, ChunkPos.containing(pending.pos()), 1);
    }

    /** Keeps the chunks around a Core loaded; more when the gate reaches further. */
    private boolean hold(Session session, GateRecord gate, int radius) {
        return hold(session, level(gate), ChunkPos.containing(gate.pos()), radius);
    }

    private boolean hold(Session session, ServerLevel level, ChunkPos center, int radius) {
        Tickets.Held held = tickets.add(level, center, radius, AstraPorta.settings().maxChunks());
        if (held == null) {
            return false;
        }
        session.tickets.removeIf(old -> {
            if (old.level() == level && old.center().equals(center) && old.radius() < radius) {
                tickets.remove(old);
                return true;
            }
            return false;
        });
        session.tickets.add(held);
        return true;
    }

    private int radius(Session session, GateRecord gate) {
        ServerLevel level = level(gate);
        ChunkPos center = ChunkPos.containing(gate.pos());
        return session.tickets.stream().filter(t -> t.level() == level && t.center().equals(center))
                .mapToInt(Tickets.Held::radius).max().orElse(0);
    }

    private void loading(Session session, GateRecord origin) {
        GateRecord destination = registry.byId(session.destination);
        if (destination == null || level(destination) == null || now() - session.since > LOAD_TIMEOUT) {
            fail(session, Result.UNAVAILABLE);
            return;
        }
        if (!session.tickets.stream().allMatch(Tickets.Held::loaded)) {
            return;
        }
        if (destination.state() == GateRecord.State.RESERVED && !ReservedGates.place(level(destination), destination)) {
            fail(session, Result.UNAVAILABLE);
            return;
        }
        if (session.restoring) {
            restore(session, destination);
            return;
        }
        // The destination is what stands in the world, not what the registry remembers.
        String dimension = destination.dimension();
        BlockPos at = destination.pos();
        if (!CoreCheck.settle(server, destination)) {
            return;
        }
        Blueprint plan = destination.kind() == GateRecord.Kind.GENERATED ? destination.blueprint() : null;
        boolean restorable = plan != null && !session.restored;
        if (destination.state() != GateRecord.State.PLACED) {
            if (restorable) {
                prepare(session, plan);
            } else {
                fail(session, destination.state() == GateRecord.State.CARRIED
                        ? Result.UNKNOWN_ADDRESS : Result.UNAVAILABLE);
            }
            return;
        }
        if (!destination.dimension().equals(dimension) || !destination.pos().equals(at)) {
            // It moved: load its new place before looking at it.
            if (!hold(session, destination, 1)) {
                fail(session, Result.LIMIT);
            }
            return;
        }
        ScanResult from = scanWhole(session, origin);
        ScanResult to = from == null ? null : scanWhole(session, destination);
        if (from == null || to == null) {
            return;
        }
        if (from.ok() && restorable && incomplete(to)) {
            prepare(session, plan);
            return;
        }
        if (!from.ok() || !to.ok()) {
            boolean blocked = from.status() == ScanResult.Status.OBSTRUCTED
                    || to.status() == ScanResult.Status.OBSTRUCTED;
            fail(session, blocked ? Result.BLOCKED : Result.NOT_A_GATE);
            return;
        }
        Blueprint.capture(level(destination), destination);
        establish(session, origin, destination, from.shape(), to.shape());
    }

    /** A gate in use or out of sight is not broken, and neither is one with something in its opening. */
    private static boolean incomplete(ScanResult scan) {
        return !scan.ok() && scan.status() != ScanResult.Status.OBSTRUCTED
                && scan.status() != ScanResult.Status.UNAVAILABLE;
    }

    /** Loads the place where the world made the gate. */
    private void prepare(Session session, Blueprint plan) {
        ServerLevel level = CoreCheck.level(server, plan.home().dimension());
        if (level == null) {
            fail(session, Result.UNAVAILABLE);
        } else if (!hold(session, level, ChunkPos.containing(plan.home().pos()), plan.reach())) {
            fail(session, Result.LIMIT);
        } else {
            session.restoring = true;
        }
    }

    private void restore(Session session, GateRecord destination) {
        session.restoring = false;
        session.restored = true;
        Blueprint plan = destination.blueprint();
        ServerLevel level = CoreCheck.level(server, plan.home().dimension());
        // What it was dialing from the place it moved to ends with it.
        Session own = sessions.get(destination.id);
        if (own != null) {
            end(own, CloseReason.DAMAGED);
        }
        unlight(destination);
        ServerPlayer actor = session.actor == null ? null : server.getPlayerList().getPlayer(session.actor);
        Restoration.Outcome outcome = Restoration.restore(level, destination, plan, actor);
        if (outcome != Restoration.Outcome.DONE) {
            fail(session, outcome == Restoration.Outcome.REFUSED ? Result.PROTECTED : Result.UNAVAILABLE);
        } else if (!hold(session, destination, 1)) {
            fail(session, Result.LIMIT);
        }
    }

    /**
     * The scan of a gate once its chunks and the space around it are loaded; null while the ticket still has to grow
     * or to load.
     */
    private @Nullable ScanResult scanWhole(Session session, GateRecord gate) {
        ScanResult scan = Gates.scan(level(gate), gate.pos());
        int radius = radius(session, gate);
        int needed = radius;
        if (scan.status() == ScanResult.Status.UNAVAILABLE) {
            needed = radius + 1;
        } else if (scan.shape() != null) {
            needed = Math.max(radius, reach(scan.shape(), gate.pos()));
        }
        int most = (AstraPorta.settings().limits().span() >> 4) + 2;
        if (needed > radius && needed <= most) {
            if (!hold(session, gate, needed)) {
                fail(session, Result.LIMIT);
            }
            return null;
        }
        return scan;
    }

    /** How many chunks from the Core the gate and a few blocks around it extend. */
    private static int reach(GateShape shape, BlockPos core) {
        int reach = 0;
        for (Pos corner : List.of(
                shape.plane().at(shape.uMin() - 4, shape.vMin() - 4, shape.w() - 4),
                shape.plane().at(shape.uMin() + shape.width() + 4, shape.vMin() + shape.height() + 4,
                        shape.w() + 4))) {
            reach = Math.max(reach, Math.abs((corner.x() >> 4) - (core.getX() >> 4)));
            reach = Math.max(reach, Math.abs((corner.z() >> 4) - (core.getZ() >> 4)));
        }
        return reach;
    }

    private void establish(Session session, GateRecord origin, GateRecord destination, GateShape from, GateShape to) {
        destination.note("connection from " + origin.address);
        Settings settings = AstraPorta.settings();
        int area = Math.max(from.area(), to.area());
        long cost;
        if (origin.dimension().equals(destination.dimension())) {
            cost = settings.costs().sameDimension(Math.sqrt(origin.pos().distSqr(destination.pos())), area,
                    origin.efficiency());
        } else {
            cost = settings.costs().betweenDimensions(
                    AstraPorta.platform().dimensionPoint(server, origin.dimension()),
                    AstraPorta.platform().dimensionPoint(server, destination.dimension()), area, origin.efficiency());
        }
        session.activationCost = cost;
        if (origin.energy.amount() < cost) {
            fail(session, Result.NO_ENERGY);
            return;
        }
        if (!reservations.connect(origin.id, destination.id)) {
            fail(session, Result.BUSY);
            return;
        }
        origin.energy.take(cost);
        origin.changed();
        destination.energy.add(session.transferMeter.step(cost, settings.transferPercent(), 100));
        destination.changed();
        session.upkeep = settings.costs().upkeepPerSecond(cost);
        session.originShape = from;
        session.destinationShape = to;
        session.link = new Link(now());
        session.state = Link.State.OUTGOING;
        origin.remember(destination.address, settings.recentDestinations());
        // The view is only ever a picture: nothing goes through it, the gate's own rules move what passes.
        boolean clear = origin.seesInto(destination) && AstraPorta.platform().openView(server, origin, from, destination, to);
        light(origin, from, clear);
        light(destination, to, false);
        sound(origin, SoundEvents.PORTAL_TRIGGER, 1.6F);
        sound(destination, SoundEvents.PORTAL_TRIGGER, 1.6F);
    }

    private void open(Session session, GateRecord origin, boolean all) {
        Settings settings = AstraPorta.settings();
        GateRecord destination = registry.byId(session.destination);
        if (destination == null || destination.state() != GateRecord.State.PLACED || level(destination) == null) {
            end(session, CloseReason.UNAVAILABLE);
            return;
        }
        CloseReason expired = session.link.expired(now(), settings.idleTicks(), settings.maxTicks());
        if (expired != null) {
            end(session, expired);
            return;
        }
        if (all || (now() - session.since) % RECHECK == 0) {
            CloseReason broken = check(origin, session, true);
            if (broken == null) {
                broken = check(destination, session, false);
            }
            if (broken != null) {
                end(session, broken);
                return;
            }
        }
        long charge = session.upkeepMeter.step(session.upkeep, 1, 20);
        if (!origin.energy.take(charge)) {
            end(session, CloseReason.NO_ENERGY);
            return;
        }
        origin.changed();
        destination.energy.add(session.transferMeter.step(charge, settings.transferPercent(), 100));
        destination.changed();
        if (shieldRaised(session)) {
            if (!destination.shield.take(session.shieldMeter.step(settings.shieldPerSecond(), 1, 20))) {
                destination.shield.set(0);
            }
            if (now() % 4 == 0) {
                sparks(level(origin), session.originShape);
            }
        }
        Transit.tick(this, session, origin, destination, level(origin), level(destination), now());
    }

    private @Nullable CloseReason check(GateRecord gate, Session session, boolean origin) {
        ScanResult scan = Gates.scan(level(gate), gate.pos());
        if (scan.ok()) {
            if (origin) {
                session.originShape = scan.shape();
            } else {
                session.destinationShape = scan.shape();
            }
            return null;
        }
        return switch (scan.status()) {
            case OBSTRUCTED -> CloseReason.BLOCKED;
            case UNAVAILABLE -> CloseReason.UNAVAILABLE;
            default -> CloseReason.DAMAGED;
        };
    }

    private static void sparks(ServerLevel level, GateShape shape) {
        List<Pos> opening = shape.opening();
        for (int i = 0; i < Math.min(6, opening.size()); i++) {
            Pos at = opening.get(level.getRandom().nextInt(opening.size()));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x() + 0.5, at.y() + 0.5, at.z() + 0.5, 1,
                    0.3, 0.3, 0.3, 0.02);
        }
    }

    private void fail(Session session, Result result) {
        AstraPorta.LOGGER.debug("Dialing {} failed: {} in {} after {} ticks, {} chunks held", session.address, result, session.state, now() - session.since, tickets.chunks());
        ServerPlayer actor = session.actor == null ? null : server.getPlayerList().getPlayer(session.actor);
        if (actor != null) {
            GateControl.say(actor, "astraporta.fail." + result.name().toLowerCase());
        }
        end(session, CloseReason.ERROR);
    }

    private void end(Session session, CloseReason reason) {
        if (sessions.remove(session.origin) == null) {
            return;
        }
        reservations.release(session.origin);
        session.tickets.forEach(tickets::remove);
        session.tickets.clear();
        if (session.link == null) {
            GateRecord dialing = registry.byId(session.origin);
            if (dialing != null) {
                unlight(dialing);
            }
            return;
        }
        GateRecord viewer = registry.byId(session.origin);
        if (viewer != null) {
            AstraPorta.platform().closeView(server, viewer, session.originShape);
        }
        for (UUID id : new UUID[]{session.origin, session.destination}) {
            GateRecord gate = registry.byId(id);
            if (gate != null) {
                unlight(gate);
                sound(gate, SoundEvents.BEACON_DEACTIVATE, 1.0F);
            }
        }
        AstraPorta.LOGGER.debug("Connection to {} closed: {}", session.address, reason);
    }

    private void light(GateRecord gate, GateShape shape, boolean clear) {
        ServerLevel level = level(gate);
        gate.lit.clear();
        for (Pos pos : shape.blocks()) {
            BlockPos at = Gates.block(pos);
            gate.lit.add(at);
            active(level, at, true, gate.appearance);
        }
        gate.changed();
        if (level.getBlockEntity(gate.pos()) instanceof CoreEntity core) {
            core.surface(CoreEntity.Surface.of(shape, gate.color, gate.appearance, clear));
        }
    }

    /** Only loaded blocks are touched; the rest are done when their Core loads. */
    private void unlight(GateRecord gate) {
        ServerLevel level = level(gate);
        if (level == null) {
            return;
        }
        if (gate.lit.removeIf(pos -> {
            if (!level.isLoaded(pos)) {
                return false;
            }
            active(level, pos, false, null);
            return true;
        })) {
            gate.changed();
        }
        if (level.isLoaded(gate.pos()) && level.getBlockEntity(gate.pos()) instanceof CoreEntity core
                && core.surface() != null) {
            core.surface(null);
        }
    }

    private static void active(ServerLevel level, BlockPos pos, boolean active, @Nullable Appearance look) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GateBlock)) {
            return;
        }
        int light = active && look != null ? look.light() : 0;
        if (state.getValue(GateBlock.ACTIVE) != active || state.getValue(GateBlock.LIGHT) != light) {
            level.setBlock(pos, state.setValue(GateBlock.ACTIVE, active).setValue(GateBlock.LIGHT, light), 2);
            // A comparator beside an interface reads this.
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
        if (level.getBlockEntity(pos) instanceof CamoEntity camo) {
            camo.appearance(active && look != null && look.dressesBlocks() ? look : null);
            camo.update();
        }
    }

    private void sound(GateRecord gate, SoundEvent sound, float pitch) {
        ServerLevel level = level(gate);
        if (level != null && level.isLoaded(gate.pos())) {
            level.playSound(null, gate.pos(), sound, SoundSource.BLOCKS, 1.0F, pitch);
        }
    }

    public @Nullable ServerLevel level(GateRecord gate) {
        Identifier id = Identifier.tryParse(gate.dimension());
        ResourceKey<Level> key = id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
        return key == null ? null : server.getLevel(key);
    }
}
