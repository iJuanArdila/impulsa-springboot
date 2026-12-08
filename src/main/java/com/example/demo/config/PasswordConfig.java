package com.example.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfig {

    // Pre-hash SHA-256 + BCrypt, para no perder el límite de 72 bytes de BCrypt
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new Sha256BCryptPasswordEncoder();
    }
}
