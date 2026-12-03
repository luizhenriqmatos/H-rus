package com.horus.config;

import com.horus.identity.web.Sessoes;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Encerra a sessão depois da duração máxima definida pela empresa (padrão 12 h), mesmo com uso contínuo. O limite por inatividade (30 min) fica
 * a cargo do próprio Spring Session.
 */
class FiltroDeSessaoMaxima extends OncePerRequestFilter {

    static final Duration DURACAO_MAXIMA = Duration.ofHours(12);

    private final Clock relogio;

    FiltroDeSessaoMaxima(Clock relogio) {
        this.relogio = relogio;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        HttpSession sessao = requisicao.getSession(false);
        if (sessao != null && expirou(sessao)) {
            sessao.invalidate();
            SecurityContextHolder.clearContext();
            resposta.sendRedirect(requisicao.getContextPath() + "/entrar?expirou");
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }

    private boolean expirou(HttpSession sessao) {
        long idadeMs = relogio.millis() - sessao.getCreationTime();
        // Limite da empresa gravado no login; sem ele (ex.: no meio do login), vale o padrão de 12 h.
        Duration limite = sessao.getAttribute(Sessoes.ATRIBUTO_SESSAO_MAX_HORAS) instanceof Integer horas
                ? Duration.ofHours(horas)
                : DURACAO_MAXIMA;
        return idadeMs > limite.toMillis();
    }
}
