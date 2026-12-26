package com.universium.astraporta.ui;

import java.util.Locale;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.block.ConsoleEntity;
import com.universium.astraporta.connection.Connections;
import com.universium.astraporta.connection.Session;
import com.universium.astraporta.core.security.Access.Permission;
import com.universium.astraporta.core.security.RateLimit;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GeneratedRules;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.Gates;
import com.universium.astraporta.gate.Upgrade;
import com.universium.astraporta.item.AccessCardItem;
import com.universium.astraporta.item.ItemData;
import com.universium.astraporta.item.TabletItem;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.SimpleMenuProvider;
import java.util.Set;
import net.minecraft.core.BlockPos;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Everything players ask of a gate goes through here, from whatever device. The device decides what is in reach; the
 * gate decides what the player may do.
 */
public final class GateControl {
    public enum Source {
        CORE, CONSOLE, TABLET
    }

    /** The Core configures, the console only dials, and the tablet operates. */
    public static boolean allows(Source source, String action) {
        // Every screen keeps itself up to date.
        return action.equals("refresh") || switch (source) {
            case CORE -> CONFIGURING.contains(action);
            case CONSOLE -> action.equals("dial") || action.equals("close");
            case TABLET -> OPERATING.contains(action);
        };
    }

    private static final Set<String> CONFIGURING = Set.of("shield_share", "open", "viewable", "look_through",
            "exit_side", "entry_side", "color", "look", "skin", "create_key", "revoke_key", "allow", "deny", "eject");
    private static final Set<String> OPERATING = Set.of("dial", "close", "unlock", "shield", "save", "forget");

    private static final double TOUCH = 8 * 8;
    private static final RateLimit REQUESTS = new RateLimit(20, 20);
    private static final RateLimit DIALS = new RateLimit(5, 100);
    private static final RateLimit KEYS = new RateLimit(3, 200);

    /** A distant point a tablet may control gates from, such as a wireless access point of another mod. */
    public interface Relay {
        @Nullable
        BlockPos find(ServerPlayer player, ItemStack tablet);
    }

    private static Relay relay = (player, tablet) -> null;

    private GateControl() {
    }

    public static void relay(Relay value) {
        relay = value;
    }

    /** Whether the tablet in the player's hand reaches the gate, by itself or through its relay. */
    /** A wireless module carries the owner's and members' requests across any distance. */
    private static boolean carried(ServerPlayer player, GateRecord gate) {
        return gate.count(Upgrade.WIRELESS) > 0 && (player.getUUID().equals(gate.access.owner())
                || gate.access.members().containsKey(player.getUUID()));
    }

    private static boolean tabletReaches(ServerPlayer player, GateRecord gate, @Nullable BlockPos relayed) {
        if (carried(player, gate)) {
            return true;
        }
        if (!gate.dimension().equals(player.level().dimension().identifier().toString())) {
            return false;
        }
        double range = Math.pow(gate.wirelessRange(AstraPorta.settings().tabletRange()), 2);
        return gate.pos().distSqr(player.blockPosition()) <= range
                || relayed != null && gate.pos().distSqr(relayed) <= range;
    }

    public static boolean permits(GateRecord gate, ServerPlayer player, Permission permission) {
        return gate.access.may(player.getUUID(), permission);
    }

    public static void open(ServerPlayer player, GateRecord gate, Source source, BlockPos pos) {
        if (!permits(gate, player, Permission.OPERATE)) {
            say(player, "astraporta.fail.no_permission");
            return;
        }
        send(player, opening(view(player, gate, source, pos)));
    }

