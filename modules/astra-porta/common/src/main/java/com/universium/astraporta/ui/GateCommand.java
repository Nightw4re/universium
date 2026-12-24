package com.universium.astraporta.ui;

import com.mojang.brigadier.CommandDispatcher;
import com.universium.astraporta.gate.GateRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /astraporta stats}, for operators. */
public final class GateCommand {
    private GateCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("astraporta")
                .requires(Commands.hasPermission(CommandPermission.GAMEMASTERS))
                .then(Commands.literal("stats").executes(context -> {
                    var server = context.getSource().getServer();
                    String stats = GateRegistry.get(server).connections(server).stats()
                            + ", " + GateControl.traffic();
                    context.getSource().sendSuccess(() -> Component.literal(stats), false);
                    return 1;
                })));
    }
}
