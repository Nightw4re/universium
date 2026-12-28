package com.universium.webcraft.essentials.wasm;

import com.universium.webcraft.essentials.shadow.runtime.Instance;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * The rules of WebCraft Essentials, written in Rust and run as WebAssembly. An object is one instance with its
 * own memory, so calls take turns; they are short.
 */
public final class EssentialsRules {
    private static final EssentialsRules STATELESS = new EssentialsRules();
    private Instance instance;

    /** An instance of its own, for rules that keep state. */
    public EssentialsRules() {
    }

    /** {@code 0} issued, {@code 1} no room, {@code 2} the code is taken. */
    public int issue(long now, int capacity, UUID player, String name, String code) {
        return (int) number("we_issue", pack(id(player), utf8(name), utf8(code)), now, capacity);
    }

    /** The first byte is the outcome; a redeemed code is followed by the player's id and name. */
    public byte[] redeem(long now, String code, UUID attempt) {
        return bytes("we_redeem", pack(utf8(code), id(attempt)), now);
    }

    public static boolean value(String text) {
        return STATELESS.number("we_value", utf8(text)) != 0;
    }

    public static boolean projectEmail(String value) {
        return STATELESS.number("we_project_email", utf8(value)) != 0;
    }

    public static boolean projectUrl(String value) {
        return STATELESS.number("we_project_url", utf8(value)) != 0;
    }

    /** {@code 0} missing, {@code 1} ambiguous, {@code 2} declared, {@code 3} multiple, {@code 4} conflicting. */
    public static int license(Iterable<String> placesAndTexts, boolean ambiguousNotice) {
        var arguments = new java.util.ArrayList<byte[]>();
        for (String value : placesAndTexts) arguments.add(utf8(value));
        return (int) STATELESS.number("we_license", pack(arguments.toArray(byte[][]::new)), ambiguousNotice ? 1 : 0);
    }

    /** The modpack name or version to publish, or {@code null}. */
    public static String identity(String value) {
        byte[] result = STATELESS.bytes("we_identity", utf8(value));
        return result.length == 0 ? null : new String(result, StandardCharsets.UTF_8);
    }

    private static byte[] id(UUID uuid) {
        return ByteBuffer.allocate(16).putLong(uuid.getMostSignificantBits()).putLong(uuid.getLeastSignificantBits()).array();
    }

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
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
    private synchronized long number(String function, byte[] input, long... more) {
        int address = write(input);
        long result = call(function, arguments(address, input.length, more));
        call("we_free", address, input.length);
        return (int) result;
    }

    /** Calls a function that takes a buffer (and further numbers) and answers with bytes. */
    private synchronized byte[] bytes(String function, byte[] input, long... more) {
        int address = write(input);
        long result = call(function, arguments(address, input.length, more));
        call("we_free", address, input.length);
        int at = (int) (result >>> 32);
        int length = (int) result;
        byte[] bytes = instance.memory().readBytes(at, length);
        call("we_free", at, length);
        return bytes;
    }

    private static long[] arguments(int address, int length, long[] more) {
        long[] arguments = new long[more.length + 2];
        arguments[0] = address;
        arguments[1] = length;
        System.arraycopy(more, 0, arguments, 2, more.length);
        return arguments;
    }

    private int write(byte[] input) {
        int address = (int) call("we_alloc", input.length);
        instance.memory().write(address, input);
        return address;
    }

    private long call(String function, long... arguments) {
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
