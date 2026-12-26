package com.davidepinna.helvetia.account;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IbanGeneratorTest {

    @Test
    void generatedIbanIsValidSwissIban() {
        String iban = IbanGenerator.generate();

        assertEquals(21, iban.length());
        assertTrue(iban.startsWith("CH"));
        assertEquals("99999", iban.substring(4, 9));
        assertTrue(IbanGenerator.isValid(iban));
    }

    @Test
    void generatedIbansAreUnique() {
        Set<String> ibans = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            ibans.add(IbanGenerator.generate());
        }
        assertEquals(1000, ibans.size());
    }

    @Test
    void knownValidIbanPassesValidation() {
        // Official Swiss example IBAN
        assertTrue(IbanGenerator.isValid("CH93 0076 2011 6238 5295 7"));
    }

    @Test
    void ibanWithWrongDigitFailsValidation() {
        assertFalse(IbanGenerator.isValid("CH93 0076 2011 6238 5295 8"));
    }

    @Test
    void rejectsNullShortAndForeignIbans() {
        assertFalse(IbanGenerator.isValid(null));
        assertFalse(IbanGenerator.isValid("CH93"));
        assertFalse(IbanGenerator.isValid("DE89370400440532013000"));
    }

    @Test
    void formatsInGroupsOfFour() {
        assertEquals("CH93 0076 2011 6238 5295 7",
                IbanGenerator.format("CH9300762011623852957"));
    }
}