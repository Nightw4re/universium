package com.universium.astraporta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What every mod loader shares. */
public final class AstraPorta {
    public static final String MOD_ID = "astraporta";
    public static final Logger LOGGER = LoggerFactory.getLogger("Astra Porta");
    private static Platform platform;

    private AstraPorta() {
    }

    /** Called once by the entry point of the loader. */
    public static void init(Platform loader) {
        platform = loader;
        LOGGER.info("Astra Porta loaded on {}", loader.loaderName());
    }

    public static Platform platform() {
        return platform;
    }

    public static Settings settings() {
        return platform.settings();
    }
}
