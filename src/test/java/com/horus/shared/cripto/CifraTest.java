package com.horus.shared.cripto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class CifraTest {

    static final String CHAVE = Base64.getEncoder().encodeToString(new byte[32]);
    static final String OUTRA_CHAVE =
            Base64.getEncoder().encodeToString("x".repeat(32).getBytes());

    Cifra cifra = new Cifra(CHAVE);

    @Test
    void cifraEDecifraDeVolta() {
        String cifrado = cifra.cifrar("JBSWY3DPEHPK3PXP");

        assertThat(cifrado).doesNotContain("JBSWY3DPEHPK3PXP");
        assertThat(cifra.decifrar(cifrado)).isEqualTo("JBSWY3DPEHPK3PXP");
    }

    @Test
    void mesmoTextoGeraResultadosDiferentes() {
        assertThat(cifra.cifrar("abc")).isNotEqualTo(cifra.cifrar("abc"));
    }

    @Test
    void textoAlteradoNoBancoEhRecusado() {
        byte[] bytes = Base64.getDecoder().decode(cifra.cifrar("segredo"));
        bytes[bytes.length - 1] ^= 1;

        assertThatThrownBy(() -> cifra.decifrar(Base64.getEncoder().encodeToString(bytes)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void chaveErradaNaoDecifra() {
        String cifrado = cifra.cifrar("segredo");

        assertThatThrownBy(() -> new Cifra(OUTRA_CHAVE).decifrar(cifrado)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void recusaChaveAusenteOuDeTamanhoErrado() {
        assertThatThrownBy(() -> new Cifra("")).hasMessageContaining("HORUS_CHAVE_CIFRA");
        assertThatThrownBy(() -> new Cifra(Base64.getEncoder().encodeToString(new byte[16])))
                .hasMessageContaining("32 bytes");
        assertThatThrownBy(() -> new Cifra("não é base64!")).hasMessageContaining("Base64");
    }
}
