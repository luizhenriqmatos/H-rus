package com.horus.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.horus.identity.repository.TentativaLoginRepository;
import com.horus.identity.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

class TentativasLoginTest {

    Instant agora = Instant.parse("2026-12-03T15:00:00Z");
    TentativaLoginRepository repositorio = mock(TentativaLoginRepository.class);
    TentativasLogin tentativas = new TentativasLogin(
            repositorio,
            mock(UsuarioRepository.class),
            Clock.fixed(agora, ZoneOffset.UTC),
            mock(TransactionTemplate.class));

    @Test
    void contaSoAsFalhasDosUltimos15Minutos() {
        when(repositorio.countByEmailAndIpAndSucessoFalseAndEmAfter(
                        eq("bia@x.com"), eq("1.2.3.4"), eq(agora.minusSeconds(15 * 60))))
                .thenReturn(5L);

        assertThat(tentativas.bloqueado("  Bia@X.com ", "1.2.3.4")).isTrue();
    }

    @Test
    void abaixoDoLimiteNaoBloqueia() {
        when(repositorio.countByEmailAndIpAndSucessoFalseAndEmAfter(any(), any(), any()))
                .thenReturn(4L);

        assertThat(tentativas.bloqueado("bia@x.com", "1.2.3.4")).isFalse();
    }
}
