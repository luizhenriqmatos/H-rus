package com.horus.conta.web;

import com.horus.identity.service.CodigosRecuperacaoService;
import com.horus.identity.service.MinhaContaService;
import com.horus.identity.service.UsuarioAutenticado;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/** Monta o que a tela Minha conta mostra; usado por mais de um controlador. */
@Component
class DadosDaTelaConta {

    private final MinhaContaService conta;
    private final CodigosRecuperacaoService codigos;

    DadosDaTelaConta(MinhaContaService conta, CodigosRecuperacaoService codigos) {
        this.conta = conta;
        this.codigos = codigos;
    }

    void preencher(UsuarioAutenticado eu, Model model) {
        model.addAttribute("eu", conta.buscar(eu.id()));
        model.addAttribute("codigosRestantes", codigos.restantes(eu.id()));
    }
}
