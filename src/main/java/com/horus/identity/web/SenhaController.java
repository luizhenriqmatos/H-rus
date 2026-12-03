package com.horus.identity.web;

import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.RecuperacaoSenhaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** "Esqueci a senha" e escolha da senha nova pelo link do e-mail. */
@Controller
@RequestMapping("/senha")
class SenhaController {

    private final RecuperacaoSenhaService recuperacao;

    SenhaController(RecuperacaoSenhaService recuperacao) {
        this.recuperacao = recuperacao;
    }

    @GetMapping("/esqueci")
    String esqueci() {
        return "identity/senha-esqueci";
    }

    @PostMapping("/esqueci")
    String pedir(@RequestParam(defaultValue = "") String email) {
        recuperacao.pedir(email);
        // Mesma resposta exista ou não a conta.
        return "redirect:/senha/esqueci?enviado";
    }

    @GetMapping("/nova")
    String nova(@RequestParam(defaultValue = "") String token, Model model) {
        if (!recuperacao.linkValido(token)) {
            return "identity/link-invalido";
        }
        model.addAttribute("token", token);
        return "identity/senha-nova";
    }

    @PostMapping("/nova")
    String redefinir(
            @RequestParam(defaultValue = "") String token, @RequestParam(defaultValue = "") String senha, Model model) {
        try {
            recuperacao.redefinir(token, senha);
        } catch (CadastroRecusado recusa) {
            if ("token".equals(recusa.campo())) {
                return "identity/link-invalido";
            }
            model.addAttribute("token", token);
            model.addAttribute("erro", recusa.getMessage());
            return "identity/senha-nova";
        }
        return "redirect:/entrar?senha";
    }
}
