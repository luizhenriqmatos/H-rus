package com.horus.identity.service;

import com.horus.identity.domain.Papel;
import com.horus.identity.domain.Usuario;
import com.horus.shared.tenant.PertenceAEmpresa;
import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Quem está logado. Vai serializado para a sessão no banco, por isso guarda só dados pequenos e estáveis;
 * o hash da senha é apagado depois do login ({@link #eraseCredentials()}).
 */
public final class UsuarioAutenticado implements UserDetails, PertenceAEmpresa, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final UUID empresaId;
    private final String email;
    private final String nome;
    private final Papel papel;
    private final boolean habilitado;
    private String senhaHash;

    public UsuarioAutenticado(Usuario usuario) {
        this.id = usuario.getId();
        this.empresaId = usuario.getEmpresaId();
        this.email = usuario.getEmail();
        this.nome = usuario.getNome();
        this.papel = usuario.getPapel();
        this.senhaHash = usuario.getSenhaHash();
        // Visitante não entra com senha; usuário desativado ou sem senha definida também não.
        this.habilitado = usuario.isAtivo() && papel != Papel.VISITANTE && senhaHash != null;
    }

    public UUID id() {
        return id;
    }

    @Override
    public UUID empresaId() {
        return empresaId;
    }

    public String nome() {
        return nome;
    }

    public Papel papel() {
        return papel;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + papel.name()));
    }

    @Override
    public String getPassword() {
        return senhaHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return habilitado;
    }

    public void eraseCredentials() {
        this.senhaHash = null;
    }
}
