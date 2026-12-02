package com.universium.webcraft.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ServerSettingsTest {
    @Test
    void networkAndSwaggerRequireExplicitConfiguration() {
        var settings = new ServerSettings();
        var instance = new InstanceSettings();
        assertFalse(settings.listenerEnabled.getDefault());
        assertFalse(settings.singleplayerEnabled.getDefault());
        assertFalse(instance.singleplayerAllowNetwork.getDefault());
        assertFalse(settings.apiDocsEnabled.getDefault());
        assertEquals("127.0.0.1", instance.bindAddress.getDefault());
        assertEquals(ApiTransport.HTTP, settings.apiTransport.getDefault());
        assertEquals(ApiTransport.INHERIT, settings.onlinePlayersTransport.getDefault());
        assertFalse(settings.advancementsEnabled.getDefault());
        assertFalse(settings.modAttributionsEnabled.getDefault());
        assertTrue(instance.advancementsLoopbackOnly.getDefault());
        assertEquals(ApiTransport.INHERIT, settings.advancementsTransport.getDefault());
    }
}
