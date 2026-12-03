package com.horus.shared.cripto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cifra AES-256-GCM para segredos guardados no banco (ex.: segredo do 2FA). O resultado é
 * Base64(iv de 12 bytes + texto cifrado + etiqueta de 16 bytes). A etiqueta faz qualquer alteração no
 * banco ser detectada na hora de decifrar.
 *
 * <p>A chave vem da variável de ambiente {@code HORUS_CHAVE_CIFRA}: 32 bytes aleatórios em Base64.
 */
@Component
public class Cifra {

    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_ETIQUETA_BITS = 128;

    private final SecretKey chave;
    private final SecureRandom aleatorio = new SecureRandom();

    public Cifra(@Value("${horus.chave-cifra:}") String chaveBase64) {
        if (chaveBase64 == null || chaveBase64.isBlank()) {
            throw new IllegalStateException("Defina a variável de ambiente HORUS_CHAVE_CIFRA (32 bytes em Base64).");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(chaveBase64.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("HORUS_CHAVE_CIFRA não está em Base64.", e);
        }
        if (bytes.length != 32) {
            throw new IllegalStateException("HORUS_CHAVE_CIFRA precisa ter 32 bytes; tem " + bytes.length + ".");
        }
        this.chave = new SecretKeySpec(bytes, "AES");
    }

    public String cifrar(String texto) {
        byte[] iv = new byte[TAMANHO_IV];
        aleatorio.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_ETIQUETA_BITS, iv));
            byte[] cifrado = cipher.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder()
                    .encodeToString(ByteBuffer.allocate(iv.length + cifrado.length)
                            .put(iv)
                            .put(cifrado)
                            .array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar", e);
        }
    }

    public String decifrar(String base64) {
        try {
            ByteBuffer dados = ByteBuffer.wrap(Base64.getDecoder().decode(base64));
            byte[] iv = new byte[TAMANHO_IV];
            dados.get(iv);
            byte[] cifrado = new byte[dados.remaining()];
            dados.get(cifrado);
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_ETIQUETA_BITS, iv));
            return new String(cipher.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException | java.nio.BufferUnderflowException e) {
            // Não revela o motivo (chave errada x dado adulterado): só que não dá para confiar no valor.
            throw new IllegalStateException("Não foi possível decifrar o valor guardado", e);
        }
    }
}
