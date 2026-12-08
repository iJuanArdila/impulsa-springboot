package com.example.demo.config;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * BCrypt solo procesa los primeros 72 bytes de la contraseña y descarta el resto.
 * Por eso primero se hace un pre-hash con SHA-256 (siempre 44 caracteres en Base64)
 * y luego BCrypt aplica la sal y el factor de costo sobre ese resultado.
 *
 *   contraseña (cualquier largo) -> SHA-256 -> Base64 (44 chars) -> BCrypt -> hash de 60 chars en BD
 */
public class Sha256BCryptPasswordEncoder implements PasswordEncoder {

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence rawPassword) {
        return bcrypt.encode(preHash(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return bcrypt.matches(preHash(rawPassword), encodedPassword);
    }

    private String preHash(CharSequence rawPassword) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            // Toda JVM está obligada a incluir SHA-256, así que esto no debería ocurrir
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
