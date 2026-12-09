package com.universium.webcraft.essentials.server;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Runs a refresh on the server thread at a fixed period, independent of game ticks.
 *
 * <p>Minecraft 1.21.2 and later pause an empty dedicated server ({@code pause-when-empty-seconds}). A paused server
 * fires no {@code ServerTickEvent}, but its main loop still runs queued tasks, so a refresh submitted through the
 * server's executor keeps wall-clock values such as uptime current. Callers throttle the refresh themselves.
 */
final class IdleRefresh implements AutoCloseable {
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(runnable -> {
        var thread = new Thread(runnable, "WebCraft server info refresh");
        thread.setDaemon(true);
        return thread;
    });

    IdleRefresh(Executor serverThread, Runnable refresh, long period, TimeUnit unit) {
        timer.scheduleAtFixedRate(() -> {
            try {
                serverThread.execute(refresh);
            } catch (RejectedExecutionException ignored) {
                // The server is shutting down; the stopping event closes this timer.
            }
        }, period, period, unit);
    }

    @Override
    public void close() {
        timer.shutdownNow();
    }
}
