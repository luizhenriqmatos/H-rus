package com.horus.identity.web;

import com.horus.identity.domain.Usuario;
import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.CadastroService;
import com.horus.identity.service.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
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
    private final SecurityContextRepository contextos;

    CadastroController(CadastroService cadastro, SecurityContextRepository contextos) {
        this.cadastro = cadastro;
        this.contextos = contextos;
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
        entrarComo(dono, requisicao, resposta);
        return "redirect:/";
    }

    /** Já deixa o dono logado; troca o id da sessão para evitar fixação de sessão. */
    private void entrarComo(Usuario usuario, HttpServletRequest requisicao, HttpServletResponse resposta) {
        UsuarioAutenticado principal = new UsuarioAutenticado(usuario);
        principal.eraseCredentials();
        var autenticacao =
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(contexto);
        requisicao.getSession(true);
        requisicao.changeSessionId();
        contextos.saveContext(contexto, requisicao, resposta);
    }
}
