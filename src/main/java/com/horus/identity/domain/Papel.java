package com.horus.identity.domain;

/** Papel do usuário dentro da empresa. */
public enum Papel {
    /** Criou a conta; gerencia usuários e tudo da empresa. 2FA obrigatório. */
    DONO,
    /** Opera câmeras e eventos (ex.: central de monitoramento). 2FA obrigatório. */
    OPERADOR,
    /** Cliente final que vê as próprias câmeras. 2FA opcional. */
    CLIENTE,
    /** Acesso temporário por link (módulo access). Não entra com senha. */
    VISITANTE;

    public boolean exige2fa() {
        return this == DONO || this == OPERADOR;
    }
}
