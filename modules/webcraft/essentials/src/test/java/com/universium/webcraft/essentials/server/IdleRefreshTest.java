package com.universium.webcraft.essentials.server;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdleRefreshTest {
    @Test
    void refreshesThroughTheServerExecutorWithoutTicks() throws InterruptedException {
        var serverThreadRuns = new AtomicInteger();
        var refreshed = new CountDownLatch(3);
        // Stands in for a paused server: no ticks, but queued tasks still run on its thread.
        Executor serverThread = task -> {
            serverThreadRuns.incrementAndGet();
            task.run();
        };
        try (var ignored = new IdleRefresh(serverThread, refreshed::countDown, 10, TimeUnit.MILLISECONDS)) {
            assertTrue(refreshed.await(2, TimeUnit.SECONDS), "refreshes keep arriving without game ticks");
        }
        assertTrue(serverThreadRuns.get() >= 3, "every refresh ran through the server executor");
    }

    @Test
    void stopsAfterCloseAndSurvivesARejectingServer() throws InterruptedException {
        var attempts = new AtomicInteger();
        Executor shuttingDown = task -> {
            attempts.incrementAndGet();
            throw new RejectedExecutionException("server stopping");
        };
        var refresh = new IdleRefresh(shuttingDown, () -> {}, 10, TimeUnit.MILLISECONDS);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (attempts.get() < 3 && System.nanoTime() < deadline) Thread.sleep(5);
        assertTrue(attempts.get() >= 3, "a rejected submission does not cancel later refreshes");
        refresh.close();
        Thread.sleep(50);
        int afterClose = attempts.get();
        Thread.sleep(100);
        assertEquals(afterClose, attempts.get(), "no refreshes after close");
    }
}
