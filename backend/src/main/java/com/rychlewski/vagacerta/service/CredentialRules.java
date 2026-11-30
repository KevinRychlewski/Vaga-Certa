package com.rychlewski.vagacerta.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class CredentialRules {

    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

    private CredentialRules() {
    }

    static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    static boolean exceedsBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES;
    }
}
