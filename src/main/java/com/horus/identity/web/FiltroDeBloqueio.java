package com.horus.identity.web;

import com.horus.identity.domain.TentativaLogin.Motivo;
import com.horus.identity.service.TentativasLogin;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Antes de conferir a senha, recusa o POST /entrar de quem está bloqueado. A resposta é a mesma de senha
 * errada: quem tenta adivinhar não descobre que foi bloqueado nem se o e-mail existe.
 */
public class FiltroDeBloqueio extends OncePerRequestFilter {

    private final TentativasLogin tentativas;

    public FiltroDeBloqueio(TentativasLogin tentativas) {
        this.tentativas = tentativas;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        String caminho =
                requisicao.getRequestURI().substring(requisicao.getContextPath().length());
        return !("POST".equals(requisicao.getMethod()) && "/entrar".equals(caminho));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String email = requisicao.getParameter("email");
        String ip = requisicao.getRemoteAddr();
        if (email != null && tentativas.bloqueado(email, ip)) {
            tentativas.registrar(email, null, Motivo.BLOQUEADO, ip);
            resposta.sendRedirect(requisicao.getContextPath() + "/entrar?erro");
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }
}
