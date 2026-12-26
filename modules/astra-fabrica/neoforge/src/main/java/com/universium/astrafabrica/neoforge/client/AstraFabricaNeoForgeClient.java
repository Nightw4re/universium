package com.universium.astrafabrica.neoforge.client;

import com.universium.astrafabrica.AstraFabrica;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = AstraFabrica.MOD_ID, dist = Dist.CLIENT)
public final class AstraFabricaNeoForgeClient {
    public AstraFabricaNeoForgeClient(IEventBus modBus) {
        ControllerRendering.register(modBus);
    }
}
