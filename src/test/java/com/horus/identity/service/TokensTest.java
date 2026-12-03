package com.horus.identity.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TokensTest {

    Tokens tokens = new Tokens();

    TokensTest() throws Exception {}

    @Test
    void tokenTem256BitsEmBase64ParaUrl() {
        String t = tokens.novo();

        assertThat(t).hasSize(43).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void tokensNaoSeRepetem() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            assertThat(vistos.add(tokens.novo())).isTrue();
        }
    }

    @Test
    void hashEhSha256EmHexadecimal() {
        // Valor de referência do SHA-256 de "abc" (FIPS 180-2)
        assertThat(tokens.hash("abc")).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
