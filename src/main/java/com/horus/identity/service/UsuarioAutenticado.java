package com.horus.identity.service;

import com.horus.identity.domain.Papel;
import com.horus.identity.domain.Usuario;
import com.horus.shared.tenant.PertenceAEmpresa;
import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Quem está logado. Vai serializado para a sessão no banco, por isso guarda só dados pequenos e estáveis;
 * o hash da senha é apagado depois do login ({@link #eraseCredentials()}).
 */
public final class UsuarioAutenticado implements UserDetails, CredentialsContainer, PertenceAEmpresa, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final UUID empresaId;
    private final String email;
    private final String nome;
    private final Papel papel;
    private final boolean habilitado;
    private final boolean totpAtivo;
    private final boolean exige2fa;
    private final int sessaoMaxHoras;
    private String senhaHash;

    public UsuarioAutenticado(Usuario usuario) {
        this(usuario, false, 12);
    }

    /** Com as regras da empresa: exigir 2FA de clientes e duração máxima da sessão. */
    public UsuarioAutenticado(Usuario usuario, boolean empresaExige2faCliente, int sessaoMaxHoras) {
        this.id = usuario.getId();
        this.empresaId = usuario.getEmpresaId();
        this.email = usuario.getEmail();
        this.nome = usuario.getNome();
        this.papel = usuario.getPapel();
        this.senhaHash = usuario.getSenhaHash();
        this.totpAtivo = usuario.isTotpAtivo();
        this.exige2fa =
                usuario.getPapel().exige2fa() || (empresaExige2faCliente && usuario.getPapel() == Papel.CLIENTE);
        this.sessaoMaxHoras = sessaoMaxHoras;
        // Visitante não entra com senha; usuário desativado ou sem senha definida também não.
        this.habilitado = usuario.isAtivo() && papel != Papel.VISITANTE && senhaHash != null;
    }

    private UsuarioAutenticado(UsuarioAutenticado base, String nome, boolean totpAtivo) {
        this.id = base.id;
        this.empresaId = base.empresaId;
        this.email = base.email;
        this.nome = nome;
        this.papel = base.papel;
        this.habilitado = base.habilitado;
        this.senhaHash = null;
        this.totpAtivo = totpAtivo;
        this.exige2fa = base.exige2fa;
        this.sessaoMaxHoras = base.sessaoMaxHoras;
    }

    /** Mesmo usuário, agora com 2FA ativo (após confirmar o primeiro código). */
    public UsuarioAutenticado comTotpAtivo() {
        return new UsuarioAutenticado(this, nome, true);
    }

    /** Mesmo usuário com o nome novo (após editar o perfil). */
    public UsuarioAutenticado comNome(String novoNome) {
        return new UsuarioAutenticado(this, novoNome, totpAtivo);
    }

    /** Mesmo usuário sem 2FA (após pedir para trocar de celular). */
    public UsuarioAutenticado semTotp() {
        return new UsuarioAutenticado(this, nome, false);
    }

    @Override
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

    /** Já configurou o app autenticador: o login pede o código. */
    public boolean temTotp() {
        return totpAtivo;
    }

    /** Papel obriga 2FA e ainda não foi configurado. */
    public boolean precisaConfigurar2fa() {
        return exige2fa && !totpAtivo;
    }

    public int sessaoMaxHoras() {
        return sessaoMaxHoras;
    }

    /** Chamado pelo Spring Security logo após o login: o hash da senha não vai para a sessão. */
    @Override
    public void eraseCredentials() {
        this.senhaHash = null;
    }
}
