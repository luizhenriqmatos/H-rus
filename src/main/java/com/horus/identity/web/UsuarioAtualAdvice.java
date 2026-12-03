package com.horus.identity.web;

import com.horus.identity.service.UsuarioAutenticado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Deixa {@code usuarioAtual} disponível em todas as telas (menu lateral). Nulo quando não há login. */
@ControllerAdvice
class UsuarioAtualAdvice {

    @ModelAttribute("usuarioAtual")
    UsuarioAutenticado usuarioAtual(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return usuario;
    }
}
