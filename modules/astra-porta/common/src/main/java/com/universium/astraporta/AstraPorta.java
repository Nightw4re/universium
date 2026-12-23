package com.universium.astraporta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What every mod loader shares. */
public final class AstraPorta {
    public static final String MOD_ID = "astra_porta";
    private static final Logger LOGGER = LoggerFactory.getLogger("Astra Porta");

    private AstraPorta() {
    }

    /** Called once by the entry point of the loader. */
    public static void init(Platform platform) {
        LOGGER.info("Astra Porta loaded on {}", platform.loaderName());
    }
}
