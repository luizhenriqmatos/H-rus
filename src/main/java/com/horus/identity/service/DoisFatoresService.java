package com.horus.identity.service;

import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.cripto.Cifra;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Configuração e conferência do 2FA de um usuário. O segredo fica cifrado no banco. */
@Service
public class DoisFatoresService {

    private final UsuarioRepository usuarios;
    private final TotpService totp;
    private final Cifra cifra;

    DoisFatoresService(UsuarioRepository usuarios, TotpService totp, Cifra cifra) {
        this.usuarios = usuarios;
        this.totp = totp;
        this.cifra = cifra;
    }

    public record Configuracao(String segredo, String qrCode) {}

    /**
     * Prepara (ou reaproveita) um segredo ainda não confirmado. Reaproveitar evita que recarregar a página
     * invalide um QR Code que a pessoa já escaneou.
     */
    @Transactional
    public Configuracao iniciar(UUID usuarioId) {
        Usuario usuario = buscar(usuarioId);
        String segredo;
        if (usuario.getTotpSegredoCifrado() != null && !usuario.isTotpAtivo()) {
            segredo = cifra.decifrar(usuario.getTotpSegredoCifrado());
        } else {
            segredo = totp.novoSegredo();
            usuario.prepararSegredo2fa(cifra.cifrar(segredo));
        }
        return new Configuracao(segredo, totp.qrCode(usuario.getEmail(), segredo));
    }

    /** Confere o primeiro código e ativa o 2FA. */
    @Transactional
    public boolean confirmar(UUID usuarioId, String codigo) {
        Usuario usuario = buscar(usuarioId);
        if (usuario.isTotpAtivo() || usuario.getTotpSegredoCifrado() == null) {
            return false;
        }
        if (!totp.confere(cifra.decifrar(usuario.getTotpSegredoCifrado()), codigo)) {
            return false;
        }
        usuario.ativar2fa();
        return true;
    }

    /** Segunda etapa do login. */
    @Transactional(readOnly = true)
    public boolean conferirNoLogin(UUID usuarioId, String codigo) {
        Usuario usuario = buscar(usuarioId);
        return usuario.isAtivo()
                && usuario.isTotpAtivo()
                && totp.confere(cifra.decifrar(usuario.getTotpSegredoCifrado()), codigo);
    }

    private Usuario buscar(UUID usuarioId) {
        return usuarios.findById(usuarioId).orElseThrow(() -> new IllegalStateException("Usuário não encontrado"));
    }
}
