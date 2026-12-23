package com.universium.astraporta.neoforge;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.universium.astraporta.AstraPorta;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.Test;

class LoadTest {
    @Test
    void theModLoads() {
        assertTrue(ModList.get().isLoaded(AstraPorta.MOD_ID));
    }
}