    /** The Core opens as an inventory of its modules; what its screen says of the gate follows. */
    public static void openCore(ServerPlayer player, GateRecord gate) {
        if (!permits(gate, player, Permission.OPERATE)) {
            say(player, "astraporta.fail.no_permission");
            return;
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new CoreMenu(id, inventory, gate),
                Component.translatable("astraporta.screen.title", gate.address)));
        send(player, opening(view(player, gate, Source.CORE, gate.pos())));
    }

    public static void openConsole(ServerPlayer player, ConsoleEntity console, boolean pairNext) {
        ServerLevel level = player.level();
        GateRegistry registry = GateRegistry.get(level.getServer());
        BlockPos at = console.getBlockPos();
        List<GateRecord> near = near(registry, level, at, AstraPorta.settings().consoleRange()).stream()
                .filter(g -> permits(g, player, Permission.OPERATE)).toList();
        GateRecord gate = console.gate() == null ? null : registry.byId(console.gate());
        // A console is public: whoever may not use its gate cannot pair it away, and re-pairing takes a configurer.
        boolean stands = gate != null && near(registry, level, at, AstraPorta.settings().consoleRange()).contains(gate);
        if (stands && !permits(gate, player, Permission.OPERATE)
                || stands && pairNext && !permits(gate, player, Permission.CONFIGURE)) {
            say(player, "astraporta.fail.no_permission");
            return;
        }
        if (near.isEmpty()) {
            say(player, "astraporta.fail.no_gate_near");
            return;
        }
        if (gate == null || !near.contains(gate) || pairNext) {
            gate = near.get((near.indexOf(gate) + 1) % near.size());
            console.pair(gate.id);
            player.sendOverlayMessage(Component.translatable("astraporta.console.paired", gate.address));
        }
        open(player, gate, Source.CONSOLE, at);
    }

    public static void openTablet(ServerPlayer player) {
        GateRecord gate = tabletTarget(player);
        if (gate == null) {
            say(player, "astraporta.fail.no_gate_near");
        } else {
            send(player, opening(view(player, gate, Source.TABLET, player.blockPosition())));
        }
    }

    /** The gate the tablet in the player's hand opens on, the nearest it reaches, or null. */
    public static @Nullable GateRecord tabletTarget(ServerPlayer player) {
        List<GateRecord> near = reachable(GateRegistry.get(player.level().getServer()), player);
        return near.isEmpty() ? null : near.getFirst();
    }

    private static List<GateRecord> near(GateRegistry registry, ServerLevel level, BlockPos pos, int range) {
        String dimension = level.dimension().identifier().toString();
        return registry.all().stream()
                .filter(g -> g.state() == GateRecord.State.PLACED && g.dimension().equals(dimension)
                        && g.pos().distSqr(pos) <= (double) range * range)
                .sorted(Comparator.comparingDouble(g -> g.pos().distSqr(pos)))
                .toList();
    }

    private static List<GateRecord> reachable(GateRegistry registry, ServerPlayer player) {
        BlockPos relayed = relay.find(player, tablet(player));
        return registry.all().stream()
                .filter(g -> g.state() == GateRecord.State.PLACED)
                .filter(g -> permits(g, player, Permission.OPERATE))
                .filter(g -> tabletReaches(player, g, relayed))
                .sorted(Comparator.comparingDouble(g -> g.pos().distSqr(player.blockPosition())))
                .toList();
    }

    /** Whether the device named in a request is really there and reaches the gate. */
    private static boolean inReach(ServerPlayer player, GateRecord gate, Source source, BlockPos pos) {
        ServerLevel level = player.level();
        if (gate.state() != GateRecord.State.PLACED || source != Source.TABLET
                && !gate.dimension().equals(level.dimension().identifier().toString())) {
            return false;
        }
        return switch (source) {
            case CORE -> gate.pos().equals(pos) && player.blockPosition().distSqr(pos) <= TOUCH;
            case CONSOLE -> player.blockPosition().distSqr(pos) <= TOUCH && level.isLoaded(pos)
                    && level.getBlockEntity(pos) instanceof ConsoleEntity console
                    && gate.id.equals(console.gate())
                    && gate.pos().distSqr(pos) <= Math.pow(AstraPorta.settings().consoleRange(), 2);
            case TABLET -> !tablet(player).isEmpty() && tabletReaches(player, gate, relay.find(player, tablet(player)));
        };
    }

    private static ItemStack tablet(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() instanceof TabletItem) {
                return player.getItemInHand(hand);
            }
        }
        return ItemStack.EMPTY;
    }

    /** A request of a client. Nothing in it is trusted. */
    public static void act(ServerPlayer player, GateActionPayload request) {
        long now = player.level().getServer().getTickCount();
        if (!REQUESTS.allow(player.getUUID(), now) || request.source() < 0
                || request.source() >= Source.values().length) {
            return;
        }
        Source source = Source.values()[request.source()];
        GateRegistry registry = GateRegistry.get(player.level().getServer());
        GateRecord gate = registry.byAddress(request.gate());
        if (gate == null || !allows(source, request.action()) || !inReach(player, gate, source, request.pos())
                || !permits(gate, player, Permission.OPERATE)) {
            return;
        }
        Connections connections = registry.connections(player.level().getServer());
        String argument = request.argument();
        switch (request.action()) {
            case "dial" -> {
                if (allowed(player, gate, Permission.DIAL) && limit(player, DIALS, now)) {
                    report(player, connections.dial(gate, argument, player));
                }
            }
            case "close" -> {
                if (allowed(player, gate, Permission.CLOSE)) {
                    report(player, connections.close(gate));
                }
            }
            case "unlock" -> {
                if (limit(player, KEYS, now)) {
                    unlock(player, registry, connections, gate, argument);
                }
            }
            case "shield" -> {
                if (allowed(player, gate, Permission.SHIELD)) {
                    gate.shieldOn = !gate.shieldOn;
                    gate.changed();
                }
            }
            case "shield_share" -> {
                if (allowed(player, gate, Permission.SHIELD)) {
                    gate.shieldShare = (gate.shieldShare + 20) % 120;
                    gate.changed();
                }
            }
            case "open" -> {
                if (allowed(player, gate, Permission.CONFIGURE)) {
                    gate.access.open(!gate.access.open());
                    gate.changed();
                }
            }
            case "viewable" -> {
                if (allowed(player, gate, Permission.CONFIGURE)) {
                    gate.viewable = !gate.viewable;
                    gate.changed();
                }
            }
            case "look_through" -> {
                if (allowed(player, gate, Permission.CONFIGURE)) {
                    gate.lookThrough = !gate.lookThrough;
                    gate.changed();
                }
            }
            case "exit_side" -> {
                if (allowed(player, gate, Permission.CONFIGURE)) {
                    gate.exitSide = -gate.exitSide;
                    gate.changed();
                }
            }
            case "entry_side" -> {
                if (allowed(player, gate, Permission.CONFIGURE)) {
                    gate.entrySide = gate.entrySide == 0 ? 1 : gate.entrySide == 1 ? -1 : 0;
                    gate.changed();
                }
            }
            case "color" -> {
                if (allowed(player, gate, Permission.CONFIGURE) && argument.matches("[0-9a-fA-F]{6}")) {
                    gate.color = Integer.parseInt(argument, 16);
                    gate.changed();
                }
            }
            case "look" -> {
                if (allowed(player, gate, Permission.CONFIGURE)) {
                    if (argument.equals("tint")) {
                        gate.appearance = gate.appearance.tinted(-1);
                    } else if (argument.matches("tint [0-9a-fA-F]{6}")) {
                        gate.appearance = gate.appearance.tinted(Integer.parseInt(argument.substring(5), 16));
                    } else {
                        gate.appearance = gate.appearance.next(argument);
                    }
                    gate.changed();
                }
            }
            case "skin" -> {
                if (allowed(player, gate, Permission.CONFIGURE)) {
                    if (GeneratedRules.unchangeable(player.level(), gate.pos())) {
                        say(player, "astraporta.gate.locked");
                    } else if (!GateSkins.apply(player.level(), gate, argument)) {
                        say(player, "astraporta.fail.skin_block");
                    }
                }
            }
            case "create_key" -> createKey(player, registry, gate, argument);
            case "revoke_key" -> {
                if (allowed(player, gate, Permission.KEYS) && gate.keys.revoke(argument)) {
                    gate.changed();
                }
            }
            case "allow", "deny" -> member(player, gate, argument, request.action().equals("allow"));
            case "eject" -> eject(player, gate, argument);
            case "save", "forget" -> addressBook(player, source, argument, request.action().equals("save"));
            default -> {
            }
        }
        if (inReach(player, gate, source, request.pos()) && permits(gate, player, Permission.OPERATE)) {
            send(player, view(player, gate, source, request.pos()));
        }
    }

    private static boolean allowed(ServerPlayer player, GateRecord gate, Permission permission) {
        if (permits(gate, player, permission)) {
            return true;
        }
        gate.note("refused " + permission.name().toLowerCase(Locale.ROOT) + ": " + player.getPlainTextName());
        say(player, "astraporta.fail.no_permission");
        return false;
    }

    private static boolean limit(ServerPlayer player, RateLimit limit, long now) {
        if (limit.allow(player.getUUID(), now)) {
            return true;
        }
        say(player, "astraporta.fail.too_many_requests");
        return false;
    }

    private static void report(ServerPlayer player, Connections.Result result) {
        if (result != Connections.Result.OK) {
            say(player, "astraporta.fail." + result.name().toLowerCase());
        }
    }

    /** With the key typed in, or else one the tablet or the gate itself holds for the destination. */
    private static void unlock(ServerPlayer player, GateRegistry registry, Connections connections, GateRecord gate,
                               String typed) {
        Session session = connections.session(gate.id);
        GateRecord destination = session == null || !session.origin.equals(gate.id) || session.destination() == null
                ? null : registry.byId(session.destination());
        if (destination == null) {
            say(player, "astraporta.fail.not_connected");
            return;
        }
        String secret = typed;
        if (secret.isEmpty()) {
            secret = ItemData.read(tablet(player)).getCompoundOrEmpty("keys").getStringOr(destination.address, "");
        }
        if (secret.isEmpty()) {
            secret = gate.cards.getOrDefault(destination.address, "");
        }
        boolean unlocked = connections.unlock(gate, secret);
        destination.note((unlocked ? "key accepted from " : "wrong key from ") + gate.address);
        say(player, unlocked ? "astraporta.shield.unlocked" : "astraporta.fail.bad_key");
    }

    private static void createKey(ServerPlayer player, GateRegistry registry, GateRecord gate, String name) {
        if (!allowed(player, gate, Permission.KEYS) || name.isBlank()) {
            return;
        }
        String secret = gate.keys.create(name.strip(), registry.random());
        if (secret == null) {
            say(player, "astraporta.fail.limit");
            return;
        }
        gate.changed();
        ItemStack card = new ItemStack(Content.accessCard.get());
        AccessCardItem.fill(card, gate.address, secret);
        player.getInventory().placeItemBackInInventory(card, Prediction.SERVER_ONLY);
    }

    private static void member(ServerPlayer player, GateRecord gate, String name, boolean allow) {
        if (!allowed(player, gate, Permission.CONFIGURE)) {
            return;
        }
        ServerPlayer other = player.level().getServer().getPlayerList().getPlayerByName(name);
        if (other == null) {
            say(player, "astraporta.fail.no_player");
            return;
        }
        gate.access.grant(other.getUUID(), allow
                ? EnumSet.of(Permission.OPERATE, Permission.DIAL, Permission.CLOSE, Permission.SCOUT,
                Permission.SHIELD)
                : EnumSet.noneOf(Permission.class));
        gate.changed();
    }

    private static void eject(ServerPlayer player, GateRecord gate, String id) {
        Upgrade upgrade = Upgrade.byId(id);
        if (upgrade == null || !allowed(player, gate, Permission.CONFIGURE)) {
            return;
        }
        if (!gate.remove(upgrade)) {
            say(player, "astraporta.fail.energy_would_be_lost");
            return;
        }
        ItemStack stack = new ItemStack(Content.upgrades.get(upgrade).get());
        player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }

    /** The personal address book of a tablet: "ADDRESS name". */
    private static void addressBook(ServerPlayer player, Source source, String argument, boolean save) {
        ItemStack tablet = tablet(player);
        if (source != Source.TABLET || tablet.isEmpty() || argument.length() < 7) {
            return;
        }
        CompoundTag data = ItemData.read(tablet);
        CompoundTag book = data.getCompoundOrEmpty("book");
        String address = argument.substring(0, 7).toUpperCase(java.util.Locale.ROOT);
        if (save && book.size() < 64) {
            book.putString(address, argument.substring(7).strip());
        } else if (!save) {
            book.remove(address);
        }
        data.put("book", book);
        ItemData.write(tablet, data);
    }

    /** Marks a view that answers the use of a device, so that it may open a screen. */
    private static CompoundTag opening(CompoundTag view) {
        view.putBoolean("opening", true);
        return view;
    }

    private static CompoundTag view(ServerPlayer player, GateRecord gate, Source source, BlockPos pos) {
        GateRegistry registry = GateRegistry.get(player.level().getServer());
        Connections connections = registry.connections(player.level().getServer());
        CompoundTag tag = new CompoundTag();
        tag.putInt("source", source.ordinal());
        tag.putLong("pos", pos.asLong());
        tag.putString("address", gate.address);
        // Everyone reaches a console, so it is told nothing of the gate but what dialing needs.
        if (source == Source.CONSOLE) {
            ListTag recent = new ListTag();
            if (gate.count(Upgrade.MEMORY) > 0) {
                gate.recent.forEach(address -> recent.add(StringTag.valueOf(address)));
            }
            tag.put("recent", recent);
            connection(player, gate, connections, tag);
            return tag;
        }
        if (source == Source.CORE) {
            GateSkins.describe(player.level(), gate, tag);
        }
        tag.putLong("energy", gate.energy.amount());
        tag.putLong("capacity", gate.energy.capacity());
        tag.putLong("shield", gate.shield.amount());
        tag.putLong("shieldCapacity", gate.shield.capacity());
        tag.putBoolean("shieldOn", gate.shieldOn);
        tag.putInt("shieldShare", gate.shieldShare);
        tag.putInt("color", gate.color);
        tag.put("appearance", gate.appearance.save());
        tag.putBoolean("open", gate.access.open());
        tag.putInt("exitSide", gate.exitSide);
        tag.putBoolean("viewable", gate.viewable);
        tag.putBoolean("lookThrough", gate.lookThrough);
        tag.putBoolean("vision", gate.count(Upgrade.VISION) > 0 && AstraPorta.platform().viewsAvailable());
        tag.putInt("entrySide", gate.entrySide);
        Session session = connection(player, gate, connections, tag);
        var scan = Gates.scan(player.level(), gate.pos());
        tag.putString("structure", scan.status().name());
        ListTag upgrades = new ListTag();
        gate.upgrades.forEach(u -> upgrades.add(StringTag.valueOf(u.id)));
        tag.put("upgrades", upgrades);
        if (permits(gate, player, Permission.KEYS)) {
            ListTag keys = new ListTag();
            gate.keys.keys().keySet().forEach(name -> keys.add(StringTag.valueOf(name)));
            tag.put("keys", keys);
            ListTag log = new ListTag();
            gate.log.forEach(event -> log.add(StringTag.valueOf(event)));
            tag.put("log", log);
        }
        if (permits(gate, player, Permission.SCOUT) && gate.count(Upgrade.SCANNER) > 0 && session != null
                && session.origin.equals(gate.id) && session.link() != null) {
            ListTag dangers = new ListTag();
            Scanner.dangers(registry, connections, session).forEach(d -> dangers.add(StringTag.valueOf(d)));
            tag.put("dangers", dangers);
        }
        if (source == Source.TABLET) {
            tag.put("book", ItemData.read(tablet(player)).getCompoundOrEmpty("book"));
            ListTag near = new ListTag();
            reachable(registry, player).forEach(g -> near.add(StringTag.valueOf(g.address)));
            tag.put("near", near);
        }
        return tag;
    }

    /** What a device says of the connection, and the answer to the last request. Gives the session, if any. */
    private static @Nullable Session connection(ServerPlayer player, GateRecord gate, Connections connections,
                                                CompoundTag tag) {
        Notice notice = NOTICES.get(player.getUUID());
        if (notice != null) {
            long age = player.level().getServer().getTickCount() - notice.tick();
            if (age >= 0 && age < NOTICE_TICKS) {
                tag.putString("message", notice.key());
            }
        }
        Session session = connections.session(gate.id);
        if (session != null) {
            boolean outgoing = session.origin.equals(gate.id);
            tag.putString("state", outgoing ? session.state().name() : "INCOMING");
            if (outgoing) {
                tag.putString("destination", session.address);
                tag.putInt("typed", session.typed());
                tag.putLong("upkeep", session.upkeepPerSecond());
            }
            if (session.link() != null) {
                long now = player.level().getServer().getTickCount();
                tag.putLong("ticksLeft", session.link().ticksLeft(now, AstraPorta.settings().idleTicks(),
                        AstraPorta.settings().maxTicks()));
                tag.putBoolean("transit", session.link().hasSuccessfulPlayerTransit());
                tag.putBoolean("shielded", outgoing && connections.shieldRaised(session));
            }
        } else {
            tag.putString("state", "IDLE");
        }
        return session;
    }

    /** Views sent since the game started and their size, the only traffic of the mod's own that grows with use. */
    private static long views;
    private static long viewBytes;

    public static String traffic() {
        return "views sent: " + views + ", average " + (views == 0 ? 0 : viewBytes / views) + " bytes";
    }

    private static void send(ServerPlayer player, CompoundTag view) {
        FriendlyByteBuf measured = new FriendlyByteBuf(Unpooled.buffer());
        measured.writeNbt(view);
        views++;
        viewBytes += measured.readableBytes();
        measured.release();
        AstraPorta.platform().send(player, new GateViewPayload(view));
    }

    private record Notice(String key, long tick) {
    }

    private static final Map<UUID, Notice> NOTICES = new HashMap<>();
    private static final long NOTICE_TICKS = 100;

    /** Tells the player, above the hot bar and in their open screen. */
    public static void say(ServerPlayer player, String key) {
        NOTICES.put(player.getUUID(), new Notice(key, player.level().getServer().getTickCount()));
        player.sendOverlayMessage(Component.translatable(key));
    }
}
