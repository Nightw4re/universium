package com.universium.astraporta.neoforge;

import com.universium.astraporta.AstraPorta;
import net.neoforged.fml.common.Mod;

@Mod(AstraPorta.MOD_ID)
public final class AstraPortaNeoForge {
    public AstraPortaNeoForge() {
        AstraPorta.init(() -> "NeoForge");
    }
}
