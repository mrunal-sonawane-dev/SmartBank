package com.smartbank.web;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory login sessions (token -> who is logged in). */
final class Sessions {

    static final class Session {
        final String role;      // CUSTOMER or ADMIN
        final String account;   // account number (customers) or username (admin)
        volatile long expires;

        Session(String role, String account, long expires) {
            this.role = role;
            this.account = account;
            this.expires = expires;
        }
    }

    private static final long TTL_MS = 20L * 60 * 1000;   // 20 minutes of inactivity
    private static final Map<String, Session> MAP = new ConcurrentHashMap<>();
    private static final SecureRandom RND = new SecureRandom();

    private Sessions() {
    }

    static String create(String role, String account) {
        long now = System.currentTimeMillis();
        MAP.values().removeIf(s -> s.expires < now);
        byte[] b = new byte[24];
        RND.nextBytes(b);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        MAP.put(token, new Session(role, account, now + TTL_MS));
        return token;
    }

    static Session require(String token, String role) {
        Session s = token == null ? null : MAP.get(token);
        long now = System.currentTimeMillis();
        if (s == null || s.expires < now || !s.role.equals(role)) {
            if (token != null) {
                MAP.remove(token);
            }
            throw new BankException(401, "Your session has expired. Please sign in again.");
        }
        s.expires = now + TTL_MS;
        return s;
    }

    static void remove(String token) {
        if (token != null) {
            MAP.remove(token);
        }
    }
}
