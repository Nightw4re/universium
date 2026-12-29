package com.universium.astraporta.core.address;

/**
 * How a writing hides the address it holds. A data pack names it: {@code reverse} writes it backwards, {@code shift:N}
 * moves every character N places on through 0-9 and A-Z. The finder has to undo it.
 */
public final class Puzzle {
    private static final String SYMBOLS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private Puzzle() {
    }

    /** The address as the writing shows it; unchanged for no puzzle or one that is not known. */
    public static String conceal(String address, String puzzle) {
        if (puzzle.equals("reverse")) {
            return new StringBuilder(address).reverse().toString();
        }
        if (puzzle.matches("shift:\\d{1,3}")) {
            int shift = Integer.parseInt(puzzle.substring(6));
            StringBuilder hidden = new StringBuilder();
            for (char c : address.toCharArray()) {
                int at = SYMBOLS.indexOf(c);
                hidden.append(at < 0 ? c : SYMBOLS.charAt((at + shift) % SYMBOLS.length()));
            }
            return hidden.toString();
        }
        return address;
    }
}
