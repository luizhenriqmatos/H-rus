package com.horus.config;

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
 * Encerra a sessão 12 h depois do login, mesmo com uso contínuo. O limite por inatividade (30 min) fica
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
        return idadeMs > DURACAO_MAXIMA.toMillis();
    }
}
