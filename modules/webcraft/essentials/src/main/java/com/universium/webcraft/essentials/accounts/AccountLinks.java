package com.universium.webcraft.essentials.accounts;

import com.universium.webcraft.essentials.wasm.EssentialsRules;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.function.LongSupplier;

final class AccountLinks {
    static final Duration CODE_LIFETIME = Duration.ofMinutes(5);
    static final Duration RETRY_LIFETIME = Duration.ofMinutes(5);
    static final int ATTEMPTS_PER_MINUTE = 60;
    private static final int CAPACITY = 4096;
    private static final SecureRandom RANDOM = new SecureRandom();

    record Player(UUID uuid, String name) {}

    enum Outcome { REDEEMED, INVALID_CODE, ATTEMPT_CONFLICT, RATE_LIMITED }

    record Redemption(Outcome outcome, Player player) {
        Redemption(Outcome outcome) {
            this(outcome, null);
        }
    }

    private final LongSupplier clock;
    private final int capacity;
    private final EssentialsRules rules = new EssentialsRules();

    AccountLinks() {
        this(System::nanoTime, CAPACITY);
    }

    AccountLinks(LongSupplier clock, int capacity) {
        this.clock = clock;
        this.capacity = capacity;
    }

    synchronized String issue(UUID uuid, String name) {
        long now = clock.getAsLong();
        var random = new byte[12];
        while (true) {
            RANDOM.nextBytes(random);
            String code = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            int result = rules.issue(now, capacity, uuid, name, code);
            if (result != 2) return result == 0 ? code : null;
        }
    }

    synchronized Redemption redeem(String code, UUID attemptId) {
        byte[] result = rules.redeem(clock.getAsLong(), code, attemptId);
        if (result[0] != 0) return new Redemption(Outcome.values()[result[0]]);
        var bytes = ByteBuffer.wrap(result, 1, result.length - 1);
        var uuid = new UUID(bytes.getLong(), bytes.getLong());
        return new Redemption(Outcome.REDEEMED, new Player(uuid, StandardCharsets.UTF_8.decode(bytes).toString()));
    }
}
