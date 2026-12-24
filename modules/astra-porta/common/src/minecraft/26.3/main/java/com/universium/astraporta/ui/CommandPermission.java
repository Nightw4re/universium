package com.universium.astraporta.ui;

import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;

/** The level of an operator who runs the game, which the versions keep in different places. */
final class CommandPermission {
    static final PermissionCheck GAMEMASTERS = Commands.LEVEL_GAMEMASTERS;

    private CommandPermission() {
    }
}
