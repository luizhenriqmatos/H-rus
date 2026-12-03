package com.horus.identity.web;

import com.horus.identity.service.Autoridades;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Quem está no meio do login e tenta abrir outra página volta para o passo que falta. */
@Component
class AcessoNegadoHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest requisicao, HttpServletResponse resposta, AccessDeniedException negado)
            throws IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (tem(autenticacao, Autoridades.FATOR_PENDENTE)) {
            resposta.sendRedirect(requisicao.getContextPath() + "/entrar/codigo");
        } else if (tem(autenticacao, Autoridades.CONFIGURAR_2FA)) {
            resposta.sendRedirect(requisicao.getContextPath() + "/2fa/configurar");
        } else {
            resposta.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }

    private static boolean tem(Authentication autenticacao, String autoridade) {
        return autenticacao != null
                && autenticacao.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(autoridade::equals);
    }
}
