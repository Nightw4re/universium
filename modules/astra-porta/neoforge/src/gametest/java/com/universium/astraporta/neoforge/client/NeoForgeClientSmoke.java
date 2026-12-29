package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.gametest.ClientSmoke;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Ticks the shared client smoke test when the system property {@code astraporta.smoke} is set. */
@Mod(value = AstraPorta.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientSmoke {
    public NeoForgeClientSmoke() {
        if (Boolean.getBoolean("astraporta.smoke")) {
            ClientSmoke smoke = new ClientSmoke(mod -> ModList.get().isLoaded(mod));
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> smoke.tick(Minecraft.getInstance()));
        }
    }
}
