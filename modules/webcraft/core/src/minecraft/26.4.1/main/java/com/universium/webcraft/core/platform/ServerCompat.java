package com.universium.webcraft.core.platform;

import net.neoforged.fml.config.ModConfig;

/** Server calls that differ between Minecraft versions. */
public final class ServerCompat {
    private ServerCompat() {}

    /** The configuration that belongs to a server, may be overridden by a world and is sent to its players. */
    public static ModConfig.Type serverConfig() {
        return ModConfig.Type.SYNCED;
    }

    public static <T extends net.minecraft.server.permissions.PermissionSetSupplier> java.util.function.Predicate<T> owners() {
        return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_OWNERS);
    }
}
