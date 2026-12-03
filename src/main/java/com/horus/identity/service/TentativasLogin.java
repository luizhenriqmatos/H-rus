package com.horus.identity.service;

import com.horus.identity.domain.TentativaLogin;
import com.horus.identity.domain.TentativaLogin.Motivo;
import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.TentativaLoginRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.tenant.TenantContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Registro e bloqueio de tentativas de login.
 *
 * <p>Regra: 5 falhas (senha ou código) do mesmo e-mail e IP nos últimos 15 minutos bloqueiam novas
 * tentativas. Tentativas feitas durante o bloqueio também contam como falha, então quem insiste continua
 * bloqueado; quem para fica livre 15 minutos depois da última falha.
 */
@Service
public class TentativasLogin {

    public static final int MAXIMO_FALHAS = 5;
    public static final Duration JANELA = Duration.ofMinutes(15);

    private final TentativaLoginRepository tentativas;
    private final UsuarioRepository usuarios;
    private final Clock relogio;
    private final TransactionTemplate transacao;

    TentativasLogin(
            TentativaLoginRepository tentativas,
            UsuarioRepository usuarios,
            Clock relogio,
            TransactionTemplate transacao) {
        this.tentativas = tentativas;
        this.usuarios = usuarios;
        this.relogio = relogio;
        this.transacao = transacao;
    }

    @Transactional(readOnly = true)
    public boolean bloqueado(String email, String ip) {
        Instant desde = relogio.instant().minus(JANELA);
        return tentativas.countByEmailAndIpAndSucessoFalseAndEmAfter(Usuario.normalizarEmail(email), ip, desde)
                >= MAXIMO_FALHAS;
    }

    /** Últimas 20 tentativas na conta (inclusive com o e-mail digitado errado na senha). */
    @Transactional(readOnly = true)
    public java.util.List<TentativaLogin> ultimas(String email) {
        return tentativas.findTop20ByEmailOrderByEmDesc(Usuario.normalizarEmail(email));
    }

    @Transactional
    public void registrar(String email, UUID empresaId, Motivo motivo, String ip) {
        tentativas.save(new TentativaLogin(email == null ? "" : email, empresaId, motivo, ip, relogio.instant()));
    }

    /**
     * Login completo (senha e, quando exigido, código): grava a data do último acesso. Roda como "sistema"
     * porque, logo após a senha, a empresa ainda não está no contexto da requisição; a transação abre
     * depois do contexto, que é quando o Hibernate lê a empresa.
     */
    public void registrarAcesso(UUID usuarioId) {
        TenantContext.comoSistema(() -> transacao.execute(status -> {
            usuarios.findById(usuarioId).ifPresent(u -> u.registrarLogin(relogio.instant()));
            return null;
        }));
    }
}
