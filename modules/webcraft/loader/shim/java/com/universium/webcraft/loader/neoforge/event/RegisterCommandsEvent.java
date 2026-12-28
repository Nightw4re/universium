package com.universium.webcraft.loader.neoforge.event;

import com.mojang.brigadier.CommandDispatcher;
import com.universium.webcraft.loader.bus.api.Event;
import net.minecraft.commands.CommandSourceStack;

public final class RegisterCommandsEvent extends Event {
    private final CommandDispatcher<CommandSourceStack> dispatcher;

    public RegisterCommandsEvent(CommandDispatcher<CommandSourceStack> dispatcher) {
        this.dispatcher = dispatcher;
    }

    public CommandDispatcher<CommandSourceStack> getDispatcher() {
        return dispatcher;
    }
}
