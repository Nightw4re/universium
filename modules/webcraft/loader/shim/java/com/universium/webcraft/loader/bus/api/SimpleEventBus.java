package com.universium.webcraft.loader.bus.api;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Listeners run by priority, then in the order they were added. */
public final class SimpleEventBus implements IEventBus {
    private record Listener(EventPriority priority, Class<?> type, Consumer<Event> consumer) {}

    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    @Override
    @SuppressWarnings("unchecked")
    public <T extends Event> void addListener(EventPriority priority, boolean receiveCanceled, Class<T> type, Consumer<T> listener) {
        listeners.add(new Listener(priority, type, (Consumer<Event>) listener));
    }

    @Override
    public <T extends Event> T post(T event) {
        var matching = new ArrayList<>(listeners.stream().filter(listener -> listener.type().isInstance(event)).toList());
        matching.sort(Comparator.comparing(Listener::priority));
        matching.forEach(listener -> listener.consumer().accept(event));
        return event;
    }
}
