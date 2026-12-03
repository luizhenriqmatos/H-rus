package com.horus.conta.web;

import com.horus.conta.service.ConfiguracoesService;
import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.UsuarioAutenticado;
import com.horus.shared.auditoria.Auditoria;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Configurações da empresa e auditoria. Só o DONO (regra em SegurancaConfig). */
@Controller
@RequestMapping("/configuracoes")
class ConfiguracoesController {

    private static final String TELA = "conta/configuracoes";

    private final ConfiguracoesService configuracoes;
    private final Auditoria auditoria;
    private final HoraLocal hora;

    ConfiguracoesController(ConfiguracoesService configuracoes, Auditoria auditoria, HoraLocal hora) {
        this.configuracoes = configuracoes;
        this.auditoria = auditoria;
        this.hora = hora;
    }

    @GetMapping
    String tela(Model model) {
        preencher(model);
        return TELA;
    }

    @PostMapping("/dados")
    String dados(
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(defaultValue = "") String documento,
            @RequestParam(defaultValue = "") String telefone,
            @RequestParam(defaultValue = "") String fuso,
            Model model,
            RedirectAttributes flash) {
        try {
            configuracoes.alterarDados(nome, documento, telefone, fuso);
        } catch (CadastroRecusado recusa) {
            model.addAttribute("erroSecao", "dados");
            model.addAttribute("erro", recusa.getMessage());
            preencher(model);
            return TELA;
        }
        flash.addFlashAttribute("aviso", "Dados da empresa salvos.");
        return "redirect:/configuracoes";
    }

    @PostMapping("/seguranca")
    String seguranca(
            @RequestParam(defaultValue = "false") boolean exigir2faCliente,
            @RequestParam(defaultValue = "12") int sessaoMaxHoras,
            Model model,
            RedirectAttributes flash) {
        try {
            configuracoes.alterarSeguranca(exigir2faCliente, sessaoMaxHoras);
        } catch (CadastroRecusado recusa) {
            model.addAttribute("erroSecao", "seguranca");
            model.addAttribute("erro", recusa.getMessage());
            preencher(model);
            return TELA;
        }
        flash.addFlashAttribute("aviso", "Regras de segurança salvas. Valem a partir do próximo login de cada pessoa.");
        return "redirect:/configuracoes";
    }

    @GetMapping("/auditoria")
    String auditoria(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
        model.addAttribute("registros", auditoria.ultimas());
        model.addAttribute("hora", hora.da(eu.empresaId()));
        return "conta/auditoria";
    }

    private void preencher(Model model) {
        model.addAttribute("empresa", configuracoes.empresa());
        model.addAttribute("fusos", ConfiguracoesService.FUSOS);
    }
}
