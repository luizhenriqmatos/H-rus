package com.horus.shared.auditoria;

import com.horus.shared.tenant.PertenceAEmpresa;
import com.horus.shared.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Registro de quem fez o quê na empresa. Só grava e lista: nenhuma tela edita ou apaga. Usa SQL direto com
 * a empresa sempre explícita, para funcionar também em telas sem login (aceite de convite, nova senha).
 */
@Service
public class Auditoria {

    public static final int LIMITE_LISTA = 100;

    private final JdbcTemplate jdbc;
    private final Clock relogio;

    Auditoria(JdbcTemplate jdbc, Clock relogio) {
        this.jdbc = jdbc;
        this.relogio = relogio;
    }

    public record Registro(Instant em, Acao acao, String quem, String alvo, String ip) {}

    /** Ação de quem está logado, na empresa dele. */
    public void registrar(Acao acao, String alvo) {
        PertenceAEmpresa quem = logado();
        if (quem == null) {
            throw new IllegalStateException("Ação auditada sem usuário logado: " + acao);
        }
        registrar(quem.empresaId(), quem.id(), acao, alvo);
    }

    /** Ação com empresa e autor explícitos (telas sem login). */
    public void registrar(UUID empresaId, UUID quem, Acao acao, String alvo) {
        jdbc.update(
                "insert into auditoria (empresa_id, usuario_id, acao, alvo, ip, em) values (?, ?, ?, ?, ?, ?)",
                empresaId,
                quem,
                acao.name(),
                alvo == null ? null : limitar(alvo, 200),
                ipAtual(),
                Timestamp.from(relogio.instant()));
    }

    /** Últimas ações da empresa do contexto atual, mais recentes primeiro. */
    public List<Registro> ultimas() {
        UUID empresaId = TenantContext.empresaAtual().orElseThrow();
        return jdbc.query(
                """
                select a.em, a.acao, coalesce(u.nome, '—') as quem, a.alvo, a.ip
                  from auditoria a left join usuario u on u.id = a.usuario_id
                 where a.empresa_id = ?
                 order by a.em desc, a.id desc
                 limit ?
                """,
                (rs, i) -> new Registro(
                        rs.getTimestamp("em").toInstant(),
                        Acao.valueOf(rs.getString("acao")),
                        rs.getString("quem"),
                        rs.getString("alvo"),
                        rs.getString("ip")),
                empresaId,
                LIMITE_LISTA);
    }

    private static PertenceAEmpresa logado() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && autenticacao.getPrincipal() instanceof PertenceAEmpresa p ? p : null;
    }

    private static String ipAtual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            HttpServletRequest requisicao = atributos.getRequest();
            return limitar(requisicao.getRemoteAddr(), 45);
        }
        return null;
    }

    private static String limitar(String texto, int maximo) {
        return texto.length() > maximo ? texto.substring(0, maximo) : texto;
    }
}
