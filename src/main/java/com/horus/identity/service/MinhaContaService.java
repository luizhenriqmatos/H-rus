package com.horus.identity.service;

import com.horus.identity.domain.TentativaLogin.Motivo;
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
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Ações da própria pessoa sobre a conta: nome, senha e e-mail. Toda troca sensível pede a senha atual, e um
 * erro de senha conta para o bloqueio de tentativas, como no login.
 */
@Service
public class MinhaContaService {

    static final Duration VALIDADE_EMAIL = Duration.ofHours(24);

    private final UsuarioRepository usuarios;
    private final TokenAcessoRepository tokens;
    private final PasswordEncoder codificador;
    private final PoliticaDeSenha politica;
    private final TentativasLogin tentativas;
    private final EncerradorDeSessoes sessoes;
    private final EmailsDeAcesso emails;
    private final Auditoria auditoria;
    private final Tokens geradorTokens;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    MinhaContaService(
            UsuarioRepository usuarios,
            TokenAcessoRepository tokens,
            PasswordEncoder codificador,
            PoliticaDeSenha politica,
            TentativasLogin tentativas,
            EncerradorDeSessoes sessoes,
            EmailsDeAcesso emails,
            Auditoria auditoria,
            Tokens geradorTokens,
            TransactionTemplate transacao,
            Clock relogio) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.codificador = codificador;
        this.politica = politica;
        this.tentativas = tentativas;
        this.sessoes = sessoes;
        this.emails = emails;
        this.auditoria = auditoria;
        this.geradorTokens = geradorTokens;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Usuario buscar(UUID usuarioId) {
        return usuarios.findById(usuarioId).orElseThrow();
    }

    @Transactional
    public void alterarNome(UUID usuarioId, String nome) {
        String limpo = nome == null ? "" : nome.strip();
        if (limpo.isEmpty() || limpo.length() > 120) {
            throw new CadastroRecusado("nome", "Informe seu nome (até 120 caracteres).");
        }
        buscar(usuarioId).definirNome(limpo);
    }

    /**
     * Troca a senha. Com {@code sairDosOutros}, encerra as outras sessões e mantém a atual.
     *
     * @return quantas sessões foram encerradas
     */
    public int trocarSenha(
            UUID usuarioId, String atual, String nova, boolean sairDosOutros, String sessaoAtual, String ip) {
        Usuario usuario = buscar(usuarioId);
        conferirSenhaAtual(usuario, atual, ip);
        politica.validar(nova, usuario.getEmail());
        String hash = codificador.encode(nova);
        transacao.executeWithoutResult(status -> buscar(usuarioId).definirSenha(hash));
        auditoria.registrar(Acao.SENHA_TROCADA, usuario.getEmail());
        return sairDosOutros ? sessoes.encerrarOutras(usuario.getEmail(), sessaoAtual) : 0;
    }

    /** Envia um link de confirmação para o e-mail novo; nada muda até ele ser aberto. */
    public void pedirTrocaDeEmail(UUID usuarioId, String novo, String senhaAtual, String ip) {
        Usuario usuario = buscar(usuarioId);
        conferirSenhaAtual(usuario, senhaAtual, ip);
        String normalizado = Usuario.normalizarEmail(novo == null ? "" : novo);
        if (!normalizado.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || normalizado.length() > 254) {
            throw new CadastroRecusado("email", "E-mail inválido.");
        }
        if (normalizado.equals(usuario.getEmail())) {
            throw new CadastroRecusado("email", "Esse já é o seu e-mail.");
        }
        if (TenantContext.comoSistema(() -> usuarios.existsByEmail(normalizado))) {
            throw new CadastroRecusado("email", "Este e-mail já tem uma conta no Hórus.");
        }
        String token = geradorTokens.novo();
        Instant agora = relogio.instant();
        transacao.executeWithoutResult(status -> {
            tokens.invalidarPendentes(usuarioId, Tipo.TROCAR_EMAIL, agora);
            tokens.save(new TokenAcesso(
                            usuarioId, Tipo.TROCAR_EMAIL, geradorTokens.hash(token), agora, agora.plus(VALIDADE_EMAIL))
                    .comDado(normalizado));
        });
        emails.confirmarEmailNovo(normalizado, token);
    }

    /**
     * Confirma o e-mail novo pelo link. Encerra todas as sessões (elas estão ligadas ao e-mail antigo) e avisa o
     * endereço antigo.
     *
     * @return o e-mail novo, ou vazio se o link não vale
     */
    public Optional<String> confirmarTrocaDeEmail(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Instant agora = relogio.instant();
        record Troca(Usuario usuario, String antigo, String novo) {}
        Troca troca = TenantContext.comoSistema(() -> transacao.execute(status -> {
            Optional<TokenAcesso> t = tokens.findByHashTokenAndTipo(geradorTokens.hash(token), Tipo.TROCAR_EMAIL)
                    .filter(x -> x.valido(agora));
            if (t.isEmpty() || usuarios.existsByEmail(t.get().getDado())) {
                return null;
            }
            Usuario u = usuarios.findById(t.get().getUsuarioId())
                    .filter(Usuario::isAtivo)
                    .orElse(null);
            if (u == null) {
                return null;
            }
            String antigo = u.getEmail();
            u.trocarEmail(t.get().getDado());
            t.get().usar(agora);
            return new Troca(u, antigo, u.getEmail());
        }));
        if (troca == null) {
            return Optional.empty();
        }
        sessoes.encerrarTodas(troca.antigo());
        auditoria.registrar(
                troca.usuario().getEmpresaId(),
                troca.usuario().getId(),
                Acao.EMAIL_TROCADO,
                troca.antigo() + " → " + troca.novo());
        emails.avisoEmailTrocado(troca.antigo(), troca.novo());
        return Optional.of(troca.novo());
    }

    private void conferirSenhaAtual(Usuario usuario, String senha, String ip) {
        if (tentativas.bloqueado(usuario.getEmail(), ip)) {
            throw new CadastroRecusado("senhaAtual", "Muitas tentativas erradas. Aguarde 15 minutos.");
        }
        if (senha == null || !codificador.matches(senha, usuario.getSenhaHash())) {
            tentativas.registrar(usuario.getEmail(), usuario.getEmpresaId(), Motivo.SENHA_ERRADA, ip);
            throw new CadastroRecusado("senhaAtual", "Senha atual incorreta.");
        }
    }
}
