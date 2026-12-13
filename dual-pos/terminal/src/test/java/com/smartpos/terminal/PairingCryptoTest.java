package com.smartpos.terminal;

import org.junit.Test;
import static org.junit.Assert.*;

public class PairingCryptoTest {
    @Test public void matchesKnownHmacSha256Vector() throws Exception {
        assertEquals(
            "8e6760f4e6f87f0bd5efde87de5c461fcb4ffa127da870c0c144ea5a38c4496b",
            PairingCrypto.hmac("123456", "test-nonce"));
    }

    @Test public void acceptsOnlySixAsciiDigits() {
        assertTrue(PairingCrypto.isValidCode("000007"));
        assertFalse(PairingCrypto.isValidCode(null));
        assertFalse(PairingCrypto.isValidCode("12345"));
        assertFalse(PairingCrypto.isValidCode("1234567"));
        assertFalse(PairingCrypto.isValidCode("12A456"));
        assertFalse(PairingCrypto.isValidCode("１２３４５６"));
    }

    @Test public void rejectsInvalidCodeAndChallenge() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> PairingCrypto.hmac("1234", "nonce"));
        assertThrows(IllegalArgumentException.class, () -> PairingCrypto.hmac("12A456", "nonce"));
        assertThrows(IllegalArgumentException.class, () -> PairingCrypto.hmac("123456", ""));
        assertThrows(IllegalArgumentException.class, () -> PairingCrypto.hmac("123456", null));
        assertThrows(IllegalArgumentException.class, () -> PairingCrypto.hmac("123456", repeat('x', 129)));
    }

    @Test public void challengeChangesTheResponse() throws Exception {
        assertNotEquals(
            PairingCrypto.hmac("123456", "nonce-one"),
            PairingCrypto.hmac("123456", "nonce-two"));
    }

    @Test public void responseComparisonRejectsTampering() {
        assertTrue(PairingCrypto.constantTimeEquals("abc123", "abc123"));
        assertFalse(PairingCrypto.constantTimeEquals("abc123", "abc124"));
        assertFalse(PairingCrypto.constantTimeEquals("abc123", null));
        assertFalse(PairingCrypto.constantTimeEquals(null, "abc123"));
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }
}
