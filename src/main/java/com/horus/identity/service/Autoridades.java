package com.horus.identity.service;

import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Permissões da sessão durante o login em etapas. Quem só passou da senha não tem papel (ROLE_*) ainda:
 * tem uma destas permissões provisórias, que só abrem a tela do próximo passo.
 */
public final class Autoridades {

    /** Senha certa; falta digitar o código de 6 dígitos. */
    public static final String FATOR_PENDENTE = "FATOR_PENDENTE";

    /** Senha certa; o papel exige 2FA e ele ainda não foi configurado. */
    public static final String CONFIGURAR_2FA = "CONFIGURAR_2FA";

    private Autoridades() {}

    public static List<GrantedAuthority> so(String autoridade) {
        return List.of(new SimpleGrantedAuthority(autoridade));
    }
}
