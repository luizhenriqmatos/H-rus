package com.horus.identity.service;

import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.tenant.TenantContext;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Busca o usuário pelo e-mail no login. Roda como "sistema" porque a empresa ainda não é conhecida. */
@Service
class UsuarioDetalhesService implements UserDetailsService {

    private final UsuarioRepository usuarios;

    UsuarioDetalhesService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        String normalizado = Usuario.normalizarEmail(email == null ? "" : email);
        return TenantContext.comoSistema(() -> usuarios.findByEmail(normalizado))
                .map(UsuarioAutenticado::new)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }
}
