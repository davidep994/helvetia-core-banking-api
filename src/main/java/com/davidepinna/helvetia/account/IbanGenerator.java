package com.davidepinna.helvetia.account;

import java.security.SecureRandom;

/**
 * Generates and validates Swiss IBANs (ISO 13616, mod-97 check digits).
 * Format: CH + 2 check digits + 5-digit bank clearing + 12-digit account number.
 * The clearing number is fictional: Helvetia Bank does not exist and the
 * generated IBANs must never be used for real payments.
 */
public final class IbanGenerator {

    private static final String COUNTRY_CODE = "CH";
    private static final String BANK_CLEARING = "99999"; // fictional, for demo only
    private static final int ACCOUNT_NUMBER_DIGITS = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private IbanGenerator() {
        // utility class
    }

    public static String generate() {
        long accountNumber = RANDOM.nextLong(1_000_000_000_000L);
        String bban = BANK_CLEARING + String.format("%012d", accountNumber);
        return COUNTRY_CODE + checkDigits(bban) + bban;
    }

    public static boolean isValid(String iban) {
        if (iban == null) {
            return false;
        }
        String normalized = iban.replace(" ", "").toUpperCase();
        if (!normalized.matches("CH\\d{19}")) {
            return false;
        }
        String rearranged = normalized.substring(4) + normalized.substring(0, 4);
        return mod97(rearranged) == 1;
    }

    public static String format(String iban) {
        String normalized = iban.replace(" ", "").toUpperCase();
        return normalized.replaceAll("(.{4})", "$1 ").trim();
    }

    private static String checkDigits(String bban) {
        int check = 98 - mod97(bban + COUNTRY_CODE + "00");
        return String.format("%02d", check);
    }

    private static int mod97(String value) {
        int remainder = 0;
        for (char c : value.toCharArray()) {
            if (Character.isDigit(c)) {
                remainder = (remainder * 10 + (c - '0')) % 97;
            } else {
                int letterValue = c - 'A' + 10; // A=10 ... Z=35
                remainder = (remainder * 10 + letterValue / 10) % 97;
                remainder = (remainder * 10 + letterValue % 10) % 97;
            }
        }
        return remainder;
    }
}