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

    /** The world folder whose files override the global server configuration. */
    public static final String WORLD_CONFIG_FOLDER = "syncedconfig";

    /** Folders that may hold a world's instance settings, oldest convention first. */
    public static java.nio.file.Path[] worldConfigDirs(java.nio.file.Path world) {
        return new java.nio.file.Path[]{world.resolve("serverconfig"), world.resolve("syncedconfig")};
    }

    /** A setting that counts only when it comes from the world's own file, or {@code null}. */
    public static String worldOnlyValue(java.nio.file.Path loaded, java.nio.file.Path worldFile, String key, String value) {
        return worldFile.equals(loaded) ? value : null;
    }
}
