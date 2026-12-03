package com.horus.identity.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PoliticaDeSenhaTest {

    PoliticaDeSenha politica = new PoliticaDeSenha();

    @Test
    void aceitaSenhaDeDezCaracteres() {
        assertThatCode(() -> politica.validar("abcdefghij", "a@b.com")).doesNotThrowAnyException();
    }

    @Test
    void recusaSenhaAcimaDe72Bytes() {
        // "ç" ocupa 2 bytes: 37 caracteres = 74 bytes, que o BCrypt cortaria em silêncio
        assertThatThrownBy(() -> politica.validar("ç".repeat(37), "a@b.com")).hasMessageContaining("no máximo 72");
    }

    @Test
    void recusaSenhaNula() {
        assertThatThrownBy(() -> politica.validar(null, "a@b.com")).isInstanceOf(CadastroRecusado.class);
    }
}
