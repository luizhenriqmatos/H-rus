package com.horus.identity.web;

import com.horus.identity.domain.TentativaLogin.Motivo;
import com.horus.identity.service.CodigosRecuperacaoService;
import com.horus.identity.service.DoisFatoresService;
import com.horus.identity.service.TentativasLogin;
import com.horus.identity.service.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class DoisFatoresController {

    /** Erros de código seguidos antes de encerrar a sessão e voltar para a senha. */
    static final int MAXIMO_ERROS_CODIGO = 5;

    private static final String ERROS_NA_SESSAO = "horus.errosCodigo";

    private final DoisFatoresService doisFatores;
    private final Sessoes sessoes;
    private final TentativasLogin tentativas;
    private final CodigosRecuperacaoService codigosRecuperacao;

    DoisFatoresController(
            DoisFatoresService doisFatores,
            Sessoes sessoes,
            TentativasLogin tentativas,
            CodigosRecuperacaoService codigosRecuperacao) {
        this.doisFatores = doisFatores;
        this.sessoes = sessoes;
        this.tentativas = tentativas;
        this.codigosRecuperacao = codigosRecuperacao;
    }

    // ---- Configurar (primeira vez) ----

    @GetMapping("/2fa/configurar")
    String configurar(@AuthenticationPrincipal UsuarioAutenticado usuario, Model model) {
        var configuracao = doisFatores.iniciar(usuario.id());
        model.addAttribute("qrCode", configuracao.qrCode());
        model.addAttribute("segredo", agrupar(configuracao.segredo()));
        model.addAttribute("obrigatorio", usuario.precisaConfigurar2fa());
        return "identity/configurar-2fa";
    }

    @PostMapping("/2fa/configurar")
    String confirmar(
            @AuthenticationPrincipal UsuarioAutenticado usuario,
            @RequestParam(defaultValue = "") String codigo,
            Model model,
            HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        if (!doisFatores.confirmar(usuario.id(), codigo)) {
            model.addAttribute("erro", "Código não confere. Use o código que aparece agora no app.");
            return configurar(usuario, model);
        }
        // Agora com 2FA: sessão completa, com o papel do usuário.
        sessoes.entrarCompleto(usuario.comTotpAtivo(), requisicao, resposta);
        tentativas.registrarAcesso(usuario.id());
        return "redirect:/?2fa=ativado";
    }

    // ---- Código no login ----

    @GetMapping("/entrar/codigo")
    String codigo() {
        return "identity/codigo";
    }

    @PostMapping("/entrar/codigo")
    String conferir(
            @AuthenticationPrincipal UsuarioAutenticado usuario,
            @RequestParam(defaultValue = "") String codigo,
            Model model,
            RedirectAttributes flash,
            HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        HttpSession sessao = requisicao.getSession();
        String ip = requisicao.getRemoteAddr();
        boolean peloApp = doisFatores.conferirNoLogin(usuario.id(), codigo);
        boolean porRecuperacao = !peloApp && codigosRecuperacao.usar(usuario.id(), codigo);
        if (peloApp || porRecuperacao) {
            sessao.removeAttribute(ERROS_NA_SESSAO);
            tentativas.registrar(usuario.getUsername(), usuario.empresaId(), Motivo.CODIGO_OK, ip);
            tentativas.registrarAcesso(usuario.id());
            sessoes.entrarCompleto(usuario, requisicao, resposta);
            if (porRecuperacao) {
                flash.addFlashAttribute(
                        "aviso",
                        "Você entrou com um código de recuperação. Restam " + codigosRecuperacao.restantes(usuario.id())
                                + ". Se perdeu o celular, configure o 2FA de novo em Minha conta.");
                return "redirect:/conta";
            }
            return "redirect:/";
        }
        tentativas.registrar(usuario.getUsername(), usuario.empresaId(), Motivo.CODIGO_ERRADO, ip);
        int erros = (sessao.getAttribute(ERROS_NA_SESSAO) instanceof Integer n ? n : 0) + 1;
        if (erros >= MAXIMO_ERROS_CODIGO) {
            sessao.invalidate();
            return "redirect:/entrar?erro";
        }
        sessao.setAttribute(ERROS_NA_SESSAO, erros);
        model.addAttribute("erro", "Código não confere. Confira o app e tente de novo.");
        return "identity/codigo";
    }

    /** "JBSWY3DPEHPK3PXP..." vira "JBSW Y3DP EHPK ..." para digitar à mão sem se perder. */
    private static String agrupar(String segredo) {
        return segredo.replaceAll("(.{4})(?!$)", "$1 ");
    }
}
