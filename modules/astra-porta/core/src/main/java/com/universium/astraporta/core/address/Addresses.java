package com.universium.astraporta.core.address;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

/** Public gate addresses: letters and digits, case does not matter. */
public final class Addresses {
    public static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    public static final int LENGTH = 7;

    /** A part of an address: which part of how many, and its characters. */
    public record Fragment(int index, int count, String text) {
    }

    private Addresses() {
    }

    /** The address in its stored form, or empty when the input is not one. */
    public static Optional<String> parse(String input) {
        if (input == null) {
            return Optional.empty();
        }
        String address = input.strip().toUpperCase(Locale.ROOT);
        return address.length() == LENGTH && address.chars().allMatch(c -> ALPHABET.indexOf(c) >= 0)
                ? Optional.of(address) : Optional.empty();
    }

    public static String generate(Random random, Predicate<String> taken) {
        while (true) {
            StringBuilder address = new StringBuilder();
            for (int i = 0; i < LENGTH; i++) {
                address.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            if (!taken.test(address.toString())) {
                return address.toString();
            }
        }
    }

    public static List<Fragment> split(String address, int count) {
        if (count < 1 || count > address.length()) {
            throw new IllegalArgumentException("Cannot split an address into " + count + " parts");
        }
        List<Fragment> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(new Fragment(i, count, address.substring(i * address.length() / count,
                    (i + 1) * address.length() / count)));
        }
        return out;
    }

    /** The address, when every part of it is there. */
    public static Optional<String> join(List<Fragment> fragments) {
        if (fragments.isEmpty()) {
            return Optional.empty();
        }
        int count = fragments.getFirst().count();
        String[] parts = new String[Math.max(count, 0)];
        for (Fragment fragment : fragments) {
            if (fragment.count() != count || fragment.index() < 0 || fragment.index() >= count) {
                return Optional.empty();
            }
            parts[fragment.index()] = fragment.text();
        }
        for (String part : parts) {
            if (part == null) {
                return Optional.empty();
            }
        }
        return parse(String.join("", parts));
    }
}
