package com.horus.identity.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Tela de login. O POST /entrar é tratado pelo Spring Security (ver SegurancaConfig). */
@Controller
class EntrarController {

    @GetMapping("/entrar")
    String entrar() {
        return "identity/entrar";
    }
}
