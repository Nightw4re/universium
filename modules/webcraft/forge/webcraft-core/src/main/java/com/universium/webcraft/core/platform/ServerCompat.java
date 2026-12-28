package com.universium.webcraft.core.platform;

import net.minecraftforge.fml.config.ModConfig;

/** Server calls that differ between Minecraft versions and mod loaders. */
public final class ServerCompat {
    private ServerCompat() {}

    /**
     * Forge keeps its server configurations inside each world. The common type stays in the instance's config
     * folder, where the other loaders and the documentation have it.
     */
    public static ModConfig.Type serverConfig() {
        return ModConfig.Type.COMMON;
    }

    public static <T extends net.minecraft.server.permissions.PermissionSetSupplier> java.util.function.Predicate<T> owners() {
        return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_OWNERS);
    }

    /** The world folder whose files override the global server configuration. */
    public static final String WORLD_CONFIG_FOLDER = "serverconfig";

    /** Folders that may hold a world's instance settings, oldest convention first. */
    public static java.nio.file.Path[] worldConfigDirs(java.nio.file.Path world) {
        return new java.nio.file.Path[]{world.resolve("serverconfig")};
    }
}
