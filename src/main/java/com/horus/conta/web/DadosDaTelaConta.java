package com.horus.conta.web;

import com.horus.identity.service.MinhaContaService;
import com.horus.identity.service.UsuarioAutenticado;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/** Monta o que a tela Minha conta mostra; usado por mais de um controlador. */
@Component
class DadosDaTelaConta {

    private final MinhaContaService conta;

    DadosDaTelaConta(MinhaContaService conta) {
        this.conta = conta;
    }

    void preencher(UsuarioAutenticado eu, Model model) {
        model.addAttribute("eu", conta.buscar(eu.id()));
    }
}
