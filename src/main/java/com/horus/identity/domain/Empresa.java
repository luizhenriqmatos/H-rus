package com.horus.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** Empresa cliente do Hórus. É a fronteira de isolamento de todos os dados. */
@Entity
public class Empresa implements Persistable<UUID> {

    /** Id gerado na criação: o cadastro precisa dele antes de gravar, para abrir o contexto da empresa. */
    @Id
    private UUID id;

    @Transient
    private boolean nova;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm = Instant.now();

    protected Empresa() {}

    public Empresa(String nome) {
        this.id = UUID.randomUUID();
        this.nova = true;
        this.nome = nome.strip();
    }

    @Override
    public boolean isNew() {
        return nova;
    }

    @PostPersist
    @PostLoad
    void marcarComoGravada() {
        this.nova = false;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
