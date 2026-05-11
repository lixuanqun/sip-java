package com.sip.ua.auth;

import java.util.Objects;

/** Username + password for Digest authentication. */
public record DigestCredentials(String username, String password) {
    public DigestCredentials {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
    }
}
