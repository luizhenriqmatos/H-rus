package com.horus.conta.web;

import com.horus.identity.service.Autoridades;
import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.CodigosRecuperacaoService;
import com.horus.identity.service.DoisFatoresService;
import com.horus.identity.service.UsuarioAutenticado;
import com.horus.identity.web.Sessoes;
import com.horus.shared.auditoria.Acao;
import com.horus.shared.auditoria.Auditoria;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Ações do 2FA em Minha conta: gerar códigos de recuperação e trocar de celular. */
@Controller
@RequestMapping("/conta/2fa")
class DoisFatoresContaController {

    private final CodigosRecuperacaoService codigos;
    private final DoisFatoresService doisFatores;
    private final MinhaContaRecarga recarga;
    private final Sessoes sessoes;
    private final Auditoria auditoria;
    private final DadosDaTelaConta dados;

    DoisFatoresContaController(
            CodigosRecuperacaoService codigos,
            DoisFatoresService doisFatores,
            MinhaContaRecarga recarga,
            Sessoes sessoes,
            Auditoria auditoria,
            DadosDaTelaConta dados) {
        this.codigos = codigos;
        this.doisFatores = doisFatores;
        this.recarga = recarga;
        this.sessoes = sessoes;
        this.auditoria = auditoria;
        this.dados = dados;
    }

    @PostMapping("/codigos")
    String gerar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(defaultValue = "") String codigo,
            Model model) {
        try {
            // Mostrados só nesta resposta: não vão para a sessão nem para redirecionamento.
            model.addAttribute("codigosNovos", codigos.gerar(eu.id(), codigo));
        } catch (CadastroRecusado recusa) {
            model.addAttribute("erroSecao", "dois-fatores");
            model.addAttribute("erro", recusa.getMessage());
        }
        dados.preencher(eu, model);
        return ContaController.TELA;
    }

    @PostMapping("/trocar")
    String trocarCelular(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(defaultValue = "") String codigo,
            Model model,
            HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        if (!doisFatores.conferirNoLogin(eu.id(), codigo)) {
            model.addAttribute("erroSecao", "dois-fatores");
            model.addAttribute("erro", "Código do app não confere.");
            dados.preencher(eu, model);
            return ContaController.TELA;
        }
        recarga.apagar2fa(eu.id());
        auditoria.registrar(Acao.DOIS_FATORES_TROCADO, null);
        // Sessão volta a ter só a permissão de configurar o app no celular novo.
        sessoes.entrar(eu.semTotp(), Autoridades.so(Autoridades.CONFIGURAR_2FA), requisicao, resposta);
        return "redirect:/2fa/configurar";
    }
}
