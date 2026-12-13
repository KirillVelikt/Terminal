package com.smartpos.terminal;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Cryptographic helpers used only for local demo-app pairing. */
final class PairingCrypto {
    private PairingCrypto() { }

    static String hmac(String code, String nonce) throws GeneralSecurityException {
        if (!isValidCode(code)) throw new IllegalArgumentException("Pairing code must contain exactly six digits");
        if (nonce == null || nonce.isEmpty() || nonce.length() > 128)
            throw new IllegalArgumentException("Invalid pairing challenge");

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(code.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(nonce.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) hex.append(String.format(java.util.Locale.US, "%02x", value & 0xff));
        return hex.toString();
    }

    static boolean isValidCode(String code) {
        if (code == null || code.length() != 6) return false;
        for (int i = 0; i < code.length(); i++) {
            char ch = code.charAt(i);
            if (ch < '0' || ch > '9') return false;
        }
        return true;
    }

    static boolean constantTimeEquals(String expected, String supplied) {
        if (expected == null || supplied == null) return false;
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                supplied.getBytes(StandardCharsets.US_ASCII));
    }
}
