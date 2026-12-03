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

    /** CPF (11) ou CNPJ (14), só dígitos. */
    @Column(length = 14)
    private String documento;

    @Column(length = 20)
    private String telefone;

    @Column(name = "fuso_horario", nullable = false, length = 40)
    private String fusoHorario = "America/Bahia";

    @Column(name = "exigir_2fa_cliente", nullable = false)
    private boolean exigir2faCliente;

    @Column(name = "sessao_max_horas", nullable = false)
    private int sessaoMaxHoras = 12;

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

    public void alterarDados(String nome, String documento, String telefone, String fusoHorario) {
        this.nome = nome.strip();
        this.documento = documento;
        this.telefone = telefone;
        this.fusoHorario = fusoHorario;
    }

    public void alterarSeguranca(boolean exigir2faCliente, int sessaoMaxHoras) {
        if (sessaoMaxHoras < 1 || sessaoMaxHoras > 24) {
            throw new IllegalArgumentException("Sessão máxima entre 1 e 24 horas");
        }
        this.exigir2faCliente = exigir2faCliente;
        this.sessaoMaxHoras = sessaoMaxHoras;
    }

    public String getDocumento() {
        return documento;
    }

    public String getTelefone() {
        return telefone;
    }

    public String getFusoHorario() {
        return fusoHorario;
    }

    public boolean isExigir2faCliente() {
        return exigir2faCliente;
    }

    public int getSessaoMaxHoras() {
        return sessaoMaxHoras;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
