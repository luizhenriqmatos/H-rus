package com.horus.identity.service;

import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

/** Regras de senha do Hórus. Usada no cadastro, no convite e na redefinição. */
@Component
public class PoliticaDeSenha {

    static final int MINIMO = 10;
    /** O BCrypt só considera os primeiros 72 bytes; acima disso a senha seria cortada em silêncio. */
    static final int MAXIMO_BYTES = 72;

    public void validar(String senha, String email) {
        if (senha == null || senha.length() < MINIMO) {
            throw new CadastroRecusado("senha", "A senha precisa ter pelo menos 10 caracteres.");
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
            throw new CadastroRecusado("senha", "A senha pode ter no máximo 72 caracteres.");
        }
        if (email != null && senha.strip().equalsIgnoreCase(email.strip())) {
            throw new CadastroRecusado("senha", "A senha não pode ser igual ao e-mail.");
        }
    }
}
