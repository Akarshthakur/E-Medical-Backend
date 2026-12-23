package com.emedical.common;

import java.nio.charset.StandardCharsets;

/** Small input checks that answer with a message the user can act on. */
public final class Checks {

    private Checks() {
    }

    /** Returns the trimmed text, or an error when it is empty. */
    public static String text(String value, int max, String emptyMessage) {
        String text = optionalText(value, max);
        if (text.isEmpty()) {
            throw ApiException.badRequest(emptyMessage);
        }
        return text;
    }

    /** Returns the trimmed text, or "" when it is missing. */
    public static String optionalText(String value, int max) {
        String text = value == null ? "" : value.replace("\u0000", "").trim();
        if (text.length() > max) {
            throw ApiException.badRequest("The text is too long. Use at most " + max + " characters.");
        }
        return text;
    }

    /** BCrypt reads only the first 72 bytes, and Hindi letters need 3 bytes each. */
    public static void password(String password) {
        if (password == null || password.length() < 8) {
            throw ApiException.badRequest("Use a password with at least 8 characters.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("This password is too long. Choose a shorter one.");
        }
    }
}
