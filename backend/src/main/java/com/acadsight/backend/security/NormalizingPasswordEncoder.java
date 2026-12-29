package com.acadsight.backend.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Map;

/**
 * New hashes are PBKDF2-HMAC-SHA256, which has no input length limit, so long or
 * non-Latin passwords are never truncated. Hashes created before this change are
 * plain BCrypt; they still verify and are re-hashed at the next successful login.
 * Passwords are Unicode NFC normalised so that the same text typed on different
 * keyboards produces the same hash.
 */
public final class NormalizingPasswordEncoder implements PasswordEncoder {

    public static final String CURRENT_ID = "pbkdf2-v1";
    private static final int ITERATIONS = 600_000;

    private final PasswordEncoder delegate;

    private NormalizingPasswordEncoder(PasswordEncoder delegate) {
        this.delegate = delegate;
    }

    public static NormalizingPasswordEncoder create() {
        PasswordEncoder pbkdf2 = new Pbkdf2PasswordEncoder(
                "", 16, ITERATIONS, Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
        DelegatingPasswordEncoder delegating =
                new DelegatingPasswordEncoder(CURRENT_ID, Map.of(CURRENT_ID, pbkdf2));
        delegating.setDefaultPasswordEncoderForMatches(new BCryptPasswordEncoder());
        return new NormalizingPasswordEncoder(delegating);
    }

    @Override
    public String encode(CharSequence rawPassword) {
        return delegate.encode(normalize(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        String normalized = normalize(rawPassword);
        // BCrypt would silently ignore everything after byte 72, so refuse instead.
        if (encodedPassword.startsWith("$2") && normalized.getBytes(StandardCharsets.UTF_8).length > 72) {
            return false;
        }
        return delegate.matches(normalized, encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return delegate.upgradeEncoding(encodedPassword);
    }

    private static String normalize(CharSequence raw) {
        return Normalizer.normalize(raw, Normalizer.Form.NFC);
    }
}
