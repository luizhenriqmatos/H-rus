package com.horus.identity.web;

import com.horus.identity.domain.TentativaLogin.Motivo;
import com.horus.identity.service.TentativasLogin;
import com.horus.identity.service.UsuarioAutenticado;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationFailureDisabledEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

/** Registra na auditoria cada resultado da etapa de senha, publicado pelo Spring Security. */
@Component
class OuvinteDeLogin {

    private final TentativasLogin tentativas;

    OuvinteDeLogin(TentativasLogin tentativas) {
        this.tentativas = tentativas;
    }

    @EventListener
    void sucesso(AuthenticationSuccessEvent evento) {
        Authentication autenticacao = evento.getAuthentication();
        if (autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario) {
            tentativas.registrar(usuario.getUsername(), usuario.empresaId(), Motivo.SENHA_OK, ip(autenticacao));
        }
    }

    @EventListener
    void falha(AbstractAuthenticationFailureEvent evento) {
        Motivo motivo =
                evento instanceof AuthenticationFailureDisabledEvent ? Motivo.CONTA_INATIVA : Motivo.SENHA_ERRADA;
        Authentication autenticacao = evento.getAuthentication();
        tentativas.registrar(autenticacao.getName(), null, motivo, ip(autenticacao));
    }

    private static String ip(Authentication autenticacao) {
        return autenticacao.getDetails() instanceof WebAuthenticationDetails detalhes
                        && detalhes.getRemoteAddress() != null
                ? detalhes.getRemoteAddress()
                : "desconhecido";
    }
}
