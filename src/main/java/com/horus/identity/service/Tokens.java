package com.horus.identity.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

/** Geração de tokens de link (256 bits aleatórios) e o hash SHA-256 que vai para o banco. */
@Component
class Tokens {

    private final SecureRandom aleatorio = new SecureRandom();
    private final MessageDigest modelo;

    Tokens() throws NoSuchAlgorithmException {
        this.modelo = MessageDigest.getInstance("SHA-256");
    }

    String novo() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
