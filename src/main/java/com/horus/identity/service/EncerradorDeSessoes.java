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

    /** Encerra todas as sessões do usuário menos a informada (a do navegador em uso). */
    public int encerrarOutras(String email, String sessaoAtual) {
        var outras = sessoes.findByPrincipalName(email).keySet().stream()
                .filter(id -> !id.equals(sessaoAtual))
                .toList();
        outras.forEach(sessoes::deleteById);
        return outras.size();
    }

    public int encerrarTodas(String email) {
        var abertas = sessoes.findByPrincipalName(email).keySet();
        abertas.forEach(sessoes::deleteById);
        return abertas.size();
    }
}
