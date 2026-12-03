package com.horus.identity.service;

import com.horus.identity.domain.TokenAcesso;
import com.horus.identity.domain.TokenAcesso.Tipo;
import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.TokenAcessoRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.auditoria.Acao;
import com.horus.shared.auditoria.Auditoria;
import com.horus.shared.tenant.TenantContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * "Esqueci a senha". A resposta é sempre a mesma, exista ou não a conta, para não revelar quais e-mails
 * estão cadastrados. Trocar a senha derruba todas as sessões abertas.
 */
@Service
public class RecuperacaoSenhaService {

    static final Duration VALIDADE = Duration.ofMinutes(30);

    private final UsuarioRepository usuarios;
    private final TokenAcessoRepository tokens;
    private final PasswordEncoder codificador;
    private final PoliticaDeSenha politica;
    private final EmailsDeAcesso emails;
    private final EncerradorDeSessoes sessoes;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final Tokens geradorTokens;
    private final Auditoria auditoria;

    RecuperacaoSenhaService(
            UsuarioRepository usuarios,
            TokenAcessoRepository tokens,
            PasswordEncoder codificador,
            PoliticaDeSenha politica,
            EmailsDeAcesso emails,
            EncerradorDeSessoes sessoes,
            TransactionTemplate transacao,
            Clock relogio,
            Tokens geradorTokens,
            Auditoria auditoria) {
        this.geradorTokens = geradorTokens;
        this.auditoria = auditoria;
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.codificador = codificador;
        this.politica = politica;
        this.emails = emails;
        this.sessoes = sessoes;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public void pedir(String email) {
        String normalizado = Usuario.normalizarEmail(email == null ? "" : email);
        Optional<Usuario> usuario = TenantContext.comoSistema(() -> usuarios.findByEmail(normalizado))
                .filter(u -> u.isAtivo() && u.getSenhaHash() != null);
        if (usuario.isEmpty()) {
            return;
        }
        Usuario u = usuario.get();
        String token = geradorTokens.novo();
        Instant agora = relogio.instant();
        TenantContext.executarComo(
                u.getEmpresaId(),
                () -> transacao.execute(status -> {
                    tokens.invalidarPendentes(u.getId(), Tipo.REDEFINIR_SENHA, agora);
                    return tokens.save(new TokenAcesso(
                            u.getId(), Tipo.REDEFINIR_SENHA, geradorTokens.hash(token), agora, agora.plus(VALIDADE)));
                }));
        emails.redefinirSenha(normalizado, token);
    }

    public boolean linkValido(String token) {
        return TenantContext.comoSistema(
                () -> transacao.execute(status -> valido(token).isPresent()));
    }

    public void redefinir(String token, String senha) {
        Instant agora = relogio.instant();
        Usuario alterado = TenantContext.comoSistema(() -> transacao.execute(status -> {
            TokenAcesso t = valido(token)
                    .orElseThrow(() -> new CadastroRecusado("token", "Link inválido ou expirado. Peça um novo."));
            Usuario u = usuarios.findById(t.getUsuarioId()).orElseThrow();
            politica.validar(senha, u.getEmail());
            u.definirSenha(codificador.encode(senha));
            t.usar(agora);
            return u;
        }));
        sessoes.encerrarTodas(alterado.getEmail());
        auditoria.registrar(alterado.getEmpresaId(), alterado.getId(), Acao.SENHA_REDEFINIDA, alterado.getEmail());
    }

    private Optional<TokenAcesso> valido(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Instant agora = relogio.instant();
        return tokens.findByHashTokenAndTipo(geradorTokens.hash(token), Tipo.REDEFINIR_SENHA)
                .filter(t -> t.valido(agora))
                .filter(t -> usuarios.findById(t.getUsuarioId())
                        .map(Usuario::isAtivo)
                        .orElse(false));
    }
}
