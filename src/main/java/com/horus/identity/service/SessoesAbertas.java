package com.horus.identity.service;

import com.horus.shared.auditoria.Acao;
import com.horus.shared.auditoria.Auditoria;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

/** As sessões (aparelhos logados) da própria pessoa: listar e encerrar. Ninguém vê sessões de outro. */
@Service
public class SessoesAbertas {

    public static final String ATRIBUTO_NAVEGADOR = "horus.navegador";
    public static final String ATRIBUTO_IP = "horus.ip";

    private final FindByIndexNameSessionRepository<? extends Session> sessoes;
    private final Auditoria auditoria;

    SessoesAbertas(FindByIndexNameSessionRepository<? extends Session> sessoes, Auditoria auditoria) {
        this.sessoes = sessoes;
        this.auditoria = auditoria;
    }

    public record Aberta(String id, String navegador, String ip, Instant inicio, Instant ultimoUso, boolean esta) {}

    public List<Aberta> listar(String email, String sessaoAtual) {
        Map<String, ? extends Session> minhas = sessoes.findByPrincipalName(email);
        return minhas.values().stream()
                .map(s -> new Aberta(
                        s.getId(),
                        texto(s.getAttribute(ATRIBUTO_NAVEGADOR), "Navegador desconhecido"),
                        texto(s.getAttribute(ATRIBUTO_IP), "—"),
                        s.getCreationTime(),
                        s.getLastAccessedTime(),
                        s.getId().equals(sessaoAtual)))
                .sorted(Comparator.comparing(Aberta::esta)
                        .reversed()
                        .thenComparing(Aberta::ultimoUso, Comparator.reverseOrder()))
                .toList();
    }

    /** Encerra uma sessão da própria pessoa. Id de sessão de outra pessoa é ignorado. */
    public boolean encerrar(String email, String id) {
        Session alvo = sessoes.findByPrincipalName(email).get(id);
        if (alvo == null) {
            return false;
        }
        sessoes.deleteById(id);
        auditoria.registrar(Acao.SESSAO_ENCERRADA, texto(alvo.getAttribute(ATRIBUTO_NAVEGADOR), id.substring(0, 8)));
        return true;
    }

    /** "Chrome no Windows", a partir do cabeçalho User-Agent. */
    public static String resumirNavegador(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Navegador desconhecido";
        }
        String ua = userAgent;
        String navegador = ua.contains("Edg/")
                ? "Edge"
                : ua.contains("OPR/")
                        ? "Opera"
                        : ua.contains("SamsungBrowser")
                                ? "Samsung Internet"
                                : ua.contains("Firefox/")
                                        ? "Firefox"
                                        : ua.contains("Chrome/")
                                                ? "Chrome"
                                                : ua.contains("Safari/") ? "Safari" : "Navegador";
        String sistema = ua.contains("Android")
                ? "Android"
                : ua.contains("iPhone") || ua.contains("iPad")
                        ? "iPhone/iPad"
                        : ua.contains("Windows")
                                ? "Windows"
                                : ua.contains("Mac OS")
                                        ? "Mac"
                                        : ua.contains("Linux") ? "Linux" : "sistema desconhecido";
        return navegador + " no " + sistema;
    }

    private static String texto(Object valor, String padrao) {
        return valor instanceof String s && !s.isBlank() ? s : padrao;
    }
}
