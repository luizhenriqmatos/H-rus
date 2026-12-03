package com.horus.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

/** Link de uso único enviado por e-mail (convite ou redefinição de senha). Guarda só o hash do token. */
@Entity
@Table(name = "token_acesso")
public class TokenAcesso {

    public enum Tipo {
        CONVITE,
        REDEFINIR_SENHA
    }

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @TenantId
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private UUID empresaId;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private Tipo tipo;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "hash_token", nullable = false, length = 64, updatable = false)
    private String hashToken;

    @Column(name = "expira_em", nullable = false, updatable = false)
    private Instant expiraEm;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected TokenAcesso() {}

    public TokenAcesso(UUID usuarioId, Tipo tipo, String hashToken, Instant agora, Instant expiraEm) {
        this.usuarioId = usuarioId;
        this.tipo = tipo;
        this.hashToken = hashToken;
        this.criadoEm = agora;
        this.expiraEm = expiraEm;
    }

    public boolean valido(Instant agora) {
        return usadoEm == null && agora.isBefore(expiraEm);
    }

    public void usar(Instant agora) {
        this.usadoEm = agora;
    }

    public UUID getEmpresaId() {
        return empresaId;
    }

    public UUID getUsuarioId() {
        return usuarioId;
    }

    public Tipo getTipo() {
        return tipo;
    }

    public Instant getExpiraEm() {
        return expiraEm;
    }
}
