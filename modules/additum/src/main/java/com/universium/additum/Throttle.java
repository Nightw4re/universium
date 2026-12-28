package com.universium.additum;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sends files to connecting players in chunks, no faster than the operator of the server allows and slower while
 * the server is busy. No Minecraft classes, so it can be tested alone.
 */
final class Throttle {
    /** config/additum/download.json */
    static final class Settings {
        /** Size of one chunk. */
        int chunk_kb = 128;
        int player_kb_per_second = 2048;
        /** All players who are downloading, together. */
        int total_kb_per_second = 8192;
        /** The server counts as busy while an average tick takes longer than this; 50 is where it starts to lag. */
        float busy_tick_ms = 45;
        /** Part of the speed that is left while it is busy. */
        float busy_share = 0.25f;

        static Settings load(Path config) throws IOException {
            Path file = config.resolve("download.json");
            if (!Files.exists(file)) {
                Files.createDirectories(config);
                Files.writeString(file, new Gson().newBuilder().setPrettyPrinting().create().toJson(new Settings()));
            }
            Settings settings;
            try {
                settings = new Gson().fromJson(Guard.json(Files.readAllBytes(file), 1 << 16), Settings.class);
            } catch (RuntimeException e) {
                throw new IOException("download.json: " + e.getMessage(), e);
            }
            Guard.range(settings.chunk_kb, 16, Mirror.CHUNK / 1024, "download.json: chunk_kb");
            Guard.range(settings.player_kb_per_second, 64, 1 << 20, "download.json: player_kb_per_second");
            Guard.range(settings.total_kb_per_second, 64, 1 << 20, "download.json: total_kb_per_second");
            Guard.range(settings.busy_tick_ms, 10, 1000, "download.json: busy_tick_ms");
            Guard.range(settings.busy_share, 0.05f, 1, "download.json: busy_share");
            return settings;
        }
    }

    /** Where the chunks of one player go. */
    interface Sink {
        void send(String hash, int offset, byte[] data);

        boolean open();

        /** False while what was sent before has not left yet: more would only pile up in the server's memory. */
        default boolean ready() {
            return true;
        }

        /** Sending threw; the player cannot be served. */
        default void failed(Throwable error) {
        }
    }

    private static final class Job {
        String hash;
        byte[] bytes;
        Sink sink;
        int offset;
        double allowance;
    }

    private final Settings settings;
    private final Map<Object, Job> jobs = new LinkedHashMap<>();
    private double allowance;

    Throttle(Settings settings) {
        this.settings = settings;
    }

    /** @return false while the player's previous file is still on its way */
    synchronized boolean offer(Object player, String hash, byte[] bytes, Sink sink) {
        if (jobs.containsKey(player)) return false;
        Job job = new Job();
        job.hash = hash;
        job.bytes = bytes;
        job.sink = sink;
        jobs.put(player, job);
        return true;
    }

    synchronized boolean pending(Object player) {
        return jobs.containsKey(player);
    }

    /**
     * @param millis     since the last call
     * @param tickMillis how long the server's average tick takes
     */
    synchronized void pump(long millis, double tickMillis) {
        jobs.values().removeIf(job -> !job.sink.open());
        if (jobs.isEmpty()) {
            allowance = 0;
            return;
        }
        // A pause is not made up for by a burst.
        double seconds = Math.min(millis, 1000) / 1000.0 * (tickMillis > settings.busy_tick_ms ? settings.busy_share : 1);
        int chunk = settings.chunk_kb * 1024;
        double each = settings.player_kb_per_second * 1024.0 * seconds;
        double all = settings.total_kb_per_second * 1024.0 * seconds;
        // Up to one chunk is carried over, or speeds below a chunk a step would never add up.
        allowance = Math.min(allowance + all, chunk + all);
        for (Object player : new ArrayList<>(jobs.keySet())) {
            Job job = jobs.get(player);
            job.allowance = Math.min(job.allowance + each, chunk + each);
            boolean sent = false;
            try {
                if (!job.sink.ready()) continue;
                while (job.offset <= job.bytes.length) {
                    int size = Math.min(chunk, job.bytes.length - job.offset);
                    if (size > job.allowance || size > allowance) break;
                    job.sink.send(job.hash, job.offset, Arrays.copyOfRange(job.bytes, job.offset, job.offset + size));
                    job.allowance -= size;
                    allowance -= size;
                    job.offset += size;
                    sent = true;
                    if (job.offset >= job.bytes.length) break;
                }
            } catch (RuntimeException e) {
                // One player's broken connection must not hold up the others.
                jobs.remove(player);
                job.sink.failed(e);
                continue;
            }
            if (sent) {
                // Who was just served waits behind the others when the total is not enough for all.
                jobs.remove(player);
                if (job.offset < job.bytes.length) jobs.put(player, job);
            }
        }
    }
}
