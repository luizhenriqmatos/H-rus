package com.horus.conta.web;

import com.horus.identity.repository.UsuarioRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Apaga o 2FA do próprio usuário para configurar num celular novo. */
@Component
class MinhaContaRecarga {

    private final UsuarioRepository usuarios;

    MinhaContaRecarga(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional
    public void apagar2fa(UUID usuarioId) {
        usuarios.findById(usuarioId).orElseThrow().redefinir2fa();
    }
}
