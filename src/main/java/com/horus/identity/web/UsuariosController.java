package com.horus.identity.web;

import com.horus.identity.domain.Papel;
import com.horus.identity.service.CadastroRecusado;
import com.horus.identity.service.ConviteService;
import com.horus.identity.service.UsuarioAutenticado;
import com.horus.identity.service.UsuariosService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Gestão da equipe: só o DONO acessa (regra em SegurancaConfig). */
@Controller
@RequestMapping("/usuarios")
class UsuariosController {

    private static final String TELA = "identity/usuarios";

    private final UsuariosService usuarios;
    private final ConviteService convites;

    UsuariosController(UsuariosService usuarios, ConviteService convites) {
        this.usuarios = usuarios;
        this.convites = convites;
    }

    record ConviteForm(
            @NotBlank(message = "Informe o e-mail.")
            @Email(message = "E-mail inválido.")
            @Size(max = 254, message = "E-mail muito longo.")
            String email,

            @NotNull(message = "Escolha o papel.") Papel papel) {}

    @GetMapping
    String lista(Model model) {
        if (!model.containsAttribute("convite")) {
            model.addAttribute("convite", new ConviteForm("", Papel.OPERADOR));
        }
        model.addAttribute("usuarios", usuarios.listar());
        return TELA;
    }

    @PostMapping("/convites")
    String convidar(
            @Valid @ModelAttribute("convite") ConviteForm form,
            BindingResult erros,
            @AuthenticationPrincipal UsuarioAutenticado dono,
            Model model,
            RedirectAttributes flash) {
        if (!erros.hasErrors()) {
            try {
                convites.convidar(form.email(), form.papel(), dono.nome());
                flash.addFlashAttribute(
                        "aviso", "Convite enviado para " + form.email().strip() + ".");
                return "redirect:/usuarios";
            } catch (CadastroRecusado recusa) {
                erros.rejectValue(recusa.campo(), "recusado", recusa.getMessage());
            }
        }
        model.addAttribute("usuarios", usuarios.listar());
        return TELA;
    }

    @PostMapping("/{id}/redefinir-2fa")
    String redefinir2fa(
            @PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado dono, RedirectAttributes flash) {
        try {
            usuarios.redefinir2fa(id, dono.id());
            flash.addFlashAttribute(
                    "aviso", "2FA redefinido. A pessoa foi desconectada e configura o app de novo no próximo login.");
        } catch (UsuariosService.NaoEncontrado e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (CadastroRecusado recusa) {
            flash.addFlashAttribute("erro", recusa.getMessage());
        }
        return "redirect:/usuarios";
    }

    @PostMapping("/{id}/desativar")
    String desativar(
            @PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado dono, RedirectAttributes flash) {
        try {
            usuarios.desativar(id, dono.id());
            flash.addFlashAttribute("aviso", "Usuário desativado. As sessões abertas dele foram encerradas.");
        } catch (UsuariosService.NaoEncontrado e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (CadastroRecusado recusa) {
            flash.addFlashAttribute("erro", recusa.getMessage());
        }
        return "redirect:/usuarios";
    }
}
