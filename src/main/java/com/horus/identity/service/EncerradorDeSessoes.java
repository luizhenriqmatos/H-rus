package com.horus.identity.service;

import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/** Apaga do banco todas as sessões abertas de um usuário (desativação, troca de senha). */
@Component
public class EncerradorDeSessoes {

    private final FindByIndexNameSessionRepository<? extends Session> sessoes;

    EncerradorDeSessoes(FindByIndexNameSessionRepository<? extends Session> sessoes) {
        this.sessoes = sessoes;
    }

    public int encerrarTodas(String email) {
        var abertas = sessoes.findByPrincipalName(email).keySet();
        abertas.forEach(sessoes::deleteById);
        return abertas.size();
    }
}
