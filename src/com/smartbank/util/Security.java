package com.smartbank.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** SHA-256 hashing so PINs / passwords are never stored in plain text. */
public class Security {

    public static String hash(String plain) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
