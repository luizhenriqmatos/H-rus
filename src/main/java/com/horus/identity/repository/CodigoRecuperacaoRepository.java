package com.horus.identity.repository;

import com.horus.identity.domain.CodigoRecuperacao;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CodigoRecuperacaoRepository extends JpaRepository<CodigoRecuperacao, UUID> {

    Optional<CodigoRecuperacao> findByUsuarioIdAndHashCodigoAndUsadoEmIsNull(UUID usuarioId, String hashCodigo);

    long countByUsuarioIdAndUsadoEmIsNull(UUID usuarioId);

    @Modifying
    @Query("update CodigoRecuperacao c set c.usadoEm = :agora where c.usuarioId = :usuarioId and c.usadoEm is null")
    int invalidarTodos(UUID usuarioId, Instant agora);
}
