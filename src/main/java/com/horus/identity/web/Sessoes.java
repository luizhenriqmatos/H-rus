package com.horus.identity.web;

import com.horus.identity.service.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Collection;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** Troca o que a sessão permite (ex.: de "falta o código" para "logado"), sempre com id de sessão novo. */
@Component
class Sessoes {

    private final SecurityContextRepository contextos;

    Sessoes(SecurityContextRepository contextos) {
        this.contextos = contextos;
    }

    void entrar(
            UsuarioAutenticado usuario,
            Collection<? extends GrantedAuthority> permissoes,
            HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        usuario.eraseCredentials();
        var autenticacao = UsernamePasswordAuthenticationToken.authenticated(usuario, null, permissoes);
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(contexto);
        requisicao.getSession(true);
        // Id de sessão novo a cada mudança de nível: evita fixação de sessão.
        requisicao.changeSessionId();
        contextos.saveContext(contexto, requisicao, resposta);
    }

    void entrarCompleto(UsuarioAutenticado usuario, HttpServletRequest requisicao, HttpServletResponse resposta) {
        entrar(usuario, usuario.getAuthorities(), requisicao, resposta);
    }
}
