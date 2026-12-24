package com.universium.astranavis.forge;

import com.universium.astranavis.AstraNavis;
import net.minecraftforge.fml.common.Mod;

@Mod(AstraNavis.MOD_ID)
public final class AstraNavisForge {
    public AstraNavisForge() {
        AstraNavis.init();
    }
}
