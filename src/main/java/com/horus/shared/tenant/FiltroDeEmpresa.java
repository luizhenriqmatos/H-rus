package com.horus.shared.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Define a empresa da requisição a partir de quem está logado e limpa no fim. É o único lugar onde a
 * empresa entra no {@link TenantContext} durante uma requisição web: nunca vem de parâmetro da tela.
 */
public class FiltroDeEmpresa extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof PertenceAEmpresa usuario) {
            TenantContext.definir(usuario.empresaId());
        }
        try {
            cadeia.doFilter(requisicao, resposta);
        } finally {
            TenantContext.limpar();
        }
    }
}
