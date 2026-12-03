package com.horus.shared.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Página inicial do painel. Os blocos com dados reais entram com os módulos seguintes. */
@Controller
class InicioController {

    @GetMapping("/")
    String inicio() {
        return "inicio";
    }
}
