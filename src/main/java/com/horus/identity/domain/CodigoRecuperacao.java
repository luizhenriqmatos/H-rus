package com.horus.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

/** Código de uso único que substitui o código do app autenticador. Guarda só o hash. */
@Entity
@Table(name = "codigo_recuperacao")
public class CodigoRecuperacao {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @TenantId
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private UUID empresaId;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "hash_codigo", nullable = false, length = 64, updatable = false)
    private String hashCodigo;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected CodigoRecuperacao() {}

    public CodigoRecuperacao(UUID usuarioId, String hashCodigo, Instant agora) {
        this.usuarioId = usuarioId;
        this.hashCodigo = hashCodigo;
        this.criadoEm = agora;
    }

    public void usar(Instant agora) {
        this.usadoEm = agora;
    }

    public UUID getUsuarioId() {
        return usuarioId;
    }
}
