package com.horus.conta.web;

import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.MinhaContaService;
import com.horus.identity.service.UsuarioAutenticado;
import com.horus.identity.web.Sessoes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Minha conta: perfil, e-mail e senha (o 2FA tem controlador próprio). */
@Controller
@RequestMapping("/conta")
class ContaController {

    static final String TELA = "conta/conta";

    private final MinhaContaService conta;
    private final Sessoes sessoes;
    private final DadosDaTelaConta dados;

    ContaController(MinhaContaService conta, Sessoes sessoes, DadosDaTelaConta dados) {
        this.conta = conta;
        this.sessoes = sessoes;
        this.dados = dados;
    }

    @GetMapping
    String tela(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
        dados.preencher(eu, model);
        return TELA;
    }

    @PostMapping("/perfil")
    String perfil(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(defaultValue = "") String nome,
            Model model,
            RedirectAttributes flash,
            HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        try {
            conta.alterarNome(eu.id(), nome);
        } catch (CadastroRecusado recusa) {
            return erro(eu, model, "perfil", recusa);
        }
        sessoes.atualizar(eu.comNome(nome.strip()), requisicao, resposta);
        flash.addFlashAttribute("aviso", "Nome atualizado.");
        return "redirect:/conta";
    }

    @PostMapping("/senha")
    String senha(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(defaultValue = "") String senhaAtual,
            @RequestParam(defaultValue = "") String senhaNova,
            @RequestParam(defaultValue = "false") boolean sairDosOutros,
            Model model,
            RedirectAttributes flash,
            HttpServletRequest requisicao) {
        try {
            int encerradas = conta.trocarSenha(
                    eu.id(),
                    senhaAtual,
                    senhaNova,
                    sairDosOutros,
                    requisicao.getSession().getId(),
                    requisicao.getRemoteAddr());
            flash.addFlashAttribute(
                    "aviso",
                    encerradas > 0
                            ? "Senha trocada. " + encerradas + " outra(s) sessão(ões) encerrada(s)."
                            : "Senha trocada.");
        } catch (CadastroRecusado recusa) {
            return erro(eu, model, "senha", recusa);
        }
        return "redirect:/conta";
    }

    @PostMapping("/email")
    String email(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(defaultValue = "") String emailNovo,
            @RequestParam(defaultValue = "") String senhaAtual,
            Model model,
            RedirectAttributes flash,
            HttpServletRequest requisicao) {
        try {
            conta.pedirTrocaDeEmail(eu.id(), emailNovo, senhaAtual, requisicao.getRemoteAddr());
        } catch (CadastroRecusado recusa) {
            model.addAttribute("emailNovo", emailNovo);
            return erro(eu, model, "email", recusa);
        }
        flash.addFlashAttribute(
                "aviso",
                "Enviamos um link para " + emailNovo.strip() + ". O e-mail só muda depois que você abrir o link.");
        return "redirect:/conta";
    }

    @GetMapping("/email/confirmar")
    String confirmarEmail(@RequestParam(defaultValue = "") String token) {
        return conta.confirmarTrocaDeEmail(token)
                .map(novo -> "redirect:/entrar?email")
                .orElse("identity/link-invalido");
    }

    private String erro(UsuarioAutenticado eu, Model model, String secao, CadastroRecusado recusa) {
        model.addAttribute("erroSecao", secao);
        model.addAttribute("erro", recusa.getMessage());
        dados.preencher(eu, model);
        return TELA;
    }
}
