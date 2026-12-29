package com.universium.astraporta.core.address;

/**
 * What a key of the computer keyboard writes into an address, letters always as capitals. The layout decides the letters; the digit keys also
 * work where the layout puts other characters on them, as the Czech one does.
 */
public final class AddressKeys {
    private static final int TOP_ROW_1 = 30;
    private static final int TOP_ROW_0 = 39;
    private static final int KEYPAD_1 = 89;
    private static final int KEYPAD_0 = 98;
    private static final String DIGITS = "1234567890";

    private AddressKeys() {
    }

    /**
     * @param scancode the physical key, numbered as USB does
     * @param keycode the character the layout puts on it
     * @return the character for the address, or 0 when the key writes none
     */
    public static char character(int scancode, int keycode) {
        if (keycode >= 'a' && keycode <= 'z') {
            return (char) (keycode - 'a' + 'A');
        }
        if (keycode >= 'A' && keycode <= 'Z') {
            return (char) keycode;
        }
        if (keycode >= '0' && keycode <= '9') {
            return (char) keycode;
        }
        if (scancode >= TOP_ROW_1 && scancode <= TOP_ROW_0) {
            return DIGITS.charAt(scancode - TOP_ROW_1);
        }
        if (scancode >= KEYPAD_1 && scancode <= KEYPAD_0) {
            return DIGITS.charAt(scancode - KEYPAD_1);
        }
        return 0;
    }
}
