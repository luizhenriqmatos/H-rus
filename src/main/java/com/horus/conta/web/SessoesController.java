package com.horus.conta.web;

import com.horus.identity.domain.TentativaLogin;
import com.horus.identity.service.EncerradorDeSessoes;
import com.horus.identity.service.SessoesAbertas;
import com.horus.identity.service.TentativasLogin;
import com.horus.identity.service.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Sessões abertas e histórico de acesso da própria pessoa. */
@Controller
class SessoesController {

    private final SessoesAbertas sessoes;
    private final TentativasLogin tentativas;
    private final HoraLocal hora;
    private final EncerradorDeSessoes encerrador;

    SessoesController(
            SessoesAbertas sessoes, TentativasLogin tentativas, HoraLocal hora, EncerradorDeSessoes encerrador) {
        this.sessoes = sessoes;
        this.tentativas = tentativas;
        this.hora = hora;
        this.encerrador = encerrador;
    }

    @GetMapping("/conta/sessoes")
    String lista(@AuthenticationPrincipal UsuarioAutenticado eu, Model model, HttpServletRequest requisicao) {
        model.addAttribute(
                "sessoes",
                sessoes.listar(eu.getUsername(), requisicao.getSession().getId()));
        model.addAttribute("hora", hora.da(eu.empresaId()));
        return "conta/sessoes";
    }

    @PostMapping("/conta/sessoes/{id}/encerrar")
    String encerrar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable String id, RedirectAttributes flash) {
        flash.addFlashAttribute(
                "aviso", sessoes.encerrar(eu.getUsername(), id) ? "Sessão encerrada." : "Sessão não encontrada.");
        return "redirect:/conta/sessoes";
    }

    @PostMapping("/conta/sessoes/encerrar-outras")
    String encerrarOutras(
            @AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes flash, HttpServletRequest requisicao) {
        int n = encerrador.encerrarOutras(
                eu.getUsername(), requisicao.getSession().getId());
        flash.addFlashAttribute("aviso", n == 0 ? "Não havia outras sessões." : n + " sessão(ões) encerrada(s).");
        return "redirect:/conta/sessoes";
    }

    @GetMapping("/conta/acessos")
    String acessos(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
        model.addAttribute("tentativas", tentativas.ultimas(eu.getUsername()));
        model.addAttribute("hora", hora.da(eu.empresaId()));
        model.addAttribute("rotulos", RotulosDeAcesso.INSTANCIA);
        return "conta/acessos";
    }

    /** Texto de cada motivo na tela. */
    public static final class RotulosDeAcesso {
        static final RotulosDeAcesso INSTANCIA = new RotulosDeAcesso();

        public String de(TentativaLogin t) {
            return switch (t.getMotivo()) {
                case "SENHA_OK" -> "Senha certa";
                case "CODIGO_OK" -> "Entrou (código do app)";
                case "SENHA_ERRADA" -> "Senha errada";
                case "CODIGO_ERRADO" -> "Código errado";
                case "BLOQUEADO" -> "Bloqueado por excesso de tentativas";
                case "CONTA_INATIVA" -> "Conta desativada";
                default -> t.getMotivo();
            };
        }
    }
}
