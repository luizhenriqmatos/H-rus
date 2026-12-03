package com.horus.shared.tenant;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Guarda de qual empresa é a requisição atual. O Hibernate lê este valor ao abrir cada sessão e filtra
 * automaticamente toda consulta de entidade marcada com {@code @TenantId}.
 *
 * <p>Sem empresa definida, as consultas usam {@link #NENHUMA} e não retornam nada: esquecer de definir a
 * empresa nunca vaza dados. Só login e cadastro usam {@link #comoSistema}, que enxerga todas.
 */
public final class TenantContext {

    /** Identificador que não pertence a nenhuma empresa: consultas com ele voltam vazias. */
    public static final UUID NENHUMA = new UUID(0L, 0L);

    /** Identificador reservado para operações do sistema que precisam ver todas as empresas. */
    public static final UUID SISTEMA = new UUID(0L, 1L);

    private static final ThreadLocal<UUID> ATUAL = new ThreadLocal<>();

    private TenantContext() {}

    public static UUID atual() {
        UUID id = ATUAL.get();
        return id != null ? id : NENHUMA;
    }

    public static Optional<UUID> empresaAtual() {
        UUID id = ATUAL.get();
        return id == null || id.equals(SISTEMA) ? Optional.empty() : Optional.of(id);
    }

    public static <T> T executarComo(UUID empresaId, Supplier<T> acao) {
        if (empresaId == null || empresaId.equals(NENHUMA) || empresaId.equals(SISTEMA)) {
            throw new IllegalArgumentException("Empresa inválida para o contexto");
        }
        return com(empresaId, acao);
    }

    public static void executarComo(UUID empresaId, Runnable acao) {
        executarComo(empresaId, () -> {
            acao.run();
            return null;
        });
    }

    public static <T> T comoSistema(Supplier<T> acao) {
        return com(SISTEMA, acao);
    }

    /** Usado pelo filtro web: define a empresa da requisição inteira. Sempre pareado com {@link #limpar()}. */
    public static void definir(UUID empresaId) {
        ATUAL.set(empresaId);
    }

    public static void limpar() {
        ATUAL.remove();
    }

    private static <T> T com(UUID id, Supplier<T> acao) {
        UUID anterior = ATUAL.get();
        ATUAL.set(id);
        try {
            return acao.get();
        } finally {
            if (anterior == null) {
                ATUAL.remove();
            } else {
                ATUAL.set(anterior);
            }
        }
    }
}
