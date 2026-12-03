package com.horus.identity.service;

import com.horus.identity.domain.CodigoRecuperacao;
import com.horus.identity.repository.CodigoRecuperacaoRepository;
import com.horus.shared.auditoria.Acao;
import com.horus.shared.auditoria.Auditoria;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Códigos de recuperação do 2FA: 10 por vez, formato XXXX-XXXX, cada um vale uma vez. Servem para entrar quem
 * perdeu o celular. Só o hash vai para o banco; o texto aparece uma única vez, na hora de gerar.
 */
@Service
public class CodigosRecuperacaoService {

    public static final int QUANTIDADE = 10;
    /** Sem 0/O e 1/I/L, que se confundem ao ler e digitar. 32 símbolos x 8 posições = 40 bits por código. */
    private static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private final CodigoRecuperacaoRepository codigos;
    private final DoisFatoresService doisFatores;
    private final Tokens hash;
    private final Auditoria auditoria;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();

    CodigosRecuperacaoService(
            CodigoRecuperacaoRepository codigos,
            DoisFatoresService doisFatores,
            Tokens hash,
            Auditoria auditoria,
            Clock relogio) {
        this.codigos = codigos;
        this.doisFatores = doisFatores;
        this.hash = hash;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /** Gera códigos novos (invalida os anteriores). Exige um código atual do app. */
    @Transactional
    public List<String> gerar(UUID usuarioId, String codigoDoApp) {
        if (!doisFatores.conferirNoLogin(usuarioId, codigoDoApp)) {
            throw new CadastroRecusado("codigo", "Código do app não confere.");
        }
        Instant agora = relogio.instant();
        codigos.invalidarTodos(usuarioId, agora);
        List<String> gerados = new ArrayList<>(QUANTIDADE);
        for (int i = 0; i < QUANTIDADE; i++) {
            String codigo = novo();
            codigos.save(new CodigoRecuperacao(usuarioId, hash.hash(normalizar(codigo)), agora));
            gerados.add(codigo);
        }
        auditoria.registrar(Acao.CODIGOS_GERADOS, null);
        return gerados;
    }

    /** Gasta um código no login. */
    @Transactional
    public boolean usar(UUID usuarioId, String digitado) {
        String normalizado = normalizar(digitado);
        if (normalizado.length() != 8) {
            return false;
        }
        return codigos.findByUsuarioIdAndHashCodigoAndUsadoEmIsNull(usuarioId, hash.hash(normalizado))
                .map(c -> {
                    c.usar(relogio.instant());
                    auditoria.registrar(Acao.CODIGO_RECUPERACAO_USADO, null);
                    return true;
                })
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public long restantes(UUID usuarioId) {
        return codigos.countByUsuarioIdAndUsadoEmIsNull(usuarioId);
    }

    @Transactional
    public void invalidarTodos(UUID usuarioId) {
        codigos.invalidarTodos(usuarioId, relogio.instant());
    }

    private String novo() {
        StringBuilder sb = new StringBuilder(9);
        for (int i = 0; i < 8; i++) {
            if (i == 4) {
                sb.append('-');
            }
            sb.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }

    static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
