package com.horus.identity.repository;

import com.horus.identity.domain.TokenAcesso;
import com.horus.identity.domain.TokenAcesso.Tipo;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TokenAcessoRepository extends JpaRepository<TokenAcesso, UUID> {

    Optional<TokenAcesso> findByHashTokenAndTipo(String hashToken, Tipo tipo);

    List<TokenAcesso> findByUsuarioIdAndTipoAndUsadoEmIsNull(UUID usuarioId, Tipo tipo);

    /** Invalida links anteriores do mesmo tipo (ex.: reenvio de convite, novo pedido de senha). */
    @Modifying
    @Query("update TokenAcesso t set t.usadoEm = :agora where t.usuarioId = :usuarioId and t.tipo = :tipo"
            + " and t.usadoEm is null")
    int invalidarPendentes(UUID usuarioId, Tipo tipo, Instant agora);
}
