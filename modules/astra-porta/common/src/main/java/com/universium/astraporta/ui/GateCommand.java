package com.universium.astraporta.ui;

import com.mojang.brigadier.CommandDispatcher;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.world.WayBack;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.world.ReservedGates;
import java.util.Locale;
import java.util.Comparator;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/** {@code /astraporta stats} for operators, {@code /astraporta addresses} for them and for players in creative. */
public final class GateCommand {
    private GateCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // From 26.4 a node may require a permission only, so who may list addresses is asked when it is run.
        dispatcher.register(Commands.literal("astraporta")
                .then(Commands.literal("return").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    if (!AstraPorta.settings().emergencyReturn()) {
                        context.getSource().sendFailure(Component.translatable("astraporta.command.return.off"));
                        return 0;
                    }
                    WayBack.Result result = WayBack.go(player);
                    Component said = Component.translatable(
                            "astraporta.command.return." + result.name().toLowerCase(Locale.ROOT));
                    context.getSource().sendSuccess(() -> said, false);
                    return result == WayBack.Result.NONE ? 0 : 1;
                }))
                .then(Commands.literal("stats")
                        .requires(Commands.hasPermission(CommandPermission.GAMEMASTERS))
                        .executes(context -> {
                            var server = context.getSource().getServer();
                            String stats = GateRegistry.get(server).connections(server).stats()
                                    + ", " + GateControl.traffic();
                            context.getSource().sendSuccess(() -> Component.literal(stats), false);
                            return 1;
                        }))
                .then(Commands.literal("addresses").executes(context -> {
                    if (!operatorOrCreative(context.getSource())) {
                        context.getSource().sendFailure(
                                Component.translatable("astraporta.command.addresses.denied"));
                        return 0;
                    }
                    List<Component> lines = addresses(context.getSource().getServer());
                    // Only to who asked: an address is not for everybody.
                    lines.forEach(line -> context.getSource().sendSuccess(() -> line, false));
                    return lines.size();
                })));
    }

    private static boolean operatorOrCreative(CommandSourceStack source) {
        return Commands.<CommandSourceStack>hasPermission(CommandPermission.GAMEMASTERS).test(source)
                || source.getPlayer() != null && source.getPlayer().isCreative();
    }

    /**
     * One line for every gate the game or a data pack made, by dimension; every dimension has at least one. Gates of
     * players are theirs and are not listed.
     */
    public static List<Component> addresses(MinecraftServer server) {
        GateRegistry registry = GateRegistry.get(server);
        // Otherwise done once a second.
        ReservedGates.register(server, registry);
        return registry.all().stream()
                .filter(gate -> !gate.definition.isEmpty())
                .sorted(Comparator.comparing(GateRecord::dimension).thenComparing(gate -> gate.definition))
                .map(gate -> line(server, gate))
                .toList();
    }

    private static Component line(MinecraftServer server, GateRecord gate) {
        MutableComponent address = Component.literal(gate.address).withStyle(style -> style
                .withUnderlined(true)
                .withClickEvent(new ClickEvent.CopyToClipboard(gate.address))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("chat.copy.click"))));
        ReservedGates.Definition definition = ReservedGates.definition(gate.definition);
        Component name = definition == null || definition.description().isEmpty()
                ? Component.literal(gate.definition)
                : Component.translatable(definition.description());
        return Component.literal(gate.dimension() + "  ").append(address).append("  ").append(name)
                .append(" (").append(state(server, gate)).append(")");
    }

    private static Component state(MinecraftServer server, GateRecord gate) {
        Identifier id = Identifier.tryParse(gate.dimension());
        boolean known = id != null
                && server.getLevel(ResourceKey.<Level>create(Registries.DIMENSION, id)) != null;
        String key = "astraporta.command.addresses.";
        if (!known) {
            return Component.translatable(key + "unavailable");
        }
        return switch (gate.state()) {
            case PLACED -> Component.literal(gate.pos().toShortString());
            case RESERVED -> Component.translatable(key + "unbuilt");
            // A gate of the world that was taken apart is made again by dialing it, if how it looked is known.
            case CARRIED -> Component.translatable(key + (gate.blueprint() != null ? "rebuilt" : "unavailable"));
        };
    }
}
