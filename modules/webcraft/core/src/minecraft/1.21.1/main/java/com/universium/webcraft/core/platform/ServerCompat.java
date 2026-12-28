package com.universium.webcraft.core.platform;

import net.neoforged.fml.config.ModConfig;

/** Server calls that differ between Minecraft versions. */
public final class ServerCompat {
    private ServerCompat() {}

    /** The configuration that belongs to a server, may be overridden by a world and is sent to its players. */
    public static ModConfig.Type serverConfig() {
        return ModConfig.Type.SERVER;
    }

    /** The world folder whose files override the global server configuration. */
    public static final String WORLD_CONFIG_FOLDER = "serverconfig";
}
