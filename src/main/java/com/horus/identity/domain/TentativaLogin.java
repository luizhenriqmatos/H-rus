package com.horus.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Uma tentativa de login (tabela {@code login_auditoria}). Não é filtrada por empresa: tentativas com
 * e-mail inexistente também são registradas, e o bloqueio precisa enxergar todas.
 */
@Entity
@Table(name = "login_auditoria")
public class TentativaLogin {

    public enum Motivo {
        SENHA_OK,
        SENHA_ERRADA,
        CONTA_INATIVA,
        BLOQUEADO,
        CODIGO_OK,
        CODIGO_ERRADO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254, updatable = false)
    private String email;

    @Column(name = "empresa_id", updatable = false)
    private UUID empresaId;

    @Column(nullable = false, updatable = false)
    private boolean sucesso;

    @Column(nullable = false, length = 40, updatable = false)
    private String motivo;

    @Column(nullable = false, length = 45, updatable = false)
    private String ip;

    @Column(nullable = false, updatable = false)
    private Instant em;

    protected TentativaLogin() {}

    public TentativaLogin(String email, UUID empresaId, Motivo motivo, String ip, Instant em) {
        this.email = Usuario.normalizarEmail(email);
        this.empresaId = empresaId;
        this.motivo = motivo.name();
        this.sucesso = motivo == Motivo.SENHA_OK || motivo == Motivo.CODIGO_OK;
        this.ip = ip.length() > 45 ? ip.substring(0, 45) : ip;
        this.em = em;
    }

    public String getEmail() {
        return email;
    }

    public UUID getEmpresaId() {
        return empresaId;
    }

    public boolean isSucesso() {
        return sucesso;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getIp() {
        return ip;
    }

    public Instant getEm() {
        return em;
    }
}
