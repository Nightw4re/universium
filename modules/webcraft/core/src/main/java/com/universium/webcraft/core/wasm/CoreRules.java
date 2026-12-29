package com.universium.webcraft.core.wasm;

import com.universium.webcraft.core.shadow.runtime.Instance;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The rules of WebCraft Core, written in Rust and run as WebAssembly. An instance has one memory, so calls
 * take turns; they are short.
 */
public final class CoreRules {
    private static Instance instance;

    private CoreRules() {
    }

    /** The canonical form of an HTTP(S) origin, or {@code null}. */
    public static String origin(String value) {
        byte[] result = bytes("wc_origin", utf8(value));
        return result.length == 0 ? null : new String(result, StandardCharsets.UTF_8);
    }

    public static boolean originPermits(Iterable<String> configured, List<String> origins, List<String> hosts) {
        if (origins.size() > 1) return false;
        return number("wc_origin_permits", pack(lines(configured), lines(origins), lines(hosts))) != 0;
    }

    /** The permits left, or {@code -1 - left} when the request may not pass. */
    public static synchronized double rate(int perSecond, double permits, long elapsedNanos) {
        return Double.longBitsToDouble(call("wc_rate", perSecond, Double.doubleToRawLongBits(permits), elapsedNanos));
    }

    /** Where the {@code =} of a well written routeTransports entry is, or -1. */
    public static int transportEntry(String entry) {
        return (int) number("wc_transport_entry", utf8(entry));
    }

    /**
     * What a subscriber is sent: the first byte is 0 for the whole document, 1 for nothing, 2 for the patch
     * that follows; empty when the input was not valid.
     */
    public static byte[] patch(byte[] baseline, int status, byte[] current, int fullSize) {
        return bytes("wc_patch", pack(baseline, current), status, fullSize);
    }

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] lines(Iterable<String> values) {
        var lines = new StringBuilder();
        // A line break would split one value into two; such a value can match nothing anyway.
        for (String value : values) lines.append(value.replace('\n', '\u0000')).append('\n');
        return utf8(lines.toString());
    }

    private static byte[] pack(byte[]... arguments) {
        var packed = new ByteArrayOutputStream();
        for (byte[] argument : arguments) {
            for (int shift = 0; shift < 32; shift += 8) packed.write(argument.length >>> shift);
            packed.writeBytes(argument);
        }
        return packed.toByteArray();
    }

    /** Calls a function that takes a buffer (and further numbers) and answers with a number. */
    private static synchronized long number(String function, byte[] input, long... more) {
        int address = write(input);
        long result = call(function, arguments(address, input.length, more));
        call("wc_free", address, input.length);
        return (int) result;
    }

    /** Calls a function that takes a buffer (and further numbers) and answers with bytes. */
    private static synchronized byte[] bytes(String function, byte[] input, long... more) {
        int address = write(input);
        long result = call(function, arguments(address, input.length, more));
        call("wc_free", address, input.length);
        int at = (int) (result >>> 32);
        int length = (int) result;
        byte[] bytes = instance.memory().readBytes(at, length);
        call("wc_free", at, length);
        return bytes;
    }

    private static long[] arguments(int address, int length, long[] more) {
        long[] arguments = new long[more.length + 2];
        arguments[0] = address;
        arguments[1] = length;
        System.arraycopy(more, 0, arguments, 2, more.length);
        return arguments;
    }

    private static int write(byte[] input) {
        int address = (int) call("wc_alloc", input.length);
        instance.memory().write(address, input);
        return address;
    }

    private static long call(String function, long... arguments) {
        if (instance == null) {
            instance = Instance.builder(Rules.load()).withMachineFactory(Rules::create).build();
        }
        try {
            long[] result = instance.export(function).apply(arguments);
            return result == null || result.length == 0 ? 0 : result[0];
        } catch (RuntimeException exception) {
            // A trap may leave the memory half written; the next call starts over.
            instance = null;
            throw exception;
        }
    }
}
