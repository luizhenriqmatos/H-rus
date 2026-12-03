package com.horus.identity.web;

import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.ConviteService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Aceite do convite pelo link do e-mail. */
@Controller
@RequestMapping("/convite")
class ConviteController {

    private static final String TELA = "identity/convite";

    private final ConviteService convites;

    ConviteController(ConviteService convites) {
        this.convites = convites;
    }

    @GetMapping
    String tela(@RequestParam(defaultValue = "") String token, Model model) {
        var aberto = convites.abrir(token);
        if (aberto.isEmpty()) {
            return "identity/link-invalido";
        }
        model.addAttribute("token", token);
        model.addAttribute("email", aberto.get().email());
        model.addAttribute("empresa", aberto.get().empresa());
        return TELA;
    }

    @PostMapping
    String aceitar(
            @RequestParam(defaultValue = "") String token,
            @RequestParam(defaultValue = "") String nome,
            @RequestParam(defaultValue = "") String senha,
            Model model) {
        if (nome.isBlank() || nome.length() > 120) {
            model.addAttribute("erro", "Informe seu nome (até 120 caracteres).");
            return tela(token, model);
        }
        try {
            convites.aceitar(token, nome, senha);
        } catch (CadastroRecusado recusa) {
            if ("token".equals(recusa.campo())) {
                return "identity/link-invalido";
            }
            model.addAttribute("erro", recusa.getMessage());
            model.addAttribute("nome", nome);
            return tela(token, model);
        }
        return "redirect:/entrar?convite";
    }
}
