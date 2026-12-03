package com.horus.identity.service;

/** Regra de negócio recusou o dado; {@code campo} diz qual campo do formulário mostra a mensagem. */
public class CadastroRecusado extends RuntimeException {

    private final String campo;

    public CadastroRecusado(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String campo() {
        return campo;
    }
}
