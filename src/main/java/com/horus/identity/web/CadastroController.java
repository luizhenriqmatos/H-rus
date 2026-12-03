package com.horus.identity.web;

import com.horus.identity.domain.Usuario;
import com.horus.identity.service.Autoridades;
import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.CadastroService;
import com.horus.identity.service.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/cadastro")
class CadastroController {

    private static final String TELA = "identity/cadastro";

    private final CadastroService cadastro;
    private final Sessoes sessoes;

    CadastroController(CadastroService cadastro, Sessoes sessoes) {
        this.cadastro = cadastro;
        this.sessoes = sessoes;
    }

    @GetMapping
    String tela(Model model) {
        model.addAttribute("form", CadastroForm.vazio());
        return TELA;
    }

    @PostMapping
    String cadastrar(
            @Valid @ModelAttribute("form") CadastroForm form,
            BindingResult erros,
            HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        if (erros.hasErrors()) {
            return TELA;
        }
        Usuario dono;
        try {
            dono = cadastro.cadastrar(form.paraServico());
        } catch (CadastroRecusado recusa) {
            erros.rejectValue(recusa.campo(), "recusado", recusa.getMessage());
            return TELA;
        }
        // Dono precisa de 2FA: entra só com permissão para configurar o app autenticador.
        sessoes.entrar(new UsuarioAutenticado(dono), Autoridades.so(Autoridades.CONFIGURAR_2FA), requisicao, resposta);
        return "redirect:/2fa/configurar";
    }
}
