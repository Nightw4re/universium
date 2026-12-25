package com.universium.astranavis.gametest;

import com.universium.astranavis.AstraNavis;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Ticks the shared client smoke test when the system property {@code astranavis.smoke} is set. */
@Mod(value = AstraNavis.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientSmoke {
    public NeoForgeClientSmoke() {
        if (Boolean.getBoolean("astranavis.smoke")) {
            ClientSmoke smoke = new ClientSmoke();
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> smoke.tick(Minecraft.getInstance()));
        }
        String role = System.getProperty("astranavis.role");
        if (role != null) {
            ServerSmoke smoke = new ServerSmoke(role);
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> smoke.tick(Minecraft.getInstance()));
        }
    }
}
