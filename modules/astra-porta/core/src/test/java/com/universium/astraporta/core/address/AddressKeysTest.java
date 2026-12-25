package com.universium.astraporta.core.address;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AddressKeysTest {
    @Test
    void lettersFollowTheLayout() {
        // The key where US keyboards have Y writes Z on a Czech one.
        assertEquals('Z', AddressKeys.character(28, 'z'));
    }

    @Test
    void eitherCaseIsWrittenAsCapitalsAndCanBePasted() {
        assertEquals('A', AddressKeys.character(4, 'a'));
        assertEquals('A', AddressKeys.character(4, 'A'));
        assertEquals("AB12CD3", Addresses.parse(" ab12Cd3\n").orElseThrow());
    }

    @Test
    void digitKeysWriteDigitsOnEveryLayout() {
        assertEquals('1', AddressKeys.character(30, '1'));
        assertEquals('2', AddressKeys.character(31, 'ě'));
        assertEquals('0', AddressKeys.character(39, 'é'));
        assertEquals('1', AddressKeys.character(89, 1073741913));
        assertEquals('0', AddressKeys.character(98, 1073741922));
    }

    @Test
    void otherKeysWriteNothing() {
        assertEquals(0, AddressKeys.character(44, ' '));
        assertEquals(0, AddressKeys.character(43, '\t'));
        assertEquals(0, AddressKeys.character(80, 1073741904));
    }
}
