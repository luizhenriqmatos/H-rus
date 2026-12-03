package com.horus.conta.web;

import com.horus.identity.repository.EmpresaRepository;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Formata datas no fuso da empresa ("03/12/2026 16:40"). */
@Component
class HoraLocal {

    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"));

    private final EmpresaRepository empresas;

    HoraLocal(EmpresaRepository empresas) {
        this.empresas = empresas;
    }

    Formatador da(UUID empresaId) {
        ZoneId zona = empresas.findById(empresaId)
                .map(e -> ZoneId.of(e.getFusoHorario()))
                .orElse(ZoneId.of("America/Bahia"));
        return new Formatador(zona);
    }

    /** Público e concreto: o Thymeleaf chama {@code hora.formatar(...)} por reflexão. */
    public static final class Formatador {
        private final ZoneId zona;

        Formatador(ZoneId zona) {
            this.zona = zona;
        }

        public String formatar(Instant instante) {
            return instante == null ? "—" : FORMATO.format(instante.atZone(zona));
        }
    }
}
