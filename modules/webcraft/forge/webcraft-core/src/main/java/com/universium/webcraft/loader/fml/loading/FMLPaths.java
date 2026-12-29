package com.universium.webcraft.loader.fml.loading;

import java.nio.file.Path;

public enum FMLPaths {
    GAMEDIR, CONFIGDIR;

    public Path get() {
        return (this == GAMEDIR ? net.minecraftforge.fml.loading.FMLPaths.GAMEDIR
                : net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR).get();
    }
}
