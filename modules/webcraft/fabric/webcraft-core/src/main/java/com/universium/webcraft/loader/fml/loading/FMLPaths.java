package com.universium.webcraft.loader.fml.loading;

import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public enum FMLPaths {
    GAMEDIR, CONFIGDIR;

    public Path get() {
        return this == GAMEDIR ? FabricLoader.getInstance().getGameDir() : FabricLoader.getInstance().getConfigDir();
    }
}
