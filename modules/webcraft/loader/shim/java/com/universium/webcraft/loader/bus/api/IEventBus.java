package com.universium.webcraft.loader.bus.api;

import java.util.function.Consumer;

public interface IEventBus {
    <T extends Event> void addListener(EventPriority priority, boolean receiveCanceled, Class<T> type, Consumer<T> listener);

    default <T extends Event> void addListener(Class<T> type, Consumer<T> listener) {
        addListener(EventPriority.NORMAL, false, type, listener);
    }

    <T extends Event> T post(T event);
}
