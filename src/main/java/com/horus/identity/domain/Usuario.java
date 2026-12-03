package com.horus.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.hibernate.annotations.UuidGenerator;

/** Pessoa que entra no painel. Pertence a uma única empresa ({@code empresa_id}, filtrado pelo Hibernate). */
@Entity
public class Usuario {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @TenantId
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private UUID empresaId;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "senha_hash", length = 100)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Papel papel;

    @Column(name = "totp_segredo_cifrado", length = 200)
    private String totpSegredoCifrado;

    @Column(name = "totp_ativo", nullable = false)
    private boolean totpAtivo;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm = Instant.now();

    @Column(name = "ultimo_login_em")
    private Instant ultimoLoginEm;

    protected Usuario() {}

    public Usuario(String nome, String email, Papel papel) {
        this.nome = nome.strip();
        this.email = normalizarEmail(email);
        this.papel = papel;
    }

    public static String normalizarEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public void definirNome(String nome) {
        this.nome = nome.strip();
    }

    /** Convidado que ainda não aceitou: tem conta, mas sem senha definida. */
    public boolean convitePendente() {
        return senhaHash == null && ativo;
    }

    public void definirSenha(String hash) {
        this.senhaHash = hash;
    }

    /** Ativa o 2FA com o segredo já preparado (ver {@link #prepararSegredo2fa}). */
    public void ativar2fa() {
        if (totpSegredoCifrado == null) {
            throw new IllegalStateException("Nenhum segredo 2FA preparado");
        }
        this.totpAtivo = true;
    }

    public void trocarEmail(String novo) {
        this.email = normalizarEmail(novo);
    }

    /** Apaga o 2FA: no próximo login a pessoa configura de novo (se o papel exigir). */
    public void redefinir2fa() {
        this.totpSegredoCifrado = null;
        this.totpAtivo = false;
    }

    public void prepararSegredo2fa(String segredoCifrado) {
        this.totpSegredoCifrado = segredoCifrado;
        this.totpAtivo = false;
    }

    public void desativar() {
        this.ativo = false;
    }

    public void registrarLogin(Instant quando) {
        this.ultimoLoginEm = quando;
    }

    public boolean precisaConfigurar2fa() {
        return papel.exige2fa() && !totpAtivo;
    }

    public UUID getId() {
        return id;
    }

    public UUID getEmpresaId() {
        return empresaId;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Papel getPapel() {
        return papel;
    }

    public String getTotpSegredoCifrado() {
        return totpSegredoCifrado;
    }

    public boolean isTotpAtivo() {
        return totpAtivo;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getUltimoLoginEm() {
        return ultimoLoginEm;
    }
}
