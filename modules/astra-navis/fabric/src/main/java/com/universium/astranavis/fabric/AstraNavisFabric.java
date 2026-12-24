package com.universium.astranavis.fabric;

import com.universium.astranavis.AstraNavis;
import net.fabricmc.api.ModInitializer;

public final class AstraNavisFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        AstraNavis.init();
    }
}
