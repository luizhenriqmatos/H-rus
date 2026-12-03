package com.horus.identity.service;

import com.horus.identity.domain.Papel;
import com.horus.identity.domain.TokenAcesso;
import com.horus.identity.domain.TokenAcesso.Tipo;
import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.EmpresaRepository;
import com.horus.identity.repository.TokenAcessoRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.auditoria.Acao;
import com.horus.shared.auditoria.Auditoria;
import com.horus.shared.tenant.TenantContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Convites: o dono informa e-mail e papel; a pessoa recebe um link de uso único (72 h) e define nome e
 * senha. A conta já existe desde o convite, sem senha, e não consegue entrar até aceitar.
 */
@Service
public class ConviteService {

    static final Duration VALIDADE = Duration.ofHours(72);
    static final Set<Papel> PAPEIS_CONVIDAVEIS = EnumSet.of(Papel.OPERADOR, Papel.CLIENTE);

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final TokenAcessoRepository tokens;
    private final PasswordEncoder codificador;
    private final PoliticaDeSenha politica;
    private final EmailsDeAcesso emails;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final Tokens geradorTokens;
    private final Auditoria auditoria;

    ConviteService(
            UsuarioRepository usuarios,
            EmpresaRepository empresas,
            TokenAcessoRepository tokens,
            PasswordEncoder codificador,
            PoliticaDeSenha politica,
            EmailsDeAcesso emails,
            TransactionTemplate transacao,
            Clock relogio,
            Tokens geradorTokens,
            Auditoria auditoria) {
        this.geradorTokens = geradorTokens;
        this.auditoria = auditoria;
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.tokens = tokens;
        this.codificador = codificador;
        this.politica = politica;
        this.emails = emails;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public record ConviteAberto(String email, String empresa) {}

    /** Convida na empresa do contexto atual. Reenviar para quem ainda não aceitou gera um link novo. */
    public void convidar(String email, Papel papel, String quemConvida) {
        if (!PAPEIS_CONVIDAVEIS.contains(papel)) {
            throw new CadastroRecusado("papel", "Escolha Operador ou Cliente.");
        }
        UUID empresaId = TenantContext.empresaAtual().orElseThrow();
        String normalizado = Usuario.normalizarEmail(email);

        // Busca em todas as empresas (o e-mail é único no Hórus), fora da transação da empresa.
        Optional<Usuario> existente = TenantContext.comoSistema(() -> usuarios.findByEmail(normalizado));
        if (existente.isPresent()
                && !(existente.get().getEmpresaId().equals(empresaId)
                        && existente.get().convitePendente())) {
            throw new CadastroRecusado("email", "Este e-mail já tem uma conta no Hórus.");
        }

        String token = geradorTokens.novo();
        Instant agora = relogio.instant();
        String nomeEmpresa = transacao.execute(status -> {
            Usuario convidado = existente.orElseGet(
                    () -> usuarios.save(new Usuario(nomeProvisorio(normalizado), normalizado, papel)));
            tokens.invalidarPendentes(convidado.getId(), Tipo.CONVITE, agora);
            tokens.save(new TokenAcesso(
                    convidado.getId(), Tipo.CONVITE, geradorTokens.hash(token), agora, agora.plus(VALIDADE)));
            return empresas.findById(empresaId).orElseThrow().getNome();
        });
        auditoria.registrar(
                Acao.CONVITE_ENVIADO, normalizado + " (" + papel.name().toLowerCase() + ")");
        // Envia só depois de gravar: se o banco falhar, ninguém recebe um link que não funciona.
        emails.convite(normalizado, nomeEmpresa, quemConvida, token);
    }

    /** Dados para a tela de aceite, se o link ainda vale. */
    public Optional<ConviteAberto> abrir(String token) {
        return TenantContext.comoSistema(() -> transacao.execute(status -> conviteValido(token)
                .map(t -> new ConviteAberto(
                        usuarios.findById(t.getUsuarioId()).orElseThrow().getEmail(),
                        empresas.findById(t.getEmpresaId()).orElseThrow().getNome()))));
    }

    /** Aceita o convite: define nome e senha e gasta o link. */
    public void aceitar(String token, String nome, String senha) {
        ConviteAberto aberto =
                abrir(token).orElseThrow(() -> new CadastroRecusado("token", "Convite inválido ou expirado."));
        politica.validar(senha, aberto.email());
        String hash = codificador.encode(senha);
        Instant agora = relogio.instant();
        Usuario aceito = TenantContext.comoSistema(() -> transacao.execute(status -> {
            TokenAcesso t = conviteValido(token)
                    .orElseThrow(() -> new CadastroRecusado("token", "Convite inválido ou expirado."));
            Usuario usuario = usuarios.findById(t.getUsuarioId()).orElseThrow();
            usuario.definirNome(nome);
            usuario.definirSenha(hash);
            t.usar(agora);
            return usuario;
        }));
        auditoria.registrar(aceito.getEmpresaId(), aceito.getId(), Acao.CONVITE_ACEITO, aceito.getEmail());
    }

    private Optional<TokenAcesso> conviteValido(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Instant agora = relogio.instant();
        return tokens.findByHashTokenAndTipo(geradorTokens.hash(token), Tipo.CONVITE)
                .filter(t -> t.valido(agora))
                .filter(t -> usuarios.findById(t.getUsuarioId())
                        .map(Usuario::convitePendente)
                        .orElse(false));
    }

    private static String nomeProvisorio(String email) {
        return email.substring(0, email.indexOf('@'));
    }
}
